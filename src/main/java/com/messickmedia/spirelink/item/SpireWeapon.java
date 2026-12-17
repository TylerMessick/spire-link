package com.messickmedia.spirelink.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.client.GeoRenderProvider;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/** A Spire weapon: a 3D GeckoLib model with a breathing glow, real sword stats, and its class's sword skills. */
public class SpireWeapon extends SwordItem implements GeoItem {
    /** Set by the client; builds the GeckoLib renderer for a weapon. Never touched on a dedicated server. */
    public static Function<SpireWeapon, GeoRenderProvider> RENDERER = w -> GeoRenderProvider.DEFAULT;

    private final WeaponSpec spec;
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final RawAnimation idle;

    public SpireWeapon(WeaponSpec spec) {
        super(Tiers.NETHERITE, new Item.Properties().durability(spec.durability()).attributes(attributes(spec)).fireResistant()
                .rarity(spec.rarity() >= 3 ? net.minecraft.world.item.Rarity.EPIC : spec.rarity() == 2 ? net.minecraft.world.item.Rarity.RARE : net.minecraft.world.item.Rarity.COMMON));
        this.spec = spec;
        this.idle = RawAnimation.begin().thenLoop("animation." + spec.id() + ".idle");
    }

    private static ItemAttributeModifiers attributes(WeaponSpec s) {
        return ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_ID, s.damage() - 1, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_ID, s.speed(), AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .build();
    }

    public WeaponSpec spec() {
        return spec;
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable(getDescriptionId(stack)).withColor(WeaponSpec.RARITY_COLOR[spec.rarity()]);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("rarity.spirelink." + spec.rarity()).withColor(WeaponSpec.RARITY_COLOR[spec.rarity()]));
        tip.add(Component.translatable("class.spirelink." + spec.cls().id).withStyle(ChatFormatting.GRAY));
        tip.add(Component.translatable(getDescriptionId() + ".lore").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (level instanceof ServerLevel sl && level.getGameTime() % 20 == 0) GeoItem.getOrAssignId(stack, sl);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "idle", 0, state -> state.setAndContinue(idle)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    @Override
    public void createGeoRenderer(Consumer<GeoRenderProvider> consumer) {
        consumer.accept(RENDERER.apply(this));
    }
}
