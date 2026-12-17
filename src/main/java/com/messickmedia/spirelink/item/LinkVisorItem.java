package com.messickmedia.spirelink.item;

import com.messickmedia.spirelink.SpireLink;
import com.messickmedia.spirelink.world.Spire;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** The headset that links you into the Spire. Use it anywhere outside to link; inside, open the menu to unlink from a town. */
public class LinkVisorItem extends Item {
    public LinkVisorItem() {
        super(new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.RARE));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp) {
            if (SpireLink.inSpire(level)) Spire.unlink(sp, false);
            else Spire.link(sp);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("item.spirelink.link_visor.tip").withStyle(ChatFormatting.GRAY));
        tip.add(Component.translatable("item.spirelink.link_visor.warn").withStyle(ChatFormatting.DARK_RED));
    }
}
