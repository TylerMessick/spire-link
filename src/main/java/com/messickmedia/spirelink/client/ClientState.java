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

    /** Glow timeline per weapon stack: {start, windupEnd, maxEnd, firedAt (-1 while held), end (-1 while held)}. */
    public static void chargeStart(int entityId, int windup, int max) {
        ItemStack stack = handOf(entityId);
        if (stack == null) return;
        long t = now();
        glow.put(stack, new long[]{t, t + windup, t + Math.max(windup + 1, max), -1, -1});
    }

    public static void chargeFire(int entityId, int duration) {
        ItemStack stack = handOf(entityId);
        if (stack == null) return;
        long t = now();
        long[] g = glow.get(stack);
        if (g == null) { glow.put(stack, new long[]{t - 4, t, t + 1, t, t + duration + 6}); return; }
        g[3] = t;
        g[4] = t + duration + 6;
    }

    private static ItemStack handOf(int entityId) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return null;
        Entity e = mc.level.getEntity(entityId);
        return e instanceof LivingEntity le ? le.getMainHandItem() : null;
    }

    /** 0..1 light on the blade's glow lines (edges, gems, runes). */
    public static float weaponGlow(ItemStack stack, float partial) {
        if (stack == null) return 0;
        long[] g = glow.get(stack);
        if (g == null) return 0;
        float t = now() + partial;
        if (g[3] < 0) {
            if (t > g[2] + 60) { glow.remove(stack); return 0; }   // lost the release message
            if (t < g[1]) return 0.25F + 0.75F * (t - g[0]) / Math.max(1, g[1] - g[0]);
            return 1.0F;
        }
        if (t > g[4] + 6) { glow.remove(stack); return 0; }
        if (t < g[4]) return 1.0F;
        return Math.max(0, 1 - (t - g[4]) / 6F);
    }

    /** 0..1 overcharge: how much of the whole blade burns with light (1 after a full 30 s hold). */
    public static float overcharge(ItemStack stack, float partial) {
        if (stack == null) return 0;
        long[] g = glow.get(stack);
        if (g == null) return 0;
        float t = now() + partial;
        float at = g[3] < 0 ? t : g[3];
        float k = Math.max(0, Math.min(1, (at - g[1]) / Math.max(1, g[2] - g[1])));
        if (g[3] >= 0 && t > g[4]) k *= Math.max(0, 1 - (t - g[4]) / 6F);
        return k;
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
