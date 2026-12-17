package com.messickmedia.spirelink.world;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.PinkPetalsBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds one floor a slice per tick so the server never stalls: the island body (rows of columns), then the town,
 * the labyrinth, the Sovereign's chamber, and last the trees, rocks and flowers of the field.
 */
public final class FloorGen {
    private static final int FLAGS = 2 | 16;
    private static final int ROWS_PER_TICK = 3;

    private final ServerLevel level;
    private final int floor, cx, seed;
    private final Theme t;
    private final RandomSource rand;
    private int stage, row = -Floors.RADIUS - 8;
    private boolean done;

    public FloorGen(ServerLevel level, int floor) {
        this.level = level;
        this.floor = floor;
        this.cx = Floors.centerX(floor);
        this.seed = 9001 + floor * 131;
        this.t = Theme.of(floor);
        this.rand = RandomSource.create(seed);
    }

    public int floor() { return floor; }
    public boolean done() { return done; }

    /** 0..1 for the "linking" banner. */
    public float progress() {
        if (done) return 1;
        float body = (row + Floors.RADIUS + 8) / (float) (2 * Floors.RADIUS + 16);
        return stage == 0 ? body * 0.7F : 0.7F + stage * 0.06F;
    }

    public void step() {
        if (done) return;
        switch (stage) {
            case 0 -> {
                for (int i = 0; i < ROWS_PER_TICK && row <= Floors.RADIUS + 8; i++, row++) bodyRow(row);
                if (row > Floors.RADIUS + 8) stage++;
            }
            case 1 -> { town(); stage++; }
            case 2 -> { labyrinth(); stage++; }
            case 3 -> { chamber(); stage++; }
            case 4 -> { field(); stage++; }
            default -> done = true;
        }
    }

    // ------------------------------------------------------------------ helpers

    private void set(int x, int y, int z, BlockState s) {
        level.setBlock(new BlockPos(x, y, z), s, FLAGS);
    }

    private void set(int x, int y, int z, Block b) {
        set(x, y, z, b.defaultBlockState());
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

    /** How flat the ground must be here: 1 inside built areas, fading to 0 a few blocks out. */
    private double flatness(int rel, int z) {
        double town = Math.hypot(rel - Floors.TOWN_X, z) - Floors.TOWN_R;
        double mx = Math.max(Math.max(Floors.MAZE_X0 - rel, rel - (Floors.MAZE_X0 + Floors.MAZE_SIZE)), 0);
        double mz = Math.max(Math.max(Floors.MAZE_Z0 - z, z - (Floors.MAZE_Z0 + Floors.MAZE_SIZE)), 0);
        double maze = Math.hypot(mx, mz);
        double ch = Math.hypot(rel - Floors.CHAMBER_X, z) - Floors.CHAMBER_R - 1;
        double corr = (rel > Floors.MAZE_X0 + Floors.MAZE_SIZE - 2 && rel < Floors.CHAMBER_X && Math.abs(z) < 4) ? 0 : 99;
        double path = pathDistance(rel, z);
        double d = Math.min(Math.min(Math.min(town, maze), Math.min(ch, corr)), path + 2);
        return d <= 0 ? 1 : Math.max(0, 1 - d / 9);
    }

    /** The paved road from town to the labyrinth's door, gently curving. */
    private double pathDistance(int rel, int z) {
        if (rel < Floors.TOWN_X + Floors.TOWN_R - 2 || rel > Floors.MAZE_X0 + 1) return 99;
        double curve = Math.sin((rel - Floors.TOWN_X) / 9.0) * 3;
        return Math.max(0, Math.abs(z - curve) - 1.5);
    }

    private int surface(int rel, int z) {
        double flat = flatness(rel, z);
        double hills = (Floors.fbm(seed, rel, z) - 0.42) * 14;
        return Floors.Y + (int) Math.round(hills * (1 - flat));
    }

    private double edge(int rel, int z) {
        double ang = Math.atan2(z, rel);
        return Floors.RADIUS - 6 + Floors.noise(seed + 3, Math.cos(ang) * 4 + 9, Math.sin(ang) * 4 + 9) * 12;
    }

    // ------------------------------------------------------------------ island body

    private void bodyRow(int rel) {
        for (int z = -Floors.RADIUS - 8; z <= Floors.RADIUS + 8; z++) {
            double d = Math.hypot(rel, z), r = edge(rel, z);
            if (d > r) continue;
            int top = surface(rel, z);
            double inward = (r - d) / r;
            int depth = 3 + (int) (Math.pow(inward, 0.7) * 34 + Floors.noise(seed + 5, rel / 6.0, z / 6.0) * 8);
            int x = cx + rel;
            for (int y = top - depth; y <= top; y++) {
                Block b;
                if (y == top) b = t.top();
                else if (y >= top - 3) b = t.sub();
                else b = (Floors.hash(seed + y, x, z) < 0.08) ? t.brickAlt() : t.stone();
                set(x, y, z, b);
            }
            // a few hanging roots and drips under the rim
            if (inward < 0.25 && Floors.hash(seed + 41, x, z) < 0.05) {
                int len = 2 + (int) (Floors.hash(seed + 42, x, z) * 5);
                for (int k = 1; k <= len; k++) set(x, top - depth - k, z, k == len ? t.glow() : t.stone());
            }
        }
    }

    // ------------------------------------------------------------------ town

    private void town() {
        int tx = cx + Floors.TOWN_X, y = Floors.Y;
        // plaza: concentric rings of masonry
        for (int dx = -Floors.TOWN_R; dx <= Floors.TOWN_R; dx++) {
            for (int dz = -Floors.TOWN_R; dz <= Floors.TOWN_R; dz++) {
                double d = Math.hypot(dx, dz);
                if (d > Floors.TOWN_R) continue;
                Block b;
                if (d < 4.5) b = t.accent();
                else if (Math.abs(d - 8) < 0.6 || Math.abs(d - 15) < 0.6) b = t.brickAlt();
                else if (d < 15.5) b = t.path();
                else b = t.top();
                set(tx + dx, y, dz, b);
                for (int k = 1; k <= 6; k++) set(tx + dx, y + k, dz, Blocks.AIR);
            }
        }
        // waycrystal plinth: stepped base, pillar, glowing heart; the floating crystal above it is drawn by the client
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            set(tx + dx, y + 1, dz, Math.abs(dx) == 2 || Math.abs(dz) == 2 ? slab(t.roof(), SlabType.BOTTOM) : t.brick().defaultBlockState());
        }
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) set(tx + dx, y + 2, dz, Math.abs(dx) + Math.abs(dz) == 2 ? slab(t.roof(), SlabType.BOTTOM) : t.brick().defaultBlockState());
        set(tx, y + 3, 0, t.brick());
        set(tx, y + 4, 0, t.glow());
        // four cottages on the diagonals, doors facing the plaza
        int[][] spots = {{-11, -11}, {11, -11}, {-11, 11}, {11, 11}};
        for (int[] s : spots) cottage(tx + s[0], y + 1, s[1], -Integer.signum(s[0]), -Integer.signum(s[1]));
        // lamp posts ring
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4 + Math.PI / 8;
            int lx = tx + (int) Math.round(Math.cos(a) * 12.5), lz = (int) Math.round(Math.sin(a) * 12.5);
            set(lx, y + 1, lz, t.brick());
            set(lx, y + 2, lz, Blocks.DARK_OAK_FENCE);
            set(lx, y + 3, lz, Blocks.DARK_OAK_FENCE);
            set(lx, y + 4, lz, t.glow());
        }
        // fountain-like planters at the cardinal points
        for (int i = 0; i < 4; i++) {
            int px = tx + (i == 0 ? 6 : i == 1 ? -6 : 0), pz = i == 2 ? 6 : i == 3 ? -6 : 0;
            if (i < 2) continue; // keep the east-west road open
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) set(px + dx, y + 1, pz + dz, dx == 0 && dz == 0 ? t.top().defaultBlockState() : slab(t.roof(), SlabType.BOTTOM));
            set(px, y + 2, pz, leaves(t.leaves()));
        }
    }

    private void cottage(int x0, int y, int z0, int fx, int fz) {
        int w = 3; // half-size: 7x7 footprint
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
        // door opening facing the plaza (on the x side)
        set(x0 + fx * w, y, z0, Blocks.AIR);
        set(x0 + fx * w, y + 1, z0, Blocks.AIR);
        set(x0 + fx * (w + 1), y + 2, z0, Blocks.LANTERN);
        // stepped roof
        for (int k = 0; k <= w + 1; k++) {
            int r = w + 1 - k;
            for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) != r && k != w + 1) continue;
                set(x0 + dx, y + 4 + k, z0 + dz, k == w + 1 ? t.roof().defaultBlockState() : slab(t.roof(), k % 2 == 0 ? SlabType.BOTTOM : SlabType.TOP));
            }
        }
        set(x0, y + 3, z0, hangingLantern());
    }

    // ------------------------------------------------------------------ labyrinth

    private void labyrinth() {
        int n = Floors.MAZE_CELLS, c = Floors.CELL, x0 = cx + Floors.MAZE_X0, z0 = Floors.MAZE_Z0, y = Floors.Y, h = 5;
        boolean[][] open = new boolean[n * 2 + 1][n * 2 + 1]; // grid of cells and walls
        boolean[][] seen = new boolean[n][n];
        List<int[]> stack = new ArrayList<>();
        int midRow = n / 2;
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
            if (next.isEmpty()) { stack.remove(stack.size() - 1); continue; }
            int[] pick = next.get(rand.nextInt(next.size()));
            open[cur[0] * 2 + 1 + pick[2]][cur[1] * 2 + 1 + pick[3]] = true;
            open[pick[0] * 2 + 1][pick[1] * 2 + 1] = true;
            seen[pick[0]][pick[1]] = true;
            stack.add(new int[]{pick[0], pick[1]});
        }
        // a few loops so it is a labyrinth, not a single corridor
        for (int i = 0; i < n; i++) {
            int gx = 1 + rand.nextInt(n * 2 - 1), gz = 1 + rand.nextInt(n * 2 - 1);
            if ((gx + gz) % 2 == 1) open[gx][gz] = true;
        }
        // entrance (west, middle row) and exit (east, middle row)
        open[0][midRow * 2 + 1] = true;
        open[n * 2][midRow * 2 + 1] = true;

        for (int lx = 0; lx < Floors.MAZE_SIZE; lx++) {
            for (int lz = 0; lz < Floors.MAZE_SIZE; lz++) {
                // wall lines map to even grid indices, cell interiors to odd ones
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
                // lights: a hanging lantern in the middle of every other cell
                if (!cellWall && lx % c == c / 2 && lz % c == c / 2 && ((lx / c + lz / c) % 2 == 0)) set(x, y + h, z, hangingLantern());
            }
        }
        // archway ornaments at the entrance and exit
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
        int ccx = cx + Floors.CHAMBER_X, y = Floors.Y, r = Floors.CHAMBER_R;
        int exitX = cx + Floors.MAZE_X0 + Floors.MAZE_SIZE;
        // corridor from the labyrinth exit to the chamber, with the sealing door frame at its end
        for (int x = exitX; x <= ccx - r; x++) for (int dz = -2; dz <= 2; dz++) {
            set(x, y, dz, Math.abs(dz) == 2 ? t.brickAlt() : t.path());
            for (int k = 1; k <= 5; k++) set(x, y + k, dz, Math.abs(dz) == 2 ? t.brick().defaultBlockState() : Blocks.AIR.defaultBlockState());
            set(x, y + 6, dz, slab(t.roof(), SlabType.BOTTOM));
        }
        // arena floor: rings and a sigil star
        for (int dx = -r - 1; dx <= r + 1; dx++) for (int dz = -r - 1; dz <= r + 1; dz++) {
            double d = Math.hypot(dx, dz);
            if (d > r + 1.2) continue;
            int x = ccx + dx;
            double ang = Math.atan2(dz, dx);
            boolean star = Math.abs(Math.sin(ang * 3)) * d < 1.1 && d < r - 2;
            Block b = d > r - 0.5 ? t.brick() : Math.abs(d - (r - 3)) < 0.55 || Math.abs(d - 4) < 0.55 ? t.accent() : star ? t.brickAlt() : t.path();
            set(x, y, dz, b);
            for (int k = 1; k <= 9; k++) set(x, y + k, dz, Blocks.AIR);
            // outer wall
            if (d > r - 0.5 && d <= r + 1.2) {
                boolean door = dx < 0 && Math.abs(dz) <= 1;
                for (int k = 1; k <= 7; k++) set(x, y + k, dz, door && k <= 4 ? Blocks.AIR.defaultBlockState() : t.brick().defaultBlockState());
            }
        }
        // pillars with braziers
        for (int i = 0; i < 10; i++) {
            double a = i * Math.PI * 2 / 10 + Math.PI / 10;
            int px = ccx + (int) Math.round(Math.cos(a) * (r - 1.5)), pz = (int) Math.round(Math.sin(a) * (r - 1.5));
            for (int k = 1; k <= 8; k++) set(px, y + k, pz, k == 8 ? t.glow().defaultBlockState() : log(t.log(), Direction.Axis.Y));
            set(px, y + 9, pz, slab(t.roof(), SlabType.BOTTOM));
        }
        // the dais and the gate arch up to the next floor
        int dx0 = cx + Floors.DAIS_X;
        for (int ax = -3; ax <= 3; ax++) for (int az = -3; az <= 3; az++) {
            if (ax * ax + az * az > 10) continue;
            set(dx0 + ax, y + 1, az, ax * ax + az * az <= 2 ? t.accent() : t.brick());
        }
        for (int k = 2; k <= 7; k++) {
            set(dx0 + 1, y + k, -3, t.accent());
            set(dx0 + 1, y + k, 3, t.accent());
        }
        for (int az = -3; az <= 3; az++) set(dx0 + 1, y + 8, az, Math.abs(az) <= 1 ? t.glow() : t.accent());
        for (int az = -2; az <= 2; az++) set(dx0 + 1, y + 7, az, Math.abs(az) == 2 ? t.accent().defaultBlockState() : Blocks.AIR.defaultBlockState());
    }

    // ------------------------------------------------------------------ field

    private void field() {
        int placedTrees = 0, tries = 0;
        while (placedTrees < 34 && tries++ < 600) {
            int rel = rand.nextInt(Floors.RADIUS * 2) - Floors.RADIUS, z = rand.nextInt(Floors.RADIUS * 2) - Floors.RADIUS;
            if (Math.hypot(rel, z) > edge(rel, z) - 8 || flatness(rel, z) > 0.05) continue;
            tree(cx + rel, surface(rel, z) + 1, z);
            placedTrees++;
        }
        for (int i = 0; i < 26; i++) {
            int rel = rand.nextInt(Floors.RADIUS * 2) - Floors.RADIUS, z = rand.nextInt(Floors.RADIUS * 2) - Floors.RADIUS;
            if (Math.hypot(rel, z) > edge(rel, z) - 5 || flatness(rel, z) > 0.05) continue;
            rock(cx + rel, surface(rel, z), z);
        }
        for (int i = 0; i < 900; i++) {
            int rel = rand.nextInt(Floors.RADIUS * 2) - Floors.RADIUS, z = rand.nextInt(Floors.RADIUS * 2) - Floors.RADIUS;
            if (Math.hypot(rel, z) > edge(rel, z) - 2 || flatness(rel, z) > 0.2) continue;
            int y = surface(rel, z) + 1;
            BlockPos p = new BlockPos(cx + rel, y, z);
            if (!level.getBlockState(p).isAir() || level.getBlockState(p.below()).isAir()) continue;
            Block f = t.flora().get(rand.nextInt(t.flora().size()));
            BlockState s = f.defaultBlockState();
            if (s.hasProperty(PinkPetalsBlock.AMOUNT)) s = s.setValue(PinkPetalsBlock.AMOUNT, 1 + rand.nextInt(4));
            level.setBlock(p, s, FLAGS);
        }
        // the road from town to the labyrinth door
        for (int rel = Floors.TOWN_X + Floors.TOWN_R - 2; rel <= Floors.MAZE_X0; rel++) {
            for (int z = -6; z <= 6; z++) {
                if (pathDistance(rel, z) > 0) continue;
                set(cx + rel, Floors.Y, z, Floors.hash(seed + 9, rel, z) < 0.15 ? t.brickAlt() : t.path());
                for (int k = 1; k <= 3; k++) set(cx + rel, Floors.Y + k, z, Blocks.AIR);
            }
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
            Block b = Floors.hash(seed + 3, x + dx, z + dz + dy) < 0.3 ? t.brickAlt() : t.stone();
            set(x + dx, y + dy, z + dz, b);
        }
    }

    private void setIfAir(int x, int y, int z, BlockState s) {
        BlockPos p = new BlockPos(x, y, z);
        if (level.getBlockState(p).isAir()) level.setBlock(p, s, FLAGS);
    }
}
