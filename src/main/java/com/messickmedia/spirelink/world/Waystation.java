package com.messickmedia.spirelink.world;

import com.messickmedia.spirelink.entity.Folk;
import com.messickmedia.spirelink.registry.ModRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

import java.util.List;
import java.util.function.DoubleToIntFunction;

/** Villages and treasure: places a floor's merchant, vendors, guards and wandering folk; fills chests. */
public final class Waystation {
    private Waystation() {}

    /** people rows: {rel, y, z, role, variant, homeRel, homeZ, radius} in the floor's local coordinates. */
    public static void populate(ServerLevel lvl, int floor, List<int[]> people, DoubleToIntFunction wx) {
        for (int[] p : people) {
            Folk f = ModRegistries.FOLK.get().create(lvl);
            if (f == null) continue;
            BlockPos home = new BlockPos(wx.applyAsInt(p[5]), p[1], p[6]);
            f.moveTo(wx.applyAsInt(p[0]) + 0.5, p[1], p[2] + 0.5, lvl.random.nextFloat() * 360, 0);
            f.setup(floor, p[3], p[4], home, p[7]);
            lvl.addFreshEntity(f);
        }
    }

    /** Fills a chest with supplies (never weapons: those come from merchants and the main bosses). */
    public static void fillChest(ServerLevel lvl, BlockPos pos, int floor, RandomSource r, boolean town) {
        if (!(lvl.getBlockEntity(pos) instanceof ChestBlockEntity c)) return;
        c.setItem(r.nextInt(4), new ItemStack(ModRegistries.MEND_CRYSTAL.get(), town ? 1 : 1 + r.nextInt(2)));
        if (!town && r.nextFloat() < 0.5F) c.setItem(9 + r.nextInt(3), new ItemStack(ModRegistries.RECALL_CRYSTAL.get()));
        c.setItem(14 + r.nextInt(3), new ItemStack(r.nextBoolean() ? Items.COOKED_BEEF : Items.BREAD, 3 + r.nextInt(5)));
        if (!town && r.nextFloat() < 0.4F) c.setItem(20 + r.nextInt(5), new ItemStack(Items.GOLDEN_CARROT, 2 + r.nextInt(4)));
        if (!town && r.nextFloat() < 0.25F) c.setItem(5 + r.nextInt(3), new ItemStack(Items.ARROW, 8 + r.nextInt(16)));
    }
}
