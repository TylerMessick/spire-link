package com.messickmedia.spirelink.entity;

import com.messickmedia.spirelink.combat.Hit;
import com.messickmedia.spirelink.net.Fx;
import com.messickmedia.spirelink.net.Net;
import com.messickmedia.spirelink.world.Floors;
import com.messickmedia.spirelink.world.Spire;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Rhazul, the Ashen Behemoth, lord of floor 20. Stomps (unparryable shockwave), charges (parry it to stagger him),
 * breathes a sweeping cone of fire (unparryable), whips his clubbed tail (parryable), and below half health calls
 * down an eruption of falling magma (unparryable, telegraphed).
 */
public class Rhazul extends Monster {
    public static final int IDLE = 0, STOMP = 1, CHARGE = 2, BREATH = 3, TAIL = 4, ERUPT = 5, STAGGER = 6;
    public static final int[] LEN = {0, 36, 34, 44, 26, 40, 24};
    private static final int PARRYABLE = 0xFFB040, UNPARRYABLE = 0xFF2A3A, FIRE = 0xFF7A2A;

    private static final EntityDataAccessor<Integer> MOVE = SynchedEntityData.defineId(Rhazul.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> MOVE_START = SynchedEntityData.defineId(Rhazul.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(Rhazul.class, EntityDataSerializers.INT);

    private int floor = 20, moveTick, rest = 40, lastPhase;
    private boolean unparryable;
    private Vec3 chargeDir = Vec3.ZERO;
    private final List<Vec3> meteors = new ArrayList<>();
    private String warning = "";
    private int warningTicks;
    private ServerPlayer lastAttacker;

    public Rhazul(EntityType<? extends Rhazul> type, Level level) {
        super(type, level);
        this.xpReward = 400;
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 900)
                .add(Attributes.ATTACK_DAMAGE, 18)
                .add(Attributes.MOVEMENT_SPEED, 0.26)
                .add(Attributes.FOLLOW_RANGE, 48)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.ARMOR, 14)
                .add(Attributes.STEP_HEIGHT, 1.6);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(MOVE, IDLE);
        b.define(MOVE_START, 0);
        b.define(PHASE, 0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
    }

    public void setup(int floor) {
        this.floor = floor;
        var h = getAttribute(Attributes.MAX_HEALTH);
        if (h != null) h.addOrUpdateTransientModifier(new AttributeModifier(com.messickmedia.spirelink.SpireLink.id("floor"), 1700, AttributeModifier.Operation.ADD_VALUE));
        setHealth(getMaxHealth());
    }

    public int move() { return entityData.get(MOVE); }
    public int phase() { return entityData.get(PHASE); }
    public boolean unparryableHit() { return unparryable; }

    public float moveTime(float partial) {
        return Math.max(0, tickCount - entityData.get(MOVE_START) + partial);
    }

    @Override
    protected Component getTypeName() {
        return Component.translatable("entity.spirelink.rhazul");
    }

    @Override public boolean removeWhenFarAway(double d) { return false; }
    @Override public boolean causeFallDamage(float a, float b, DamageSource s) { return false; }
    @Override public boolean fireImmune() { return true; }
    @Override public boolean isPushable() { return false; }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }

    private void start(int m) {
        entityData.set(MOVE, m);
        entityData.set(MOVE_START, tickCount);
        moveTick = 0;
    }

    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (src.getEntity() instanceof ServerPlayer p) lastAttacker = p;
        return super.hurt(src, amount);
    }

    /** Parrying his charge stops him dead and leaves him reeling. */
    public void parried() {
        if (move() != CHARGE) return;
        start(STAGGER);
        setDeltaMovement(Vec3.ZERO);
        rest = 20;
        level().playSound(null, blockPosition(), SoundEvents.RAVAGER_STUNNED, SoundSource.HOSTILE, 1.6F, 0.6F);
    }

    private List<ServerPlayer> near(double r) {
        List<ServerPlayer> out = new ArrayList<>();
        if (level() instanceof ServerLevel sl) for (ServerPlayer p : sl.players()) if (!p.isSpectator() && !p.isCreative() && p.distanceToSqr(this) < r * r) out.add(p);
        return out;
    }

    private Vec3 forward() {
        float yaw = getYRot() * Mth.DEG_TO_RAD;
        return new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
    }

    private void hit(LivingEntity t, float mult, boolean canParry) {
        unparryable = !canParry;
        t.invulnerableTime = 0;
        t.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * mult);
        unparryable = false;
    }

    private void warn(String key) { warning = key; warningTicks = 30; }

    private void telegraph(ServerLevel sl, Vec3 at, float r, float yaw, float arc, int life, boolean parryable) {
        Fx.send(sl, Fx.TELEGRAPH, parryable ? PARRYABLE : UNPARRYABLE, (float) at.x, (float) at.y + 0.05F, (float) at.z, r, yaw, arc, life);
    }

    private void face(Entity e) {
        Vec3 d = e.position().subtract(position());
        float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90;
        setYRot(yaw); setYBodyRot(yaw); setYHeadRot(yaw);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel sl)) return;
        int ph = Mth.clamp(3 - (int) Math.floor(getHealth() / getMaxHealth() * 4 - 1e-4), 0, 3);
        if (ph != lastPhase) {
            lastPhase = ph;
            entityData.set(PHASE, ph);
            start(ph >= 2 ? ERUPT : STAGGER);
            warn(ph >= 2 ? "warning.spirelink.eruption" : "warning.spirelink.roar");
        }
        List<ServerPlayer> players = near(Floors.CHAMBER_R + 8);
        ServerPlayer target = null;
        double best = Double.MAX_VALUE;
        for (ServerPlayer p : players) { double d = p.distanceToSqr(this); if (d < best) { best = d; target = p; } }
        if (target != null) setTarget(target);
        if (warningTicks > 0) warningTicks--;
        if (tickCount % 4 == 0) {
            Net.Boss b = new Net.Boss(getId(), floor, getHealth(), getMaxHealth(), ph, warningTicks > 0 ? warning : "", true);
            for (ServerPlayer p : near(56)) Net.boss(p, b);
        }
        int m = move();
        if (m != IDLE) { moveTick++; run(sl, m, target); return; }
        if (target == null) { getNavigation().stop(); return; }
        getLookControl().setLookAt(target, 20, 20);
        double dist = Math.sqrt(best);
        if (dist > 6) getNavigation().moveTo(target, 1.0); else getNavigation().stop();
        if (--rest > 0) return;
        double r = random.nextDouble();
        // is someone behind him? the tail answers
        Vec3 to = target.position().subtract(position()).multiply(1, 0, 1);
        boolean behind = to.lengthSqr() > 0.01 && to.normalize().dot(forward()) < -0.2;
        int next;
        if (behind && dist < 7) next = TAIL;
        else if (ph >= 2 && r < 0.22) next = ERUPT;
        else if (dist > 10) next = r < 0.6 ? CHARGE : BREATH;
        else if (dist < 6) next = r < 0.5 ? STOMP : (r < 0.8 ? BREATH : TAIL);
        else next = r < 0.5 ? BREATH : CHARGE;
        if (next != TAIL) face(target);
        if (next == CHARGE) chargeDir = to.lengthSqr() > 0.01 ? to.normalize() : forward();
        start(next);
        getNavigation().stop();
        switch (next) {
            case STOMP -> { warn("warning.spirelink.stomp"); telegraph(sl, position(), 7.5F, 0, 360, 20, false); }
            case CHARGE -> { warn(""); telegraph(sl, position(), 16F, (float) (Math.atan2(-chargeDir.x, chargeDir.z) * Mth.RAD_TO_DEG), 24, 14, true); }
            case BREATH -> { warn("warning.spirelink.breath"); telegraph(sl, position(), 10F, getYRot(), 110, 14, false); }
            case TAIL -> { warn(""); telegraph(sl, position(), 7F, getYRot() + 180, 220, 12, true); }
            case ERUPT -> warn("warning.spirelink.eruption");
            default -> { }
        }
        sl.playSound(null, blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 1.8F, 0.5F);
    }

    private void run(ServerLevel sl, int m, ServerPlayer target) {
        int t = moveTick;
        switch (m) {
            case STOMP -> {
                if (t == 20) {
                    Fx.send(sl, Fx.RING, FIRE, (float) getX(), (float) getY() + 0.1F, (float) getZ(), 7.5F, 20);
                    Fx.send(sl, Fx.BURST, 0x4A3E3A, (float) getX(), (float) getY() + 0.4F, (float) getZ(), 3.5F, 50);
                    Fx.send(sl, Fx.BURST, FIRE, (float) getX(), (float) getY() + 0.4F, (float) getZ(), 3.0F, 30);
                    sl.playSound(null, blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.6F, 0.5F);
                    for (ServerPlayer p : near(7.5)) { hit(p, 1.2F, false); Hit.knock(p, position(), 1.0, 0.6); }
                }
            }
            case CHARGE -> {
                if (t < 14 && t % 4 == 0) Fx.send(sl, Fx.BURST, 0x4A3E3A, (float) getX(), (float) getY() + 0.2F, (float) getZ(), 1.0F, 6);
                if (t >= 14 && t <= 30) {
                    setYRot((float) (Math.atan2(-chargeDir.x, chargeDir.z) * Mth.RAD_TO_DEG));
                    setYBodyRot(getYRot());
                    setDeltaMovement(chargeDir.scale(1.05).add(0, getDeltaMovement().y, 0));
                    hurtMarked = true;
                    if (t % 2 == 0) Fx.send(sl, Fx.BURST, FIRE, (float) getX(), (float) getY() + 0.4F, (float) getZ(), 1.4F, 8);
                    for (ServerPlayer p : near(3.2)) {
                        if (p.invulnerableTime > 10) continue;
                        hit(p, 1.3F, true);
                        if (move() == STAGGER) return;
                        Hit.knock(p, position(), 1.4, 0.6);
                    }
                }
            }
            case BREATH -> {
                if (t >= 14 && t <= 38) {
                    float sweep = Mth.lerp((t - 14) / 24F, -50F, 50F);
                    float yaw = getYRot() + sweep;
                    float yr = yaw * Mth.DEG_TO_RAD;
                    Vec3 dir = new Vec3(-Mth.sin(yr), 0, Mth.cos(yr));
                    Vec3 mouth = position().add(forward().scale(4.2)).add(0, 2.6, 0);
                    Vec3 end = mouth.add(dir.scale(10)).add(0, -2.2, 0);
                    Fx.send(sl, Fx.THRUST, FIRE, (float) mouth.x, (float) mouth.y, (float) mouth.z, (float) end.x, (float) end.y, (float) end.z, 1.1F, 6);
                    if (t % 2 == 0) Fx.send(sl, Fx.BURST, 0xFFC060, (float) end.x, (float) end.y + 0.3F, (float) end.z, 1.6F, 10);
                    if (t % 3 == 0) {
                        for (ServerPlayer p : near(11)) {
                            Vec3 to = p.position().subtract(position()).multiply(1, 0, 1);
                            if (to.lengthSqr() < 0.01 || to.normalize().dot(dir) > Math.cos(Math.toRadians(22))) {
                                hit(p, 0.22F, false);
                                p.igniteForSeconds(4);
                            }
                        }
                        sl.playSound(null, blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 1.2F, 0.5F);
                    }
                }
            }
            case TAIL -> {
                if (t == 13) {
                    Vec3 c = position().add(0, 1.4, 0);
                    Fx.send(sl, Fx.SLASH, FIRE, (float) c.x, (float) c.y, (float) c.z, getYRot() + 180, 0, 4, 7F, 220, 10);
                    sl.playSound(null, blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1.8F, 0.4F);
                    for (ServerPlayer p : near(7)) {
                        Vec3 to = p.position().subtract(position()).multiply(1, 0, 1);
                        if (to.lengthSqr() > 0.01 && to.normalize().dot(forward()) > 0.6) continue; // the head side is safe
                        hit(p, 1.0F, true);
                        Hit.knock(p, position(), 1.3, 0.4);
                    }
                }
            }
            case ERUPT -> {
                if (t == 8) {
                    meteors.clear();
                    sl.playSound(null, blockPosition(), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 1.0F, 0.6F);
                    List<ServerPlayer> ps = near(30);
                    for (int i = 0; i < 7; i++) {
                        Vec3 base = ps.isEmpty() ? position() : ps.get(i % ps.size()).position();
                        double a = random.nextDouble() * Math.PI * 2, d = i < ps.size() ? 0 : 2 + random.nextDouble() * 6;
                        double x = base.x + Math.cos(a) * d, z = base.z + Math.sin(a) * d;
                        int y = sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z));
                        Vec3 at = new Vec3(x, y, z);
                        meteors.add(at);
                        telegraph(sl, at, 2.6F, 0, 360, 22, false);
                    }
                }
                if (t == 30) {
                    for (Vec3 at : meteors) {
                        Fx.send(sl, Fx.PILLAR, FIRE, (float) at.x, (float) at.y, (float) at.z, 1.3F, 14F, 18);
                        Fx.send(sl, Fx.RING, FIRE, (float) at.x, (float) at.y + 0.1F, (float) at.z, 2.8F, 14);
                        Fx.send(sl, Fx.BURST, 0xFFC060, (float) at.x, (float) at.y + 0.4F, (float) at.z, 1.6F, 18);
                        for (ServerPlayer p : near(40)) if (p.position().distanceToSqr(at) < 2.6 * 2.6) { hit(p, 1.1F, false); p.igniteForSeconds(5); }
                    }
                    sl.playSound(null, blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2.0F, 0.7F);
                }
            }
            default -> { }
        }
        if (t >= LEN[m]) {
            start(IDLE);
            rest = phase() >= 3 ? 12 + random.nextInt(12) : 24 + random.nextInt(20);
        }
    }

    @Override
    public void die(DamageSource src) {
        super.die(src);
        if (level() instanceof ServerLevel sl) {
            Net.Boss b = new Net.Boss(getId(), floor, 0, getMaxHealth(), 3, "", false);
            for (ServerPlayer p : near(64)) Net.boss(p, b);
            Fx.send(sl, Fx.SHATTER, FIRE, (float) getX(), (float) getY() + 2, (float) getZ());
            Spire.onBossDeath(sl, floor, src.getEntity() instanceof ServerPlayer p ? p : lastAttacker);
            spawnAtLocation(new net.minecraft.world.item.ItemStack(com.messickmedia.spirelink.registry.ModRegistries.MEND_CRYSTAL.get(), 4));
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("floor", floor);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        floor = Math.max(1, tag.getInt("floor"));
    }

    @Override
    public void setTarget(LivingEntity t) {
        if (t == null || t instanceof Player) super.setTarget(t);
    }
}
