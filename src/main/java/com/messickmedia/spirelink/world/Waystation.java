package com.messickmedia.spirelink.world;

import com.messickmedia.spirelink.item.Loot;
import com.messickmedia.spirelink.registry.ModRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerData;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

/** Town services and treasure: the quartermaster who sells crystals and gear for emeralds, and chest loot. */
public final class Waystation {
    private Waystation() {}

    public static void spawnQuartermaster(ServerLevel lvl, int floor, BlockPos at) {
        if (at == null) return;
        Villager v = EntityType.VILLAGER.create(lvl);
        if (v == null) return;
        v.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 180, 0);
        v.setVillagerData(new VillagerData(VillagerType.PLAINS, VillagerProfession.WEAPONSMITH, 5));
        v.setNoAi(true);
        v.setInvulnerable(true);
        v.setPersistenceRequired();
        v.setCustomName(Component.translatable("npc.spirelink.quartermaster", floor));
        v.setCustomNameVisible(true);
        v.addTag("spirelink_quartermaster");
        MerchantOffers offers = new MerchantOffers();
        offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 5), new ItemStack(ModRegistries.MEND_CRYSTAL.get(), 2), 999, 0, 0));
        offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 4), new ItemStack(ModRegistries.RECALL_CRYSTAL.get()), 999, 0, 0));
        offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 3), new ItemStack(Items.COOKED_BEEF, 8), 999, 0, 0));
        offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 6), new ItemStack(Items.ARROW, 32), 999, 0, 0));
        int tier = Loot.tier(floor);
        RandomSource r = RandomSource.create(floor * 31L);
        offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 18 + tier * 8), Loot.common(floor, r), 999, 0, 0));
        offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 18 + tier * 8), Loot.common(floor, r), 999, 0, 0));
        offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 30 + tier * 10), Loot.common(Math.min(Floors.MAX, floor + 4), r), 999, 0, 0));
        v.setOffers(offers);
        lvl.addFreshEntity(v);
    }

    /** Fills a chest: crystals, emeralds, food, sometimes a weapon. Town chests are small, field and labyrinth chests better. */
    public static void fillChest(ServerLevel lvl, BlockPos pos, int floor, RandomSource r, boolean town) {
        if (!(lvl.getBlockEntity(pos) instanceof ChestBlockEntity c)) return;
        int slot = 0;
        c.setItem(slot++ + r.nextInt(3), new ItemStack(Items.EMERALD, (town ? 1 : 3) + r.nextInt(town ? 3 : 6) + floor / 3));
        c.setItem(5 + r.nextInt(3), new ItemStack(ModRegistries.MEND_CRYSTAL.get(), town ? 1 : 1 + r.nextInt(2)));
        if (!town && r.nextFloat() < 0.5F) c.setItem(10 + r.nextInt(3), new ItemStack(ModRegistries.RECALL_CRYSTAL.get()));
        c.setItem(14 + r.nextInt(3), new ItemStack(r.nextBoolean() ? Items.COOKED_BEEF : Items.BREAD, 3 + r.nextInt(5)));
        if (!town && r.nextFloat() < 0.3F) c.setItem(20 + r.nextInt(5), Loot.common(floor, r));
    }
}
