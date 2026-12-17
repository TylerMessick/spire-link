package com.messickmedia.spirelink;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class Config {
    private Config() {}

    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();

    public static final ModConfigSpec.ConfigValue<String> SHATTER = B
            .comment("What happens when a linked player dies inside the Spire.",
                    "spectator = they become a spectator for good (default), kick = they are disconnected and cannot link again, off = they wake in the floor's town")
            .define("shatter", "spectator");
    public static final ModConfigSpec.DoubleValue MOB_SCALING = B
            .comment("Extra health and damage per floor for field monsters (0.12 = +12% per floor)")
            .defineInRange("mobScaling", 0.12D, 0.0D, 2.0D);
    public static final ModConfigSpec.IntValue FIELD_MOBS = B
            .comment("How many field monsters the Spire keeps around each player outside town")
            .defineInRange("fieldMobs", 6, 0, 24);

    public static final ModConfigSpec SPEC = B.build();

    public static boolean permadeath() {
        return !"off".equalsIgnoreCase(SHATTER.get());
    }

    public static boolean kick() {
        return "kick".equalsIgnoreCase(SHATTER.get());
    }
}
