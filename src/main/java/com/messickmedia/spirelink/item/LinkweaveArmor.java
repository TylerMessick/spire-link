package com.messickmedia.spirelink.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** Linkweave armour. Wearing all four pieces adds the set bonus: faster footwork and slow regeneration outside fights. */
public class LinkweaveArmor extends ArmorItem {
    public LinkweaveArmor(Holder<ArmorMaterial> material, ArmorItem.Type type, Item.Properties props) {
        super(material, type, props);
    }

    public static boolean fullSet(Player p) {
        for (EquipmentSlot s : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET})
            if (!(p.getItemBySlot(s).getItem() instanceof LinkweaveArmor)) return false;
        return true;
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (level.isClientSide || getType() != ArmorItem.Type.CHESTPLATE || !(entity instanceof Player p) || level.getGameTime() % 40 != 0) return;
        if (p.getItemBySlot(EquipmentSlot.CHEST) != stack || !fullSet(p)) return;
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 60, 0, true, false, true));
        if (p.getLastHurtByMobTimestamp() + 200 < p.tickCount) p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 60, 0, true, false, true));
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("item.spirelink.linkweave.set").withStyle(ChatFormatting.AQUA));
    }
}
