package com.messickmedia.spirelink.entity;

import com.messickmedia.spirelink.world.Shop;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * Spire villagers: hooded townsfolk who wander their village, chat when you talk to them, and (as merchants) trade
 * gear for points. Their own cube model, never a vanilla villager. They can't be hurt and never despawn.
 */
public class Folk extends PathfinderMob {
    public static final int VARIANTS = 6;
    public static final int FOLK = 0, MERCHANT = 1, GUARD = 2;
    private static final EntityDataAccessor<Integer> VARIANT = SynchedEntityData.defineId(Folk.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ROLE = SynchedEntityData.defineId(Folk.class, EntityDataSerializers.INT);
    private int floor = 1, homeR = 14;
    private BlockPos home = BlockPos.ZERO;
    private int chatCooldown;

    public Folk(EntityType<? extends Folk> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setInvulnerable(true);
    }

    public static AttributeSupplier.Builder attributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, 0.24).add(Attributes.FOLLOW_RANGE, 16);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(VARIANT, 0);
        b.define(ROLE, FOLK);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MoveTowardsRestrictionGoal(this, 0.6));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.5) {
            @Override public boolean canUse() { return role() != MERCHANT && super.canUse(); }
        });
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8F));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    /** Sets who this is and where they live; folk wander within radius of home, merchants stay at their stall. */
    public Folk setup(int floor, int role, int variant, BlockPos home, int radius) {
        this.floor = floor;
        this.home = home;
        this.homeR = radius;
        entityData.set(ROLE, role);
        entityData.set(VARIANT, Math.floorMod(variant, VARIANTS));
        restrictTo(home, radius);
        String key = role == MERCHANT ? "npc.spirelink.merchant" : role == GUARD ? "npc.spirelink.guard" : "npc.spirelink.folk." + Math.floorMod(variant, VARIANTS);
        setCustomName(role == MERCHANT ? Component.translatable(key, floor) : Component.translatable(key));
        setCustomNameVisible(role == MERCHANT);
        return this;
    }

    public int variant() { return entityData.get(VARIANT); }
    public int role() { return entityData.get(ROLE); }
    public int floor() { return floor; }

    @Override
    public void tick() {
        super.tick();
        if (chatCooldown > 0) chatCooldown--;
        if (role() == MERCHANT && !level().isClientSide && home != BlockPos.ZERO && distanceToSqr(home.getX() + 0.5, home.getY(), home.getZ() + 0.5) > 2.5) {
            moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, getYRot(), 0);
        }
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player instanceof ServerPlayer sp) {
            getLookControl().setLookAt(player);
            if (role() == MERCHANT) {
                Shop.open(sp, this);
                level().playSound(null, blockPosition(), SoundEvents.VILLAGER_TRADE, SoundSource.NEUTRAL, 0.6F, 1.5F);
            } else if (chatCooldown <= 0) {
                chatCooldown = 30;
                int line = sp.getRandom().nextInt(12);
                sp.displayClientMessage(Component.translatable("npc.spirelink.says", getName(), Component.translatable("folk.spirelink.line." + line)), false);
                level().playSound(null, blockPosition(), SoundEvents.VILLAGER_AMBIENT, SoundSource.NEUTRAL, 0.5F, 1.6F);
            }
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override public boolean hurt(DamageSource s, float amount) { return s.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY) && super.hurt(s, amount); }
    @Override public boolean isPushable() { return role() != MERCHANT; }
    @Override public boolean removeWhenFarAway(double d) { return false; }
    @Override protected net.minecraft.sounds.SoundEvent getAmbientSound() { return null; }

    @Override
    public void addAdditionalSaveData(CompoundTag t) {
        super.addAdditionalSaveData(t);
        t.putInt("variant", variant());
        t.putInt("role", role());
        t.putInt("floor", floor);
        t.putInt("homeR", homeR);
        t.putLong("home", home.asLong());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        entityData.set(VARIANT, t.getInt("variant"));
        entityData.set(ROLE, t.getInt("role"));
        floor = Math.max(1, t.getInt("floor"));
        homeR = Math.max(4, t.getInt("homeR"));
        home = BlockPos.of(t.getLong("home"));
        restrictTo(home, homeR);
    }
}
