package com.messickmedia.spirelink;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.util.INBTSerializable;
import org.jetbrains.annotations.UnknownNullability;

/** Everything the Spire knows about one player: link state, level, slotted sword skills and where they came from. */
public class Linker implements INBTSerializable<CompoundTag> {
    public boolean linked, shattered;
    public int level = 1;
    public long xp;
    public int highestFloor = 1;
    /** Three sword-skill slots (R, G, V) for the weapon class in hand; ids from Skills. Empty = auto-fill. */
    public String[] slots = {"", "", ""};
    public String returnDim = "minecraft:overworld";
    public double rx, ry = 80, rz;
    public long linkedAt;
    /** The Spire's currency, won from bosses, mini-bosses and hordes and spent at village merchants. */
    public int points;

    // live, not saved
    public final int[] cooldown = new int[3];
    public final int[] cooldownMax = new int[3];
    /** chargeTicks counts up while a sword skill is held; chargeMin is the skill's own wind-up. */
    public int chargeTicks, chargeSlot = -1, chargeMin, freezeTicks, counterTicks;
    public boolean chargeHeld;
    /** Damage multiplier of the skill being performed: 1 at a tap, up to 3 after a full 30-second hold. */
    public float chargeMult = 1;
    public int parryTicks, parryCooldown, rollTicks, rollCooldown;
    public int zone = -1, floor;
    public String activeSkill = "";

    public static long xpFor(int level) {
        return Math.round(30 * Math.pow(level, 1.4D));
    }

    public void resetLive() {
        java.util.Arrays.fill(cooldown, 0);
        java.util.Arrays.fill(cooldownMax, 0);
        chargeTicks = 0; chargeSlot = -1; chargeMin = 0; chargeHeld = false; chargeMult = 1; freezeTicks = 0; counterTicks = 0; parryTicks = 0; parryCooldown = 0; rollTicks = 0; rollCooldown = 0; zone = -1; activeSkill = "";
    }

    public ResourceLocation returnDimension() {
        ResourceLocation r = ResourceLocation.tryParse(returnDim);
        return r == null ? ResourceLocation.withDefaultNamespace("overworld") : r;
    }

    @Override
    public @UnknownNullability CompoundTag serializeNBT(HolderLookup.Provider provider) {
        CompoundTag t = new CompoundTag();
        t.putBoolean("linked", linked);
        t.putBoolean("shattered", shattered);
        t.putInt("level", level);
        t.putLong("xp", xp);
        t.putInt("highest", highestFloor);
        for (int i = 0; i < 3; i++) t.putString("slot" + i, slots[i]);
        t.putString("rdim", returnDim);
        t.putDouble("rx", rx); t.putDouble("ry", ry); t.putDouble("rz", rz);
        t.putLong("since", linkedAt);
        t.putInt("points", points);
        return t;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag t) {
        linked = t.getBoolean("linked");
        shattered = t.getBoolean("shattered");
        level = Math.max(1, t.getInt("level"));
        xp = t.getLong("xp");
        highestFloor = Math.max(1, t.getInt("highest"));
        for (int i = 0; i < 3; i++) slots[i] = t.contains("slot" + i, Tag.TAG_STRING) ? t.getString("slot" + i) : "";
        if (t.contains("rdim", Tag.TAG_STRING)) returnDim = t.getString("rdim");
        rx = t.getDouble("rx"); ry = t.getDouble("ry"); rz = t.getDouble("rz");
        linkedAt = t.getLong("since");
        points = t.getInt("points");
    }
}
