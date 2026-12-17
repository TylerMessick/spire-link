package com.messickmedia.spirelink.entity;

import com.messickmedia.spirelink.combat.Hit;
import com.messickmedia.spirelink.net.Fx;
import com.messickmedia.spirelink.net.Net;
import com.messickmedia.spirelink.world.Floors;
import com.messickmedia.spirelink.world.Spire;
import com.messickmedia.spirelink.world.Theme;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Kaos, the Undead Ruler: the Sovereign waiting at the top of every floor. Four HP stacks; each lost stack makes him
 * stagger and roar, and the last one sends him into a frenzy. Every attack is telegraphed on the ground: amber can be
 * parried, red cannot (slam, roar, the frenzy's last turn).
 */
public class Kaos extends Monster {
    public static final int IDLE = 0, CLEAVE = 1, SLAM = 2, CHARGE = 3, ROAR = 4, FRENZY = 5, STAGGER = 6;
    public static final int[] LEN = {0, 32, 38, 28, 32, 40, 24};
    private static final int PARRYABLE = 0xFFB040, UNPARRYABLE = 0xFF2A3A;

    private static final EntityDataAccessor<Integer> FLOOR = SynchedEntityData.defineId(Kaos.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> MOVE = SynchedEntityData.defineId(Kaos.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> MOVE_START = SynchedEntityData.defineId(Kaos.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(Kaos.class, EntityDataSerializers.INT);

    private int moveTick, rest = 30, lastPhase;
    private boolean unparryable;
    private Vec3 chargeDir = Vec3.ZERO;
    private String warning = "";
    private int warningTicks;
    private ServerPlayer lastAttacker;

    public Kaos(EntityType<? extends Kaos> type, Level level) {
        super(type, level);
        this.xpReward = 200;
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 400)
                .add(Attributes.ATTACK_DAMAGE, 10)
                .add(Attributes.MOVEMENT_SPEED, 0.24)
                .add(Attributes.FOLLOW_RANGE, 48)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.ARMOR, 10)
                .add(Attributes.STEP_HEIGHT, 1.1);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(FLOOR, 1);
        b.define(MOVE, IDLE);
        b.define(MOVE_START, 0);
        b.define(PHASE, 0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
    }

    public void setup(int floor) {
        entityData.set(FLOOR, floor);
        double hp = 300 + 140 * floor;
        double dmg = 9 + floor * 0.7;
        var h = getAttribute(Attributes.MAX_HEALTH);
        if (h != null) h.addOrUpdateTransientModifier(new AttributeModifier(com.messickmedia.spirelink.SpireLink.id("floor"), hp - 400, AttributeModifier.Operation.ADD_VALUE));
        var a = getAttribute(Attributes.ATTACK_DAMAGE);
        if (a != null) a.setBaseValue(dmg);
        setHealth(getMaxHealth());
    }

    public int floor() { return entityData.get(FLOOR); }
    public int move() { return entityData.get(MOVE); }
    public int phase() { return entityData.get(PHASE); }
    public boolean enraged() { return phase() >= 3; }
    public boolean unparryableHit() { return unparryable; }
    public Theme theme() { return Theme.of(floor()); }

    /** Client: ticks since the current move began, including the partial tick. */
    public float moveTime(float partial) {
        return Math.max(0, tickCount - entityData.get(MOVE_START) + partial);
    }

    public static Component title(int floor) {
        return Component.translatable("entity.spirelink.kaos.title", Floors.roman(floor));
    }

    @Override
    protected Component getTypeName() {
        return Component.translatable("entity.spirelink.kaos");
    }

    @Override public boolean removeWhenFarAway(double d) { return false; }
    @Override public boolean causeFallDamage(float a, float b, DamageSource s) { return false; }
    @Override public boolean fireImmune() { return true; }
    @Override public boolean isPushable() { return false; }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }

    private void start(int move) {
        entityData.set(MOVE, move);
        entityData.set(MOVE_START, tickCount);
        moveTick = 0;
    }

    private void warn(String key) {
        warning = key;
        warningTicks = 30;
    }

    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (src.getEntity() instanceof ServerPlayer p) lastAttacker = p;
        if (move() == ROAR && moveTick < 20) amount *= 0.3F; // braced while roaring
        return super.hurt(src, amount);
    }

    /** A player parried one of his blows: he reels and is open. */
    public void parried() {
        if (move() == FRENZY || move() == STAGGER) return;
        start(STAGGER);
        rest = 10;
        level().playSound(null, blockPosition(), SoundEvents.SKELETON_HURT, SoundSource.HOSTILE, 1.5F, 0.5F);
        if (level() instanceof ServerLevel sl) Fx.send(sl, Fx.BURST, 0xFFE0A0, (float) getX(), (float) getY() + 3.2F, (float) getZ(), 1.0F, 20);
    }

    private List<ServerPlayer> nearPlayers(double r) {
        List<ServerPlayer> out = new ArrayList<>();
        if (level() instanceof ServerLevel sl) for (ServerPlayer p : sl.players()) if (!p.isSpectator() && !p.isCreative() && p.distanceToSqr(this) < r * r) out.add(p);
        return out;
    }

    private Vec3 forward() {
        float yaw = getYRot() * Mth.DEG_TO_RAD;
        return new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
    }

    private void telegraph(float radius, float yaw, float arc, int life, boolean parryable) {
        if (level() instanceof ServerLevel sl)
            Fx.send(sl, Fx.TELEGRAPH, parryable ? PARRYABLE : UNPARRYABLE, (float) getX(), (float) getY() + 0.05F, (float) getZ(), radius, yaw, arc, life);
    }

    private void strike(LivingEntity t, float mult, boolean canParry) {
        unparryable = !canParry;
        t.invulnerableTime = 0;
        t.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * mult);
        unparryable = false;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel sl)) return;
        int ph = Mth.clamp(3 - (int) Math.floor(getHealth() / getMaxHealth() * 4 - 1e-4), 0, 3);
        if (ph != lastPhase) {
            lastPhase = ph;
            entityData.set(PHASE, ph);
            start(ROAR);
            warn(ph == 3 ? "warning.spirelink.enraged" : "warning.spirelink.roar");
            telegraph(7, 0, 360, 14, false);
        }
        List<ServerPlayer> players = nearPlayers(Floors.CHAMBER_R + 6);
        ServerPlayer target = null;
        double best = Double.MAX_VALUE;
        for (ServerPlayer p : players) { double d = p.distanceToSqr(this); if (d < best) { best = d; target = p; } }
        if (target != null) setTarget(target);
        if (warningTicks > 0) warningTicks--;
        if (tickCount % 4 == 0) {
            Net.Boss b = new Net.Boss(getId(), floor(), getHealth(), getMaxHealth(), ph, warningTicks > 0 ? warning : "", true);
            for (ServerPlayer p : nearPlayers(48)) Net.boss(p, b);
        }
        int m = move();
        if (m != IDLE) { moveTick++; runMove(sl, m, target); return; }
        if (target == null) { getNavigation().stop(); return; }
        getLookControl().setLookAt(target, 30, 30);
        double dist = Math.sqrt(best);
        if (dist > 4.2) getNavigation().moveTo(target, enraged() ? 1.35 : 1.0);
        else getNavigation().stop();
        if (--rest > 0) return;
        // choose a move
        double r = random.nextDouble();
        int next;
        if (enraged() && r < 0.3) next = FRENZY;
        else if (dist > 8) next = r < 0.6 ? CHARGE : SLAM;
        else if (dist < 4.8) next = r < 0.55 ? CLEAVE : (r < 0.85 ? SLAM : CHARGE);
        else next = r < 0.5 ? CHARGE : CLEAVE;
        if (next == CHARGE) chargeDir = target.position().subtract(position()).multiply(1, 0, 1).normalize();
        faceTowards(target);
        start(next);
        getNavigation().stop();
        switch (next) {
            case CLEAVE -> { warn(""); telegraph(5.5F, getYRot(), 130, 18, true); }
            case SLAM -> { warn("warning.spirelink.slam"); telegraph(6.5F, 0, 360, 22, false); }
            case CHARGE -> { warn(""); telegraph(12F, (float) (Math.atan2(-chargeDir.x, chargeDir.z) * Mth.RAD_TO_DEG), 22, 14, true); }
            case FRENZY -> { warn("warning.spirelink.frenzy"); telegraph(5.5F, 0, 360, 30, true); }
            default -> { }
        }
        level().playSound(null, blockPosition(), SoundEvents.WITHER_SKELETON_AMBIENT, SoundSource.HOSTILE, 1.4F, 0.55F);
    }

    private void faceTowards(Entity e) {
        Vec3 d = e.position().subtract(position());
        float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90;
        setYRot(yaw); setYBodyRot(yaw); setYHeadRot(yaw);
    }

    private void runMove(ServerLevel sl, int m, ServerPlayer target) {
        int t = moveTick;
        switch (m) {
            case CLEAVE -> {
                if (t == 19) {
                    Vec3 c = position().add(0, 1.8, 0);
                    Fx.send(sl, Fx.SLASH, 0x7DFFB0, (float) c.x, (float) c.y, (float) c.z, getYRot(), 0, 80, 5.2F, 150, 10);
                    sl.playSound(null, blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1.6F, 0.5F);
                    for (ServerPlayer p : nearPlayers(6.2)) {
                        Vec3 to = p.position().subtract(position()).multiply(1, 0, 1);
                        if (to.lengthSqr() < 1e-3 || to.normalize().dot(forward()) > Math.cos(Math.toRadians(65))) strike(p, 1.0F, true);
                    }
                }
            }
            case SLAM -> {
                if (t == 23) {
                    Fx.send(sl, Fx.RING, 0x7DFFB0, (float) getX(), (float) getY() + 0.1F, (float) getZ(), 6.5F, 18);
                    Fx.send(sl, Fx.BURST, 0x6B5E50, (float) getX(), (float) getY() + 0.4F, (float) getZ(), 3.0F, 40);
                    sl.playSound(null, blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.2F, 0.6F);
                    for (ServerPlayer p : nearPlayers(6.5)) {
                        strike(p, 1.25F, false);
                        Hit.knock(p, position(), 0.9, 0.55);
                    }
                }
            }
            case CHARGE -> {
                if (t >= 14 && t <= 26) {
                    setYRot((float) (Math.atan2(-chargeDir.x, chargeDir.z) * Mth.RAD_TO_DEG));
                    setYBodyRot(getYRot());
                    setDeltaMovement(chargeDir.scale(0.95).add(0, getDeltaMovement().y, 0));
                    hurtMarked = true;
                    if (t % 3 == 0) Fx.send(sl, Fx.BURST, 0x6B5E50, (float) getX(), (float) getY() + 0.2F, (float) getZ(), 0.8F, 6);
                    for (ServerPlayer p : nearPlayers(2.4)) {
                        if (p.invulnerableTime > 10) continue;
                        strike(p, 1.1F, true);
                        Hit.knock(p, position(), 1.1, 0.4);
                    }
                }
            }
            case ROAR -> {
                if (t == 8) {
                    sl.playSound(null, blockPosition(), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 0.8F, 1.4F);
                    Fx.send(sl, Fx.RING, 0x7DFFB0, (float) getX(), (float) getY() + 2.5F, (float) getZ(), 8F, 20);
                    for (ServerPlayer p : nearPlayers(7)) {
                        strike(p, 0.35F, false);
                        Hit.knock(p, position(), 1.0, 0.3);
                        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 1));
                    }
                    if (phase() >= 2) summonGuards(sl, phase() == 3 ? 3 : 2);
                }
            }
            case FRENZY -> {
                if (t >= 6 && t <= 34 && t % 5 == 0) {
                    boolean last = t >= 30;
                    Vec3 c = position().add(0, 1.8, 0);
                    Fx.send(sl, Fx.SLASH, last ? 0xFF4050 : 0x7DFFB0, (float) c.x, (float) c.y, (float) c.z, getYRot() + t * 40, 0, 4, 5.4F, 360, 8);
                    sl.playSound(null, blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1.4F, 0.6F + t * 0.01F);
                    for (ServerPlayer p : nearPlayers(5.6)) strike(p, last ? 1.1F : 0.6F, !last);
                    if (target != null && t < 30) setDeltaMovement(target.position().subtract(position()).multiply(1, 0, 1).normalize().scale(0.35));
                    if (t == 25) telegraph(5.6F, 0, 360, 8, false);
                }
            }
            default -> { }
        }
        if (t >= LEN[m]) {
            start(IDLE);
            rest = enraged() ? 10 + random.nextInt(12) : 22 + random.nextInt(20);
        }
    }

    private void summonGuards(ServerLevel sl, int n) {
        Theme th = theme();
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n + random.nextDouble();
            Entity e = th.mobs().get(random.nextInt(th.mobs().size())).get().create(sl);
            if (!(e instanceof Mob mob)) continue;
            mob.moveTo(getX() + Math.cos(a) * 5, getY() + 0.2, getZ() + Math.sin(a) * 5, random.nextFloat() * 360, 0);
            mob.finalizeSpawn(sl, sl.getCurrentDifficultyAt(mob.blockPosition()), net.minecraft.world.entity.MobSpawnType.MOB_SUMMONED, null);
            Spire.scale(mob, floor(), 1.1);
            mob.addTag(Spire.FIELD_TAG);
            sl.addFreshEntity(mob);
            Fx.send(sl, Fx.PILLAR, 0x7DFFB0, (float) mob.getX(), (float) mob.getY(), (float) mob.getZ(), 0.7F, 3F, 16);
        }
    }

    @Override
    public void die(DamageSource src) {
        super.die(src);
        if (level() instanceof ServerLevel sl) {
            Net.Boss b = new Net.Boss(getId(), floor(), 0, getMaxHealth(), 3, "", false);
            for (ServerPlayer p : nearPlayers(64)) Net.boss(p, b);
            Fx.send(sl, Fx.SHATTER, 0x7DFFB0, (float) getX(), (float) getY() + 2, (float) getZ());
            ServerPlayer last = src.getEntity() instanceof ServerPlayer p ? p : lastAttacker;
            Spire.onBossDeath(sl, floor(), last);
            spawnAtLocation(new net.minecraft.world.item.ItemStack(com.messickmedia.spirelink.registry.ModRegistries.MEND_CRYSTAL.get(), 2 + random.nextInt(2)));
            if (random.nextFloat() < 0.5F) spawnAtLocation(com.messickmedia.spirelink.item.Loot.common(floor(), random));
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("floor", floor());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(FLOOR, Math.max(1, tag.getInt("floor")));
    }

    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        return effect.getEffect() != MobEffects.POISON && effect.getEffect() != MobEffects.WITHER && super.canBeAffected(effect);
    }

    @Override
    public boolean isAlliedTo(Entity other) {
        return other instanceof Monster || super.isAlliedTo(other);
    }

    @Override
    public void setTarget(LivingEntity t) {
        if (t == null || t instanceof Player) super.setTarget(t);
    }
}
