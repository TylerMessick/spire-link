package com.messickmedia.spirelink.client;

import com.messickmedia.spirelink.net.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

import java.util.HashMap;
import java.util.Map;

/**
 * The menu gesture: right hand rises with two fingers, swipes down, a panel unfolds in the air and the hand rests on it.
 * Timeline (ticks): 0-6 raise, 6-10 swipe, 10+ hold. Closing lowers the arm over 6 ticks.
 */
public final class Gesture {
    private Gesture() {}

    public static final int RAISE = 6, SWIPE = 10, CLOSE = 6;
    private static final Map<Integer, float[]> STATE = new HashMap<>(); // id -> {startTime, closeTime or -1}

    public static void clear() { STATE.clear(); }

    public static void accept(Net.Gesture g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && g.entityId() == mc.player.getId() && STATE.containsKey(g.entityId()) == g.open()) return;
        if (g.open()) start(g.entityId()); else close(g.entityId());
    }

    public static void start(int id) {
        STATE.put(id, new float[]{ClientState.now(), -1});
    }

    public static void close(int id) {
        float[] s = STATE.get(id);
        if (s != null && s[1] < 0) s[1] = ClientState.now();
    }

    /** Ticks since the gesture began (with partial), or -1. */
    public static float time(int id, float partial) {
        float[] s = STATE.get(id);
        if (s == null) return -1;
        return ClientState.now() - s[0] + partial;
    }

    /** 0..1 how open the floating panel is. */
    public static float panel(int id, float partial) {
        float[] s = STATE.get(id);
        if (s == null) return 0;
        float t = ClientState.now() - s[0] + partial;
        float open = Mth.clamp((t - SWIPE + 3) / 5F, 0, 1);
        if (s[1] >= 0) {
            float c = (ClientState.now() - s[1] + partial) / CLOSE;
            if (c >= 1) { STATE.remove(id); return 0; }
            open *= 1 - c;
        }
        return open * open * (3 - 2 * open);
    }

    private static float ease(float x) {
        x = Mth.clamp(x, 0, 1);
        return x * x * (3 - 2 * x);
    }

    /**
     * Arm rotations {rx, ry, rz, lx, ly, lz} for the player model, or null when not gesturing.
     * ageInTicks carries the partial tick; the start time is in game ticks.
     */
    public static float[] armPose(int id, float ageInTicks) {
        float[] s = STATE.get(id);
        if (s == null) return null;
        float partial = ageInTicks - (float) Math.floor(ageInTicks);
        float t = ClientState.now() - s[0] + partial;
        float raise = ease(t / RAISE);
        float swipe = ease((t - RAISE) / (SWIPE - RAISE));
        float hold = 1;
        if (s[1] >= 0) hold = 1 - ease((ClientState.now() - s[1] + partial) / CLOSE);
        if (s[1] >= 0 && hold <= 0) return null;
        // right arm: up to the sky (two fingers), then down in front onto the panel
        float rx = Mth.lerp(swipe, -2.75F * raise, -1.15F) * hold;
        float rz = Mth.lerp(swipe, -0.15F * raise, 0.05F) * hold;
        float ry = Mth.lerp(swipe, 0.0F, -0.35F) * hold;
        // left hand rises to steady the panel once it is open
        float lx = -0.95F * swipe * hold, ly = 0.4F * swipe * hold, lz = 0;
        return new float[]{rx, ry, rz, lx, ly, lz};
    }
}
