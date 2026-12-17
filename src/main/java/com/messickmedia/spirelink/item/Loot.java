package com.messickmedia.spirelink.item;

import com.messickmedia.spirelink.registry.ModRegistries;
import net.minecraft.world.item.ItemStack;

/** What Sovereigns leave behind. The player who lands the last attack gets the floor's bonus weapon. */
public final class Loot {
    private Loot() {}

    public static ItemStack lastAttack(int floor) {
        String id = switch (Math.floorMod(floor - 1, 5)) {
            case 0 -> floor >= 10 ? "umbral_longsword" : "frostline_sword";
            case 1 -> floor >= 10 ? "starthorn_rapier" : "gale_rapier";
            case 2 -> "skyreach_spear";
            case 3 -> floor >= 10 ? "sunforge_claymore" : "titans_cleaver";
            default -> floor >= 6 ? "umbral_longsword" : "ember_katana";
        };
        return new ItemStack(ModRegistries.WEAPONS.get(id).get());
    }

    public static ItemStack common(int floor, net.minecraft.util.RandomSource r) {
        String[] pool = floor < 4 ? new String[]{"gale_rapier", "ember_katana", "viper_kris", "titans_cleaver", "frostline_sword"}
                : new String[]{"gale_rapier", "ember_katana", "viper_kris", "titans_cleaver", "frostline_sword", "skyreach_spear", "starthorn_rapier"};
        return new ItemStack(ModRegistries.WEAPONS.get(pool[r.nextInt(pool.length)]).get());
    }
}
