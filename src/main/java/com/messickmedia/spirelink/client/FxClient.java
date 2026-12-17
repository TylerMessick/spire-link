package com.messickmedia.spirelink.client;

import com.messickmedia.spirelink.entity.Kaos;
import com.messickmedia.spirelink.net.Fx;
import com.messickmedia.spirelink.world.Floors;
import com.messickmedia.spirelink.world.Theme;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * Everything drawn in the world: sword-skill crescents and thrusts, shockwaves, light pillars, danger zones, shards,
 * damage numbers, dash afterimages, the floating link-menu panels, waycrystals, floor gates and monster health bars.
 * preview/lib/fx.js mirrors the shapes.
 */
public final class FxClient {
    private FxClient() {}

    private static final Random R = new Random();
    private static final int MAX_SHARDS = 3000;

    static final class E {
        int kind, color;
        float[] f;
        float age, life;
    }

    static final class Shard {
        double x, y, z, vx, vy, vz;
        float size, life, age, rot, spin, gravity = 0.03F;
        float[] c;
    }

    private static final List<E> EFFECTS = new ArrayList<>();
    private static final List<Shard> SHARDS = new ArrayList<>();

    public static void clear() {
        EFFECTS.clear();
        SHARDS.clear();
    }

    static float[] rgb(int c) {
        return new float[]{((c >> 16) & 255) / 255F, ((c >> 8) & 255) / 255F, (c & 255) / 255F};
    }

    public static void handle(Fx p) {
        float[] f = p.f();
        E e = new E();
        e.kind = p.kind();
        e.color = p.color();
        e.f = f;
        switch (p.kind()) {
            case Fx.SLASH -> e.life = f.length > 8 ? f[8] : 8;
            case Fx.THRUST -> e.life = f.length > 7 ? f[7] : 7;
            case Fx.RING -> e.life = f[4];
            case Fx.PILLAR -> e.life = f[5];
            case Fx.TELEGRAPH -> e.life = f[6];
            case Fx.DAMAGE -> e.life = 26;
            case Fx.AFTERIMAGE -> { e.life = f[6]; streakShards(f, p.color()); }
            case Fx.BURST -> { burst(f[0], f[1], f[2], f[3], (int) f[4], p.color(), 1F); return; }
            case Fx.SHATTER -> {
                burst(f[0], f[1], f[2], 1.2F, 90, p.color(), 1.6F);
                burst(f[0], f[1], f[2], 0.6F, 40, 0xFFFFFF, 1.1F);
                E pillar = new E(); pillar.kind = Fx.PILLAR; pillar.color = p.color(); pillar.f = new float[]{f[0], f[1] - 1, f[2], 0.9F, 4.5F, 24}; pillar.life = 24;
                EFFECTS.add(pillar);
                return;
            }
            case Fx.CHARGE -> {
                int id = (int) f[0];
                ClientState.skillGlow(id, (int) f[1], f.length > 2 ? (int) f[2] : 0);
                if (f[1] > 0) { e.life = f[1]; break; }
                return;
            }
            default -> { return; }
        }
        EFFECTS.add(e);
    }

    private static void burst(double x, double y, double z, float spread, int n, int color, float size) {
        float[] c = rgb(color);
        for (int i = 0; i < n && SHARDS.size() < MAX_SHARDS; i++) {
            Shard s = new Shard();
            s.x = x + (R.nextDouble() - 0.5) * spread * 0.5; s.y = y + (R.nextDouble() - 0.5) * spread * 0.5; s.z = z + (R.nextDouble() - 0.5) * spread * 0.5;
            double a = R.nextDouble() * Math.PI * 2, up = R.nextDouble() * 0.9 - 0.2;
            double sp = (0.05 + R.nextDouble() * 0.18) * Math.max(0.6, spread);
            s.vx = Math.cos(a) * sp; s.vz = Math.sin(a) * sp; s.vy = up * sp * 1.4 + 0.04;
            s.size = (0.04F + R.nextFloat() * 0.07F) * size;
            s.life = 14 + R.nextInt(14);
            s.spin = (R.nextFloat() - 0.5F) * 0.6F;
            s.c = R.nextFloat() < 0.25F ? new float[]{1, 1, 1} : c;
            SHARDS.add(s);
        }
    }

    private static void streakShards(float[] f, int color) {
        float[] c = rgb(color);
        for (int i = 0; i < 18 && SHARDS.size() < MAX_SHARDS; i++) {
            float t = R.nextFloat();
            Shard s = new Shard();
            s.x = Mth.lerp(t, f[0], f[3]); s.y = Mth.lerp(t, f[1], f[4]) + (R.nextFloat() - 0.5F) * 1.2F; s.z = Mth.lerp(t, f[2], f[5]);
            s.vx = (R.nextFloat() - 0.5F) * 0.02F; s.vy = 0.01F; s.vz = (R.nextFloat() - 0.5F) * 0.02F;
            s.gravity = 0; s.size = 0.05F; s.life = 10 + R.nextInt(8); s.c = c;
            SHARDS.add(s);
        }
    }

    public static void tick() {
        for (Iterator<E> it = EFFECTS.iterator(); it.hasNext(); ) {
            E e = it.next();
            if (++e.age > e.life) it.remove();
            else if (e.kind == Fx.CHARGE) chargeMotes(e);
        }
        Minecraft mc = Minecraft.getInstance();
        for (Iterator<Shard> it = SHARDS.iterator(); it.hasNext(); ) {
            Shard s = it.next();
            if (++s.age > s.life) { it.remove(); continue; }
            s.x += s.vx; s.y += s.vy; s.z += s.vz;
            s.vy -= s.gravity; s.vx *= 0.92; s.vz *= 0.92; s.vy *= 0.96;
            s.rot += s.spin;
            if (mc.level != null && s.vy < 0 && !mc.level.getBlockState(net.minecraft.core.BlockPos.containing(s.x, s.y, s.z)).isAir()) { s.vy = -s.vy * 0.3; s.vx *= 0.5; s.vz *= 0.5; }
        }
    }

    /** Light spirals into the weapon while a sword skill charges. */
    private static void chargeMotes(E e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Entity ent = mc.level.getEntity((int) e.f[0]);
        if (ent == null) return;
        Vec3 hand = handPos(ent, 1);
        float[] c = rgb(e.color);
        for (int i = 0; i < 3 && SHARDS.size() < MAX_SHARDS; i++) {
            double a = R.nextDouble() * Math.PI * 2, r = 0.7 + R.nextDouble() * 0.5;
            Shard s = new Shard();
            s.x = hand.x + Math.cos(a) * r; s.y = hand.y + (R.nextDouble() - 0.3) * 0.8; s.z = hand.z + Math.sin(a) * r;
            s.vx = (hand.x - s.x) * 0.16; s.vy = (hand.y - s.y) * 0.16; s.vz = (hand.z - s.z) * 0.16;
            s.gravity = 0; s.size = 0.035F; s.life = 7; s.c = c;
            SHARDS.add(s);
        }
    }

    static Vec3 handPos(Entity e, float partial) {
        float yaw = (e instanceof LivingEntity le ? Mth.rotLerp(partial, le.yBodyRotO, le.yBodyRot) : e.getYRot()) * Mth.DEG_TO_RAD;
        Vec3 fwd = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw)), right = new Vec3(-Mth.cos(yaw), 0, -Mth.sin(yaw));
        return e.getPosition(partial).add(0, e.getBbHeight() * 0.55, 0).add(fwd.scale(0.45)).add(right.scale(0.35));
    }

    // ------------------------------------------------------------------ render

    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Camera cam = event.getCamera();
        Vec3 cp = cam.getPosition();
        float pt = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        PoseStack ps = event.getPoseStack();
        ps.pushPose();
        ps.translate(-cp.x, -cp.y, -cp.z);
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        Matrix4f m = ps.last().pose();
        VertexConsumer glow = buf.getBuffer(FxRenderTypes.GLOW);
        for (E e : EFFECTS) drawEffect(glow, m, e, pt);
        for (Shard s : SHARDS) drawShard(glow, m, s, pt, cam);
        if (ClientState.inSpire()) {
            world(glow, m, pt);
            panels(glow, m, pt, mc);
        } else panels(glow, m, pt, mc);
        buf.endBatch(FxRenderTypes.GLOW);

        VertexConsumer solid = buf.getBuffer(FxRenderTypes.SOLID);
        if (ClientState.inSpire()) mobBars(solid, ps, pt, cam, mc);
        for (E e : EFFECTS) if (e.kind == Fx.TELEGRAPH) telegraph(solid, m, e, pt);
        buf.endBatch(FxRenderTypes.SOLID);

        // text: damage numbers and monster levels
        Font font = mc.font;
        for (E e : EFFECTS) if (e.kind == Fx.DAMAGE) damageNumber(ps, buf, font, e, pt, cam);
        if (ClientState.inSpire()) mobLabels(ps, buf, font, pt, cam, mc);
        buf.endBatch();
        ps.popPose();
    }

    private static void v(VertexConsumer vc, Matrix4f m, double x, double y, double z, float[] c, float a) {
        vc.addVertex(m, (float) x, (float) y, (float) z).setColor(c[0], c[1], c[2], Mth.clamp(a, 0, 1));
    }

    private static void quad(VertexConsumer vc, Matrix4f m, Vec3 a, Vec3 b, Vec3 c, Vec3 d, float[] col, float aa, float ab, float ac, float ad) {
        v(vc, m, a.x, a.y, a.z, col, aa); v(vc, m, b.x, b.y, b.z, col, ab); v(vc, m, c.x, c.y, c.z, col, ac); v(vc, m, d.x, d.y, d.z, col, ad);
    }

    private static Vec3 yawDir(float yawDeg) {
        float y = yawDeg * Mth.DEG_TO_RAD;
        return new Vec3(-Mth.sin(y), 0, Mth.cos(y));
    }

    private static void drawEffect(VertexConsumer vc, Matrix4f m, E e, float pt) {
        float t = (e.age + pt) / e.life;
        float[] f = e.f;
        float[] col = rgb(e.color), white = {1, 1, 1};
        switch (e.kind) {
            case Fx.SLASH -> {
                Vec3 c = new Vec3(f[0], f[1], f[2]);
                Vec3 fwd = yawDir(f[3]);
                Vec3 right = new Vec3(-fwd.z, 0, fwd.x);
                float roll = f[5] * Mth.DEG_TO_RAD;
                Vec3 side = right.scale(Mth.cos(roll)).add(0, Mth.sin(roll), 0);
                float rad = f[6], arc = f[7] * Mth.DEG_TO_RAD;
                float sweep = Mth.clamp(t / 0.35F, 0, 1);
                float fade = t < 0.35F ? 1 : 1 - (t - 0.35F) / 0.65F;
                int n = 28;
                for (int layer = 0; layer < 2; layer++) {
                    float inner = layer == 0 ? 0.62F : 0.86F, outer = layer == 0 ? 1.0F : 0.97F;
                    float[] lc = layer == 0 ? col : white;
                    float la = layer == 0 ? 0.85F : 0.9F;
                    for (int i = 0; i < n; i++) {
                        float u0 = i / (float) n, u1 = (i + 1) / (float) n;
                        if (u0 > sweep) break;
                        float th0 = -arc / 2 + arc * u0, th1 = -arc / 2 + arc * u1;
                        float taper0 = Mth.sin(u0 * Mth.PI), taper1 = Mth.sin(u1 * Mth.PI);
                        // the leading edge is brightest, the tail fades
                        float head0 = 1 - Mth.clamp((sweep - u0) * 1.6F, 0, 0.75F), head1 = 1 - Mth.clamp((sweep - u1) * 1.6F, 0, 0.75F);
                        Vec3 d0 = fwd.scale(Mth.cos(th0)).add(side.scale(Mth.sin(th0)));
                        Vec3 d1 = fwd.scale(Mth.cos(th1)).add(side.scale(Mth.sin(th1)));
                        float w0 = (outer - inner) * taper0, w1 = (outer - inner) * taper1;
                        Vec3 a0 = c.add(d0.scale(rad * (outer - w0))), b0 = c.add(d0.scale(rad * outer));
                        Vec3 a1 = c.add(d1.scale(rad * (outer - w1))), b1 = c.add(d1.scale(rad * outer));
                        float al0 = la * fade * head0, al1 = la * fade * head1;
                        quad(vc, m, a0, b0, b1, a1, lc, al0 * 0.4F, al0, al1, al1 * 0.4F);
                    }
                }
            }
            case Fx.THRUST -> {
                Vec3 a = new Vec3(f[0], f[1], f[2]), b = new Vec3(f[3], f[4], f[5]);
                float ext = Mth.clamp(t / 0.25F, 0, 1), fade = t < 0.25F ? 1 : 1 - (t - 0.25F) / 0.75F;
                Vec3 tip = a.add(b.subtract(a).scale(ext));
                Vec3 d = b.subtract(a).normalize();
                Vec3 s1 = d.cross(new Vec3(0, 1, 0));
                if (s1.lengthSqr() < 1e-4) s1 = new Vec3(1, 0, 0);
                s1 = s1.normalize();
                Vec3 s2 = d.cross(s1).normalize();
                float w = f[6];
                for (Vec3 s : new Vec3[]{s1, s2}) {
                    Vec3 mid = a.add(tip.subtract(a).scale(0.25));
                    quad(vc, m, a, mid.add(s.scale(w)), tip, mid.subtract(s.scale(w)), col, 0, 0.9F * fade, fade, 0.9F * fade);
                    quad(vc, m, a, mid.add(s.scale(w * 0.35)), tip, mid.subtract(s.scale(w * 0.35)), white, 0, fade, fade, fade);
                }
                ring(vc, m, tip, s1, s2, w * (1.2F + 2.2F * t), w * 0.25F, col, fade * 0.9F);
            }
            case Fx.RING -> {
                Vec3 c = new Vec3(f[0], f[1], f[2]);
                float r = f[3] * (1 - (1 - t) * (1 - t) * (1 - t));
                float fade = 1 - t;
                ring(vc, m, c, new Vec3(1, 0, 0), new Vec3(0, 0, 1), r, 0.35F + 0.2F * (1 - t), col, fade);
                ring(vc, m, c.add(0, 0.02, 0), new Vec3(1, 0, 0), new Vec3(0, 0, 1), r * 0.96F, 0.08F, white, fade);
                // a short shimmering wall on the wave front
                int n = 32;
                for (int i = 0; i < n; i++) {
                    float a0 = i * Mth.TWO_PI / n, a1 = (i + 1) * Mth.TWO_PI / n;
                    Vec3 p0 = c.add(Mth.cos(a0) * r, 0, Mth.sin(a0) * r), p1 = c.add(Mth.cos(a1) * r, 0, Mth.sin(a1) * r);
                    quad(vc, m, p0, p1, p1.add(0, 0.6 * fade, 0), p0.add(0, 0.6 * fade, 0), col, 0.5F * fade, 0.5F * fade, 0, 0);
                }
            }
            case Fx.PILLAR -> {
                Vec3 c = new Vec3(f[0], f[1], f[2]);
                float r = f[3], h = f[4];
                float in = Mth.clamp(t / 0.15F, 0, 1), fade = t < 0.15F ? in : 1 - (t - 0.15F) / 0.85F;
                float hh = h * (0.4F + 0.6F * in);
                cylinder(vc, m, c, r * (1 + 0.3F * t), hh, col, 0.55F * fade);
                cylinder(vc, m, c, r * 0.35F, hh * 1.1F, white, 0.8F * fade);
            }
            case Fx.AFTERIMAGE -> {
                Vec3 a = new Vec3(f[0], f[1], f[2]), b = new Vec3(f[3], f[4], f[5]);
                float fade = 1 - t;
                int n = 10;
                for (int i = 0; i < n; i++) {
                    float u0 = i / (float) n, u1 = (i + 1) / (float) n;
                    Vec3 p0 = a.add(b.subtract(a).scale(u0)), p1 = a.add(b.subtract(a).scale(u1));
                    float h0 = 0.95F * u0, h1 = 0.95F * u1;
                    quad(vc, m, p0.add(0, -h0, 0), p1.add(0, -h1, 0), p1.add(0, h1, 0), p0.add(0, h0, 0), col, u0 * 0.5F * fade, u1 * 0.5F * fade, u1 * 0.5F * fade, u0 * 0.5F * fade);
                    quad(vc, m, p0.add(0, -h0 * 0.2, 0), p1.add(0, -h1 * 0.2, 0), p1.add(0, h1 * 0.2, 0), p0.add(0, h0 * 0.2, 0), white, u0 * fade, u1 * fade, u1 * fade, u0 * fade);
                }
            }
            default -> { }
        }
    }

    private static void ring(VertexConsumer vc, Matrix4f m, Vec3 c, Vec3 ax, Vec3 bx, float r, float width, float[] col, float alpha) {
        int n = 40;
        for (int i = 0; i < n; i++) {
            float a0 = i * Mth.TWO_PI / n, a1 = (i + 1) * Mth.TWO_PI / n;
            Vec3 d0 = ax.scale(Mth.cos(a0)).add(bx.scale(Mth.sin(a0))), d1 = ax.scale(Mth.cos(a1)).add(bx.scale(Mth.sin(a1)));
            float ri = Math.max(0, r - width);
            quad(vc, m, c.add(d0.scale(ri)), c.add(d0.scale(r)), c.add(d1.scale(r)), c.add(d1.scale(ri)), col, 0, alpha, alpha, 0);
        }
    }

    private static void cylinder(VertexConsumer vc, Matrix4f m, Vec3 c, float r, float h, float[] col, float alpha) {
        int n = 16;
        for (int i = 0; i < n; i++) {
            float a0 = i * Mth.TWO_PI / n, a1 = (i + 1) * Mth.TWO_PI / n;
            Vec3 p0 = c.add(Mth.cos(a0) * r, 0, Mth.sin(a0) * r), p1 = c.add(Mth.cos(a1) * r, 0, Mth.sin(a1) * r);
            quad(vc, m, p0, p1, p1.add(0, h, 0), p0.add(0, h, 0), col, alpha, alpha, 0, 0);
        }
    }

    private static void drawShard(VertexConsumer vc, Matrix4f m, Shard s, float pt, Camera cam) {
        float t = (s.age + pt) / s.life;
        float a = t < 0.6F ? 1 : 1 - (t - 0.6F) / 0.4F;
        double x = s.x + s.vx * pt, y = s.y + s.vy * pt, z = s.z + s.vz * pt;
        // a spinning diamond facing the camera
        org.joml.Vector3f l = cam.getLeftVector(), u = cam.getUpVector();
        float rot = s.rot + s.spin * pt, sz = s.size * (1 - t * 0.4F);
        float cr = Mth.cos(rot), sr = Mth.sin(rot);
        Vec3 L = new Vec3(l.x(), l.y(), l.z()), U = new Vec3(u.x(), u.y(), u.z());
        Vec3 ax = L.scale(cr).add(U.scale(sr)).scale(sz), ay = U.scale(cr).subtract(L.scale(sr)).scale(sz * 1.6);
        Vec3 c = new Vec3(x, y, z);
        quad(vc, m, c.add(ay), c.add(ax), c.subtract(ay), c.subtract(ax), s.c, a, a, a, a);
    }

    private static void telegraph(VertexConsumer vc, Matrix4f m, E e, float pt) {
        float[] f = e.f;
        float t = (e.age + pt) / e.life;
        Vec3 c = new Vec3(f[0], f[1] + 0.03, f[2]);
        float r = f[3], arc = f[5] * Mth.DEG_TO_RAD;
        Vec3 fwd = yawDir(f[4]);
        float[] col = rgb(e.color);
        float pulse = 0.55F + 0.25F * Mth.sin((e.age + pt) * 1.1F);
        boolean full = f[5] >= 359;
        int n = full ? 48 : 24;
        for (int i = 0; i < n; i++) {
            float th0 = full ? i * Mth.TWO_PI / n : -arc / 2 + arc * i / n, th1 = full ? (i + 1) * Mth.TWO_PI / n : -arc / 2 + arc * (i + 1) / n;
            Vec3 d0 = rot(fwd, th0), d1 = rot(fwd, th1);
            // dim base, the fill grows from the centre as the attack approaches, bright rim
            quad(vc, m, c, c, c.add(d1.scale(r)), c.add(d0.scale(r)), col, 0.12F, 0.12F, 0.18F, 0.18F);
            float fr = r * t;
            quad(vc, m, c, c, c.add(d1.scale(fr)), c.add(d0.scale(fr)), col, 0.22F, 0.22F, 0.38F, 0.38F);
            quad(vc, m, c.add(d0.scale(r * 0.94)), c.add(d0.scale(r)), c.add(d1.scale(r)), c.add(d1.scale(r * 0.94)), col, pulse, pulse, pulse, pulse);
        }
        if (!full) {
            for (float th : new float[]{-arc / 2, arc / 2}) {
                Vec3 d = rot(fwd, th), s = rot(fwd, th + Mth.HALF_PI).scale(0.06);
                quad(vc, m, c.add(s), c.subtract(s), c.add(d.scale(r)).subtract(s), c.add(d.scale(r)).add(s), col, pulse, pulse, pulse, pulse);
            }
        }
    }

    private static Vec3 rot(Vec3 d, float th) {
        float c = Mth.cos(th), s = Mth.sin(th);
        return new Vec3(d.x * c - d.z * s, 0, d.x * s + d.z * c);
    }

    private static void damageNumber(PoseStack ps, MultiBufferSource buf, Font font, E e, float pt, Camera cam) {
        float t = (e.age + pt) / e.life;
        float[] f = e.f;
        boolean parry = f[3] < 0;
        boolean crit = f[4] >= 1;
        String s = parry ? "PARRY" : String.valueOf(Math.round(f[3]));
        float pop = t < 0.15F ? 0.6F + 2.6F * t : 1.0F;
        float scale = (crit || parry ? 0.034F : 0.026F) * pop;
        int alpha = Math.round(255 * (t < 0.7F ? 1 : 1 - (t - 0.7F) / 0.3F));
        if (alpha < 8) return;
        ps.pushPose();
        ps.translate(f[0], f[1] + t * 0.9, f[2]);
        ps.mulPose(cam.rotation());
        ps.scale(-scale, -scale, scale);
        int col = (alpha << 24) | (e.color & 0xFFFFFF);
        float x = -font.width(s) / 2F;
        font.drawInBatch(s, x, 0, col, true, ps.last().pose(), buf, Font.DisplayMode.SEE_THROUGH, 0, LightTexture.FULL_BRIGHT);
        ps.popPose();
    }

    // ------------------------------------------------------------------ the world's own lights

    private static void world(VertexConsumer vc, Matrix4f m, float pt) {
        int floor = ClientState.floorHere();
        if (floor < 1) return;
        Minecraft mc = Minecraft.getInstance();
        float time = ClientState.now() + pt;
        Theme th = Theme.of(floor);
        float[] col = rgb(th.color()), white = {1, 1, 1};
        // the waycrystal: a slowly turning octahedron floating over the plinth
        Vec3 cpos = Vec3.atBottomCenterOf(Floors.crystal(floor)).add(0, 4.6 + 0.25 * Mth.sin(time * 0.05F), 0);
        float rot = time * 0.03F;
        float rad = 0.85F, h = 1.45F;
        Vec3 top = cpos.add(0, h, 0), bot = cpos.add(0, -h, 0);
        for (int i = 0; i < 4; i++) {
            float a0 = rot + i * Mth.HALF_PI, a1 = rot + (i + 1) * Mth.HALF_PI;
            Vec3 p0 = cpos.add(Mth.cos(a0) * rad, 0, Mth.sin(a0) * rad), p1 = cpos.add(Mth.cos(a1) * rad, 0, Mth.sin(a1) * rad);
            float shade = 0.35F + 0.25F * (i % 2);
            quad(vc, m, top, p0, p1, top, col, 0.8F, shade, shade, 0.8F);
            quad(vc, m, bot, p0, p1, bot, col, 0.6F, shade * 0.8F, shade * 0.8F, 0.6F);
        }
        ring(vc, m, cpos.add(0, -h - 1.2, 0), new Vec3(1, 0, 0), new Vec3(0, 0, 1), 1.4F + 0.15F * Mth.sin(time * 0.1F), 0.1F, white, 0.5F);
        // the gate up, once this floor's Kaos has fallen
        if (ClientState.cleared(floor)) {
            Vec3 g = Floors.gate(floor).add(0.5, 3.0, 0);
            Vec3 ax = new Vec3(0, 1, 0), bx = new Vec3(0, 0, 1);
            for (int k = 0; k < 3; k++) {
                float r = 2.4F - k * 0.55F;
                float a = 0.55F - k * 0.12F;
                ringSpin(vc, m, g, ax, bx, r, 0.18F, k % 2 == 0 ? white : col, a, time * (0.04F + k * 0.03F) * (k % 2 == 0 ? 1 : -1));
            }
            disc(vc, m, g, ax, bx, 2.3F, col, 0.22F + 0.06F * Mth.sin(time * 0.15F));
        }
    }

    private static void ringSpin(VertexConsumer vc, Matrix4f m, Vec3 c, Vec3 ax, Vec3 bx, float r, float w, float[] col, float alpha, float phase) {
        int n = 36;
        for (int i = 0; i < n; i++) {
            if (i % 6 == 5) continue; // gaps make the spin readable
            float a0 = phase + i * Mth.TWO_PI / n, a1 = phase + (i + 1) * Mth.TWO_PI / n;
            Vec3 d0 = ax.scale(Mth.cos(a0)).add(bx.scale(Mth.sin(a0))), d1 = ax.scale(Mth.cos(a1)).add(bx.scale(Mth.sin(a1)));
            quad(vc, m, c.add(d0.scale(r - w)), c.add(d0.scale(r)), c.add(d1.scale(r)), c.add(d1.scale(r - w)), col, alpha * 0.4F, alpha, alpha, alpha * 0.4F);
        }
    }

    private static void disc(VertexConsumer vc, Matrix4f m, Vec3 c, Vec3 ax, Vec3 bx, float r, float[] col, float alpha) {
        int n = 36;
        for (int i = 0; i < n; i++) {
            float a0 = i * Mth.TWO_PI / n, a1 = (i + 1) * Mth.TWO_PI / n;
            Vec3 d0 = ax.scale(Mth.cos(a0)).add(bx.scale(Mth.sin(a0))), d1 = ax.scale(Mth.cos(a1)).add(bx.scale(Mth.sin(a1)));
            quad(vc, m, c, c, c.add(d1.scale(r)), c.add(d0.scale(r)), col, alpha * 1.4F, alpha * 1.4F, alpha * 0.4F, alpha * 0.4F);
        }
    }

    /** The floating panel in front of anyone opening their link menu (not drawn for yourself in first person). */
    private static void panels(VertexConsumer vc, Matrix4f m, float pt, Minecraft mc) {
        for (Player p : mc.level.players()) {
            float open = Gesture.panel(p.getId(), pt);
            if (open <= 0.01F) continue;
            if (p == mc.player && mc.options.getCameraType().isFirstPerson()) continue;
            float yaw = Mth.rotLerp(pt, p.yBodyRotO, p.yBodyRot) * Mth.DEG_TO_RAD;
            Vec3 fwd = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw)), right = new Vec3(-Mth.cos(yaw), 0, -Mth.sin(yaw));
            Vec3 c = p.getPosition(pt).add(0, 1.3, 0).add(fwd.scale(0.85)).add(right.scale(-0.12));
            float w = 0.55F, h = 0.36F * open;
            Vec3 tl = c.add(right.scale(-w)).add(0, h, 0), tr = c.add(right.scale(w)).add(0, h, 0), br = c.add(right.scale(w)).add(0, -h, 0), bl = c.add(right.scale(-w)).add(0, -h, 0);
            float[] col = {0.55F, 0.85F, 1.0F}, white = {1, 1, 1};
            quad(vc, m, tl, tr, br, bl, col, 0.16F * open, 0.16F * open, 0.1F * open, 0.1F * open);
            // frame
            float b = 0.018F;
            Vec3 up = new Vec3(0, 1, 0);
            quad(vc, m, tl, tr, tr.add(up.scale(-b)), tl.add(up.scale(-b)), white, 0.9F * open, 0.9F * open, 0.9F * open, 0.9F * open);
            quad(vc, m, bl.add(up.scale(b)), br.add(up.scale(b)), br, bl, white, 0.9F * open, 0.9F * open, 0.9F * open, 0.9F * open);
            // a column of round tabs and a few content lines
            for (int i = 0; i < 5; i++) {
                Vec3 tc = c.add(right.scale(-w * 0.72)).add(0, h * (0.62 - i * 0.31), 0);
                float s = 0.045F * open;
                quad(vc, m, tc.add(right.scale(-s)).add(0, s, 0), tc.add(right.scale(s)).add(0, s, 0), tc.add(right.scale(s)).add(0, -s, 0), tc.add(right.scale(-s)).add(0, -s, 0),
                        i == 0 ? white : col, 0.85F * open, 0.85F * open, 0.85F * open, 0.85F * open);
            }
            for (int i = 0; i < 4; i++) {
                Vec3 l0 = c.add(right.scale(-w * 0.45)).add(0, h * (0.55 - i * 0.33), 0);
                Vec3 l1 = l0.add(right.scale(w * (1.2 - (i % 2) * 0.35)));
                quad(vc, m, l0, l1, l1.add(0, -0.012, 0), l0.add(0, -0.012, 0), col, 0.6F * open, 0.6F * open, 0.6F * open, 0.6F * open);
            }
        }
    }

    // ------------------------------------------------------------------ monster health bars

    private static boolean barred(Entity e, Minecraft mc) {
        return e instanceof LivingEntity le && !(e instanceof Player) && !(e instanceof Kaos) && !(e instanceof com.messickmedia.spirelink.entity.Rhazul) && !com.messickmedia.spirelink.client.ClientState.isBossEntity(e.getId()) && le.isAlive() && !e.isInvisible()
                && e.distanceToSqr(mc.player) < 22 * 22 && !(e instanceof net.minecraft.world.entity.decoration.ArmorStand);
    }

    private static void mobBars(VertexConsumer vc, PoseStack ps, float pt, Camera cam, Minecraft mc) {
        if (mc.player == null) return;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!barred(e, mc)) continue;
            LivingEntity le = (LivingEntity) e;
            float pct = Mth.clamp(le.getHealth() / le.getMaxHealth(), 0, 1);
            Vec3 p = e.getPosition(pt).add(0, e.getBbHeight() + 0.42, 0);
            ps.pushPose();
            ps.translate(p.x, p.y, p.z);
            ps.mulPose(cam.rotation());
            Matrix4f m = ps.last().pose();
            float w = 0.5F, h = 0.045F;
            float[] bg = {0.05F, 0.07F, 0.1F};
            float[] fill = pct > 0.5F ? new float[]{0.42F, 0.88F, 0.48F} : pct > 0.25F ? new float[]{0.95F, 0.83F, 0.36F} : new float[]{0.94F, 0.31F, 0.35F};
            // slanted plate: the right end leans, like the player's own bar
            float sl = 0.03F;
            quadF(vc, m, -w - 0.02F, h + 0.02F, w + 0.02F + sl, h + 0.02F, w + 0.02F, -h - 0.02F, -w - 0.02F - sl, -h - 0.02F, bg, 0.75F);
            float x1 = -w + 2 * w * pct;
            quadF(vc, m, -w, h, x1 + sl * pct, h, x1, -h, -w - sl, -h, fill, 0.95F);
            quadF(vc, m, -w, h, x1 + sl * pct, h, x1 + sl * pct * 0.6F, h * 0.4F, -w - sl * 0.4F, h * 0.4F, new float[]{1, 1, 1}, 0.25F);
            ps.popPose();
        }
    }

    private static void quadF(VertexConsumer vc, Matrix4f m, float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3, float[] c, float a) {
        // quads are drawn with the camera rotation, so x is mirrored: flip to read left-to-right
        vc.addVertex(m, -x0, y0, 0).setColor(c[0], c[1], c[2], a);
        vc.addVertex(m, -x1, y1, 0).setColor(c[0], c[1], c[2], a);
        vc.addVertex(m, -x2, y2, 0).setColor(c[0], c[1], c[2], a);
        vc.addVertex(m, -x3, y3, 0).setColor(c[0], c[1], c[2], a);
    }

    private static void mobLabels(PoseStack ps, MultiBufferSource buf, Font font, float pt, Camera cam, Minecraft mc) {
        if (mc.player == null) return;
        int floor = Math.max(1, ClientState.floorHere());
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!barred(e, mc)) continue;
            LivingEntity le = (LivingEntity) e;
            int lv = Math.max(1, floor * 3 - 2 + (le.getMaxHealth() > 30 ? 2 : le.getMaxHealth() > 20 ? 1 : 0));
            Vec3 p = e.getPosition(pt).add(0, e.getBbHeight() + 0.62, 0);
            ps.pushPose();
            ps.translate(p.x, p.y, p.z);
            ps.mulPose(cam.rotation());
            ps.scale(-0.016F, -0.016F, 0.016F);
            String name = e.getDisplayName().getString();
            String s = "Lv " + lv + "  " + name;
            font.drawInBatch(s, -font.width(s) / 2F, 0, 0xFFEAF2FF, true, ps.last().pose(), buf, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
            ps.popPose();
        }
    }
}
