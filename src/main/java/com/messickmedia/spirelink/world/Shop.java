package com.messickmedia.spirelink.world;

import com.messickmedia.spirelink.entity.Folk;
import com.messickmedia.spirelink.item.Loot;
import com.messickmedia.spirelink.net.Net;
import com.messickmedia.spirelink.registry.ModRegistries;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/** Village merchants: every floor's merchant sells supplies and that floor's blades and armour for points. */
public final class Shop {
    private Shop() {}

    public record Offer(ItemStack item, int price) {}

    public static List<Offer> offers(int floor) {
        List<Offer> o = new ArrayList<>();
        int t = Loot.tier(floor);
        o.add(new Offer(new ItemStack(ModRegistries.MEND_CRYSTAL.get(), 3), 30));
        o.add(new Offer(new ItemStack(ModRegistries.RECALL_CRYSTAL.get()), 45));
        o.add(new Offer(new ItemStack(Items.COOKED_BEEF, 12), 10));
        o.add(new Offer(new ItemStack(Items.GOLDEN_CARROT, 8), 25));
        List<ItemStack> blades = Loot.stock(floor);
        for (int i = 0; i < blades.size(); i++) o.add(new Offer(blades.get(i), (i >= 6 ? 300 : 120 + i * 15) + t * 150));
        if (t == 0) {
            o.add(new Offer(new ItemStack(Items.IRON_CHESTPLATE), 90));
            o.add(new Offer(new ItemStack(Items.IRON_LEGGINGS), 80));
            o.add(new Offer(new ItemStack(Items.SHIELD), 40));
        } else if (t <= 2) {
            o.add(new Offer(new ItemStack(Items.DIAMOND_CHESTPLATE), 260 + t * 60));
            o.add(new Offer(new ItemStack(Items.DIAMOND_LEGGINGS), 230 + t * 60));
            o.add(new Offer(new ItemStack(Items.DIAMOND_HELMET), 160 + t * 40));
        } else {
            o.add(new Offer(new ItemStack(Items.NETHERITE_CHESTPLATE), 700));
            o.add(new Offer(new ItemStack(Items.NETHERITE_LEGGINGS), 640));
            o.add(new Offer(new ItemStack(Items.NETHERITE_HELMET), 480));
        }
        return o;
    }

    public static void open(ServerPlayer p, Folk merchant) {
        send(p, merchant.floor());
    }

    private static void send(ServerPlayer p, int floor) {
        List<ItemStack> items = new ArrayList<>();
        List<Integer> prices = new ArrayList<>();
        for (Offer o : offers(floor)) { items.add(o.item()); prices.add(o.price()); }
        PacketDistributor.sendToPlayer(p, new Net.Shop(floor, "npc.spirelink.merchant", items, prices, Spire.data(p).points));
    }

    /** A purchase only counts while you're standing at a merchant; the price list is the server's own. */
    public static void buy(ServerPlayer p, int index) {
        List<Folk> near = p.level().getEntitiesOfClass(Folk.class, p.getBoundingBox().inflate(7), f -> f.role() == Folk.MERCHANT);
        if (near.isEmpty()) return;
        int floor = near.get(0).floor();
        List<Offer> list = offers(floor);
        if (index < 0 || index >= list.size()) return;
        Offer o = list.get(index);
        if (!Points.spend(p, o.price())) {
            p.displayClientMessage(Component.translatable("message.spirelink.shop_short", o.price() - Spire.data(p).points).withStyle(ChatFormatting.RED), true);
            p.level().playSound(null, p.blockPosition(), SoundEvents.VILLAGER_NO, SoundSource.NEUTRAL, 0.7F, 1.4F);
            return;
        }
        p.getInventory().placeItemBackInInventory(o.item().copy());
        p.displayClientMessage(Component.translatable("message.spirelink.shop_bought", o.item().getHoverName(), o.price()).withStyle(ChatFormatting.GREEN), true);
        p.level().playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1F, 1.4F);
        send(p, floor);
    }
}
