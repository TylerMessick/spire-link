package com.messickmedia.spirelink.entity;

import com.messickmedia.spirelink.combat.Hit;
import com.messickmedia.spirelink.net.Fx;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.monster.Stray;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The Spire's fiends: Minecraft monsters remade, carried over from Tyler's Slayer Craft demon set. Each keeps its vanilla
 * body and animations with a new hide, glowing eyes and one trick of its own.
 */
public final class Fiends {
    private Fiends() {}

    /** Regenerates fast unless it was cut by a sword skill or parried recently. */
    public static class HollowGhoul extends Zombie {
        private int lastSkillHit = -999;
        public HollowGhoul(EntityType<? extends Zombie> t, Level l) { super(t, l); }
        @Override protected boolean isSunSensitive() { return false; }
        @Override public boolean hurt(DamageSource s, float a) {
            if (s.getEntity() instanceof net.minecraft.world.entity.player.Player) lastSkillHit = tickCount;
            return super.hurt(s, a);
        }
        @Override public void aiStep() {
            super.aiStep();
            if (!level().isClientSide && tickCount % 10 == 0 && tickCount - lastSkillHit > 60 && getHealth() < getMaxHealth()) heal(1.5F);
        }
        @Override protected boolean convertsInWater() { return false; }
    }

    /** Raises the dead: two risen husks every so often. */
    public static class GraveCaller extends Zombie {
        private int raise = 120;
        public GraveCaller(EntityType<? extends Zombie> t, Level l) { super(t, l); }
        @Override protected boolean isSunSensitive() { return false; }
        @Override protected boolean convertsInWater() { return false; }
        @Override public void aiStep() {
            super.aiStep();
            if (!(level() instanceof ServerLevel lvl) || getTarget() == null || --raise > 0) return;
            raise = 220;
            Fx.send(lvl, Fx.TELEGRAPH, 0x8A60C0, (float) getX(), (float) getY() + 0.05F, (float) getZ(), 3, 0, 360, 16);
            for (int i = 0; i < 2; i++) {
                Zombie z = EntityType.HUSK.create(lvl);
                if (z == null) continue;
                z.moveTo(getX() + random.nextDouble() * 4 - 2, getY(), getZ() + random.nextDouble() * 4 - 2, random.nextFloat() * 360, 0);
                z.finalizeSpawn(lvl, lvl.getCurrentDifficultyAt(z.blockPosition()), MobSpawnType.MOB_SUMMONED, null);
                z.setTarget(getTarget());
                z.addTag(com.messickmedia.spirelink.world.Spire.FIELD_TAG);
                lvl.addFreshEntity(z);
                Fx.send(lvl, Fx.PILLAR, 0x8A60C0, (float) z.getX(), (float) z.getY(), (float) z.getZ(), 0.5F, 2.2F, 14);
            }
            playSound(SoundEvents.EVOKER_PREPARE_SUMMON, 1, 0.6F);
        }
    }

    /** Shoots a line of silk that drags you in and slows you. */
    public static class SilkStalker extends Spider {
        private int web = 80;
        public SilkStalker(EntityType<? extends Spider> t, Level l) { super(t, l); }
        @Override public void aiStep() {
            super.aiStep();
            LivingEntity t = getTarget();
            if (!(level() instanceof ServerLevel lvl) || t == null || --web > 0 || distanceTo(t) > 12 || distanceTo(t) < 3) return;
            web = 120;
            Vec3 a = position().add(0, 0.6, 0), b = Hit.chest(t);
            Fx.send(lvl, Fx.THRUST, 0xF0F0E8, (float) a.x, (float) a.y, (float) a.z, (float) b.x, (float) b.y, (float) b.z, 0.1F, 12);
            Vec3 pull = position().subtract(t.position()).normalize().scale(0.9);
            t.setDeltaMovement(pull.x, 0.3, pull.z);
            t.hurtMarked = true;
            t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 2));
        }
    }

    /** A frost archer: its arrows slow, and it shoots in threes. */
    public static class HollowArcher extends Stray {
        public HollowArcher(EntityType<? extends Stray> t, Level l) { super(t, l); }
        @Override public void performRangedAttack(LivingEntity target, float v) {
            for (int i = -1; i <= 1; i++) {
                super.performRangedAttack(target, v);
                if (i < 1) setYRot(getYRot() + 7);
            }
        }
    }

    /** Doesn't blow up the floor: it bursts into a shockwave of embers. */
    public static class EmberFuse extends Creeper {
        public EmberFuse(EntityType<? extends Creeper> t, Level l) { super(t, l); }
        @Override public void tick() {
            if (!level().isClientSide && isAlive() && getSwelling(1) >= 0.99F) {
                ServerLevel lvl = (ServerLevel) level();
                Fx.send(lvl, Fx.RING, 0xFF7A3A, (float) getX(), (float) getY() + 0.1F, (float) getZ(), 4.5F, 16);
                Fx.send(lvl, Fx.BURST, 0xFFB060, (float) getX(), (float) getY() + 0.8F, (float) getZ(), 2F, 40);
                playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.2F, 1.2F);
                for (LivingEntity e : lvl.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(4.5), e -> e != this)) {
                    e.hurt(damageSources().explosion(this, this), 14);
                    e.igniteForSeconds(4);
                    Hit.knock(e, position(), 1.0, 0.5);
                }
                discard();
                return;
            }
            super.tick();
        }
    }

    /** Glides in from the dark and dives at night and day alike. */
    public static class DuskWraith extends Phantom {
        public DuskWraith(EntityType<? extends Phantom> t, Level l) { super(t, l); }
        @Override public boolean isSensitiveToWater() { return false; }
        @Override protected boolean isSunBurnTick() { return false; }
    }

    /** Throws hexes instead of potions: weakness and blindness that make you miss your parries. */
    public static class HexVessel extends Witch {
        public HexVessel(EntityType<? extends Witch> t, Level l) { super(t, l); }
        @Override public void performRangedAttack(LivingEntity target, float v) {
            if (!(level() instanceof ServerLevel lvl)) return;
            Vec3 a = position().add(0, 1.6, 0), b = Hit.chest(target);
            Fx.send(lvl, Fx.THRUST, 0xA050E0, (float) a.x, (float) a.y, (float) a.z, (float) b.x, (float) b.y, (float) b.z, 0.2F, 10);
            target.addEffect(new MobEffectInstance(random.nextBoolean() ? MobEffects.WEAKNESS : MobEffects.DARKNESS, 80, 0));
            target.hurt(damageSources().indirectMagic(this, this), 3);
            playSound(SoundEvents.WITCH_THROW, 1, 0.8F);
        }
    }

    /** A bell-throated ravager: its roar staggers everyone around it. */
    public static class TollingRavager extends Ravager {
        private int toll = 160;
        public TollingRavager(EntityType<? extends Ravager> t, Level l) { super(t, l); }
        @Override public void aiStep() {
            super.aiStep();
            if (!(level() instanceof ServerLevel lvl) || getTarget() == null || --toll > 0) return;
            toll = 200;
            Fx.send(lvl, Fx.RING, 0xFFD27A, (float) getX(), (float) getY() + 1.5F, (float) getZ(), 6, 18);
            playSound(SoundEvents.BELL_BLOCK, 2, 0.5F);
            for (LivingEntity e : lvl.getEntitiesOfClass(net.minecraft.world.entity.player.Player.class, getBoundingBox().inflate(6))) {
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 3));
                e.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 60, 0));
            }
        }
    }
}
