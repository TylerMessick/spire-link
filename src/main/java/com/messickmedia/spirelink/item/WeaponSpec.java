package com.messickmedia.spirelink.item;

import com.messickmedia.spirelink.combat.WeaponClass;

import java.util.List;

/**
 * One of the Spire's weapons. rarity: 0 common, 1 rare, 2 epic, 3 legendary (name colour, glow strength).
 * The 3D model, glowmask and idle animation come from gen/weapons.py (assets/spirelink/geo/item/<id>.geo.json).
 */
public record WeaponSpec(String id, WeaponClass cls, int damage, float speed, int rarity, int durability) {
    public static final List<WeaponSpec> ALL = List.of(
            new WeaponSpec("novice_blade", WeaponClass.ONE_HANDED, 5, -2.4F, 0, 600),
            new WeaponSpec("frostline_sword", WeaponClass.ONE_HANDED, 7, -2.4F, 1, 1400),
            new WeaponSpec("umbral_longsword", WeaponClass.ONE_HANDED, 9, -2.5F, 2, 2400),
            new WeaponSpec("gale_rapier", WeaponClass.RAPIER, 5, -1.9F, 1, 1200),
            new WeaponSpec("starthorn_rapier", WeaponClass.RAPIER, 7, -1.8F, 2, 2000),
            new WeaponSpec("ember_katana", WeaponClass.KATANA, 7, -2.2F, 1, 1500),
            new WeaponSpec("titans_cleaver", WeaponClass.GREATSWORD, 10, -3.0F, 1, 1800),
            new WeaponSpec("sunforge_claymore", WeaponClass.GREATSWORD, 13, -3.0F, 3, 3200),
            new WeaponSpec("viper_kris", WeaponClass.DAGGER, 4, -1.4F, 1, 1000),
            new WeaponSpec("skyreach_spear", WeaponClass.SPEAR, 8, -2.7F, 2, 2200));

    public static final int[] RARITY_COLOR = {0xD8DEE6, 0x6FB8FF, 0xC07BFF, 0xFFC23D};
}
