package com.messickmedia.spirelink.combat;

import com.messickmedia.spirelink.Linker;
import com.messickmedia.spirelink.entity.Kaos;
import com.messickmedia.spirelink.net.Fx;
import com.messickmedia.spirelink.net.Net;
import com.messickmedia.spirelink.world.Spire;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

/**
 * Rolls and parries. A roll is a short dash with invulnerability frames. A parry needs a weapon in hand and opens a
 * short window: a parryable hit in that window is cancelled and the attacker is staggered. Kaos's slam, roar and the
 * last turn of his frenzy, explosions and magic can't be parried.
 */
public final class Defense {
    private Defense() {}

    public static final int PARRY_WINDOW = 6, PARRY_COOLDOWN = 18, ROLL_IFRAMES = 8, ROLL_COOLDOWN = 22;

    public static void tick(Linker d) {
        if (d.parryTicks > 0) d.parryTicks--;
        if (d.parryCooldown > 0) d.parryCooldown--;
        if (d.rollTicks > 0) d.rollTicks--;
        if (d.rollCooldown > 0) d.rollCooldown--;
    }

    public static void parry(ServerPlayer p) {
        Linker d = Spire.data(p);
        if (WeaponClass.of(p.getMainHandItem()) == null || d.parryCooldown > 0 || d.freezeTicks > 0 || d.rollTicks > 0) return;
        d.parryTicks = PARRY_WINDOW;
        d.parryCooldown = PARRY_COOLDOWN;
        p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
        p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_WEAK, SoundSource.PLAYERS, 0.6F, 1.6F);
    }

    /** dir: 0 forward, 1 back, 2 left, 3 right, relative to where the player looks. */
    public static void roll(ServerPlayer p, int dir) {
        Linker d = Spire.data(p);
        if (d.rollCooldown > 0 || d.freezeTicks > 0 || d.chargeTicks > 0 || !p.onGround()) return;
        float yaw = (p.getYRot() + switch (dir) { case 1 -> 180; case 2 -> -90; case 3 -> 90; default -> 0; }) * Mth.DEG_TO_RAD;
        Vec3 v = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
        d.rollTicks = ROLL_IFRAMES;
        d.rollCooldown = ROLL_COOLDOWN;
        p.setDeltaMovement(v.scale(0.95).add(0, 0.12, 0));
        p.hurtMarked = true;
        p.level().playSound(null, p.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 0.8F, 0.8F);
        Fx.send(p.serverLevel(), Fx.BURST, 0xCFC6B4, (float) p.getX(), (float) p.getY() + 0.1F, (float) p.getZ(), 0.6F, 8);
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new Net.Roll(p.getId(), (float) Math.atan2(-v.x, v.z)));
    }

    /** Set while a mini-boss lands a blow that can't be parried. */
    public static boolean forceUnparryable;

    public static boolean unparryable(DamageSource src) {
        if (forceUnparryable) return true;
        if (src.is(DamageTypeTags.IS_EXPLOSION) || src.is(DamageTypeTags.BYPASSES_ARMOR) || src.is(DamageTypeTags.IS_FIRE) || src.is(DamageTypeTags.IS_FALL)) return true;
        Entity attacker = src.getEntity();
        return (attacker instanceof Kaos k && k.unparryableHit()) || (attacker instanceof com.messickmedia.spirelink.entity.Rhazul r && r.unparryableHit());
    }

    /** Returns true if the hit is cancelled by a roll or a parry. */
    public static boolean onIncoming(ServerPlayer p, DamageSource src) {
        Linker d = Spire.data(p);
        Entity attacker = src.getEntity();
        if (d.rollTicks > 0 && attacker != null) return true;
        if (d.parryTicks <= 0 || unparryable(src) || WeaponClass.of(p.getMainHandItem()) == null) return false;
        Entity direct = src.getDirectEntity();
        // must be facing the hit (within 120 degrees)
        Entity from = direct != null ? direct : attacker;
        if (from != null) {
            Vec3 to = from.position().subtract(p.position()).multiply(1, 0, 1);
            Vec3 look = p.getLookAngle().multiply(1, 0, 1);
            if (to.lengthSqr() > 1e-4 && look.lengthSqr() > 1e-4 && to.normalize().dot(look.normalize()) < -0.5) return false;
        }
        d.parryTicks = 0;
        d.parryCooldown = 4; // a clean parry lets you parry again quickly
        ServerLevel lvl = p.serverLevel();
        Vec3 c = p.position().add(p.getLookAngle().multiply(1, 0, 1).normalize().scale(0.7)).add(0, 1.25, 0);
        Fx.send(lvl, Fx.BURST, 0xFFD27A, (float) c.x, (float) c.y, (float) c.z, 0.7F, 22);
        Fx.send(lvl, Fx.RING, 0xFFFFFF, (float) c.x, (float) c.y, (float) c.z, 1.4F, 8);
        Fx.send(lvl, Fx.DAMAGE, 0xFFD27A, (float) c.x, (float) c.y + 0.5F, (float) c.z, -1, 2);
        lvl.playSound(null, p.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.5F, 1.9F);
        lvl.playSound(null, p.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1.0F, 1.3F);
        if (direct instanceof Projectile proj) {
            proj.setDeltaMovement(proj.getDeltaMovement().scale(-0.6));
            proj.setOwner(p);
            proj.hurtMarked = true;
        }
        if (attacker instanceof Kaos k) k.parried();
        else if (attacker instanceof com.messickmedia.spirelink.entity.Rhazul r) r.parried();
        else if (attacker instanceof LivingEntity le && direct == attacker) {
            Hit.knock(le, p.position(), 0.9, 0.25);
            le.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 3));
            le.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 1));
        }
        // reward: shave time off skill cooldowns
        for (int i = 0; i < 3; i++) d.cooldown[i] = Math.max(0, d.cooldown[i] - 20);
        Net.sync(p);
        return true;
    }
}
