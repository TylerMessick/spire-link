package com.messickmedia.spirelink.entity;

import com.messickmedia.spirelink.combat.Hit;
import com.messickmedia.spirelink.net.Fx;
import com.messickmedia.spirelink.registry.ModRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * A Spire beast. One class for every kind; the kind decides the rig, stats and special: swarmers come in clouds,
 * lurkers stay unseen until close, rotmaws spit, hounds leap, hulks slam the ground, gazers fire a freezing beam.
 */
public class Beast extends Monster {
    private final BeastKind kind;
    private int ability = 60;
    /** Client: tick the last attack swing started, for the strike animation. */
    public float attackAnimStart = -100;

    public Beast(EntityType<? extends Beast> type, Level level, BeastKind kind) {
        super(type, level);
        this.kind = kind;
        this.xpReward = 4 + Math.round(kind.health / 8);
        if (kind.rig.flies) {
            this.moveControl = new FlyingMoveControl(this, 20, true);
            this.setNoGravity(true);
        }
    }

    public BeastKind kind() { return kind; }

    public static AttributeSupplier.Builder attributes(BeastKind k) {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, k.health)
                .add(Attributes.ATTACK_DAMAGE, k.damage)
                .add(Attributes.MOVEMENT_SPEED, k.speed)
                .add(Attributes.FLYING_SPEED, k.speed * 1.4)
                .add(Attributes.ARMOR, k.armor)
                .add(Attributes.FOLLOW_RANGE, 28)
                .add(Attributes.KNOCKBACK_RESISTANCE, Math.min(0.9, (k.scale - 0.5) * 0.5));
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        if (kind != null && kind.rig.flies) {
            FlyingPathNavigation nav = new FlyingPathNavigation(this, level);
            nav.setCanOpenDoors(false);
            nav.setCanFloat(true);
            return nav;
        }
        return super.createNavigation(level);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, true));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public boolean causeFallDamage(float d, float m, net.minecraft.world.damagesource.DamageSource s) {
        return !kind.rig.flies && super.causeFallDamage(d, m, s);
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == 4) attackAnimStart = tickCount;
        else super.handleEntityEvent(id);
    }

    @Override
    public boolean doHurtTarget(net.minecraft.world.entity.Entity target) {
        level().broadcastEntityEvent(this, (byte) 4);
        return super.doHurtTarget(target);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (kind.rig.flies && !level().isClientSide && getTarget() != null) {
            LivingEntity t = getTarget();
            Vec3 aim = t.getEyePosition().add(0, 0.4, 0);
            if (distanceTo(t) > 2.2) getMoveControl().setWantedPosition(aim.x, aim.y, aim.z, 1.2);
        }
        if (kind.has(BeastKind.F.AMBUSH) && !level().isClientSide) {
            boolean near = getTarget() != null && distanceTo(getTarget()) < 6;
            setInvisible(!near && getTarget() != null && hurtTime == 0);
        }
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        LivingEntity t = getTarget();
        if (t == null || !(level() instanceof ServerLevel lvl) || --ability > 0) return;
        ability = 60 + random.nextInt(50);
        double dist = distanceTo(t);
        Vec3 from = position().add(0, getBbHeight() * 0.6, 0), to = Hit.chest(t);
        if (kind.has(BeastKind.F.SPIT) && dist < 14) {
            Fx.send(lvl, Fx.THRUST, 0xB4FF50, (float) from.x, (float) from.y, (float) from.z, (float) to.x, (float) to.y, (float) to.z, 0.25F, 10);
            t.hurt(damageSources().mobAttack(this), kind.damage * 0.8F);
            t.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 0));
            playSound(SoundEvents.LLAMA_SPIT, 1, 0.6F);
        } else if (kind.has(BeastKind.F.BEAM) && dist < 18 && hasLineOfSight(t)) {
            Fx.send(lvl, Fx.THRUST, 0xFFF078, (float) from.x, (float) from.y, (float) from.z, (float) to.x, (float) to.y, (float) to.z, 0.35F, 12);
            t.hurt(damageSources().mobAttack(this), kind.damage * 0.9F);
            t.setTicksFrozen(Math.min(t.getTicksRequiredToFreeze() + 60, t.getTicksFrozen() + 80));
            playSound(SoundEvents.GUARDIAN_ATTACK, 1, 1.6F);
        } else if (kind.has(BeastKind.F.LEAP) && dist > 3 && dist < 12 && onGround()) {
            Vec3 d = t.position().subtract(position());
            setDeltaMovement(d.x * 0.18, 0.55 + dist * 0.03, d.z * 0.18);
            hurtMarked = true;
            Fx.send(lvl, Fx.BURST, 0xBEB49C, (float) getX(), (float) getY() + 0.2F, (float) getZ(), 0.8F, 12);
            playSound(SoundEvents.WOLF_GROWL, 1, 0.6F);
        } else if (kind.has(BeastKind.F.SLAM) && dist < 4 + getBbWidth()) {
            level().broadcastEntityEvent(this, (byte) 4);
            Fx.send(lvl, Fx.TELEGRAPH, 0xFF2A3A, (float) getX(), (float) getY() + 0.05F, (float) getZ(), 3.5F, 0, 360, 10);
            com.messickmedia.spirelink.combat.Scheduler.schedule(10, () -> {
                if (!isAlive()) return;
                Fx.send(lvl, Fx.RING, 0x8CC8FF, (float) getX(), (float) getY() + 0.1F, (float) getZ(), 3.8F, 14);
                playSound(SoundEvents.GENERIC_EXPLODE.value(), 0.8F, 0.8F);
                com.messickmedia.spirelink.combat.Defense.forceUnparryable = true;
                for (Player p : lvl.getEntitiesOfClass(Player.class, getBoundingBox().inflate(3.5))) {
                    p.hurt(damageSources().mobAttack(this), kind.damage * 0.8F);
                    Hit.knock(p, position(), 0.9, 0.5);
                }
                com.messickmedia.spirelink.combat.Defense.forceUnparryable = false;
            });
        } else ability = 15;
    }

    /** Swarmers arrive in a cloud of four. */
    public void spawnCompanions(ServerLevel lvl) {
        if (!kind.has(BeastKind.F.SWARM)) return;
        for (int i = 0; i < 3; i++) {
            Beast b = ModRegistries.beast(kind).create(lvl);
            if (b == null) continue;
            b.moveTo(getX() + random.nextDouble() * 2 - 1, getY() + 0.5, getZ() + random.nextDouble() * 2 - 1, random.nextFloat() * 360, 0);
            b.addTag(com.messickmedia.spirelink.world.Spire.FIELD_TAG);
            lvl.addFreshEntity(b);
        }
    }
}
