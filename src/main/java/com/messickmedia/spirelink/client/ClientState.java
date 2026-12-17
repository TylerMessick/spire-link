package com.messickmedia.spirelink.client;

import com.messickmedia.spirelink.net.Net;
import com.messickmedia.spirelink.world.Floors;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

/** What the client knows: HUD data, the boss bar, gestures, rolls, sword-skill glow, link transitions. */
public final class ClientState {
    private ClientState() {}

    public static Net.Hud hud;
    public static Net.Boss boss;
    public static long bossSeen;
    public static int lastZone = -9, lastFloor = -9;
    public static long bannerStart = -1000;
    public static long flashStart = -1000, loadingSeen = -1000;
    public static int loadingFloor;
    public static float loadingProgress;
    /** Health shown with a lag so a hit leaves a pale ghost that drains after it. */
    public static float ghostHp = -1;
    public static final Map<Integer, Float> rolls = new HashMap<>();      // entity -> world yaw of the roll
    public static final Map<Integer, Long> rollStart = new HashMap<>();
    private static final Map<ItemStack, long[]> glow = new WeakHashMap<>(); // stack -> {start, chargeEnd, end}

    public static long now() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? 0 : mc.level.getGameTime();
    }

    public static void clear() {
        hud = null; boss = null; ghostHp = -1; lastZone = -9; lastFloor = -9;
        rolls.clear(); rollStart.clear(); glow.clear();
        Gesture.clear();
    }

    public static void accept(Net.Hud h) {
        hud = h;
        if (h.zone() != lastZone || h.floor() != lastFloor) {
            if (h.zone() >= 0) bannerStart = now();
            lastZone = h.zone();
            lastFloor = h.floor();
        }
    }

    /** Recent point gains, newest last: {amount, startMs}. */
    public static final java.util.List<long[]> gains = new java.util.ArrayList<>();

    public static void gain(Net.Gain g) {
        gains.add(new long[]{g.amount(), now()});
        if (gains.size() > 4) gains.remove(0);
    }

    public static void accept(Net.Boss b) {
        boss = b.active() ? b : null;
        bossSeen = now();
    }

    public static void screen(Net.Screen s) {
        if (s.mode() == Net.Screen.FLASH) flashStart = now();
        else { loadingSeen = now(); loadingFloor = s.floor(); loadingProgress = s.progress(); }
    }

    public static void roll(Net.Roll r) {
        rolls.put(r.entityId(), r.yaw());
        rollStart.put(r.entityId(), now());
    }

    /** 0..1 through a roll for an entity, or -1. Rolls last 8 ticks. */
    public static float rollProgress(int id, float partial) {
        Long s = rollStart.get(id);
        if (s == null) return -1;
        float t = (now() - s + partial) / 8F;
        if (t >= 1) { rollStart.remove(id); return -1; }
        return t;
    }

    /** A sword skill starts (ticks > 0: charge) or runs (duration > 0): light the blade in that entity's hand. */
    public static void skillGlow(int entityId, int chargeTicks, int duration) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Entity e = mc.level.getEntity(entityId);
        if (!(e instanceof LivingEntity le)) return;
        ItemStack stack = le.getMainHandItem();
        long t = now();
        if (chargeTicks > 0) glow.put(stack, new long[]{t, t + chargeTicks, t + chargeTicks + 12});
        else if (duration > 0) {
            long[] g = glow.get(stack);
            if (g == null) glow.put(stack, new long[]{t - 4, t, t + duration + 6});
            else g[2] = t + duration + 6;
        }
    }

    /** 0..1 glow strength of a weapon stack right now. */
    public static float weaponGlow(ItemStack stack, float partial) {
        if (stack == null) return 0;
        long[] g = glow.get(stack);
        if (g == null) return 0;
        float t = now() + partial;
        if (t > g[2] + 6) { glow.remove(stack); return 0; }
        if (t < g[1]) return 0.25F + 0.75F * (t - g[0]) / Math.max(1, g[1] - g[0]);     // gathering light
        if (t < g[2]) return 1.0F;
        return Math.max(0, 1 - (t - g[2]) / 6F);                                         // fades after the last hit
    }

    public static boolean isBossEntity(int id) {
        return boss != null && boss.entityId() == id;
    }

    public static boolean inSpire() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null && mc.level.dimension() == com.messickmedia.spirelink.SpireLink.SPIRE;
    }

    public static boolean cleared(int floor) {
        if (hud == null || floor < 1 || floor > 127) return false;
        return (hud.cleared()[floor / 64] & (1L << (floor % 64))) != 0;
    }

    public static int floorHere() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player == null ? 0 : Floors.floorAt(mc.player.getX());
    }
}
