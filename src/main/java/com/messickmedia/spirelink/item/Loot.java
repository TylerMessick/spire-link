package com.messickmedia.spirelink.item;

import com.messickmedia.spirelink.registry.ModRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

/** What the Spire gives back: guardian bonuses, drops by floor tier, and chest loot. */
public final class Loot {
    private Loot() {}

    private static final String[][] TIERS = {
            {"gale_rapier", "ember_katana", "viper_kris", "titans_cleaver", "frostline_sword", "brambleguard_sword", "thornfang_dagger", "sandsting_rapier"},
            {"skyreach_spear", "starthorn_rapier", "dunewind_glaive", "dawnsteel_saber", "moonthread_rapier", "duskneedle", "frostbite_katana"},
            {"umbral_longsword", "glacierbreaker", "frostpike_lance", "moonthread_rapier", "frostbite_katana", "dawnsteel_saber"},
            {"riftglass_blade", "nightbloom_katana", "emberhook_halberd", "cinderfall_greatsword", "sunforge_claymore", "glacierbreaker"}};

    public static int tier(int floor) {
        return floor <= 4 ? 0 : floor <= 9 ? 1 : floor <= 14 ? 2 : 3;
    }

    private static ItemStack w(String id) {
        return new ItemStack(ModRegistries.WEAPONS.get(id).get());
    }

    /** The weapon a floor's guardian leaves to whoever lands the last blow. */
    public static ItemStack lastAttack(int floor) {
        if (floor == 10) return w("soulreaver_cleaver");
        if (floor == 20) return w("cinderfall_greatsword");
        String[] pool = TIERS[Math.min(3, tier(floor) + 1)];
        return w(pool[Math.floorMod(floor * 7, pool.length)]);
    }

    public static ItemStack common(int floor, RandomSource r) {
        String[] pool = TIERS[tier(floor)];
        return w(pool[r.nextInt(pool.length)]);
    }
}
