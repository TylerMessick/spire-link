package com.messickmedia.spirelink.world;

import com.messickmedia.spirelink.SpireLink;
import com.messickmedia.spirelink.combat.Defense;
import com.messickmedia.spirelink.combat.Hit;
import com.messickmedia.spirelink.net.Fx;
import com.messickmedia.spirelink.net.Net;
import com.messickmedia.spirelink.registry.ModRegistries;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Mini-bosses: oversized, named elites of a floor's monsters, each with two telegraphed moves of its own and a boss bar.
 * One guards each non-boss floor's chamber; rarer ones roam the fields.
 */
public final class Elite {
    private Elite() {}

    public enum Kind {
        THORNBACK_BRUTE("thornback_brute", EntityType.ZOMBIE, 1.9, 0x8FD46A),
        SANDFANG_MATRIARCH("sandfang_matriarch", EntityType.SPIDER, 2.1, 0xE8B85A),
        GLOAMBLADE_DUELIST("gloamblade_duelist", EntityType.VINDICATOR, 1.45, 0xC58BFF),
        FROSTBOUND_MARKSMAN("frostbound_marksman", EntityType.STRAY, 1.55, 0x9FDCFF),
        CINDERSKULL_EXECUTIONER("cinderskull_executioner", EntityType.WITHER_SKELETON, 1.6, 0xFF7A3A);

        public final String id;
        final EntityType<?> type;
        final double scale;
        final int color;

        Kind(String id, EntityType<?> type, double scale, int color) {
            this.id = id; this.type = type; this.scale = scale; this.color = color;
        }

        public static Kind forTheme(Theme t) {
            return switch (t.id()) {
                case "dunescar" -> SANDFANG_MATRIARCH;
                case "gloamspire" -> GLOAMBLADE_DUELIST;
                case "rimefrost" -> FROSTBOUND_MARKSMAN;
                case "cinderdeep" -> CINDERSKULL_EXECUTIONER;
                default -> THORNBACK_BRUTE;
            };
        }
    }

    static final class Plan {
        final Kind kind;
        final int floor;
        final boolean guardian;
        int move = -1, t, rest = 40;
        Vec3 aim = Vec3.ZERO;
        Plan(Kind k, int floor, boolean guardian) { this.kind = k; this.floor = floor; this.guardian = guardian; }
    }

    private static final Map<UUID, Plan> PLANS = new HashMap<>();

    public static void clear() { PLANS.clear(); }

    public static int roamingOn(int floor) {
        int n = 0;
        for (Plan p : PLANS.values()) if (p.floor == floor && !p.guardian) n++;
        return n;
    }

    public static boolean isElite(Entity e) {
        return PLANS.containsKey(e.getUUID());
    }

    public static Mob spawn(ServerLevel lvl, Kind kind, int floor, Vec3 at, boolean guardian) {
        Entity e = kind.type.create(lvl);
        if (!(e instanceof Mob mob)) return null;
        mob.moveTo(at.x, at.y, at.z, 90, 0);
        mob.finalizeSpawn(lvl, lvl.getCurrentDifficultyAt(mob.blockPosition()), MobSpawnType.EVENT, null);
        double hp = (guardian ? 90 : 60) + 28 * floor;
        var mh = mob.getAttribute(Attributes.MAX_HEALTH);
        if (mh != null) mh.addOrUpdateTransientModifier(new AttributeModifier(SpireLink.id("elite_health"), hp - mh.getBaseValue(), AttributeModifier.Operation.ADD_VALUE));
        var dmg = mob.getAttribute(Attributes.ATTACK_DAMAGE);
        if (dmg != null) dmg.addOrUpdateTransientModifier(new AttributeModifier(SpireLink.id("elite_damage"), 3 + floor * 0.6, AttributeModifier.Operation.ADD_VALUE));
        var sc = mob.getAttribute(Attributes.SCALE);
        if (sc != null) sc.setBaseValue(kind.scale);
        var kb = mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        if (kb != null) kb.setBaseValue(0.8);
        mob.setHealth(mob.getMaxHealth());
        mob.setPersistenceRequired();
        mob.setCustomName(Component.translatable("elite.spirelink." + kind.id).withColor(kind.color));
        mob.setCustomNameVisible(false);
        if (kind == Kind.CINDERSKULL_EXECUTIONER) mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_AXE));
        if (kind == Kind.THORNBACK_BRUTE) mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.CHAINMAIL_HELMET));
        mob.addTag(Spire.FIELD_TAG);
        mob.addTag("spirelink_elite");
        lvl.addFreshEntity(mob);
        PLANS.put(mob.getUUID(), new Plan(kind, floor, guardian));
        Fx.send(lvl, Fx.PILLAR, kind.color, (float) at.x, (float) at.y, (float) at.z, 1.2F, 5F, 26);
        Fx.send(lvl, Fx.RING, kind.color, (float) at.x, (float) at.y + 0.1F, (float) at.z, 5F, 20);
        lvl.playSound(null, mob.blockPosition(), SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.HOSTILE, 1.2F, 0.7F);
        return mob;
    }

    public static void onDeath(ServerLevel lvl, LivingEntity e, ServerPlayer killer) {
        Plan p = PLANS.remove(e.getUUID());
        if (p == null) return;
        Net.Boss gone = new Net.Boss(e.getId(), p.floor, 0, 1, 0, "", false);
        for (ServerPlayer pl : lvl.players()) if (pl.distanceToSqr(e) < 64 * 64) Net.boss(pl, gone);
        Fx.send(lvl, Fx.SHATTER, p.kind.color, (float) e.getX(), (float) e.getY() + 1, (float) e.getZ());
        e.spawnAtLocation(new ItemStack(ModRegistries.MEND_CRYSTAL.get(), 1 + lvl.random.nextInt(2)));
        if (lvl.random.nextFloat() < (p.guardian ? 0.6F : 0.35F)) e.spawnAtLocation(com.messickmedia.spirelink.item.Loot.common(p.floor, lvl.random));
        for (ServerPlayer pl : lvl.players()) if (pl.distanceToSqr(e) < 40 * 40) com.messickmedia.spirelink.combat.Progress.addXp(pl, 80 + 30L * p.floor);
        if (p.guardian) Spire.onBossDeath(lvl, p.floor, killer);
        else if (killer != null) killer.sendSystemMessage(Component.translatable("message.spirelink.elite_down", Component.translatable("elite.spirelink." + p.kind.id)).withStyle(ChatFormatting.GOLD));
    }

    public static void tick(ServerLevel lvl) {
        for (Iterator<Map.Entry<UUID, Plan>> it = PLANS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Plan> en = it.next();
            Entity e = lvl.getEntity(en.getKey());
            if (!(e instanceof Mob mob) || !mob.isAlive()) { if (e == null || !e.isAlive()) it.remove(); continue; }
            Plan p = en.getValue();
            if (mob.tickCount % 4 == 0) {
                Net.Boss b = new Net.Boss(mob.getId(), p.floor, mob.getHealth(), mob.getMaxHealth(), mob.getHealth() < mob.getMaxHealth() / 2 ? 1 : 0,
                        p.move >= 0 && p.t < 20 ? warning(p) : "", true);
                for (ServerPlayer pl : lvl.players()) if (pl.distanceToSqr(mob) < 28 * 28) Net.boss(pl, b);
            }
            LivingEntity target = mob.getTarget();
            if (target == null || !target.isAlive()) {
                ServerPlayer near = lvl.getNearestPlayer(mob, 24) instanceof ServerPlayer sp && !sp.isCreative() && !sp.isSpectator() ? sp : null;
                if (near != null) mob.setTarget(near);
                continue;
            }
            if (p.move < 0) {
                if (--p.rest > 0) continue;
                p.move = mob.getRandom().nextInt(2);
                p.t = 0;
                p.aim = target.position();
                telegraph(lvl, mob, p, target);
            } else {
                p.t++;
                run(lvl, mob, p, target);
            }
        }
    }

    private static String warning(Plan p) {
        boolean unblockable = switch (p.kind) {
            case THORNBACK_BRUTE -> p.move == 0;
            case FROSTBOUND_MARKSMAN -> p.move == 1;
            case CINDERSKULL_EXECUTIONER -> p.move == 0;
            default -> false;
        };
        return unblockable ? "warning.spirelink.unparryable" : "";
    }

    private static float yawTo(Entity a, Vec3 b) {
        Vec3 d = b.subtract(a.position());
        return (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90;
    }

    private static void telegraph(ServerLevel lvl, Mob mob, Plan p, LivingEntity target) {
        int red = 0xFF2A3A, amber = 0xFFB040;
        float yaw = yawTo(mob, target.position());
        switch (p.kind) {
            case THORNBACK_BRUTE -> {
                if (p.move == 0) Fx.send(lvl, Fx.TELEGRAPH, red, (float) target.getX(), (float) target.getY() + 0.05F, (float) target.getZ(), 4.5F, 0, 360, 22);
                else Fx.send(lvl, Fx.TELEGRAPH, amber, (float) mob.getX(), (float) mob.getY() + 0.05F, (float) mob.getZ(), 4F, yaw, 120, 14);
            }
            case SANDFANG_MATRIARCH -> Fx.send(lvl, Fx.TELEGRAPH, amber, (float) mob.getX(), (float) mob.getY() + 0.05F, (float) mob.getZ(), p.move == 0 ? 14F : 6F, yaw, p.move == 0 ? 16 : 60, 16);
            case GLOAMBLADE_DUELIST -> Fx.send(lvl, Fx.TELEGRAPH, amber, (float) mob.getX(), (float) mob.getY() + 0.05F, (float) mob.getZ(), 9F, yaw, 30, 14);
            case FROSTBOUND_MARKSMAN -> {
                if (p.move == 0) Fx.send(lvl, Fx.TELEGRAPH, amber, (float) mob.getX(), (float) mob.getY() + 0.05F, (float) mob.getZ(), 16F, yaw, 50, 16);
                else Fx.send(lvl, Fx.TELEGRAPH, red, (float) mob.getX(), (float) mob.getY() + 0.05F, (float) mob.getZ(), 6F, 0, 360, 20);
            }
            case CINDERSKULL_EXECUTIONER -> {
                if (p.move == 0) Fx.send(lvl, Fx.TELEGRAPH, red, (float) mob.getX(), (float) mob.getY() + 0.05F, (float) mob.getZ(), 7F, yaw, 80, 20);
                else Fx.send(lvl, Fx.TELEGRAPH, amber, (float) mob.getX(), (float) mob.getY() + 0.05F, (float) mob.getZ(), 4.5F, yaw, 140, 14);
            }
        }
        lvl.playSound(null, mob.blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 0.6F, 1.5F);
    }

    private static void hurt(Mob mob, LivingEntity t, float mult, boolean parryable) {
        Defense.forceUnparryable = !parryable;
        t.invulnerableTime = 0;
        t.hurt(mob.damageSources().mobAttack(mob), (float) mob.getAttributeValue(Attributes.ATTACK_DAMAGE) * mult);
        Defense.forceUnparryable = false;
    }

    private static void inCone(ServerLevel lvl, Mob mob, double r, double arcDeg, float mult, boolean parryable) {
        float yaw = mob.getYRot() * Mth.DEG_TO_RAD;
        Vec3 f = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
        for (ServerPlayer p : lvl.players()) {
            if (p.isSpectator() || p.isCreative() || p.distanceToSqr(mob) > r * r) continue;
            Vec3 to = p.position().subtract(mob.position()).multiply(1, 0, 1);
            if (to.lengthSqr() > 0.01 && to.normalize().dot(f) < Math.cos(Math.toRadians(arcDeg / 2))) continue;
            hurt(mob, p, mult, parryable);
        }
    }

    private static void finish(Plan p, Mob mob) {
        p.move = -1;
        p.rest = 35 + mob.getRandom().nextInt(30);
    }

    private static void run(ServerLevel lvl, Mob mob, Plan p, LivingEntity target) {
        int t = p.t;
        switch (p.kind) {
            case THORNBACK_BRUTE -> {
                if (p.move == 0) { // leap slam onto where the target stood
                    if (t == 10) {
                        Vec3 d = p.aim.subtract(mob.position());
                        mob.setDeltaMovement(d.x * 0.17, 0.95, d.z * 0.17);
                        mob.hurtMarked = true;
                    }
                    if (t >= 16 && (mob.onGround() || t > 40)) {
                        Fx.send(lvl, Fx.RING, p.kind.color, (float) mob.getX(), (float) mob.getY() + 0.1F, (float) mob.getZ(), 4.5F, 16);
                        Fx.send(lvl, Fx.BURST, 0x6B5E50, (float) mob.getX(), (float) mob.getY() + 0.3F, (float) mob.getZ(), 2F, 30);
                        lvl.playSound(null, mob.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 0.9F, 0.8F);
                        for (ServerPlayer pl : lvl.players()) if (!pl.isSpectator() && pl.distanceToSqr(mob) < 4.5 * 4.5) { hurt(mob, pl, 1.3F, false); Hit.knock(pl, mob.position(), 0.8, 0.5); }
                        finish(p, mob);
                    }
                } else if (t == 14) { inCone(lvl, mob, 4, 120, 1.1F, true); slash(lvl, mob, p); finish(p, mob); }
            }
            case SANDFANG_MATRIARCH -> {
                if (p.move == 0) { // web pull
                    if (t == 16) {
                        Vec3 a = mob.position().add(0, 0.8, 0), b = target.position().add(0, 1, 0);
                        Fx.send(lvl, Fx.THRUST, 0xF0F0E8, (float) a.x, (float) a.y, (float) a.z, (float) b.x, (float) b.y, (float) b.z, 0.12F, 12);
                        if (target.distanceToSqr(mob) < 15 * 15 && !(target instanceof ServerPlayer sp && Spire.data(sp).rollTicks > 0)) {
                            Vec3 pull = mob.position().subtract(target.position()).normalize().scale(1.3);
                            target.setDeltaMovement(pull.x, 0.4, pull.z);
                            target.hurtMarked = true;
                            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 2));
                        }
                        lvl.playSound(null, mob.blockPosition(), SoundEvents.SPIDER_AMBIENT, SoundSource.HOSTILE, 1.4F, 0.6F);
                        finish(p, mob);
                    }
                } else { // pounce
                    if (t == 14) {
                        Vec3 d = p.aim.subtract(mob.position());
                        mob.setDeltaMovement(d.x * 0.2, 0.5, d.z * 0.2);
                        mob.hurtMarked = true;
                    }
                    if (t == 24) { inCone(lvl, mob, 3.5, 360, 1.2F, true); finish(p, mob); }
                }
            }
            case GLOAMBLADE_DUELIST -> { // three dashing cuts
                if (t == 14 || t == 22 || t == 30) {
                    Vec3 d = target.position().subtract(mob.position()).multiply(1, 0, 1);
                    if (d.lengthSqr() > 0.01) d = d.normalize();
                    Vec3 a = mob.position();
                    mob.setYRot(yawTo(mob, target.position()));
                    mob.setDeltaMovement(d.scale(1.4).add(0, 0.1, 0));
                    mob.hurtMarked = true;
                    Vec3 b = a.add(d.scale(4));
                    Fx.send(lvl, Fx.AFTERIMAGE, p.kind.color, (float) a.x, (float) a.y + 1, (float) a.z, (float) b.x, (float) b.y + 1, (float) b.z, 10);
                    lvl.playSound(null, mob.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1.2F, 1.3F);
                }
                if (t == 17 || t == 25 || t == 33) { inCone(lvl, mob, 3.2, 160, 0.8F, true); slash(lvl, mob, p); }
                if (t >= 34) finish(p, mob);
            }
            case FROSTBOUND_MARKSMAN -> {
                if (p.move == 0) { // fan volley
                    if (t == 16) {
                        for (int i = -2; i <= 2; i++) {
                            Arrow arrow = new Arrow(lvl, mob, new ItemStack(Items.ARROW), null);
                            float yaw = yawTo(mob, target.position()) + i * 9;
                            arrow.shootFromRotation(mob, -6, yaw, 0, 2.2F, 1.0F);
                            arrow.setBaseDamage(2 + p.floor * 0.4);
                            arrow.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
                            lvl.addFreshEntity(arrow);
                        }
                        lvl.playSound(null, mob.blockPosition(), SoundEvents.SKELETON_SHOOT, SoundSource.HOSTILE, 1.5F, 0.8F);
                        finish(p, mob);
                    }
                } else if (t == 20) { // frost nova
                    Fx.send(lvl, Fx.RING, p.kind.color, (float) mob.getX(), (float) mob.getY() + 0.1F, (float) mob.getZ(), 6F, 18);
                    Fx.send(lvl, Fx.BURST, 0xE8F8FF, (float) mob.getX(), (float) mob.getY() + 1, (float) mob.getZ(), 2F, 40);
                    lvl.playSound(null, mob.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 1.5F, 0.5F);
                    for (ServerPlayer pl : lvl.players()) if (!pl.isSpectator() && pl.distanceToSqr(mob) < 36) {
                        hurt(mob, pl, 0.8F, false);
                        pl.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 3));
                        pl.setTicksFrozen(Math.max(pl.getTicksFrozen(), 160));
                    }
                    finish(p, mob);
                }
            }
            case CINDERSKULL_EXECUTIONER -> {
                if (p.move == 0) { // flame sweep
                    if (t >= 20 && t <= 30) {
                        float yaw = mob.getYRot() + (t - 25) * 8;
                        Vec3 c = mob.position().add(0, 1.6, 0);
                        if (t % 2 == 0) Fx.send(lvl, Fx.SLASH, 0xFF7A3A, (float) c.x, (float) c.y, (float) c.z, yaw, 0, 2, 6.5F, 40, 8);
                        if (t == 25) {
                            inCone(lvl, mob, 7, 80, 1.2F, false);
                            for (ServerPlayer pl : lvl.players()) if (pl.distanceToSqr(mob) < 49) pl.igniteForSeconds(3);
                            lvl.playSound(null, mob.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 1.5F, 0.6F);
                        }
                    }
                    if (t > 30) finish(p, mob);
                } else if (t == 14) { inCone(lvl, mob, 4.5, 140, 1.3F, true); slash(lvl, mob, p); finish(p, mob); }
            }
        }
        if (t > 60) finish(p, mob);
    }

    private static void slash(ServerLevel lvl, Mob mob, Plan p) {
        Vec3 c = mob.position().add(0, mob.getBbHeight() * 0.55, 0);
        Fx.send(lvl, Fx.SLASH, p.kind.color, (float) c.x, (float) c.y, (float) c.z, mob.getYRot(), 0, 35, (float) (2.2 * p.kind.scale), 140, 9);
        lvl.playSound(null, mob.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1.2F, 0.7F);
    }
}
