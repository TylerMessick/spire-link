package com.messickmedia.spirelink.world;

import com.messickmedia.spirelink.Config;
import com.messickmedia.spirelink.Linker;
import com.messickmedia.spirelink.SpireLink;
import com.messickmedia.spirelink.entity.Kaos;
import com.messickmedia.spirelink.net.Fx;
import com.messickmedia.spirelink.net.Net;
import com.messickmedia.spirelink.registry.ModRegistries;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Server side of the Spire: building floors, linking in and out, zones, field monsters, Sovereign encounters, gates. */
public final class Spire {
    private Spire() {}

    public static final String FIELD_TAG = "spirelink_field";

    private static final ArrayDeque<FloorGen> JOBS = new ArrayDeque<>();
    /** Players waiting for a floor to finish building: player -> floor. */
    private static final Map<UUID, Integer> WAITING = new HashMap<>();
    private static final Map<Integer, Encounter> FIGHTS = new HashMap<>();

    public static void clear() {
        SAFE.clear();
        Elite.clear();
        Horde.clear();
        JOBS.clear();
        WAITING.clear();
        FIGHTS.clear();
    }

    public static ServerLevel level(MinecraftServer server) {
        return server.getLevel(SpireLink.SPIRE);
    }

    public static Linker data(ServerPlayer p) {
        return p.getData(ModRegistries.LINKER);
    }

    // ------------------------------------------------------------------ building

    public static boolean isBuilt(MinecraftServer server, int floor) {
        return SpireState.get(server).built.get(floor);
    }

    public static void requestBuild(MinecraftServer server, int floor) {
        if (isBuilt(server, floor)) return;
        for (FloorGen g : JOBS) if (g.floor() == floor) return;
        ServerLevel lvl = level(server);
        if (lvl != null) JOBS.add(new FloorGen(lvl, floor));
    }

    public static float buildProgress(int floor) {
        for (FloorGen g : JOBS) if (g.floor() == floor) return g.progress();
        return 1;
    }

    /** Sends the player to a floor's town, building it first if needed (they hang in the link screen meanwhile). */
    public static void sendTo(ServerPlayer p, int floor) {
        MinecraftServer server = p.server;
        if (isBuilt(server, floor)) { arrive(p, floor); return; }
        requestBuild(server, floor);
        WAITING.put(p.getUUID(), floor);
    }

    private static void arrive(ServerPlayer p, int floor) {
        ServerLevel lvl = level(p.server);
        if (lvl == null) return;
        Vec3 t = Floors.town(floor);
        p.teleportTo(lvl, t.x, t.y, t.z, Floors.layout(floor).dir() > 0 ? -90 : 90, 0);
        p.fallDistance = 0;
        p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 100, 4, true, false, true));
        Linker d = data(p);
        d.highestFloor = Math.max(d.highestFloor, floor);
        title(p, Component.translatable("title.spirelink.floor", floor).withStyle(ChatFormatting.WHITE),
                Component.translatable("theme.spirelink." + Theme.of(floor).id()).withColor(Theme.of(floor).color()), 10, 50, 20);
        lvl.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 1.2F);
        Fx.send(lvl, Fx.PILLAR, Theme.of(floor).color(), (float) t.x, (float) t.y - 1, (float) t.z, 3.5F, 1.2F, 30);
        Net.sync(p);
    }

    // ------------------------------------------------------------------ link

    public static void link(ServerPlayer p) {
        Linker d = data(p);
        if (d.shattered && Config.permadeath()) {
            p.displayClientMessage(Component.translatable("message.spirelink.shattered_no_link").withStyle(ChatFormatting.RED), true);
            return;
        }
        if (SpireLink.inSpire(p.level())) return;
        d.returnDim = p.level().dimension().location().toString();
        d.rx = p.getX(); d.ry = p.getY(); d.rz = p.getZ();
        d.linked = true;
        d.linkedAt = p.level().getGameTime();
        p.setHealth(p.getMaxHealth());
        Net.linkFlash(p);
        p.level().playSound(null, p.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8F, 1.6F);
        int floor = Math.min(d.highestFloor, SpireState.get(p.server).frontier());
        sendTo(p, Math.max(1, floor));
    }

    public static boolean unlink(ServerPlayer p, boolean force) {
        Linker d = data(p);
        if (SpireLink.inSpire(p.level()) && !force && !Floors.safe(Floors.zone(p.getX(), p.getY(), p.getZ()))) {
            p.displayClientMessage(Component.translatable("message.spirelink.unlink_town").withStyle(ChatFormatting.GOLD), true);
            return false;
        }
        d.linked = false;
        WAITING.remove(p.getUUID());
        ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION, d.returnDimension());
        ServerLevel back = p.server.getLevel(key);
        if (back == null) back = p.server.overworld();
        p.teleportTo(back, d.rx, d.ry, d.rz, p.getYRot(), p.getXRot());
        Net.linkFlash(p);
        Net.sync(p);
        return true;
    }

    public static boolean warp(ServerPlayer p, int floor) {
        Linker d = data(p);
        if (!SpireLink.inSpire(p.level()) || !Floors.safe(Floors.zone(p.getX(), p.getY(), p.getZ()))) {
            p.displayClientMessage(Component.translatable("message.spirelink.warp_town").withStyle(ChatFormatting.GOLD), true);
            return false;
        }
        if (floor < 1 || floor > d.highestFloor || floor > SpireState.get(p.server).frontier()) return false;
        sendTo(p, floor);
        return true;
    }

    // ------------------------------------------------------------------ tick

    public static void tick(MinecraftServer server) {
        FloorGen job = JOBS.peek();
        if (job != null) {
            // build in slices against a time budget so the server (and a laptop's integrated server) never stalls:
            // a bigger slice while someone is waiting on the loading screen, a small one otherwise
            long budget = (WAITING.isEmpty() ? 8L : 22L) * 1_000_000L;
            long start = System.nanoTime();
            do job.step(); while (!job.done() && System.nanoTime() - start < budget);
            if (job.done()) {
                JOBS.poll();
                SpireState st = SpireState.get(server);
                st.built.set(job.floor());
                st.setDirty();
            }
        }
        for (Iterator<Map.Entry<UUID, Integer>> it = WAITING.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Integer> e = it.next();
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            if (p == null) { it.remove(); continue; }
            if (isBuilt(server, e.getValue())) { it.remove(); arrive(p, e.getValue()); }
            else if (server.getTickCount() % 5 == 0) Net.loading(p, e.getValue(), buildProgress(e.getValue()));
        }
        ServerLevel lvl = level(server);
        if (lvl == null) return;
        for (Encounter enc : new ArrayList<>(FIGHTS.values())) enc.tick(lvl);
        Elite.tick(lvl);
        Horde.tick(lvl);
        for (ServerPlayer p : lvl.players()) tickPlayer(lvl, p);
        if (server.getTickCount() % 40 == 0) keepTownsSafe(lvl);
    }

    public static boolean waiting(ServerPlayer p) {
        return WAITING.containsKey(p.getUUID());
    }

    private static final Map<UUID, Vec3> SAFE = new HashMap<>();

    private static void tickPlayer(ServerLevel lvl, ServerPlayer p) {
        Linker d = data(p);
        if (p.isSpectator()) return;
        int zone = Floors.zone(p.getX(), p.getY(), p.getZ());
        int floor = Floors.floorAt(p.getX());
        // labyrinths open by level: turned back at the arch until you're strong enough
        if ((zone == Floors.LABYRINTH || zone == Floors.CHAMBER) && floor >= 1 && d.level < Floors.lockLevel(floor) && !p.isCreative()) {
            Vec3 back = SAFE.getOrDefault(p.getUUID(), Floors.labyrinthEntrance(floor).add(Floors.layout(floor).dir() * -4, 0, 0));
            p.teleportTo(lvl, back.x, back.y, back.z, p.getYRot(), p.getXRot());
            if (lvl.getGameTime() % 10 == 0) {
                p.displayClientMessage(Component.translatable("message.spirelink.locked", Floors.lockLevel(floor), d.level).withStyle(ChatFormatting.RED), true);
                Fx.send(lvl, Fx.RING, 0xFF3344, (float) back.x, (float) back.y + 1, (float) back.z, 1.5F, 10);
            }
            return;
        }
        if ((zone == Floors.FIELD || Floors.safe(zone)) && p.onGround() && lvl.getGameTime() % 10 == 0) SAFE.put(p.getUUID(), p.position());
        if (zone == Floors.TOWN && lvl.getGameTime() % 40 == 0 && p.getHealth() < p.getMaxHealth())
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.REGENERATION, 60, 1, true, false, true));
        if (zone != d.zone || floor != d.floor) {
            d.zone = zone;
            d.floor = floor;
            Net.sync(p);
        }
        // fell off the island: the Spire catches you, at a price
        if (p.getY() < Floors.Y - 70 && floor >= 1) {
            Vec3 t = Floors.town(floor);
            p.teleportTo(lvl, t.x, t.y, t.z, p.getYRot(), p.getXRot());
            p.fallDistance = 0;
            p.hurt(p.damageSources().fellOutOfWorld(), p.getMaxHealth() * 0.4F);
        }
        if (floor < 1) return;
        SpireState st = SpireState.get(lvl.getServer());
        // the gate up
        if (st.cleared.get(floor) && p.position().distanceToSqr(Floors.gate(floor)) < 2.6) {
            if (floor >= Floors.MAX) {
                if (lvl.getGameTime() % 40 == 0) p.displayClientMessage(Component.translatable("message.spirelink.sealed").withStyle(ChatFormatting.LIGHT_PURPLE), true);
                return;
            }
            Fx.send(lvl, Fx.PILLAR, 0xFFFFFF, (float) p.getX(), (float) p.getY(), (float) p.getZ(), 1.6F, 0.6F, 20);
            sendTo(p, floor + 1);
            return;
        }
        if (zone == Floors.CHAMBER && !st.cleared.get(floor) && !FIGHTS.containsKey(floor)) {
            Encounter e = new Encounter(floor);
            FIGHTS.put(floor, e);
            e.begin(lvl);
        }
        if ((zone == Floors.FIELD || zone == Floors.LABYRINTH) && (lvl.getGameTime() + p.getId()) % 50 == 0) spawnNear(lvl, p, floor, zone);
        if (zone == Floors.FIELD) Horde.consider(lvl, p, floor);
    }

    // ------------------------------------------------------------------ field monsters

    private static void spawnNear(ServerLevel lvl, ServerPlayer p, int floor, int zone) {
        int cap = Config.FIELD_MOBS.get();
        List<Mob> near = lvl.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(32), m -> m.getTags().contains(FIELD_TAG));
        if (near.size() >= cap) return;
        Theme t = Theme.of(floor);
        for (int attempt = 0; attempt < 8; attempt++) {
            double a = lvl.random.nextDouble() * Math.PI * 2, r = 12 + lvl.random.nextDouble() * 14;
            int x = (int) Math.floor(p.getX() + Math.cos(a) * r), z = (int) Math.floor(p.getZ() + Math.sin(a) * r);
            int y;
            if (zone == Floors.LABYRINTH) y = Floors.Y + 1;
            else y = lvl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            int z2 = Floors.zone(x + 0.5, y, z + 0.5);
            if (z2 != Floors.FIELD && z2 != Floors.LABYRINTH) continue;
            BlockPos pos = new BlockPos(x, y, z);
            if (!lvl.getBlockState(pos).isAir() || !lvl.getBlockState(pos.above()).isAir() || lvl.getBlockState(pos.below()).isAir()) continue;
            if (zone == Floors.FIELD && lvl.random.nextFloat() < 0.03F && Elite.roamingOn(floor) == 0) {
                Elite.spawn(lvl, Elite.Kind.forTheme(t), floor, new Vec3(x + 0.5, y, z + 0.5), false);
                return;
            }
            int pack = zone == Floors.LABYRINTH && lvl.random.nextFloat() < 0.2F ? 3 : 1;
            for (int k = 0; k < pack; k++) {
                Mob mob = spawnMob(lvl, t, floor, new Vec3(x + 0.5 + (k > 0 ? lvl.random.nextFloat() - 0.5 : 0), y, z + 0.5), zone == Floors.LABYRINTH ? 1.25 : 1.0);
                if (mob == null) return;
            }
            return;
        }
    }

    public static Mob spawnMob(ServerLevel lvl, Theme t, int floor, Vec3 at, double extra) {
        EntityType<?> type = t.mobs().get(lvl.random.nextInt(t.mobs().size())).get();
        Entity e = type.create(lvl);
        if (!(e instanceof Mob mob)) return null;
        mob.moveTo(at.x, at.y, at.z, lvl.random.nextFloat() * 360, 0);
        DifficultyInstance diff = lvl.getCurrentDifficultyAt(BlockPos.containing(at));
        mob.finalizeSpawn(lvl, diff, MobSpawnType.EVENT, null);
        scale(mob, floor, extra);
        mob.addTag(FIELD_TAG);
        lvl.addFreshEntity(mob);
        if (mob instanceof com.messickmedia.spirelink.entity.Beast b) b.spawnCompanions(lvl);
        Fx.send(lvl, Fx.BURST, 0x9AD8FF, (float) mob.getX(), (float) mob.getY() + 0.8F, (float) mob.getZ(), 0.7F, 10);
        return mob;
    }

    public static void scale(Mob mob, int floor, double extra) {
        double s = (1 + Config.MOB_SCALING.get() * (floor - 1)) * extra;
        mod(mob.getAttribute(Attributes.MAX_HEALTH), "floor_health", s - 1);
        mod(mob.getAttribute(Attributes.ATTACK_DAMAGE), "floor_damage", (s - 1) * 0.8);
        mob.setHealth(mob.getMaxHealth());
    }

    private static void mod(AttributeInstance a, String id, double mult) {
        if (a == null) return;
        a.addOrUpdateTransientModifier(new AttributeModifier(SpireLink.id(id), mult, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
    }

    /** Monsters never walk into town or its settlement; they dissolve at the edge. */
    private static void keepTownsSafe(ServerLevel lvl) {
        for (ServerPlayer p : lvl.players()) {
            int f = Floors.floorAt(p.getX());
            if (f < 1) continue;
            Vec3 c = Floors.town(f);
            int r = Floors.SETTLE_R;
            AABB box = new AABB(c.x - r, c.y - 30, c.z - r, c.x + r, c.y + 40, c.z + r);
            for (Mob m : lvl.getEntitiesOfClass(Mob.class, box, m -> m instanceof Enemy && !(m instanceof Kaos))) {
                if (!Floors.safe(Floors.zone(m.getX(), m.getY(), m.getZ()))) continue;
                Fx.send(lvl, Fx.BURST, 0xCFEFFF, (float) m.getX(), (float) m.getY() + 0.8F, (float) m.getZ(), 1.0F, 16);
                m.discard();
            }
        }
    }

    // ------------------------------------------------------------------ Sovereign encounters

    /** A floor's guardian fell (Kaos, Rhazul or a mini-boss): the floor is cleared. */
    public static void onBossDeath(ServerLevel lvl, int floor, ServerPlayer lastHit) {
        Encounter e = FIGHTS.get(floor);
        if (e != null) e.won(lvl, lastHit);
    }

    public static boolean inFight(int floor) {
        return FIGHTS.containsKey(floor);
    }

    public static Component guardianName(int floor) {
        if (floor == 10) return Kaos.title(floor);
        if (floor == 20) return Component.translatable("entity.spirelink.rhazul.title");
        return Component.translatable("elite.spirelink." + Elite.Kind.forTheme(Theme.of(floor)).id);
    }

    static net.minecraft.world.entity.LivingEntity spawnGuardian(ServerLevel lvl, int floor, Vec3 at) {
        if (floor == 10) {
            Kaos k = ModRegistries.KAOS.get().create(lvl);
            if (k == null) return null;
            k.setup(floor);
            k.moveTo(at.x, at.y, at.z, 90, 0);
            lvl.addFreshEntity(k);
            return k;
        }
        if (floor == 20) {
            com.messickmedia.spirelink.entity.Rhazul r = ModRegistries.RHAZUL.get().create(lvl);
            if (r == null) return null;
            r.setup(floor);
            r.moveTo(at.x, at.y, at.z, 90, 0);
            lvl.addFreshEntity(r);
            return r;
        }
        return Elite.spawn(lvl, Elite.Kind.forTheme(Theme.of(floor)), floor, at, true);
    }

    static void title(ServerPlayer p, Component title, Component sub, int in, int stay, int out) {
        p.connection.send(new ClientboundSetTitlesAnimationPacket(in, stay, out));
        p.connection.send(new ClientboundSetSubtitleTextPacket(sub));
        p.connection.send(new ClientboundSetTitleTextPacket(title));
    }

    /** One fight against a floor's Sovereign: seal the door, a short intro, the fight, then the gate or a reset. */
    static final class Encounter {
        final int floor;
        int intro = 50, idle;
        UUID boss;

        Encounter(int floor) { this.floor = floor; }

        void begin(ServerLevel lvl) {
            door(lvl, true);
            Theme t = Theme.of(floor);
            Component name = guardianName(floor);
            for (ServerPlayer p : playersInChamber(lvl)) {
                title(p, name.copy().withColor(t.color()), Component.translatable(Floors.bossFloor(floor) ? "title.spirelink.boss_sub" : "title.spirelink.mini_sub", floor), 8, 50, 16);
            }
            Vec3 d = Floors.gate(floor);
            Fx.send(lvl, Fx.TELEGRAPH, 0xFF3344, (float) d.x - 1, Floors.Y + 1.05F, (float) d.z, 4.0F, 0, 360, intro);
            lvl.playSound(null, BlockPos.containing(d), SoundEvents.WARDEN_EMERGE, SoundSource.HOSTILE, 1.4F, 0.8F);
        }

        void tick(ServerLevel lvl) {
            List<ServerPlayer> inside = playersInChamber(lvl);
            if (intro > 0) {
                if (--intro == 0) {
                    Vec3 d = Floors.gate(floor);
                    net.minecraft.world.entity.LivingEntity s = spawnGuardian(lvl, floor, new Vec3(d.x - 1, Floors.Y + 2, d.z));
                    if (s == null) { end(lvl); return; }
                    boss = s.getUUID();
                    Fx.send(lvl, Fx.RING, Theme.of(floor).color(), (float) d.x - 1, Floors.Y + 1.1F, (float) d.z, 9F, 24);
                    Fx.send(lvl, Fx.BURST, Theme.of(floor).color(), (float) d.x - 1, Floors.Y + 2.5F, (float) d.z, 2.5F, 60);
                }
                return;
            }
            Entity e = boss == null ? null : lvl.getEntity(boss);
            if (!(e instanceof net.minecraft.world.entity.LivingEntity s) || !s.isAlive()) {
                if (e == null && boss != null && !SpireState.get(lvl.getServer()).cleared.get(floor)) idle++;
                if (idle > 100) end(lvl);
                return;
            }
            if (inside.isEmpty()) {
                if (++idle > 200) {
                    s.discard();
                    end(lvl);
                }
            } else idle = 0;
        }

        void won_unused() {}

        void won(ServerLevel lvl, ServerPlayer lastHit) {
            SpireState st = SpireState.get(lvl.getServer());
            st.cleared.set(floor);
            st.setDirty();
            Component msg = Component.translatable("message.spirelink.floor_cleared", floor, Kaos.title(floor)).withStyle(ChatFormatting.AQUA);
            for (ServerPlayer p : lvl.getServer().getPlayerList().getPlayers()) {
                p.sendSystemMessage(msg);
                if (Floors.floorAt(p.getX()) == floor && SpireLink.inSpire(p.level())) {
                    title(p, Component.translatable("title.spirelink.congrats").withStyle(ChatFormatting.WHITE),
                            Component.translatable("title.spirelink.cleared_sub", floor), 6, 70, 24);
                    com.messickmedia.spirelink.combat.Progress.addXp(p, 200 + 90L * floor);
                    int pts = floor == 10 ? 400 : floor == 20 ? 900 : 60 + 15 * floor;
                    if (p == lastHit) pts += pts / 4;
                    Points.award(p, pts, guardianName(floor));
                }
            }
            if (lastHit != null && Floors.bossFloor(floor)) {
                lastHit.sendSystemMessage(Component.translatable("message.spirelink.last_attack").withStyle(ChatFormatting.GOLD));
                lastHit.getInventory().placeItemBackInInventory(com.messickmedia.spirelink.item.Loot.lastAttack(floor));
            }
            Vec3 g = Floors.gate(floor);
            Fx.send(lvl, Fx.PILLAR, 0xFFFFFF, (float) g.x, (float) g.y - 1, (float) g.z, 2.2F, 18F, 120);
            lvl.playSound(null, BlockPos.containing(g), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.0F, 1.0F);
            end(lvl);
        }

        void end(ServerLevel lvl) {
            door(lvl, false);
            FIGHTS.remove(floor);
        }

        List<ServerPlayer> playersInChamber(ServerLevel lvl) {
            List<ServerPlayer> out = new ArrayList<>();
            for (ServerPlayer p : lvl.players())
                if (!p.isSpectator() && Floors.floorAt(p.getX()) == floor && Floors.zone(p.getX(), p.getY(), p.getZ()) == Floors.CHAMBER) out.add(p);
            return out;
        }

        /** The chamber's west door: sealed with glowing bars during a fight. */
        void door(ServerLevel lvl, boolean sealed) {
            Floors.Layout l = Floors.layout(floor);
            int local = l.chamberX() - Floors.CHAMBER_R;
            for (int lx = local - 1; lx <= local; lx++) for (int dz = -1; dz <= 1; dz++) for (int k = 1; k <= 4; k++) {
                int x = (int) Math.floor(Floors.wx(floor, lx));
                lvl.setBlock(new BlockPos(x, Floors.Y + k, l.chamberZ() + dz), sealed ? Blocks.IRON_BARS.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
            }
            if (sealed) lvl.playSound(null, BlockPos.containing(Floors.chamber(floor)), SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 1.5F, 0.6F);
        }
    }
}
