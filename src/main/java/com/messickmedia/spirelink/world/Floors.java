package com.messickmedia.spirelink.world;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.Set;

/**
 * Geometry of the Spire. Every floor is a floating island 1024 blocks apart along x, and every floor has its own
 * hand-tuned layout: island shape, terrain, features, which way the climb runs and where the town, labyrinth and
 * guardian's chamber sit. Shared by server (generation, zones, gates) and client (HUD, crystals, objectives).
 *
 * Layouts are written in "local" coordinates where the climb runs toward +x: town, then labyrinth, then chamber.
 * dir = -1 mirrors a floor so the climb runs west instead.
 */
public final class Floors {
    private Floors() {}

    public static final int MAX = 20, SPACING = 1024, Y = 120;
    public static final int TOWN_R = 34, SAFE_R = 32, CELL = 4, CHAMBER_R = 14;
    /** Every floor's island is drawn at this multiple of its table size: big, roamable fields. */
    public static final double BIG = 1.9;

    public static final int NONE = -1, TOWN = 0, FIELD = 1, LABYRINTH = 2, CHAMBER = 3, SETTLEMENT = 4;
    /** Settlement grounds: a safe ring around each town where players may build and live. */
    public static final int SETTLE_R = 66, CORE_R = 5;

    /** Town or its settlement grounds: no monsters, no damage, building allowed. */
    public static boolean safe(int zone) { return zone == TOWN || zone == SETTLEMENT; }

    public enum Shape { ROUND, OVAL, TWIN, CRESCENT, ARCHIPELAGO }
    public enum Terrain { ROLLING, FLAT, TERRACED, PEAKS, CANYON, DUNES, CRATER }
    public enum Feature { LAKE, RIVER, RUINS, PILLARS, CRYSTALS, GRAVEYARD, GEYSERS, LAVA_POOLS, SATELLITES, CLIFFS, ORCHARD }

    public record Layout(int floor, Shape shape, int radius, Terrain terrain, double amp, int dir, int townX, int townZ,
                         int mazeX0, int mazeZ0, int cells, int wallH, Set<Feature> features) {
        public int mazeSize() { return cells * CELL + 1; }
        public int mid() { return cells / 2; }
        /** Local z of the labyrinth's entrance and exit row. */
        public int exitZ() { return mazeZ0 + mid() * CELL + CELL / 2; }
        public int chamberX() { return mazeX0 + mazeSize() + 8 + CHAMBER_R; }
        public int chamberZ() { return exitZ(); }
        public int daisX() { return chamberX() + 9; }
        /** Where a canyon's river crosses the island (local x), between town and labyrinth. */
        public int riverX() { return (townX + TOWN_R + mazeX0) / 2; }
        public boolean has(Feature f) { return features.contains(f); }
    }

    private static Layout L(int f, Shape s, int r, Terrain t, double amp, int dir, int tx, int tz, int mx, int mz, int cells, int wall, Feature... fs) {
        Set<Feature> set = EnumSet.noneOf(Feature.class);
        java.util.Collections.addAll(set, fs);
        int townX = (int) Math.round(tx * BIG) - 8;
        int mazeX = (int) Math.round(mx * BIG) + 30;
        return new Layout(f, s, (int) Math.round(r * BIG), t, amp * 1.25, dir, townX, (int) Math.round(tz * BIG), mazeX, mz, cells + 1, wall, set);
    }

    private static final Layout[] LAYOUTS = {
            null,
            L(1, Shape.ROUND, 100, Terrain.ROLLING, 1.0, 1, -45, 0, 5, -18, 9, 5, Feature.LAKE, Feature.ORCHARD),
            L(2, Shape.OVAL, 105, Terrain.TERRACED, 1.0, -1, -48, 12, 2, -24, 9, 6, Feature.RUINS),
            L(3, Shape.TWIN, 104, Terrain.CANYON, 1.0, 1, -50, -6, 10, -20, 9, 5, Feature.RIVER),
            L(4, Shape.ARCHIPELAGO, 92, Terrain.ROLLING, 0.8, -1, -40, 6, 4, -16, 8, 5, Feature.SATELLITES, Feature.RUINS),
            L(5, Shape.ROUND, 102, Terrain.DUNES, 1.0, 1, -46, 0, 4, -20, 9, 6, Feature.PILLARS),
            L(6, Shape.CRESCENT, 108, Terrain.FLAT, 1.0, -1, -48, -8, 2, -26, 10, 5, Feature.LAKE, Feature.RUINS),
            L(7, Shape.OVAL, 100, Terrain.CANYON, 1.0, 1, -44, 4, 6, -18, 9, 6, Feature.RIVER, Feature.PILLARS),
            L(8, Shape.ROUND, 100, Terrain.TERRACED, 1.2, -1, -46, 0, 4, -18, 9, 6, Feature.CRYSTALS, Feature.ORCHARD),
            L(9, Shape.ARCHIPELAGO, 95, Terrain.PEAKS, 1.0, 1, -42, -4, 4, -14, 8, 6, Feature.SATELLITES, Feature.CRYSTALS),
            L(10, Shape.ROUND, 106, Terrain.FLAT, 0.6, 1, -50, 0, 2, -22, 10, 7, Feature.GRAVEYARD, Feature.RUINS),
            L(11, Shape.OVAL, 104, Terrain.FLAT, 0.6, -1, -46, 6, 4, -20, 9, 5, Feature.LAKE, Feature.CRYSTALS),
            L(12, Shape.TWIN, 104, Terrain.PEAKS, 1.2, 1, -50, 0, 8, -18, 9, 6, Feature.CLIFFS),
            L(13, Shape.ROUND, 100, Terrain.ROLLING, 1.0, -1, -45, -6, 4, -20, 9, 5, Feature.ORCHARD),
            L(14, Shape.CRESCENT, 106, Terrain.CANYON, 1.0, 1, -48, -6, 4, -24, 10, 6, Feature.RIVER, Feature.CRYSTALS),
            L(15, Shape.ROUND, 100, Terrain.ROLLING, 1.0, -1, -45, 0, 4, -18, 9, 6, Feature.LAVA_POOLS, Feature.GEYSERS),
            L(16, Shape.OVAL, 104, Terrain.PEAKS, 1.1, 1, -48, 6, 4, -20, 9, 7, Feature.PILLARS),
            L(17, Shape.ARCHIPELAGO, 94, Terrain.FLAT, 0.7, -1, -40, 0, 4, -16, 8, 6, Feature.SATELLITES, Feature.GEYSERS, Feature.LAVA_POOLS),
            L(18, Shape.TWIN, 104, Terrain.TERRACED, 1.0, 1, -50, -4, 8, -20, 9, 6, Feature.RUINS, Feature.GRAVEYARD),
            L(19, Shape.CRESCENT, 108, Terrain.CANYON, 1.2, -1, -48, -8, 2, -26, 10, 7, Feature.RIVER, Feature.CLIFFS),
            L(20, Shape.ROUND, 110, Terrain.CRATER, 1.0, 1, -56, 0, 0, -22, 10, 7, Feature.LAVA_POOLS, Feature.GEYSERS)
    };

    public static Layout layout(int floor) {
        return LAYOUTS[Math.max(1, Math.min(MAX, floor))];
    }

    /** The level a player needs before a floor's labyrinth (and chamber) will let them in. Floor 1: level 5. */
    public static int lockLevel(int floor) {
        return 5 + (Math.max(1, floor) - 1) * 3;
    }

    public static boolean bossFloor(int floor) {
        return floor % 10 == 0;
    }

    public static int centerX(int floor) {
        return floor * SPACING;
    }

    public static int floorAt(double x) {
        int f = (int) Math.round(x / SPACING);
        return f >= 1 && f <= MAX && Math.abs(x - centerX(f)) <= layout(f).radius() + 40 ? f : 0;
    }

    /** World x of a local x on a floor. */
    public static double wx(int floor, double localX) {
        return centerX(floor) + layout(floor).dir() * localX;
    }

    /** Local x of a world x on a floor. */
    public static double lx(int floor, double worldX) {
        return (worldX - centerX(floor)) * layout(floor).dir();
    }

    public static Vec3 town(int floor) {
        Layout l = layout(floor);
        return new Vec3(wx(floor, l.townX()) + 0.5, Y + 1, l.townZ() + 6.5);
    }

    public static BlockPos crystal(int floor) {
        Layout l = layout(floor);
        return new BlockPos((int) Math.floor(wx(floor, l.townX())), Y + 1, l.townZ());
    }

    public static Vec3 labyrinthEntrance(int floor) {
        Layout l = layout(floor);
        return new Vec3(wx(floor, l.mazeX0() - 2) + 0.5, Y + 1, l.exitZ() + 0.5);
    }

    public static Vec3 chamber(int floor) {
        Layout l = layout(floor);
        return new Vec3(wx(floor, l.chamberX()) + 0.5, Y + 1, l.chamberZ() + 0.5);
    }

    public static Vec3 gate(int floor) {
        Layout l = layout(floor);
        return new Vec3(wx(floor, l.daisX()) + 0.5, Y + 2, l.chamberZ() + 0.5);
    }

    public static int zone(double x, double y, double z) {
        int f = floorAt(x);
        if (f == 0) return NONE;
        Layout l = layout(f);
        double rel = lx(f, x);
        double tx = rel - l.townX(), tz = z - l.townZ();
        if (tx * tx + tz * tz <= SAFE_R * SAFE_R && y > Y - 6) return TOWN;
        if (rel >= l.mazeX0() && rel <= l.mazeX0() + l.mazeSize() && z >= l.mazeZ0() && z <= l.mazeZ0() + l.mazeSize() && y < Y + l.wallH() + 3) return LABYRINTH;
        double cx = rel - l.chamberX(), cz = z - l.chamberZ();
        if (cx * cx + cz * cz <= CHAMBER_R * CHAMBER_R) return CHAMBER;
        if (tx * tx + tz * tz <= SETTLE_R * SETTLE_R && y > Y - 30) return SETTLEMENT;
        return FIELD;
    }

    /** May a (non-creative) player break or place a block here? Only on settlement grounds, never on the waycrystal. */
    public static boolean buildable(double x, double y, double z) {
        int f = floorAt(x);
        if (f == 0) return false;
        int zone = zone(x, y, z);
        if (!safe(zone)) return false;
        Layout l = layout(f);
        double tx = lx(f, x) - l.townX(), tz = z - l.townZ();
        return tx * tx + tz * tz > CORE_R * CORE_R;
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
