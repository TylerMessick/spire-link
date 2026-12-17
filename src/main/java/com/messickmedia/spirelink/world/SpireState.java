package com.messickmedia.spirelink.world;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.BitSet;

/** World-wide progress of the Spire: which floors have been built and which Sovereigns have fallen. */
public class SpireState extends SavedData {
    public final BitSet built = new BitSet(Floors.MAX + 2);
    public final BitSet cleared = new BitSet(Floors.MAX + 2);

    public static SpireState get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(SpireState::new, SpireState::load, null), "spirelink_spire");
    }

    public static SpireState load(CompoundTag tag, HolderLookup.Provider provider) {
        SpireState s = new SpireState();
        s.built.or(BitSet.valueOf(tag.getLongArray("built")));
        s.cleared.or(BitSet.valueOf(tag.getLongArray("cleared")));
        return s;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        tag.putLongArray("built", built.toLongArray());
        tag.putLongArray("cleared", cleared.toLongArray());
        return tag;
    }

    /** The highest floor anyone may stand on: one past the last cleared floor. */
    public int frontier() {
        int f = 1;
        while (f < Floors.MAX && cleared.get(f)) f++;
        return f;
    }

    public long[] clearedBits() {
        long[] b = cleared.toLongArray();
        long[] out = new long[2];
        System.arraycopy(b, 0, out, 0, Math.min(2, b.length));
        return out;
    }
}
