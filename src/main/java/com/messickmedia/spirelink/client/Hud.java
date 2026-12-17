package com.messickmedia.spirelink.client;

import com.messickmedia.spirelink.combat.WeaponClass;
import com.messickmedia.spirelink.net.Net;
import com.messickmedia.spirelink.world.Floors;
import com.messickmedia.spirelink.world.Theme;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/**
 * The Spire HUD (our own design): a slanted link plate top-left with name, level, a segmented health bar that drains
 * green to amber to red and leaves a pale ghost on each hit, the experience line and status icons; party plates under
 * it; the floor tag and zone banner at the top; the guardian bar with its stacks and warnings; the three sword-skill
 * chips by the hotbar; and the link transitions.
 */
public final class Hud {
    private Hud() {}

    private static final int CYAN = 0xFF8FE3FF, PANEL = 0xB8101620, PANEL_EDGE = 0xFF2B3A52;
    private static final String[] SKILL_KEYS = {"R", "G", "V"};

    /** Virtual screen size the HUD lays out in; smaller screens are drawn scaled down so nothing overlaps or clips. */
    static int W, H;

    public static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;
        float pt = delta.getGameTimeDeltaPartialTick(false);
        float sc = Math.min(1F, Math.min(g.guiWidth() / 560F, g.guiHeight() / 300F));
        sc = Math.max(0.55F, sc);
        W = Math.round(g.guiWidth() / sc);
        H = Math.round(g.guiHeight() / sc);
        g.pose().pushPose();
        g.pose().scale(sc, sc, 1);
        try {
            draw(g, mc, pt);
        } finally {
            g.pose().popPose();
        }
    }

    private static void draw(GuiGraphics g, Minecraft mc, float pt) {
        Net.Hud h = ClientState.hud;
        boolean spire = ClientState.inSpire();
        if (h != null && (spire || h.linked())) {
            plate(g, mc, h, pt);
            party(g, mc, h);
            if (spire) {
                floorTag(g, mc, h);
                objective(g, mc, h, pt);
                banner(g, mc, h, pt);
            }
            skills(g, mc, h, pt);
            points(g, mc, h);
        }
        boss(g, mc, pt);
        transitions(g, mc, pt);
        if (h != null && h.shattered() && mc.player.isSpectator()) {
            Component s = Component.translatable("hud.spirelink.shattered");
            g.drawCenteredString(mc.font, s, W / 2, H / 2 - 40, 0x99FF8080);
        }
    }

    // ------------------------------------------------------------------ shapes

    /** A parallelogram leaning right by "lean" pixels over its height. */
    static void slant(GuiGraphics g, int x, int y, int w, int h, int lean, int color) {
        for (int r = 0; r < h; r++) {
            int off = Math.round(lean * (h - 1 - r) / (float) Math.max(1, h - 1));
            g.fill(x + off, y + r, x + off + w, y + r + 1, color);
        }
    }

    private static int lerpColor(int a, int b, float t) {
        t = Mth.clamp(t, 0, 1);
        int ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255, br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        return 0xFF000000 | (Math.round(ar + (br - ar) * t) << 16) | (Math.round(ag + (bg - ag) * t) << 8) | Math.round(ab + (bb - ab) * t);
    }

    static int healthColor(float pct) {
        if (pct > 0.5F) return lerpColor(0xF2D45C, 0x6FE07A, (pct - 0.5F) * 2);
        if (pct > 0.25F) return lerpColor(0xF0505A, 0xF2D45C, (pct - 0.25F) * 4);
        return 0xFFF0505A;
    }

    /** Segmented health bar: fill, ghost, sheen and tick marks every tenth. */
    static void bar(GuiGraphics g, int x, int y, int w, int h, float pct, float ghost, int fillColor, boolean ticks) {
        slant(g, x - 1, y - 1, w + 2, h + 2, h / 2, PANEL_EDGE);
        slant(g, x, y, w, h, h / 2, 0xE0060A10);
        int gw = Math.round(w * Mth.clamp(ghost, 0, 1)), fw = Math.round(w * Mth.clamp(pct, 0, 1));
        if (gw > fw) slant(g, x + fw, y, gw - fw, h, h / 2, 0xC8FFF1D0);
        if (fw > 0) {
            slant(g, x, y, fw, h, h / 2, fillColor);
            slant(g, x, y, fw, Math.max(1, h / 3), h / 6, 0x40FFFFFF);
        }
        if (ticks) for (int i = 1; i < 10; i++) {
            int tx = x + w * i / 10;
            slant(g, tx, y, 1, h, h / 2, 0x50000000);
        }
    }

    // ------------------------------------------------------------------ link plate

    private static void plate(GuiGraphics g, Minecraft mc, Net.Hud h, float pt) {
        Player p = mc.player;
        Font font = mc.font;
        int x = 10, y = 8, w = 182;
        float hp = p.getHealth(), max = Math.max(1, p.getMaxHealth()), pct = hp / max;
        if (ClientState.ghostHp < 0 || ClientState.ghostHp < pct) ClientState.ghostHp = pct;
        else ClientState.ghostHp = Math.max(pct, ClientState.ghostHp - 0.004F);
        // backing plate with a notched leading edge
        slant(g, x - 4, y - 3, w + 16, 34, 10, PANEL);
        slant(g, x - 4, y - 3, 3, 34, 10, CYAN);
        String name = p.getGameProfile().getName();
        g.drawString(font, name, x + 12, y + 1, 0xFFF4F8FF, true);
        // level pill
        String lv = "LV " + h.level();
        int lw = font.width(lv) + 10, lx = x + w - lw + 6;
        slant(g, lx, y, lw, 10, 3, 0xFF1D2A3D);
        g.drawString(font, lv, lx + 6, y + 1, CYAN, false);
        // health
        boolean low = pct < 0.25F;
        int col = healthColor(pct);
        if (low && (ClientState.now() / 6) % 2 == 0) slant(g, x + 8, y + 12, w + 4, 11, 5, 0x50FF2030);
        bar(g, x + 10, y + 13, w - 6, 9, pct, ClientState.ghostHp, col, true);
        String nums = Math.round(Math.ceil(hp)) + " / " + Math.round(max);
        g.pose().pushPose();
        g.pose().scale(0.75F, 0.75F, 1);
        g.drawString(font, nums, Math.round((x + w - font.width(nums) * 0.75F + 2) / 0.75F), Math.round((y + 24) / 0.75F), 0xFFDDE6F2, true);
        g.pose().popPose();
        // experience line
        float xp = h.xpNext() <= 0 ? 0 : (float) h.xp() / h.xpNext();
        g.fill(x + 10, y + 24, x + 10 + Math.round((w - 64) * 1.0F), y + 26, 0x90203040);
        g.fill(x + 10, y + 24, x + 10 + Math.round((w - 64) * xp), y + 26, CYAN);
        // status icons under the plate
        int ix = x + 6;
        for (MobEffectInstance e : p.getActiveEffects()) {
            if (!e.isVisible() && !e.showIcon()) continue;
            TextureAtlasSprite s = mc.getMobEffectTextures().get(e.getEffect());
            boolean bad = !e.getEffect().value().isBeneficial();
            g.fill(ix - 1, y + 33, ix + 13, y + 47, bad ? 0xB04A1820 : 0xB0183A28);
            g.blit(ix, y + 34, 0, 12, 12, s);
            ix += 16;
            if (ix > x + w) break;
        }
    }

    private static void party(GuiGraphics g, Minecraft mc, Net.Hud h) {
        if (h.party().isEmpty()) return;
        int x = 14, y = 60;
        for (Net.Member m : h.party()) {
            slant(g, x - 4, y - 2, 128, 20, 6, PANEL);
            g.pose().pushPose();
            g.pose().scale(0.8F, 0.8F, 1);
            g.drawString(mc.font, m.name(), Math.round((x + 4) / 0.8F), Math.round(y / 0.8F), 0xFFE6EEF8, true);
            String lv = "LV " + m.level();
            g.drawString(mc.font, lv, Math.round((x + 116 - mc.font.width(lv) * 0.8F) / 0.8F), Math.round(y / 0.8F), CYAN, false);
            g.pose().popPose();
            float pct = m.hp() / Math.max(1, m.max());
            bar(g, x + 4, y + 9, 108, 5, pct, pct, healthColor(pct), false);
            y += 22;
        }
    }

    // ------------------------------------------------------------------ floor tag and zone banner

    private static Component zoneName(int zone) {
        return Component.translatable("zone.spirelink." + switch (zone) { case Floors.TOWN -> "town"; case Floors.SETTLEMENT -> "settlement"; case Floors.LABYRINTH -> "labyrinth"; case Floors.CHAMBER -> "chamber"; default -> "field"; });
    }

    private static void floorTag(GuiGraphics g, Minecraft mc, Net.Hud h) {
        if (h.floor() < 1) return;
        Theme t = Theme.of(h.floor());
        Component s = Component.translatable("hud.spirelink.floor_tag", h.floor(), Component.translatable("theme.spirelink." + t.id()), zoneName(h.zone()));
        int w = mc.font.width(s) + 20, x = W - w - 10, y = ClientState.boss != null && W < 900 ? 70 : 8;
        slant(g, x, y - 2, w, 13, 4, PANEL);
        g.fill(x + 3, y + 9, x + w - 2, y + 10, 0xFF000000 | t.color());
        g.drawString(mc.font, s, x + 10, y + 1, Floors.safe(h.zone()) ? 0xFF9FF0C0 : 0xFFE6EEF8, true);
    }

    /** One line telling you what to do next on this floor, with an arrow pointing the way and the distance. */
    private static void objective(GuiGraphics g, Minecraft mc, Net.Hud h, float pt) {
        int f = h.floor();
        if (f < 1 || mc.player == null) return;
        int lock = Floors.lockLevel(f);
        boolean cleared = ClientState.cleared(f);
        net.minecraft.world.phys.Vec3 target = null;
        Component text;
        if (cleared) {
            text = Component.translatable(f >= Floors.MAX ? "objective.spirelink.sealed" : "objective.spirelink.gate");
            if (f < Floors.MAX) target = Floors.gate(f);
        } else if (h.level() < lock) {
            text = Component.translatable("objective.spirelink.level", lock, h.level());
        } else if (h.zone() == Floors.CHAMBER) {
            text = Component.translatable("objective.spirelink.defeat");
        } else if (h.zone() == Floors.LABYRINTH) {
            text = Component.translatable("objective.spirelink.chamber");
            target = Floors.chamber(f);
        } else {
            text = Component.translatable("objective.spirelink.labyrinth");
            target = Floors.labyrinthEntrance(f);
        }
        int y = (ClientState.boss != null && W < 900 ? 70 : 8) + 16;
        int w = mc.font.width(text) + (target != null ? 46 : 14);
        int x = W - w - 10;
        slant(g, x, y - 2, w, 13, 4, 0x90101620);
        g.drawString(mc.font, text, x + 8, y + 1, h.level() < lock && !cleared ? 0xFFFFB07A : 0xFFE6EEF8, true);
        if (target != null) {
            double dx = target.x - mc.player.getX(), dz = target.z - mc.player.getZ();
            int dist = (int) Math.round(Math.hypot(dx, dz));
            float ang = (float) (Math.atan2(dz, dx) * 180 / Math.PI) - 90 - mc.player.getViewYRot(pt);
            int ax = x + w - 30, ay = y + 4;
            g.pose().pushPose();
            g.pose().translate(ax, ay, 0);
            g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(ang + 180));
            for (int i = 0; i < 5; i++) g.fill(-i, -3 + i, i + 1, -2 + i, CYAN);
            g.fill(-1, 1, 2, 5, CYAN);
            g.pose().popPose();
            String d = dist + "m";
            g.drawString(mc.font, d, ax + 7, y + 1, 0xFF9AA8BC, false);
        }
    }

    /** Point balance under the plate, with "+N P" tickers floating up when a boss pays out. */
    private static void points(GuiGraphics g, Minecraft mc, Net.Hud h) {
        int x = 10, y = 42 + (h.party().isEmpty() ? 0 : h.party().size() * 14 + 4);
        String s = String.format("%,d P", h.points());
        int w = mc.font.width(s) + 22;
        slant(g, x, y, w, 12, 3, 0x90101620);
        g.fill(x + 6, y + 3, x + 12, y + 9, 0xFFFFC94A);
        g.fill(x + 7, y + 4, x + 11, y + 8, 0xFFFFE9A0);
        g.drawString(mc.font, s, x + 16, y + 2, 0xFFFFE08A, true);
        long now = ClientState.now();
        int i = 0;
        for (long[] gn : ClientState.gains) {
            long age = now - gn[1];
            if (age > 2600) continue;
            float t = age / 2600F;
            int a = Math.round(255 * (1 - t * t));
            if (a < 8) continue;
            g.drawString(mc.font, "+" + gn[0] + " P", x + w + 6, y + 2 - Math.round(t * 18) - i * 10, (a << 24) | 0xFFD84A, true);
            i++;
        }
    }

    private static void banner(GuiGraphics g, Minecraft mc, Net.Hud h, float pt) {
        float t = ClientState.now() - ClientState.bannerStart + pt;
        if (t > 70 || h.floor() < 1) return;
        float a = t < 10 ? t / 10 : t > 50 ? 1 - (t - 50) / 20 : 1;
        int alpha = Math.round(255 * Mth.clamp(a, 0, 1));
        if (alpha < 6) return;
        Theme th = Theme.of(h.floor());
        int cx = W / 2, y = H / 4;
        float slide = (1 - Mth.clamp(t / 12, 0, 1)) * 30;
        Component title = Component.translatable("hud.spirelink.banner_floor", h.floor(), Component.translatable("theme.spirelink." + th.id()));
        Component sub = zoneName(h.zone()).copy().append(h.zone() == Floors.TOWN ? Component.translatable("hud.spirelink.safe") : h.zone() == Floors.SETTLEMENT ? Component.translatable("hud.spirelink.build") : Component.empty());
        g.pose().pushPose();
        g.pose().translate(cx, y, 0);
        g.pose().scale(1.6F, 1.6F, 1);
        int tw = mc.font.width(title);
        g.drawString(mc.font, title, Math.round(-tw / 2F - slide), 0, (alpha << 24) | 0xF4F8FF, true);
        g.pose().popPose();
        int lineW = Math.round(140 * Mth.clamp(t / 14, 0, 1));
        g.fill(cx - lineW, y + 17, cx + lineW, y + 18, (alpha << 24) | (th.color() & 0xFFFFFF));
        int sw = mc.font.width(sub);
        g.drawString(mc.font, sub, cx - sw / 2 + Math.round(slide), y + 22, (alpha << 24) | (Floors.safe(h.zone()) ? 0x9FF0C0 : 0xCFD8E6), true);
    }

    // ------------------------------------------------------------------ guardian bar

    private static final int[] STACK = {0xFF6FE07A, 0xFFF2D45C, 0xFFF29A4C, 0xFFF0505A};

    private static void boss(GuiGraphics g, Minecraft mc, float pt) {
        Net.Boss b = ClientState.boss;
        if (b == null || ClientState.now() - ClientState.bossSeen > 60) return;
        Entity e = mc.level == null ? null : mc.level.getEntity(b.entityId());
        Component name = e != null ? e.getDisplayName() : Component.translatable("entity.spirelink.kaos");
        int w = Math.min(320, W - 2 * 215), y = 30;
        if (w < 200) { w = Math.min(320, W - 40); y = 76; } // not enough room beside the link plate: sit under it
        int x = W / 2 - w / 2;
        float pct = Mth.clamp(b.hp() / Math.max(1, b.max()), 0, 1);
        // four stacks: the current one fills the bar, the rest wait as pips
        int stacks = 4;
        float per = 1F / stacks;
        int current = Math.min(stacks - 1, (int) Math.floor((1 - pct) / per + 1e-4));
        float inStack = Mth.clamp((pct - (stacks - 1 - current) * per) / per, 0, 1);
        slant(g, x - 8, y - 14, w + 20, 32, 8, PANEL);
        g.drawString(mc.font, name, x, y - 11, 0xFFF4F8FF, true);
        Component fl = Component.translatable("hud.spirelink.boss_floor", b.floor());
        g.drawString(mc.font, fl, x + w - mc.font.width(fl), y - 11, 0xFF9AA8BC, false);
        int nextColor = current + 1 < stacks ? (STACK[current + 1] & 0x00FFFFFF) | 0xC0000000 : 0xE0060A10;
        slant(g, x - 1, y - 1, w + 2, 10, 4, PANEL_EDGE);
        slant(g, x, y, w, 8, 4, nextColor);
        slant(g, x, y, Math.round(w * inStack), 8, 4, STACK[current]);
        slant(g, x, y, Math.round(w * inStack), 2, 1, 0x40FFFFFF);
        for (int i = 0; i < stacks; i++) {
            int px = x + i * 12, py = y + 11;
            boolean left = i >= current;
            g.fill(px, py, px + 9, py + 3, left ? STACK[i] : 0x60303844);
        }
        if (!b.warning().isEmpty() && (ClientState.now() / 4) % 3 != 0) {
            Component w2 = Component.translatable(b.warning());
            int ww = mc.font.width(w2);
            slant(g, W / 2 - ww / 2 - 8, y + 18, ww + 16, 12, 4, 0xC0601018);
            g.drawString(mc.font, w2, W / 2 - ww / 2, y + 20, 0xFFFF6070, true);
        }
    }

    // ------------------------------------------------------------------ sword skills

    private static void skills(GuiGraphics g, Minecraft mc, Net.Hud h, float pt) {
        if (h.weaponClass().isEmpty()) return;
        WeaponClass wc = WeaponClass.byId(h.weaponClass());
        int color = wc == null ? 0xFF8FE3FF : 0xFF000000 | wc.color;
        int x = Math.max(6, W / 2 - 91 - 3 * 50 - 12), y = H - 26;
        if (x + 150 > W / 2 - 91) y = H - 50; // narrow screen: lift the chips above the hotbar
        for (int i = 0; i < 3; i++) {
            String id = h.slots()[i];
            int cx = x + i * 50;
            boolean charging = h.chargeSlot() == i;
            slant(g, cx, y, 46, 20, 5, PANEL);
            if (charging) {
                float pulse = 0.5F + 0.5F * Mth.sin((ClientState.now() + pt) * 1.4F);
                int a = Math.round(120 + 120 * pulse);
                slant(g, cx - 1, y - 1, 48, 22, 5, (a << 24) | (color & 0xFFFFFF));
                slant(g, cx + 1, y + 1, 44, 18, 5, 0xE0101620);
                float over = ClientState.overcharge(mc.player.getMainHandItem(), pt);
                int fillW = Math.round(44 * over);
                if (fillW > 0) slant(g, cx + 1, y + 16, fillW, 3, 1, 0xFF000000 | (color & 0xFFFFFF));
                String m = String.format("x%.1f", 1 + 2 * over);
                g.drawString(mc.font, m, cx + 23 - mc.font.width(m) / 2, y - 11, over >= 0.99F ? 0xFFFFFFFF : 0xFF000000 | (color & 0xFFFFFF), true);
            }
            if (h.cd()[i] > 0) slant(g, cx, y + 20 - Math.round(20 * h.cd()[i] / 100F), 46, Math.round(20 * h.cd()[i] / 100F), 2, 0x90505A68);
            g.drawString(mc.font, SKILL_KEYS[i], cx + 8, y + 6, id.isEmpty() ? 0xFF555C68 : h.cd()[i] > 0 ? 0xFF8A93A0 : color, true);
            if (!id.isEmpty()) {
                g.pose().pushPose();
                g.pose().scale(0.6F, 0.6F, 1);
                Component n = Component.translatable("skill.spirelink." + id);
                String s = mc.font.substrByWidth(n, 52).getString();
                g.drawString(mc.font, s, Math.round((cx + 18) / 0.6F), Math.round((y + 7) / 0.6F), 0xFFE6EEF8, false);
                g.pose().popPose();
            }
        }
        if (h.freeze() > 0) {
            Component d = Component.translatable("hud.spirelink.delay");
            g.drawString(mc.font, d, x + 75 - mc.font.width(d) / 2, y - 11, 0xFFFF9A6A, true);
        }
    }

    // ------------------------------------------------------------------ link transitions

    private static void transitions(GuiGraphics g, Minecraft mc, float pt) {
        float lt = ClientState.now() - ClientState.loadingSeen + pt;
        if (lt < 12) {
            g.fill(0, 0, W, H, 0xF0060A12);
            float spin = (ClientState.now() + pt) * 0.15F;
            for (int i = 0; i < 3; i++) {
                int r = 30 + i * 16;
                for (int k = 0; k < 24; k++) {
                    if ((k + i) % 4 == 0) continue;
                    float a = spin * (i % 2 == 0 ? 1 : -1) + k * Mth.TWO_PI / 24;
                    int px = W / 2 + Math.round(Mth.cos(a) * r), py = H / 2 - 10 + Math.round(Mth.sin(a) * r);
                    g.fill(px - 1, py - 1, px + 2, py + 2, 0xFF8FE3FF);
                }
            }
            Component s = Component.translatable("hud.spirelink.linking", ClientState.loadingFloor, Math.round(ClientState.loadingProgress * 100));
            g.drawCenteredString(mc.font, s, W / 2, H / 2 + 60, 0xFFE6F6FF);
        }
        float ft = ClientState.now() - ClientState.flashStart + pt;
        if (ft >= 0 && ft < 24) {
            float a = ft < 4 ? ft / 4 : 1 - (ft - 4) / 20;
            int alpha = Math.round(235 * Mth.clamp(a, 0, 1));
            g.fill(0, 0, W, H, (alpha << 24) | 0xF4FBFF);
            int r = Math.round(ft * 22);
            for (int k = 0; k < 64; k++) {
                float ang = k * Mth.TWO_PI / 64;
                int px = W / 2 + Math.round(Mth.cos(ang) * r), py = H / 2 + Math.round(Mth.sin(ang) * r);
                g.fill(px - 2, py - 2, px + 2, py + 2, (Math.min(255, alpha + 20) << 24) | 0x5FC8FF);
            }
        }
    }
}
