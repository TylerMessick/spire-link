package com.messickmedia.spirelink.world;

import com.messickmedia.spirelink.world.Floors.Feature;
import com.messickmedia.spirelink.world.Floors.Layout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.PinkPetalsBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds one floor from its layout, a slice per tick so the server never stalls: the island body (its shape and
 * terrain), the town, the labyrinth, the guardian's chamber, then the floor's own features (lakes, rivers and bridges,
 * ruins, pillars, crystals, graveyards, geysers, lava, satellite islets, cliffs) and finally trees, rocks and flowers.
 * Everything is laid out in local coordinates (the climb runs to +x) and mirrored for floors that run west.
 */
public final class FloorGen {
    private static final int FLAGS = 2 | 16;

    private final ServerLevel level;
    private final int floor, cx, seed;
    private final Theme t;
    private final Layout L;
    private final RandomSource rand;
    private final int span;
    private int stage, row;
    private boolean done;
    /** Villagers to place once the floor is built: {rel, y, z, role, variant, homeRel, homeZ, radius}. */
    private final List<int[]> people = new ArrayList<>();
    /** Island area relative to a radius-100 floor; feature and flora counts scale with it. */
    private final double area;

    public FloorGen(ServerLevel level, int floor) {
        this.level = level;
        this.floor = floor;
        this.cx = Floors.centerX(floor);
        this.seed = 9001 + floor * 131;
        this.t = Theme.of(floor);
        this.L = Floors.layout(floor);
        this.rand = RandomSource.create(seed);
        this.span = L.radius() + (L.has(Feature.SATELLITES) ? 40 : 10);
        this.area = Math.pow(L.radius() / 100.0, 2);
        this.row = -span;
    }

    public int floor() { return floor; }
    public boolean done() { return done; }

    public float progress() {
        if (done) return 1;
        float body = (row + span) / (float) (2 * span);
        return stage == 0 ? body * 0.7F : 0.7F + stage * 0.04F;
    }

    /** Feature and field work, queued in order (same random sequence as building it all at once) and run in slices. */
    private final java.util.ArrayDeque<Runnable> work = new java.util.ArrayDeque<>();
    private boolean queued;

    /** Does a little more of the floor; returns once its slice is done. Call repeatedly within a tick's time budget. */
    public void step() {
        if (done) return;
        switch (stage) {
            case 0 -> {
                if (row <= span) bodyRow(row++);
                if (row > span) stage++;
            }
            case 1 -> { if (drain(this::features)) stage++; }
            case 2 -> { town(); stage++; }
            case 3 -> { labyrinth(); stage++; }
            case 4 -> { chamber(); stage++; }
            case 5 -> { road(); stage++; }
            case 6 -> { if (drain(this::field)) stage++; }
            case 7 -> { Waystation.populate(level, floor, people, this::wx); stage++; }
            default -> done = true;
        }
    }

    /** First call queues a stage's pieces; each call after runs one. True once the stage is finished. */
    private boolean drain(Runnable queueAll) {
        if (!queued) { queueAll.run(); queued = true; }
        Runnable r = work.poll();
        if (r != null) r.run();
        if (!work.isEmpty()) return false;
        queued = false;
        return true;
    }

    // ------------------------------------------------------------------ helpers

    private int wx(double rel) { return (int) Math.floor(cx + L.dir() * rel); }

    private void set(int rel, int y, int z, BlockState s) {
        level.setBlock(new BlockPos(wx(rel), y, z), s, FLAGS);
    }

    private void set(int rel, int y, int z, Block b) {
        set(rel, y, z, b.defaultBlockState());
    }

    private BlockState get(int rel, int y, int z) {
        return level.getBlockState(new BlockPos(wx(rel), y, z));
    }

    private void setIfAir(int rel, int y, int z, BlockState s) {
        BlockPos p = new BlockPos(wx(rel), y, z);
        if (level.getBlockState(p).isAir()) level.setBlock(p, s, FLAGS);
    }

    private static BlockState leaves(Block b) {
        BlockState s = b.defaultBlockState();
        return s.hasProperty(LeavesBlock.PERSISTENT) ? s.setValue(LeavesBlock.PERSISTENT, true) : s;
    }

    private static BlockState slab(Block b, SlabType type) {
        BlockState s = b.defaultBlockState();
        return s.hasProperty(SlabBlock.TYPE) ? s.setValue(SlabBlock.TYPE, type) : s;
    }

    private static BlockState log(Block b, Direction.Axis axis) {
        BlockState s = b.defaultBlockState();
        return s.hasProperty(RotatedPillarBlock.AXIS) ? s.setValue(RotatedPillarBlock.AXIS, axis) : s;
    }

    private static BlockState hangingLantern() {
        return Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
    }

    private Block fluid() {
        return switch (t.id()) {
            case "rimefrost" -> Blocks.ICE;
            case "cinderdeep" -> Blocks.LAVA;
            default -> Blocks.WATER;
        };
    }

    // ------------------------------------------------------------------ shape and terrain

    /** Signed distance into the island (positive inside), before edge noise. */
    private double inside(double rel, double z) {
        double R = L.radius();
        double d = Math.hypot(rel, z);
        return switch (L.shape()) {
            case ROUND -> R - d;
            case OVAL -> R * (1 - Math.hypot(rel / R, z / (0.72 * R)));
            case TWIN -> Math.max(R * 0.62 - Math.hypot(rel + R * 0.45, z), R * 0.62 - Math.hypot(rel - R * 0.45, z));
            case CRESCENT -> Math.min(R - d, Math.hypot(rel, z - R * 0.95) - R * 0.62);
            case ARCHIPELAGO -> {
                double main = R * 0.9 - d;
                for (double[] s : satellites()) main = Math.max(main, s[2] - Math.hypot(rel - s[0], z - s[1]));
                yield main;
            }
        };
    }

    /** Satellite islets: {x, z, radius} in local coordinates, away from the climb's axis. */
    private List<double[]> satCache, cliffCache;

    private List<double[]> satellites() {
        if (satCache == null) satCache = computeSatellites();
        return satCache;
    }

    private List<double[]> cliffs() {
        if (cliffCache == null) cliffCache = computeCliffs();
        return cliffCache;
    }

    private List<double[]> computeSatellites() {
        List<double[]> out = new ArrayList<>();
        if (L.shape() != Floors.Shape.ARCHIPELAGO) return out;
        double R = L.radius();
        double[] angles = {Math.PI * 0.5, Math.PI * 1.2, Math.PI * 1.78};
        for (int i = 0; i < angles.length; i++) {
            double a = angles[i] + Floors.hash(seed, i, 3) * 0.3;
            out.add(new double[]{Math.cos(a) * (R * 0.9 + 26), Math.sin(a) * (R * 0.9 + 26), 15 + Floors.hash(seed, i, 7) * 6});
        }
        return out;
    }

    private double edgeNoise(double rel, double z) {
        return (Floors.noise(seed + 3, rel / 14, z / 14) - 0.5) * 10;
    }

    /** How flat the ground must be here: 1 inside built areas, fading to 0 a few blocks out. */
    private double flatness(int rel, int z) {
        double town = Math.hypot(rel - L.townX(), z - L.townZ()) - Floors.TOWN_R;
        double mx = Math.max(Math.max(L.mazeX0() - rel, rel - (L.mazeX0() + L.mazeSize())), 0);
        double mz = Math.max(Math.max(L.mazeZ0() - z, z - (L.mazeZ0() + L.mazeSize())), 0);
        double maze = Math.hypot(mx, mz);
        double ch = Math.hypot(rel - L.chamberX(), z - L.chamberZ()) - Floors.CHAMBER_R - 1;
        double corr = (rel > L.mazeX0() + L.mazeSize() - 2 && rel < L.chamberX() && Math.abs(z - L.chamberZ()) < 4) ? 0 : 99;
        double path = pathDistance(rel, z);
        double d = Math.min(Math.min(maze, Math.min(ch, corr)), path + 2);
        double built = d <= 0 ? 1 : Math.max(0, 1 - d / 9);
        // the town sits on a broad, gentle shelf so the settlement grounds around it are easy to build on
        double shelf = town <= 8 ? 1 : Math.max(0, 1 - (town - 8) / 26.0);
        return Math.max(built, shelf * shelf * (3 - 2 * shelf));
    }

    /** The road from town to the labyrinth's door, gently curving between the two z positions. */
    private double roadZ(int rel) {
        double a = L.townX() + Floors.TOWN_R - 2, b = L.mazeX0();
        double u = Math.max(0, Math.min(1, (rel - a) / Math.max(1, b - a)));
        double base = L.townZ() + (L.exitZ() - L.townZ()) * (u * u * (3 - 2 * u));
        return base + Math.sin(u * Math.PI * 2 + floor) * 3;
    }

    private double pathDistance(int rel, int z) {
        if (rel < L.townX() + Floors.TOWN_R - 2 || rel > L.mazeX0() + 1) return 99;
        return Math.max(0, Math.abs(z - roadZ(rel)) - 1.5);
    }

    /** Distance to the canyon's river centre line (local x along z), or a large number. */
    private double riverDistance(int rel, int z) {
        if (L.terrain() != Floors.Terrain.CANYON) return 99;
        double line = L.riverX() + Math.sin(z / 13.0 + floor) * 6;
        return Math.abs(rel - line);
    }

    private double terrain(int rel, int z) {
        double n = Floors.fbm(seed, rel, z);
        double amp = L.amp();
        double h = switch (L.terrain()) {
            case FLAT -> (n - 0.45) * 5;
            case ROLLING -> (n - 0.42) * 14;
            case TERRACED -> Math.floor((n - 0.38) * 24 / 3) * 3;
            case PEAKS -> {
                double r = 1 - Math.abs(Floors.noise(seed + 21, rel / 18.0, z / 18.0) * 2 - 1);
                yield r * r * 24 - 4;
            }
            case DUNES -> Math.sin(rel / 9.0 + Floors.noise(seed + 5, rel / 30.0, z / 30.0) * 4) * 4 + (n - 0.4) * 8;
            case CANYON -> (n - 0.42) * 12;
            case CRATER -> Math.pow(Math.hypot(rel, z) / L.radius(), 2) * 22 - 2 + (n - 0.5) * 4;
        };
        h *= amp;
        if (L.has(Feature.CLIFFS)) {
            for (double[] c : cliffs()) {
                double d = Math.hypot(rel - c[0], z - c[1]);
                if (d < c[2]) h = Math.max(h, c[3] + (n - 0.5) * 2);
                else if (d < c[2] + 3) h = Math.max(h, c[3] * (1 - (d - c[2]) / 3));
            }
        }
        return h;
    }

    private List<double[]> computeCliffs() {
        List<double[]> out = new ArrayList<>();
        RandomSource r = RandomSource.create(seed + 99);
        int tries = 0;
        while (out.size() < 3 && tries++ < 60) {
            double a = r.nextDouble() * Math.PI * 2, d = 30 + r.nextDouble() * (L.radius() - 50);
            double x = Math.cos(a) * d, z = Math.sin(a) * d;
            if (flatnessRaw(x, z) > 0) continue;
            out.add(new double[]{x, z, 9 + r.nextDouble() * 5, 9 + r.nextDouble() * 5});
        }
        return out;
    }

    private double flatnessRaw(double x, double z) {
        return flatness((int) Math.round(x), (int) Math.round(z)) > 0 || Math.hypot(x - L.townX(), z - L.townZ()) < 40 ? 1 : 0;
    }

    private int surface(int rel, int z) {
        double flat = flatness(rel, z);
        double h = terrain(rel, z) * (1 - flat);
        double river = riverDistance(rel, z);
        if (river < 6 && flat < 0.5) h = Math.min(h, -6 + river);
        return Floors.Y + (int) Math.round(h);
    }

    // ------------------------------------------------------------------ island body

    private void bodyRow(int rel) {
        for (int z = -span; z <= span; z++) {
            double in = inside(rel, z) + edgeNoise(rel, z);
            if (in < 0) continue;
            int top = surface(rel, z);
            double inward = Math.min(1, in / 60.0);
            int depth = 4 + (int) (Math.pow(inward, 0.7) * 34 + Floors.noise(seed + 5, rel / 6.0, z / 6.0) * 8);
            for (int y = top - depth; y <= top; y++) {
                Block b;
                if (y == top) b = t.top();
                else if (y >= top - 3) b = t.sub();
                else b = (Floors.hash(seed + y, rel, z) < 0.08) ? t.brickAlt() : t.stone();
                set(rel, y, z, b);
            }
            // rivers fill the canyon floor
            if (riverDistance(rel, z) < 4 && flatness(rel, z) < 0.5) {
                for (int y = top + 1; y <= Floors.Y - 3; y++) set(rel, y, z, fluid());
            }
            if (inward < 0.18 && Floors.hash(seed + 41, rel, z) < 0.05) {
                int len = 2 + (int) (Floors.hash(seed + 42, rel, z) * 5);
                for (int k = 1; k <= len; k++) set(rel, top - depth - k, z, k == len ? t.glow() : t.stone());
            }
        }
    }

    // ------------------------------------------------------------------ town

    private void town() {
        int tx = L.townX(), tz = L.townZ(), y = Floors.Y, R = Floors.TOWN_R;
        for (int dx = -R; dx <= R; dx++) {
            for (int dz = -R; dz <= R; dz++) {
                double d = Math.hypot(dx, dz);
                if (d > R) continue;
                boolean spoke = Math.abs(dz) <= 1 || Math.abs(dx) <= 1;
                Block b;
                if (d < 4.5) b = t.accent();
                else if (Math.abs(d - 9) < 0.6 || Math.abs(d - 19) < 0.6) b = t.brickAlt();
                else if (d < 19.5) b = Floors.hash(seed + 11, dx, dz) < 0.12 ? t.brickAlt() : t.path();
                else if (spoke) b = t.path();
                else b = t.top();
                set(tx + dx, y, tz + dz, b);
                for (int k = 1; k <= 9; k++) set(tx + dx, y + k, tz + dz, Blocks.AIR);
                for (int k = 1; k <= 8 && get(tx + dx, y - k, tz + dz).isAir(); k++) set(tx + dx, y - k, tz + dz, k == 1 ? t.sub() : t.stone());
            }
        }
        // waycrystal plinth
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++)
            set(tx + dx, y + 1, tz + dz, Math.abs(dx) == 2 || Math.abs(dz) == 2 ? slab(t.roof(), SlabType.BOTTOM) : t.brick().defaultBlockState());
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
            set(tx + dx, y + 2, tz + dz, Math.abs(dx) + Math.abs(dz) == 2 ? slab(t.roof(), SlabType.BOTTOM) : t.brick().defaultBlockState());
        set(tx, y + 3, tz, t.brick());
        set(tx, y + 4, tz, t.glow());
        // market: four stalls on the diagonals, the merchant at one, vendors and wares at the rest
        Block[][] canopies = {{Blocks.RED_WOOL, Blocks.WHITE_WOOL}, {Blocks.BLUE_WOOL, Blocks.WHITE_WOOL}, {Blocks.YELLOW_WOOL, Blocks.BROWN_WOOL}, {Blocks.GREEN_WOOL, Blocks.WHITE_WOOL}};
        for (int i = 0; i < 4; i++) {
            double a = Math.PI / 4 + i * Math.PI / 2;
            int sx = tx + (int) Math.round(Math.cos(a) * 13), sz = tz + (int) Math.round(Math.sin(a) * 13);
            stall(sx, y + 1, sz, Integer.signum(tx - sx), Integer.signum(tz - sz), canopies[(i + floor) % 4], i);
            if (i == 2) people.add(new int[]{sx, y + 1, sz, 1, 0, sx, sz, 1});
            else people.add(new int[]{sx, y + 1, sz, 0, i + floor, sx, sz, 2});
        }
        well(tx - 6, y + 1, tz + 6 - (floor % 2) * 12);
        // houses and gardens on the outer ring, leaving the four roads clear
        int[] slotDeg = {30, 60, 120, 150, 210, 240, 300, 330};
        for (int i = 0; i < slotDeg.length; i++) {
            double a = Math.toRadians(slotDeg[i] + (floor * 7 % 11) - 5);
            int hx = tx + (int) Math.round(Math.cos(a) * 26), hz = tz + (int) Math.round(Math.sin(a) * 26);
            if ((i + floor) % 4 == 1) garden(hx, y, hz);
            else cottage(hx, y + 1, hz, Integer.signum(tx - hx));
        }
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6 + Math.PI / 12;
            int lx = tx + (int) Math.round(Math.cos(a) * 21), lz = tz + (int) Math.round(Math.sin(a) * 21);
            set(lx, y + 1, lz, t.brick());
            set(lx, y + 2, lz, Blocks.DARK_OAK_FENCE);
            set(lx, y + 3, lz, Blocks.DARK_OAK_FENCE);
            set(lx, y + 4, lz, t.glow());
        }
        // a cooking fire with benches, and guards at the road out
        int fx = tx + 6, fz = tz - 6 + (floor % 2) * 12;
        set(fx, y + 1, fz, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true));
        for (int[] o : new int[][]{{2, 0}, {-2, 0}, {0, 2}, {0, -2}}) set(fx + o[0], y + 1, fz + o[1], log(t.log(), o[0] == 0 ? Direction.Axis.X : Direction.Axis.Z));
        for (int i = 0; i < 9; i++) {
            double a = rand.nextDouble() * Math.PI * 2, d = 6 + rand.nextDouble() * 12;
            int px = tx + (int) Math.round(Math.cos(a) * d), pz = tz + (int) Math.round(Math.sin(a) * d);
            people.add(new int[]{px, y + 1, pz, 0, rand.nextInt(64), tx, tz, 24});
        }
        for (int s : new int[]{-3, 3}) people.add(new int[]{tx + R - 3, y + 1, tz + s, 2, 0, tx + R - 3, tz + s, 2});
        // boundary stones mark the settlement grounds, where climbers may build their own homes
        for (int i = 0; i < 24; i++) {
            double a = i * Math.PI / 12;
            int bx = tx + (int) Math.round(Math.cos(a) * (Floors.SETTLE_R - 1)), bz = tz + (int) Math.round(Math.sin(a) * (Floors.SETTLE_R - 1));
            if (inside(bx, bz) + edgeNoise(bx, bz) < 3 || riverDistance(bx, bz) < 5) continue;
            if (bx >= L.mazeX0() - 4) continue;
            int by = surface(bx, bz);
            set(bx, by + 1, bz, t.brickAlt());
            set(bx, by + 2, bz, Blocks.STONE_BRICK_WALL);
            set(bx, by + 3, bz, Blocks.LANTERN);
        }
    }

    /** A market stall: corner posts, striped canopy, a counter on the two plaza-facing sides, barrels and a lantern. */
    private void stall(int x0, int y, int z0, int fx, int fz, Block[] canopy, int kind) {
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            boolean corner = Math.abs(dx) == 2 && Math.abs(dz) == 2;
            if (corner) for (int k = 0; k < 3; k++) set(x0 + dx, y + k, z0 + dz, Blocks.DARK_OAK_FENCE);
            set(x0 + dx, y + 3, z0 + dz, ((dx + 2) % 2 == 0 ? canopy[0] : canopy[1]));
            boolean counter = (dx == 2 * fx && Math.abs(dz) <= 1) || (dz == 2 * fz && Math.abs(dx) <= 1);
            if (counter) set(x0 + dx, y, z0 + dz, slab(t.planks() == Blocks.SPRUCE_PLANKS ? Blocks.SPRUCE_SLAB : Blocks.OAK_SLAB, SlabType.TOP));
        }
        set(x0, y + 2, z0, hangingLantern());
        set(x0 - fx * 2, y, z0 - fz * 1, Blocks.BARREL);
        set(x0 - fx * 1, y, z0 - fz * 2, kind == 1 ? Blocks.HAY_BLOCK : kind == 3 ? Blocks.COMPOSTER : Blocks.BARREL);
    }

    private void well(int x0, int y, int z0) {
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            boolean rim = Math.abs(dx) == 1 || Math.abs(dz) == 1;
            set(x0 + dx, y - 1, z0 + dz, rim ? t.brick() : Blocks.WATER);
            set(x0 + dx, y, z0 + dz, rim ? t.brick().defaultBlockState() : Blocks.AIR.defaultBlockState());
            if (Math.abs(dx) == 1 && Math.abs(dz) == 1) { set(x0 + dx, y + 1, z0 + dz, Blocks.DARK_OAK_FENCE); set(x0 + dx, y + 2, z0 + dz, Blocks.DARK_OAK_FENCE); }
            set(x0 + dx, y + 3, z0 + dz, slab(t.roof(), SlabType.BOTTOM));
        }
        set(x0, y - 2, z0, Blocks.WATER);
        set(x0, y + 2, z0, hangingLantern());
    }

    private void garden(int x0, int y, int z0) {
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
            boolean edge = Math.abs(dx) == 3 || Math.abs(dz) == 3;
            if (edge) { set(x0 + dx, y, z0 + dz, log(t.log(), Math.abs(dx) == 3 ? Direction.Axis.Z : Direction.Axis.X)); continue; }
            if (dx == 0 && dz == 0) { set(x0, y, z0, Blocks.WATER); continue; }
            set(x0 + dx, y, z0 + dz, Blocks.FARMLAND.defaultBlockState().setValue(net.minecraft.world.level.block.FarmBlock.MOISTURE, 7));
            Block crop = (dx + floor) % 3 == 0 ? Blocks.CARROTS : (dx + floor) % 3 == 1 ? Blocks.WHEAT : Blocks.POTATOES;
            BlockState cs = crop.defaultBlockState();
            if (cs.hasProperty(net.minecraft.world.level.block.CropBlock.AGE)) cs = cs.setValue(net.minecraft.world.level.block.CropBlock.AGE, 4 + rand.nextInt(4));
            set(x0 + dx, y + 1, z0 + dz, cs);
        }
        set(x0 + 3, y + 1, z0 + 3, Blocks.LANTERN);
        set(x0 - 3, y + 1, z0 - 3, Blocks.DARK_OAK_FENCE);
        set(x0 - 3, y + 2, z0 - 3, Blocks.CARVED_PUMPKIN);
    }

    /** A travellers' camp out in the field: a canvas tent, a fire, log seats and a couple of folk resting. */
    private void camp() {
        int[] p = randomFieldSpot(22, 7);
        if (p == null) return;
        int x0 = p[0], z0 = p[1], y = surface(x0, z0);
        for (int dx = -5; dx <= 5; dx++) for (int dz = -5; dz <= 5; dz++) {
            if (dx * dx + dz * dz > 30) continue;
            set(x0 + dx, y, z0 + dz, Floors.hash(seed + 31, x0 + dx, z0 + dz) < 0.5 ? Blocks.COARSE_DIRT : t.top());
            for (int k = 1; k <= 5; k++) set(x0 + dx, y + k, z0 + dz, Blocks.AIR);
            for (int k = 1; k <= 6 && get(x0 + dx, y - k, z0 + dz).isAir(); k++) set(x0 + dx, y - k, z0 + dz, t.sub());
        }
        Block cloth = new Block[]{Blocks.WHITE_WOOL, Blocks.LIGHT_GRAY_WOOL, Blocks.BROWN_WOOL}[rand.nextInt(3)];
        for (int l = -2; l <= 2; l++) {
            set(x0 - 3, y + 1, z0 + l, cloth); set(x0 + 1, y + 1, z0 + l, cloth);
            set(x0 - 2, y + 2, z0 + l, cloth); set(x0, y + 2, z0 + l, cloth);
            set(x0 - 1, y + 3, z0 + l, cloth);
        }
        set(x0 - 1, y + 1, z0 - 2, Blocks.AIR);
        set(x0 - 1, y + 1, z0 + 1, Blocks.CHEST);
        Waystation.fillChest(level, new BlockPos(wx(x0 - 1), y + 1, z0 + 1), floor, rand, false);
        set(x0 + 3, y + 1, z0 + 3, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true));
        set(x0 + 5, y + 1, z0 + 3, log(t.log(), Direction.Axis.Z));
        set(x0 + 3, y + 1, z0 + 5, log(t.log(), Direction.Axis.X));
        people.add(new int[]{x0 + 4, y + 1, z0 + 1, 0, rand.nextInt(64), x0 + 2, z0 + 2, 5});
        if (rand.nextBoolean()) people.add(new int[]{x0 + 1, y + 1, z0 + 4, 0, rand.nextInt(64), x0 + 2, z0 + 2, 5});
    }

    private void cottage(int x0, int y, int z0, int face) {
        int w = 3;
        for (int dx = -w; dx <= w; dx++) for (int dz = -w; dz <= w; dz++) {
            boolean wall = Math.abs(dx) == w || Math.abs(dz) == w;
            boolean corner = Math.abs(dx) == w && Math.abs(dz) == w;
            set(x0 + dx, y - 1, z0 + dz, t.planks());
            for (int k = 0; k < 4; k++) {
                BlockState s;
                if (!wall) s = Blocks.AIR.defaultBlockState();
                else if (corner) s = log(t.log(), Direction.Axis.Y);
                else if (k == 3) s = log(t.log(), Math.abs(dx) == w ? Direction.Axis.Z : Direction.Axis.X);
                else if (k == 1 && (Math.abs(dx) == 1 || Math.abs(dz) == 1) && !(dx == 0 || dz == 0)) s = Blocks.GLASS.defaultBlockState();
                else s = t.planks().defaultBlockState();
                set(x0 + dx, y + k, z0 + dz, s);
            }
        }
        int f = face == 0 ? 1 : face;
        set(x0 + f * w, y, z0, Blocks.AIR);
        set(x0 + f * w, y + 1, z0, Blocks.AIR);
        set(x0 + f * (w + 1), y + 2, z0, Blocks.LANTERN);
        for (int k = 0; k <= w + 1; k++) {
            int r = w + 1 - k;
            for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) != r && k != w + 1) continue;
                set(x0 + dx, y + 4 + k, z0 + dz, k == w + 1 ? t.roof().defaultBlockState() : slab(t.roof(), k % 2 == 0 ? SlabType.BOTTOM : SlabType.TOP));
            }
        }
        set(x0, y + 3, z0, hangingLantern());
        set(x0 - f * 2, y, z0 + 2, Blocks.CHEST);
        Waystation.fillChest(level, new BlockPos(wx(x0 - f * 2), y, z0 + 2), floor, rand, true);
    }

    // ------------------------------------------------------------------ labyrinth

    private void labyrinth() {
        int n = L.cells(), c = Floors.CELL, x0 = L.mazeX0(), z0 = L.mazeZ0(), y = Floors.Y, h = L.wallH();
        boolean[][] open = new boolean[n * 2 + 1][n * 2 + 1];
        boolean[][] seen = new boolean[n][n];
        List<int[]> stack = new ArrayList<>();
        List<int[]> deadEnds = new ArrayList<>();
        int midRow = L.mid();
        stack.add(new int[]{0, midRow});
        seen[0][midRow] = true;
        open[1][midRow * 2 + 1] = true;
        while (!stack.isEmpty()) {
            int[] cur = stack.get(stack.size() - 1);
            List<int[]> next = new ArrayList<>();
            int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            for (int[] d : dirs) {
                int nx = cur[0] + d[0], nz = cur[1] + d[1];
                if (nx >= 0 && nz >= 0 && nx < n && nz < n && !seen[nx][nz]) next.add(new int[]{nx, nz, d[0], d[1]});
            }
            if (next.isEmpty()) {
                deadEnds.add(cur);
                stack.remove(stack.size() - 1);
                continue;
            }
            int[] pick = next.get(rand.nextInt(next.size()));
            open[cur[0] * 2 + 1 + pick[2]][cur[1] * 2 + 1 + pick[3]] = true;
            open[pick[0] * 2 + 1][pick[1] * 2 + 1] = true;
            seen[pick[0]][pick[1]] = true;
            stack.add(new int[]{pick[0], pick[1]});
        }
        for (int i = 0; i < n; i++) {
            int gx = 1 + rand.nextInt(n * 2 - 1), gz = 1 + rand.nextInt(n * 2 - 1);
            if ((gx + gz) % 2 == 1) open[gx][gz] = true;
        }
        open[0][midRow * 2 + 1] = true;
        open[n * 2][midRow * 2 + 1] = true;
        for (int lx = 0; lx < L.mazeSize(); lx++) {
            for (int lz = 0; lz < L.mazeSize(); lz++) {
                int gx = lx % c == 0 ? lx / c * 2 : lx / c * 2 + 1, gz = lz % c == 0 ? lz / c * 2 : lz / c * 2 + 1;
                boolean cellWall = lx % c == 0 || lz % c == 0;
                boolean pillar = lx % c == 0 && lz % c == 0;
                boolean solid = pillar || (cellWall && !open[gx][gz]);
                int x = x0 + lx, z = z0 + lz;
                set(x, y, z, Floors.hash(seed + 77, x, z) < 0.2 ? t.brickAlt() : t.path());
                for (int k = 1; k <= h; k++) {
                    Block b = solid ? (k == h ? t.accent() : (Floors.hash(seed + k, x, z) < 0.25 ? t.brickAlt() : t.brick())) : Blocks.AIR;
                    set(x, y + k, z, b);
                }
                set(x, y + h + 1, z, t.brick());
                for (int k = 1; k <= 8 && get(x, y - k, z).isAir(); k++) set(x, y - k, z, t.stone());
                if (!cellWall && lx % c == c / 2 && lz % c == c / 2 && ((lx / c + lz / c) % 2 == 0)) set(x, y + h, z, hangingLantern());
            }
        }
        // treasure at a few dead ends
        int chests = 0;
        for (int[] d : deadEnds) {
            if (chests >= 3 || d[0] == 0 || rand.nextFloat() > 0.5F) continue;
            int x = x0 + d[0] * c + c / 2, z = z0 + d[1] * c + c / 2;
            set(x, y + 1, z, Blocks.CHEST);
            Waystation.fillChest(level, new BlockPos(wx(x), y + 1, z), floor, rand, false);
            chests++;
        }
        int mz = z0 + midRow * c + c / 2;
        for (int k = 1; k <= h + 2; k++) {
            set(x0 - 1, y + k, mz - 2, t.accent());
            set(x0 - 1, y + k, mz + 2, t.accent());
        }
        for (int dz = -2; dz <= 2; dz++) set(x0 - 1, y + h + 2, mz + dz, t.accent());
        set(x0 - 2, y + h + 1, mz, t.glow());
    }

    // ------------------------------------------------------------------ chamber

    private void chamber() {
        int ccx = L.chamberX(), ccz = L.chamberZ(), y = Floors.Y, r = Floors.CHAMBER_R;
        int exitX = L.mazeX0() + L.mazeSize();
        for (int x = exitX; x <= ccx - r; x++) for (int dz = -2; dz <= 2; dz++) {
            int z = ccz + dz;
            set(x, y, z, Math.abs(dz) == 2 ? t.brickAlt() : t.path());
            for (int k = 1; k <= 5; k++) set(x, y + k, z, Math.abs(dz) == 2 ? t.brick().defaultBlockState() : Blocks.AIR.defaultBlockState());
            set(x, y + 6, z, slab(t.roof(), SlabType.BOTTOM));
            for (int k = 1; k <= 6 && get(x, y - k, z).isAir(); k++) set(x, y - k, z, t.stone());
        }
        for (int dx = -r - 1; dx <= r + 1; dx++) for (int dz = -r - 1; dz <= r + 1; dz++) {
            double d = Math.hypot(dx, dz);
            if (d > r + 1.2) continue;
            int x = ccx + dx, z = ccz + dz;
            double ang = Math.atan2(dz, dx);
            boolean star = Math.abs(Math.sin(ang * 3)) * d < 1.1 && d < r - 2;
            Block b = d > r - 0.5 ? t.brick() : Math.abs(d - (r - 3)) < 0.55 || Math.abs(d - 4) < 0.55 ? t.accent() : star ? t.brickAlt() : t.path();
            set(x, y, z, b);
            for (int k = 1; k <= 9; k++) set(x, y + k, z, Blocks.AIR);
            for (int k = 1; k <= 8 && get(x, y - k, z).isAir(); k++) set(x, y - k, z, t.stone());
            if (d > r - 0.5 && d <= r + 1.2) {
                boolean door = dx < 0 && Math.abs(dz) <= 1;
                for (int k = 1; k <= 7; k++) set(x, y + k, z, door && k <= 4 ? Blocks.AIR.defaultBlockState() : t.brick().defaultBlockState());
            }
        }
        for (int i = 0; i < 10; i++) {
            double a = i * Math.PI * 2 / 10 + Math.PI / 10;
            int px = ccx + (int) Math.round(Math.cos(a) * (r - 1.5)), pz = ccz + (int) Math.round(Math.sin(a) * (r - 1.5));
            for (int k = 1; k <= 8; k++) set(px, y + k, pz, k == 8 ? t.glow().defaultBlockState() : log(t.log(), Direction.Axis.Y));
            set(px, y + 9, pz, slab(t.roof(), SlabType.BOTTOM));
        }
        int d0 = L.daisX();
        for (int ax = -3; ax <= 3; ax++) for (int az = -3; az <= 3; az++) {
            if (ax * ax + az * az > 10) continue;
            set(d0 + ax, y + 1, ccz + az, ax * ax + az * az <= 2 ? t.accent() : t.brick());
        }
        for (int k = 2; k <= 7; k++) {
            set(d0 + 1, y + k, ccz - 3, t.accent());
            set(d0 + 1, y + k, ccz + 3, t.accent());
        }
        for (int az = -3; az <= 3; az++) set(d0 + 1, y + 8, ccz + az, Math.abs(az) <= 1 ? t.glow() : t.accent());
        for (int az = -2; az <= 2; az++) set(d0 + 1, y + 7, ccz + az, Math.abs(az) == 2 ? t.accent().defaultBlockState() : Blocks.AIR.defaultBlockState());
    }

    // ------------------------------------------------------------------ road and bridges

    private void road() {
        for (int rel = L.townX() + Floors.TOWN_R - 2; rel <= L.mazeX0(); rel++) {
            int rz = (int) Math.round(roadZ(rel));
            boolean overRiver = riverDistance(rel, rz) < 5;
            for (int z = rz - 3; z <= rz + 3; z++) {
                if (pathDistance(rel, z) > 0) continue;
                if (overRiver) {
                    set(rel, Floors.Y, z, t.planks());
                    if (Math.abs(z - rz) >= 2) set(rel, Floors.Y + 1, z, Blocks.DARK_OAK_FENCE);
                } else {
                    set(rel, Floors.Y, z, Floors.hash(seed + 9, rel, z) < 0.15 ? t.brickAlt() : t.path());
                    for (int k = 1; k <= 6 && get(rel, Floors.Y - k, z).isAir(); k++) set(rel, Floors.Y - k, z, t.stone());
                }
                for (int k = 1; k <= 3; k++) if (!(overRiver && Math.abs(z - rz) >= 2 && k == 1)) set(rel, Floors.Y + k, z, Blocks.AIR);
            }
        }
    }

    // ------------------------------------------------------------------ features

    private int[] randomFieldSpot(double margin, double clearance) {
        for (int i = 0; i < 80; i++) {
            int rel = rand.nextInt(L.radius() * 2) - L.radius(), z = rand.nextInt(L.radius() * 2) - L.radius();
            if (inside(rel, z) < margin) continue;
            boolean clear = true;
            for (int dx = -1; dx <= 1 && clear; dx++) for (int dz = -1; dz <= 1 && clear; dz++)
                if (flatness(rel + (int) (dx * clearance), z + (int) (dz * clearance)) > 0.05) clear = false;
            if (clear && riverDistance(rel, z) > clearance) return new int[]{rel, z};
        }
        return null;
    }

    private void features() {
        if (L.has(Feature.LAKE)) for (int i = 0; i < 2; i++) work.add(this::lake);
        for (int i = 0; i < 3; i++) work.add(this::camp);
        if (L.has(Feature.SATELLITES)) work.add(this::bridges);
        if (L.has(Feature.RUINS)) for (int i = 0; i < (int) (5 * area * 0.7); i++) { boolean chest = i % 3 == 0; work.add(() -> ruin(chest)); }
        if (L.has(Feature.PILLARS)) for (int i = 0; i < (int) (12 * area * 0.7); i++) work.add(this::pillar);
        if (L.has(Feature.CRYSTALS)) for (int i = 0; i < (int) (16 * area * 0.7); i++) work.add(this::crystal);
        if (L.has(Feature.GRAVEYARD)) { work.add(this::graveyard); work.add(this::graveyard); }
        if (L.has(Feature.LAVA_POOLS)) for (int i = 0; i < (int) (6 * area * 0.7); i++) work.add(this::lavaPool);
        if (L.has(Feature.GEYSERS)) for (int i = 0; i < (int) (8 * area * 0.7); i++) work.add(this::geyser);
        if (L.has(Feature.CLIFFS)) work.add(() -> {
            for (double[] c : cliffs()) {
                int x = (int) c[0], z = (int) c[1];
                int y = surface(x, z) + 1;
                set(x, y, z, Blocks.CHEST);
                Waystation.fillChest(level, new BlockPos(wx(x), y, z), floor, rand, false);
            }
        });
    }

    private void lake() {
        int[] p = randomFieldSpot(28, 14);
        if (p == null) return;
        double r = 10 + rand.nextDouble() * 4;
        int ir = (int) Math.ceil(r);
        for (int dx = -ir; dx <= ir; dx++) for (int dz = -ir; dz <= ir; dz++) {
            double d = Math.hypot(dx, dz) + (Floors.noise(seed + 61, dx / 4.0, dz / 4.0) - 0.5) * 3;
            if (d > r) continue;
            int x = p[0] + dx, z = p[1] + dz;
            int top = surface(x, z);
            int depth = (int) Math.round((1 - d / r) * 4) + 1;
            for (int k = 0; k < depth; k++) set(x, top - k, z, k == 0 && fluid() == Blocks.ICE ? Blocks.ICE : fluid());
            set(x, top - depth, z, d > r - 2 ? Blocks.SAND : Blocks.GRAVEL);
            for (int k = 1; k <= 3; k++) set(x, top + k, z, Blocks.AIR);
        }
    }

    private void bridges() {
        for (double[] s : satellites()) {
            double ang = Math.atan2(s[1], s[0]);
            double startD = L.radius() * 0.9 - 6, endD = Math.hypot(s[0], s[1]) - s[2] + 4;
            for (double d = startD; d <= endD; d += 0.5) {
                int x = (int) Math.round(Math.cos(ang) * d), z = (int) Math.round(Math.sin(ang) * d);
                double nx = -Math.sin(ang), nz = Math.cos(ang);
                for (int w = -1; w <= 1; w++) {
                    int bx = x + (int) Math.round(nx * w), bz = z + (int) Math.round(nz * w);
                    set(bx, Floors.Y, bz, t.planks());
                    set(bx, Floors.Y + 1, bz, Blocks.AIR);
                    set(bx, Floors.Y + 2, bz, Blocks.AIR);
                }
                int rx = x + (int) Math.round(nx * 2), rz = z + (int) Math.round(nz * 2), lx = x - (int) Math.round(nx * 2), lz = z - (int) Math.round(nz * 2);
                set(rx, Floors.Y + 1, rz, Blocks.DARK_OAK_FENCE);
                set(lx, Floors.Y + 1, lz, Blocks.DARK_OAK_FENCE);
            }
            int sx = (int) s[0], sz = (int) s[1];
            int y = surface(sx, sz) + 1;
            ruinAt(sx + 3, sz + 3, true);
            tree(sx - 4, surface(sx - 4, sz - 3) + 1, sz - 3);
            set(sx, y, sz, t.glow());
        }
    }

    private void ruin(boolean chest) {
        int[] p = randomFieldSpot(14, 6);
        if (p != null) ruinAt(p[0], p[1], chest);
    }

    private void ruinAt(int x0, int z0, boolean chest) {
        int y = surface(x0, z0);
        int w = 3 + rand.nextInt(3);
        for (int i = -w; i <= w; i++) {
            int hA = 1 + (int) (Floors.hash(seed + 5, x0 + i, z0) * 5), hB = 1 + (int) (Floors.hash(seed + 6, x0, z0 + i) * 4);
            for (int k = 1; k <= hA; k++) set(x0 + i, y + k, z0 - w, k == hA ? t.brickAlt() : t.brick());
            if (i > -w / 2) for (int k = 1; k <= hB; k++) set(x0 - w, y + k, z0 + i, k == hB ? t.brickAlt() : t.brick());
            set(x0 + i, y, z0 + i / 2, t.path());
        }
        // a fallen arch
        for (int k = 1; k <= 5; k++) { set(x0 + w, y + k, z0 - 1, t.brick()); set(x0 + w, y + k, z0 + 2, t.brick()); }
        set(x0 + w, y + 6, z0, t.accent()); set(x0 + w, y + 6, z0 + 1, t.accent());
        if (chest) {
            set(x0, y + 1, z0, Blocks.CHEST);
            Waystation.fillChest(level, new BlockPos(wx(x0), y + 1, z0), floor, rand, false);
        }
    }

    private void pillar() {
        int[] p = randomFieldSpot(10, 3);
        if (p == null) return;
        int y = surface(p[0], p[1]);
        int h = 6 + rand.nextInt(11);
        Block b = t.id().equals("cinderdeep") ? Blocks.BASALT : t.id().equals("dunescar") ? Blocks.SANDSTONE : t.stone();
        for (int k = 1; k <= h; k++) {
            set(p[0], y + k, p[1], b);
            if (k < h - 2) { set(p[0] + 1, y + k, p[1], b); set(p[0], y + k, p[1] + 1, b); set(p[0] + 1, y + k, p[1] + 1, b); }
        }
        set(p[0], y + h + 1, p[1], t.glow());
    }

    private void crystal() {
        int[] p = randomFieldSpot(8, 3);
        if (p == null) return;
        int y = surface(p[0], p[1]);
        boolean ice = t.id().equals("rimefrost");
        Block core = ice ? Blocks.PACKED_ICE : Blocks.AMETHYST_BLOCK, tip = ice ? Blocks.BLUE_ICE : Blocks.BUDDING_AMETHYST;
        int h = 4 + rand.nextInt(7);
        double lean = rand.nextDouble() * Math.PI * 2;
        for (int k = 1; k <= h; k++) {
            int ox = (int) Math.round(Math.cos(lean) * k * 0.25), oz = (int) Math.round(Math.sin(lean) * k * 0.25);
            set(p[0] + ox, y + k, p[1] + oz, k > h - 2 ? tip : core);
            if (k < h / 2) { set(p[0] + ox + 1, y + k, p[1] + oz, core); set(p[0] + ox, y + k, p[1] + oz + 1, core); }
        }
        if (!ice) setIfAir(p[0], y + 1, p[1] + 2, Blocks.AMETHYST_CLUSTER.defaultBlockState());
    }

    private void graveyard() {
        int[] p = randomFieldSpot(26, 12);
        if (p == null) return;
        int x0 = p[0], z0 = p[1], y = surface(x0, z0);
        for (int dx = -10; dx <= 10; dx++) for (int dz = -7; dz <= 7; dz++) {
            int x = x0 + dx, z = z0 + dz;
            set(x, y, z, Floors.hash(seed + 7, x, z) < 0.3 ? Blocks.COARSE_DIRT : Blocks.PODZOL);
            for (int k = 1; k <= 4; k++) set(x, y + k, z, Blocks.AIR);
            if (Math.abs(dx) == 10 || Math.abs(dz) == 7) set(x, y + 1, z, Blocks.DARK_OAK_FENCE);
            else if (dx % 3 == 0 && dz % 3 == 0 && Math.abs(dz) < 6) {
                set(x, y + 1, z, Blocks.CHISELED_STONE_BRICKS);
                set(x, y + 2, z, slab(Blocks.STONE_BRICK_SLAB, SlabType.BOTTOM));
            }
        }
        set(x0 - 10, y + 1, z0, Blocks.AIR);
        for (int i = 0; i < 4; i++) set(x0 + (i - 2) * 6, y + 2, z0 + 7, Blocks.SOUL_LANTERN);
        // a crypt with a chest
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int k = 1; k <= 4; k++) {
            boolean wall = Math.abs(dx) == 2 || Math.abs(dz) == 2;
            set(x0 + dx, y + k, z0 + dz, k == 4 ? t.brick().defaultBlockState() : wall ? (dx == -2 && dz == 0 && k <= 2 ? Blocks.AIR.defaultBlockState() : t.brickAlt().defaultBlockState()) : Blocks.AIR.defaultBlockState());
        }
        set(x0, y + 1, z0, Blocks.CHEST);
        Waystation.fillChest(level, new BlockPos(wx(x0), y + 1, z0), floor, rand, false);
        set(x0 + 1, y + 3, z0, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
    }

    private void lavaPool() {
        int[] p = randomFieldSpot(10, 5);
        if (p == null) return;
        int r = 2 + rand.nextInt(3), y = surface(p[0], p[1]);
        for (int dx = -r - 1; dx <= r + 1; dx++) for (int dz = -r - 1; dz <= r + 1; dz++) {
            double d = Math.hypot(dx, dz);
            if (d > r + 1) continue;
            set(p[0] + dx, y, p[1] + dz, d > r ? Blocks.POLISHED_BLACKSTONE : Blocks.LAVA);
            if (d <= r) set(p[0] + dx, y - 1, p[1] + dz, Blocks.BLACKSTONE);
            for (int k = 1; k <= 2; k++) set(p[0] + dx, y + k, p[1] + dz, Blocks.AIR);
        }
    }

    private void geyser() {
        int[] p = randomFieldSpot(8, 3);
        if (p == null) return;
        int y = surface(p[0], p[1]);
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) set(p[0] + dx, y, p[1] + dz, Blocks.MAGMA_BLOCK);
        set(p[0], y, p[1], Blocks.HAY_BLOCK); // campfire smoke rises higher over hay
        set(p[0], y + 1, p[1], Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true).setValue(CampfireBlock.SIGNAL_FIRE, true));
    }

    // ------------------------------------------------------------------ field

    private int treesPlaced, treeTries;

    private void field() {
        int targetTrees = (int) ((L.has(Feature.ORCHARD) ? 76 : t.tree() == Theme.Tree.FUNGUS ? 24 : 34) * area);
        treesPlaced = 0; treeTries = 0;
        // trees in batches of 8; the batch re-queues itself until the target is met (same sequence as one long loop)
        work.add(new Runnable() {
            @Override public void run() {
                int batch = 0;
                while (treesPlaced < targetTrees && treeTries++ < targetTrees * 40) {
                    int rel = rand.nextInt(L.radius() * 2) - L.radius(), z = rand.nextInt(L.radius() * 2) - L.radius();
                    if (inside(rel, z) < 8 || flatness(rel, z) > 0.05 || riverDistance(rel, z) < 6) continue;
                    int y = surface(rel, z);
                    if (!get(rel, y, z).is(t.top()) && !get(rel, y, z).is(t.sub())) continue;
                    tree(rel, y + 1, z);
                    treesPlaced++;
                    if (++batch >= 8) { work.addFirst(this); return; }
                }
                work.addFirst(FloorGen.this::rocksAndFlora);
            }
        });
    }

    private void rocksAndFlora() {
        for (int i = 0; i < (int) (26 * area); i++) {
            int rel = rand.nextInt(L.radius() * 2) - L.radius(), z = rand.nextInt(L.radius() * 2) - L.radius();
            if (inside(rel, z) < 5 || flatness(rel, z) > 0.05 || riverDistance(rel, z) < 5) continue;
            rock(rel, surface(rel, z), z);
        }
        for (int i = 0; i < (int) (1100 * area); i++) {
            int rel = rand.nextInt(L.radius() * 2) - L.radius(), z = rand.nextInt(L.radius() * 2) - L.radius();
            if (inside(rel, z) < 2 || flatness(rel, z) > 0.2) continue;
            int y = surface(rel, z) + 1;
            BlockPos p = new BlockPos(wx(rel), y, z);
            if (!level.getBlockState(p).isAir() || !level.getBlockState(p.below()).is(t.top())) continue;
            Block f = t.flora().get(rand.nextInt(t.flora().size()));
            BlockState s = f.defaultBlockState();
            if (s.hasProperty(PinkPetalsBlock.AMOUNT)) s = s.setValue(PinkPetalsBlock.AMOUNT, 1 + rand.nextInt(4));
            level.setBlock(p, s, FLAGS);
        }
    }

    private void tree(int x, int y, int z) {
        switch (t.tree()) {
            case BROAD -> {
                int h = 5 + rand.nextInt(3);
                for (int k = 0; k < h; k++) set(x, y + k, z, log(t.log(), Direction.Axis.Y));
                blob(x, y + h, z, 3.2, 2.4);
            }
            case CONIFER -> {
                int h = 8 + rand.nextInt(4);
                for (int k = 0; k < h; k++) set(x, y + k, z, log(t.log(), Direction.Axis.Y));
                for (int k = 2; k <= h + 1; k++) {
                    double r = (h + 1 - k) * 0.42 + (k % 2 == 0 ? 0.6 : 0);
                    for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++)
                        if (Math.hypot(dx, dz) <= r && (dx != 0 || dz != 0 || k >= h)) setIfAir(x + dx, y + k, z + dz, leaves(t.leaves()));
                }
                setIfAir(x, y + h + 1, z, Blocks.SNOW.defaultBlockState());
            }
            case PALM -> {
                int h = 6 + rand.nextInt(3);
                double lean = rand.nextDouble() * Math.PI * 2;
                int px = x, pz = z;
                for (int k = 0; k < h; k++) {
                    px = x + (int) Math.round(Math.cos(lean) * k * k / 18.0);
                    pz = z + (int) Math.round(Math.sin(lean) * k * k / 18.0);
                    set(px, y + k, pz, log(t.log(), Direction.Axis.Y));
                }
                int top = y + h;
                setIfAir(px, top, pz, leaves(t.leaves()));
                for (int i = 0; i < 6; i++) {
                    double a = i * Math.PI / 3 + lean;
                    for (int s = 1; s <= 4; s++) {
                        int fx = px + (int) Math.round(Math.cos(a) * s), fz = pz + (int) Math.round(Math.sin(a) * s);
                        setIfAir(fx, top - (s >= 3 ? 1 : 0) - (s == 4 ? 1 : 0), fz, leaves(t.leaves()));
                    }
                }
            }
            case FUNGUS -> {
                int h = 6 + rand.nextInt(5);
                for (int k = 0; k < h; k++) set(x, y + k, z, t.log());
                for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
                    double d = Math.hypot(dx, dz);
                    if (d > 3.3) continue;
                    int drop = d > 2.4 ? 2 : d > 1.5 ? 1 : 0;
                    for (int k = 0; k <= drop; k++) setIfAir(x + dx, y + h - k, z + dz, (k == drop && Floors.hash(seed, x + dx, z + dz) < 0.18) ? t.glow().defaultBlockState() : t.leaves().defaultBlockState());
                    setIfAir(x + dx, y + h + 1, z + dz, d < 2 ? t.leaves().defaultBlockState() : Blocks.AIR.defaultBlockState());
                }
            }
            case BLOSSOM -> {
                int h = 4 + rand.nextInt(2);
                for (int k = 0; k < h; k++) set(x, y + k, z, log(t.log(), Direction.Axis.Y));
                for (int b = 0; b < 3; b++) {
                    double a = b * Math.PI * 2 / 3 + rand.nextDouble();
                    int bx = x, bz = z, by = y + h;
                    for (int s = 1; s <= 3; s++) {
                        bx = x + (int) Math.round(Math.cos(a) * s);
                        bz = z + (int) Math.round(Math.sin(a) * s);
                        by = y + h - 1 + s / 2;
                        set(bx, by, bz, log(t.log(), Math.abs(Math.cos(a)) > 0.7 ? Direction.Axis.X : Direction.Axis.Z));
                    }
                    blob(bx, by + 1, bz, 2.8, 1.7);
                }
            }
        }
    }

    private void blob(int x, int y, int z, double r, double ry) {
        int ir = (int) Math.ceil(r);
        for (int dx = -ir; dx <= ir; dx++) for (int dy = -(int) Math.ceil(ry); dy <= Math.ceil(ry); dy++) for (int dz = -ir; dz <= ir; dz++) {
            double d = dx * dx / (r * r) + dy * dy / (ry * ry) + dz * dz / (r * r);
            if (d <= 1 && Floors.hash(seed + dy, x + dx, z + dz) > d * 0.35) setIfAir(x + dx, y + dy, z + dz, leaves(t.leaves()));
        }
    }

    private void rock(int x, int y, int z) {
        double r = 1.3 + rand.nextDouble() * 1.6;
        int ir = (int) Math.ceil(r);
        for (int dx = -ir; dx <= ir; dx++) for (int dy = 0; dy <= ir; dy++) for (int dz = -ir; dz <= ir; dz++) {
            if (dx * dx + dy * dy * 1.6 + dz * dz > r * r) continue;
            set(x + dx, y + dy, z + dz, Floors.hash(seed + 3, x + dx, z + dz + dy) < 0.3 ? t.brickAlt() : t.stone());
        }
    }
}
