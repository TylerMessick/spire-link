package com.messickmedia.spirelink;

import com.messickmedia.spirelink.world.Floors;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.CRC32;
import java.util.zip.Deflater;

/** Self-test helper: writes a top-down picture of a built floor (map colours, shaded by height) to logs/spire-maps. */
public final class MapExport {
    private MapExport() {}

    public static void write(ServerLevel lvl, int floor) {
        try {
            int R = Floors.layout(floor).radius() + 46, size = R * 2, cx = Floors.centerX(floor);
            int[] rgb = new int[size * size];
            for (int x = 0; x < size; x++) for (int z = 0; z < size; z++) {
                int wx = cx - R + x, wz = -R + z;
                int y = lvl.getChunk(wx >> 4, wz >> 4).getHeight(Heightmap.Types.WORLD_SURFACE, wx & 15, wz & 15);
                int c = 0x0B1018;
                if (y > lvl.getMinBuildHeight()) {
                    BlockPos p = new BlockPos(wx, y, wz);
                    BlockState s = lvl.getBlockState(p);
                    int col = s.getMapColor(lvl, p).col;
                    if (col == 0) col = 0x808080;
                    double shade = Math.max(0.55, Math.min(1.25, 1.0 + (y - Floors.Y) * 0.025));
                    c = ((int) Math.min(255, ((col >> 16) & 255) * shade) << 16) | ((int) Math.min(255, ((col >> 8) & 255) * shade) << 8) | (int) Math.min(255, (col & 255) * shade);
                }
                rgb[z * size + x] = c;
            }
            Path dir = Path.of("logs", "spire-maps");
            Files.createDirectories(dir);
            Files.write(dir.resolve(String.format("floor_%02d.png", floor)), png(size, size, rgb));
            SpireLink.LOG.info("SPIRELINK map exported floor {}", floor);
        } catch (Exception e) {
            SpireLink.LOG.warn("SPIRELINK map export failed for floor {}", floor, e);
        }
    }

    private static byte[] png(int w, int h, int[] rgb) throws IOException {
        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        for (int y = 0; y < h; y++) {
            raw.write(0);
            for (int x = 0; x < w; x++) { int c = rgb[y * w + x]; raw.write((c >> 16) & 255); raw.write((c >> 8) & 255); raw.write(c & 255); }
        }
        Deflater d = new Deflater(6);
        d.setInput(raw.toByteArray());
        d.finish();
        ByteArrayOutputStream z = new ByteArrayOutputStream();
        byte[] buf = new byte[65536];
        while (!d.finished()) z.write(buf, 0, d.deflate(buf));
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        DataOutputStream o = new DataOutputStream(out);
        o.write(new byte[]{(byte) 137, 80, 78, 71, 13, 10, 26, 10});
        ByteArrayOutputStream ih = new ByteArrayOutputStream();
        DataOutputStream ihd = new DataOutputStream(ih);
        ihd.writeInt(w); ihd.writeInt(h); ihd.writeByte(8); ihd.writeByte(2); ihd.writeByte(0); ihd.writeByte(0); ihd.writeByte(0);
        chunk(o, "IHDR", ih.toByteArray());
        chunk(o, "IDAT", z.toByteArray());
        chunk(o, "IEND", new byte[0]);
        return out.toByteArray();
    }

    private static void chunk(DataOutputStream o, String type, byte[] data) throws IOException {
        o.writeInt(data.length);
        byte[] t = type.getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        o.write(t);
        o.write(data);
        CRC32 crc = new CRC32();
        crc.update(t);
        crc.update(data);
        o.writeInt((int) crc.getValue());
    }
}
