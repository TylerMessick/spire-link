package com.messickmedia.spirelink.world;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * Geometry of the Spire. Every floor is a floating island in the Spire dimension, 1024 blocks apart along x.
 * West: the town (safe zone) around its waycrystal. Middle: the labyrinth. East: the Sovereign's chamber and the gate up.
 * Shared by server (zones, spawning, gates) and client (banners, crystals, mob bars).
 */
public final class Floors {
    private Floors() {}

    public static final int MAX = 20, SPACING = 1024, Y = 120, RADIUS = 100;
    public static final int TOWN_X = -45, TOWN_R = 22, SAFE_R = 20;
    public static final int MAZE_X0 = 5, MAZE_CELLS = 9, CELL = 4, MAZE_SIZE = MAZE_CELLS * CELL + 1; // 37
    public static final int MAZE_Z0 = -MAZE_SIZE / 2;
    public static final int CHAMBER_X = 64, CHAMBER_R = 14, DAIS_X = CHAMBER_X + 9;

    public static final int NONE = -1, TOWN = 0, FIELD = 1, LABYRINTH = 2, CHAMBER = 3;

    /** Main bosses wait on every tenth floor; every other floor's chamber holds a mini-boss. */
    public static boolean bossFloor(int floor) {
        return floor % 10 == 0;
    }

    public static int centerX(int floor) {
        return floor * SPACING;
    }

    public static int floorAt(double x) {
        int f = (int) Math.round(x / SPACING);
        return f >= 1 && f <= MAX && Math.abs(x - centerX(f)) <= RADIUS + 24 ? f : 0;
    }

    public static Vec3 town(int floor) {
        return new Vec3(centerX(floor) + TOWN_X + 0.5, Y + 1, 6.5);
    }

    public static BlockPos crystal(int floor) {
        return new BlockPos(centerX(floor) + TOWN_X, Y + 1, 0);
    }

    public static Vec3 chamber(int floor) {
        return new Vec3(centerX(floor) + CHAMBER_X + 0.5, Y + 1, 0.5);
    }

    public static Vec3 gate(int floor) {
        return new Vec3(centerX(floor) + DAIS_X + 0.5, Y + 2, 0.5);
    }

    public static int zone(double x, double y, double z) {
        int f = floorAt(x);
        if (f == 0) return NONE;
        double rel = x - centerX(f);
        double tx = rel - TOWN_X;
        if (tx * tx + z * z <= SAFE_R * SAFE_R && y > Y - 6) return TOWN;
        if (rel >= MAZE_X0 && rel <= MAZE_X0 + MAZE_SIZE && z >= MAZE_Z0 && z <= MAZE_Z0 + MAZE_SIZE && y < Y + 8) return LABYRINTH;
        double cx = rel - CHAMBER_X;
        if (cx * cx + z * z <= CHAMBER_R * CHAMBER_R) return CHAMBER;
        return FIELD;
    }

    public static String roman(int n) {
        int[] v = {100, 90, 50, 40, 10, 9, 5, 4, 1};
        String[] s = {"C", "XC", "L", "XL", "X", "IX", "V", "IV", "I"};
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < v.length; i++) while (n >= v[i]) { b.append(s[i]); n -= v[i]; }
        return b.toString();
    }

    /** Deterministic noise for terrain shape. */
    public static double noise(int seed, double x, double z) {
        int x0 = (int) Math.floor(x), z0 = (int) Math.floor(z);
        double fx = x - x0, fz = z - z0;
        double a = hash(seed, x0, z0), b = hash(seed, x0 + 1, z0), c = hash(seed, x0, z0 + 1), d = hash(seed, x0 + 1, z0 + 1);
        double ux = fx * fx * (3 - 2 * fx), uz = fz * fz * (3 - 2 * fz);
        return (a + (b - a) * ux) + ((c + (d - c) * ux) - (a + (b - a) * ux)) * uz;
    }

    public static double fbm(int seed, double x, double z) {
        return noise(seed, x / 24, z / 24) * 0.55 + noise(seed + 7, x / 11, z / 11) * 0.3 + noise(seed + 13, x / 5, z / 5) * 0.15;
    }

    public static double hash(int seed, int x, int z) {
        long h = seed * 374761393L + x * 668265263L + z * 2147483647L;
        h = (h ^ (h >>> 13)) * 1274126177L;
        h ^= h >>> 16;
        return (h & 0xFFFFFF) / (double) 0xFFFFFF;
    }
}
