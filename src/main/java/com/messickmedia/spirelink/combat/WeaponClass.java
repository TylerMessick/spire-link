package com.messickmedia.spirelink.combat;

import com.messickmedia.spirelink.item.SpireWeapon;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;

import javax.annotation.Nullable;

/** Weapon families. Each has its own sword skills, glow colour and Epic Fight moveset. */
public enum WeaponClass {
    ONE_HANDED("one_handed", 0x7FD8FF),
    RAPIER("rapier", 0xFFD36A),
    KATANA("katana", 0xFF5A6E),
    GREATSWORD("greatsword", 0xFFA040),
    DAGGER("dagger", 0x8CFF7A),
    SPEAR("spear", 0xB48CFF);

    public final String id;
    public final int color;

    WeaponClass(String id, int color) {
        this.id = id;
        this.color = color;
    }

    @Nullable
    public static WeaponClass of(ItemStack stack) {
        if (stack.getItem() instanceof SpireWeapon w) return w.spec().cls();
        if (stack.getItem() instanceof SwordItem) return ONE_HANDED;
        return null;
    }

    @Nullable
    public static WeaponClass byId(String id) {
        for (WeaponClass c : values()) if (c.id.equals(id)) return c;
        return null;
    }
}
