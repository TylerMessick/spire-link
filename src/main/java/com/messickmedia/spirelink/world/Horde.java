package com.messickmedia.spirelink.world;

import com.messickmedia.spirelink.combat.Progress;
import com.messickmedia.spirelink.net.Fx;
import com.messickmedia.spirelink.registry.ModRegistries;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Hordes: a horn, a warning, then three waves that converge on the player. Clear all three for a reward. */
public final class Horde {
    private Horde() {}

    static final class Run {
        final UUID player;
        final int floor;
        int wave, timer;
        final List<UUID> alive = new ArrayList<>();
        Run(UUID p, int floor) { this.player = p; this.floor = floor; }
    }

    private static final Map<UUID, Long> NEXT = new HashMap<>();
    private static final List<Run> RUNS = new ArrayList<>();

    public static void clear() { NEXT.clear(); RUNS.clear(); }

    public static void consider(ServerLevel lvl, ServerPlayer p, int floor) {
        long now = lvl.getGameTime();
        Long next = NEXT.get(p.getUUID());
        if (next == null) { NEXT.put(p.getUUID(), now + 20 * 90); return; }
        if (now < next) return;
        NEXT.put(p.getUUID(), now + 20 * (240 + lvl.random.nextInt(120)));
        for (Run r : RUNS) if (r.player.equals(p.getUUID())) return;
        if (lvl.random.nextFloat() > 0.55F) return;
        start(lvl, p, floor);
    }

    /** Starts a horde on a player right now (also used by /spireadmin horde). */
    public static void start(ServerLevel lvl, ServerPlayer p, int floor) {
        RUNS.removeIf(r -> r.player.equals(p.getUUID()));
        Run r = new Run(p.getUUID(), floor);
        r.timer = 60;
        RUNS.add(r);
        Spire.title(p, Component.translatable("title.spirelink.horde").withStyle(ChatFormatting.RED), Component.translatable("title.spirelink.horde_sub"), 6, 40, 12);
        lvl.playSound(null, p.blockPosition(), SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 64F, 0.9F);
    }

    public static void tick(ServerLevel lvl) {
        for (Iterator<Run> it = RUNS.iterator(); it.hasNext(); ) {
            Run r = it.next();
            ServerPlayer p = lvl.getServer().getPlayerList().getPlayer(r.player);
            if (p == null || p.level() != lvl || !p.isAlive() || Floors.floorAt(p.getX()) != r.floor) { it.remove(); continue; }
            r.alive.removeIf(id -> { var e = lvl.getEntity(id); return e == null || !e.isAlive(); });
            if (r.timer > 0) { r.timer--; continue; }
            if (r.wave > 0 && r.alive.size() > 2 && r.timer > -20 * 40) { r.timer--; continue; }
            if (r.wave >= 3) {
                if (!r.alive.isEmpty()) continue;
                // cleared
                Spire.title(p, Component.translatable("title.spirelink.horde_clear").withStyle(ChatFormatting.GOLD), Component.empty(), 4, 40, 12);
                for (ServerPlayer o : lvl.players()) if (o.distanceToSqr(p) < 40 * 40) { Progress.addXp(o, 60 + 30L * r.floor); Points.award(o, 15 + 4 * r.floor, Component.translatable("title.spirelink.horde_clear")); }
                p.getInventory().placeItemBackInInventory(new ItemStack(ModRegistries.MEND_CRYSTAL.get(), 2));
                p.getInventory().placeItemBackInInventory(new ItemStack(ModRegistries.RECALL_CRYSTAL.get()));
                lvl.playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1F, 0.8F);
                it.remove();
                continue;
            }
            r.wave++;
            r.timer = 0;
            int n = 4 + r.floor / 3 + r.wave;
            Theme t = Theme.of(r.floor);
            p.displayClientMessage(Component.translatable("message.spirelink.horde_wave", r.wave, 3).withStyle(ChatFormatting.RED), true);
            double base = lvl.random.nextDouble() * Math.PI * 2;
            for (int i = 0; i < n; i++) {
                double a = base + (i % 3 - 1) * 0.35 + (i / 3) * 0.12;
                double d = 16 + lvl.random.nextDouble() * 6;
                int x = (int) Math.floor(p.getX() + Math.cos(a) * d), z = (int) Math.floor(p.getZ() + Math.sin(a) * d);
                int y = lvl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                int zone = Floors.zone(x + 0.5, y, z + 0.5);
                if (zone != Floors.FIELD || y < Floors.Y - 20) continue;
                Mob m = Spire.spawnMob(lvl, t, r.floor, new Vec3(x + 0.5, y, z + 0.5), 1.0 + r.wave * 0.1);
                if (m == null) continue;
                m.setTarget(p);
                r.alive.add(m.getUUID());
                Fx.send(lvl, Fx.PILLAR, 0xFF3344, (float) m.getX(), (float) m.getY(), (float) m.getZ(), 0.6F, 3F, 16);
            }
        }
    }
}
