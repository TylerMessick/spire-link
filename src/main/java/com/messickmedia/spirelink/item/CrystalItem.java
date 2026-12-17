package com.messickmedia.spirelink.item;

import com.messickmedia.spirelink.SpireLink;
import com.messickmedia.spirelink.net.Fx;
import com.messickmedia.spirelink.world.Floors;
import com.messickmedia.spirelink.world.Spire;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Consumable crystals: mend (full heal) and recall (back to this floor's town). They shatter into light when used. */
public class CrystalItem extends Item {
    public enum Kind { MEND(0x7CFFB0), RECALL(0x7FB8FF);
        final int color;
        Kind(int c) { color = c; }
    }

    private final Kind kind;

    public CrystalItem(Kind kind) {
        super(new Item.Properties().stacksTo(16).rarity(net.minecraft.world.item.Rarity.UNCOMMON));
        this.kind = kind;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer sp)) return InteractionResultHolder.success(stack);
        if (kind == Kind.MEND) {
            if (sp.getHealth() >= sp.getMaxHealth()) return InteractionResultHolder.fail(stack);
            sp.setHealth(sp.getMaxHealth());
        } else {
            int f = Floors.floorAt(sp.getX());
            if (!SpireLink.inSpire(level) || f < 1 || Spire.inFight(f) && Floors.zone(sp.getX(), sp.getY(), sp.getZ()) == Floors.CHAMBER) {
                sp.displayClientMessage(Component.translatable("message.spirelink.recall_blocked").withStyle(ChatFormatting.RED), true);
                return InteractionResultHolder.fail(stack);
            }
            Vec3 t = Floors.town(f);
            sp.teleportTo(sp.serverLevel(), t.x, t.y, t.z, sp.getYRot(), sp.getXRot());
        }
        Fx.send(sp.serverLevel(), Fx.BURST, kind.color, (float) sp.getX(), (float) sp.getY() + 1.2F, (float) sp.getZ(), 0.8F, 24);
        Fx.send(sp.serverLevel(), Fx.PILLAR, kind.color, (float) sp.getX(), (float) sp.getY(), (float) sp.getZ(), 0.7F, 2.6F, 18);
        level.playSound(null, sp.blockPosition(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.0F, 1.4F);
        if (!sp.getAbilities().instabuild) stack.shrink(1);
        sp.getCooldowns().addCooldown(this, 40);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable(getDescriptionId() + ".tip").withStyle(ChatFormatting.GRAY));
    }
}
