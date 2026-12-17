package com.messickmedia.spirelink.client;

import com.messickmedia.spirelink.combat.SkillDef;
import com.messickmedia.spirelink.combat.Skills;
import com.messickmedia.spirelink.combat.WeaponClass;
import com.messickmedia.spirelink.net.Net;
import com.messickmedia.spirelink.world.Floors;
import com.messickmedia.spirelink.world.Theme;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * The link menu: a column of round tabs and a panel beside it, opened with a two-finger swipe. It doesn't pause the
 * game or blur the world, so in third person your character stays visible holding the floating panel.
 */
public class LinkMenuScreen extends Screen {
    private static final String[] TABS = {"items", "skills", "party", "floors", "status", "unlink"};
    private static final ItemStack[] ICONS = {new ItemStack(Items.CHEST), new ItemStack(Items.IRON_SWORD), new ItemStack(Items.PLAYER_HEAD),
            new ItemStack(Items.ENDER_EYE), new ItemStack(Items.WRITABLE_BOOK), new ItemStack(Items.BARRIER)};
    private static final int CYAN = 0xFF8FE3FF;

    private int tab = 4;
    private long opened;
    private EditBox invite;
    private boolean confirmUnlink;
    private final boolean thirdPerson;
    /** The menu lays out on a virtual canvas (VW x VH) drawn at scale s, so it always fits the window. */
    private float s = 1;
    private int VW, VH;

    private void fit() {
        s = Math.min(1F, Math.min((width - 12) / 300F, (height - 12) / 210F));
        s = Math.max(0.4F, s);
        VW = Math.round(width / s);
        VH = Math.round(height / s);
    }

    public LinkMenuScreen(boolean thirdPerson) {
        super(Component.translatable("menu.spirelink.title"));
        this.thirdPerson = thirdPerson;
    }

    @Override
    protected void init() {
        fit();
        opened = ClientState.now();
        invite = new EditBox(font, panelX() + 12, panelY() + 128, 120, 16, Component.translatable("menu.spirelink.invite_hint"));
        invite.setMaxLength(16);
        invite.setVisible(tab == 2);
        addRenderableWidget(invite);
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        // no blur: a soft vignette only, so the world (and you) stay visible
        g.fillGradient(0, 0, width, height, 0x20000814, 0x60000814);
    }

    private int tabsX() {
        // third person: beside your character if there is room, otherwise centred
        int beside = VW / 2 + 34;
        return thirdPerson && beside + 34 + PW + 8 <= VW ? beside : VW / 2 - 140;
    }
    private int panelX() { return tabsX() + 34; }
    private int panelY() { return Math.max(8, VH / 2 - 92); }
    private static final int PW = 220, PH = 184;

    private float anim(float pt, float delay, float len) {
        return Mth.clamp((ClientState.now() - opened + pt - delay) / len, 0, 1);
    }

    private static void circle(GuiGraphics g, int cx, int cy, int r, int color) {
        for (int dy = -r; dy <= r; dy++) {
            int dx = (int) Math.floor(Math.sqrt(r * r - dy * dy));
            g.fill(cx - dx, cy + dy, cx + dx + 1, cy + dy + 1, color);
        }
    }

    @Override
    public void render(GuiGraphics g, int rmx, int rmy, float pt) {
        renderBackground(g, rmx, rmy, pt);
        int mx = Math.round(rmx / s), my = Math.round(rmy / s);
        g.pose().pushPose();
        g.pose().scale(s, s, 1);
        draw(g, mx, my, pt);
        g.pose().popPose();
    }

    private void draw(GuiGraphics g, int mx, int my, float pt) {
        Net.Hud h = ClientState.hud;
        int tx = tabsX(), ty = panelY() + 8;
        // round tabs drop in one after another
        for (int i = 0; i < TABS.length; i++) {
            float a = anim(pt, i * 1.2F, 5);
            if (a <= 0) continue;
            int cy = ty + i * 30 + Math.round((1 - a) * -14);
            boolean hover = Math.hypot(mx - tx, my - cy) <= 12;
            boolean sel = i == tab;
            circle(g, tx, cy, 13, sel ? 0xFFEAF8FF : 0xD0182232);
            circle(g, tx, cy, 11, sel ? 0xFF8FE3FF : hover ? 0xFF2B3E58 : 0xF0101826);
            g.renderItem(ICONS[i], tx - 8, cy - 8);
        }
        // the panel unfolds downward
        float open = anim(pt, 3, 6);
        int px = panelX(), py = panelY(), ph = Math.round(PH * open);
        if (ph > 4) {
            g.fill(px, py, px + PW, py + ph, 0xE60B111C);
            g.fill(px, py, px + PW, py + 1, CYAN);
            g.fill(px, py + ph - 1, px + PW, py + ph, 0x808FE3FF);
            g.fill(px, py, px + 1, py + ph, 0x608FE3FF);
            g.enableScissor(px, py, px + PW, py + ph);
            g.drawString(font, Component.translatable("menu.spirelink.tab." + TABS[tab]), px + 12, py + 8, 0xFFF4F8FF, true);
            g.fill(px + 12, py + 19, px + PW - 12, py + 20, 0x408FE3FF);
            if (h != null) switch (tab) {
                case 0 -> items(g);
                case 1 -> skills(g, h, mx, my);
                case 2 -> party(g, h);
                case 3 -> floors(g, h, mx, my, pt);
                case 4 -> status(g, h);
                case 5 -> unlink(g, h, mx, my);
                default -> { }
            }
            g.disableScissor();
        }
        invite.setVisible(tab == 2 && open >= 1);
        for (var r : renderables) r.render(g, mx, my, pt);
    }

    private void line(GuiGraphics g, int y, Component label, Component value) {
        g.drawString(font, label, panelX() + 14, y, 0xFF9AA8BC, false);
        g.drawString(font, value, panelX() + PW - 14 - font.width(value), y, 0xFFE6EEF8, false);
    }

    private void items(GuiGraphics g) {
        g.drawWordWrap(font, Component.translatable("menu.spirelink.items_hint"), panelX() + 14, panelY() + 30, PW - 28, 0xFFCFD8E6);
        button(g, panelX() + 14, panelY() + 70, PW - 28, Component.translatable("menu.spirelink.open_inventory"), false);
    }

    private void button(GuiGraphics g, int x, int y, int w, Component text, boolean danger) {
        g.fill(x, y, x + w, y + 18, danger ? 0xC0401018 : 0xC01B2A40);
        g.fill(x, y + 17, x + w, y + 18, danger ? 0xFFFF6070 : CYAN);
        g.drawCenteredString(font, text, x + w / 2, y + 5, 0xFFF4F8FF);
    }

    private void skills(GuiGraphics g, Net.Hud h, int mx, int my) {
        WeaponClass wc = WeaponClass.byId(h.weaponClass());
        int x = panelX() + 12, y = panelY() + 26;
        if (wc == null) {
            g.drawWordWrap(font, Component.translatable("menu.spirelink.no_weapon"), x + 2, y + 4, PW - 28, 0xFFCFD8E6);
            return;
        }
        g.drawString(font, Component.translatable("class.spirelink." + wc.id), x + 2, y, 0xFF000000 | wc.color, false);
        y += 12;
        for (SkillDef s : Skills.forClass(wc)) {
            boolean unlocked = java.util.Arrays.asList(h.unlocked()).contains(s.id());
            g.fill(x, y, x + PW - 24, y + 26, unlocked ? 0x90141E2E : 0x600A0E16);
            g.fill(x, y, x + 2, y + 26, unlocked ? 0xFF000000 | s.color() : 0xFF3A404C);
            g.drawString(font, Component.translatable("skill.spirelink." + s.id()), x + 6, y + 3, unlocked ? 0xFFF4F8FF : 0xFF6A7280, false);
            Component info = unlocked ? Component.translatable("menu.spirelink.skill_info", s.hits(), String.format("%.1f", s.power()), s.cooldown() / 20)
                    : Component.translatable("menu.spirelink.skill_locked", s.level());
            g.pose().pushPose();
            g.pose().scale(0.75F, 0.75F, 1);
            g.drawString(font, info, Math.round((x + 6) / 0.75F), Math.round((y + 15) / 0.75F), 0xFF9AA8BC, false);
            g.pose().popPose();
            if (unlocked) for (int k = 0; k < 3; k++) {
                int bx = x + PW - 24 - 3 * 15 + k * 15, by = y + 5;
                boolean in = h.slots()[k].equals(s.id());
                g.fill(bx, by, bx + 13, by + 13, in ? 0xFF000000 | s.color() : 0xC0222E42);
                g.drawCenteredString(font, new String[]{"R", "G", "V"}[k], bx + 7, by + 3, in ? 0xFF0B111C : 0xFFCFD8E6);
            }
            y += 29;
        }
    }

    private void party(GuiGraphics g, Net.Hud h) {
        int x = panelX() + 14, y = panelY() + 28;
        g.drawString(font, Component.literal(minecraft.player.getGameProfile().getName() + "  LV " + h.level()), x, y, CYAN, false);
        y += 14;
        for (Net.Member m : h.party()) {
            g.drawString(font, m.name() + "  LV " + m.level(), x, y, 0xFFE6EEF8, false);
            float pct = m.hp() / Math.max(1, m.max());
            Hud.bar(g, x + 110, y + 1, 80, 6, pct, pct, Hud.healthColor(pct), false);
            y += 13;
        }
        if (h.party().isEmpty()) g.drawString(font, Component.translatable("menu.spirelink.party_alone"), x, y, 0xFF9AA8BC, false);
        int by = panelY() + 128;
        button(g, panelX() + 140, by - 1, 66, Component.translatable("menu.spirelink.invite"), false);
        if (!h.invite().isEmpty()) {
            g.drawString(font, Component.translatable("menu.spirelink.invited_by", h.invite()), x, panelY() + 150, 0xFFFFD27A, false);
            button(g, panelX() + 14, panelY() + 162, 90, Component.translatable("menu.spirelink.accept"), false);
        }
        if (!h.party().isEmpty()) button(g, panelX() + 116, panelY() + 162, 90, Component.translatable("menu.spirelink.leave"), true);
    }

    private int floorCellX(int i) { return panelX() + 16 + (i % 5) * 38; }
    private int floorCellY(int i) { return panelY() + 28 + (i / 5) * 30; }

    private void floors(GuiGraphics g, Net.Hud h, int mx, int my, float pt) {
        for (int i = 0; i < Floors.MAX; i++) {
            int f = i + 1, x = floorCellX(i), y = floorCellY(i);
            boolean cleared = ClientState.cleared(f), reachable = f <= h.highest() && f <= h.frontier(), here = f == h.floor();
            Theme t = Theme.of(f);
            int base = cleared ? 0xE0000000 | (t.color() & 0xFFFFFF) : reachable ? 0xC0223248 : 0x900A0E16;
            if (f == h.frontier() && !cleared) base = ((ClientState.now() / 8) % 2 == 0) ? 0xF0EAF8FF : 0xC0223248;
            g.fill(x, y, x + 32, y + 24, base);
            if (here) { g.fill(x - 1, y - 1, x + 33, y, CYAN); g.fill(x - 1, y + 24, x + 33, y + 25, CYAN); }
            if (Floors.bossFloor(f)) g.fill(x + 26, y + 2, x + 30, y + 6, 0xFFFF5060);
            g.drawCenteredString(font, String.valueOf(f), x + 16, y + 4, cleared ? 0xFF0B111C : reachable ? 0xFFF4F8FF : 0xFF4A505C);
            g.pose().pushPose();
            g.pose().scale(0.6F, 0.6F, 1);
            String lv = "LV " + Floors.lockLevel(f);
            g.drawString(font, lv, Math.round((x + 16 - font.width(lv) * 0.3F) / 0.6F), Math.round((y + 15) / 0.6F), h.level() >= Floors.lockLevel(f) ? 0xFF9FF0C0 : 0xFFFF8A8A, false);
            g.pose().popPose();
        }
        g.pose().pushPose();
        g.pose().scale(0.75F, 0.75F, 1);
        g.drawString(font, Component.translatable("menu.spirelink.floors_hint2"), Math.round((panelX() + 14) / 0.75F), Math.round((panelY() + 152) / 0.75F), 0xFF9AA8BC, false);
        g.pose().popPose();
    }

    private void status(GuiGraphics g, Net.Hud h) {
        int y = panelY() + 30;
        var p = minecraft.player;
        line(g, y, Component.translatable("menu.spirelink.level"), Component.literal(String.valueOf(h.level()))); y += 13;
        line(g, y, Component.translatable("menu.spirelink.xp"), Component.literal(h.xp() + " / " + h.xpNext())); y += 13;
        line(g, y, Component.translatable("menu.spirelink.points"), Component.literal(String.format("%,d", h.points()))); y += 13;
        line(g, y, Component.translatable("menu.spirelink.hp"), Component.literal(Math.round(p.getHealth()) + " / " + Math.round(p.getMaxHealth()))); y += 13;
        line(g, y, Component.translatable("menu.spirelink.attack"), Component.literal(String.format("%.1f", p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE)))); y += 13;
        line(g, y, Component.translatable("menu.spirelink.highest"), Component.literal(String.valueOf(h.highest()))); y += 13;
        line(g, y, Component.translatable("menu.spirelink.frontier"), Component.literal(h.frontier() + " / " + Floors.MAX)); y += 13;
        line(g, y, Component.translatable("menu.spirelink.state"), Component.translatable(h.shattered() ? "status.spirelink.shattered" : h.linked() ? "status.spirelink.linked" : "status.spirelink.offline")); y += 18;
        g.drawWordWrap(font, Component.translatable("menu.spirelink.permadeath"), panelX() + 14, y, PW - 28, 0xFFFF8A8A);
    }

    private void unlink(GuiGraphics g, Net.Hud h, int mx, int my) {
        g.drawWordWrap(font, Component.translatable("menu.spirelink.unlink_hint"), panelX() + 14, panelY() + 30, PW - 28, 0xFFCFD8E6);
        button(g, panelX() + 14, panelY() + 90, PW - 28, Component.translatable(confirmUnlink ? "menu.spirelink.unlink_confirm" : "menu.spirelink.unlink"), true);
    }

    private static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @Override
    public boolean mouseClicked(double rmx, double rmy, int button) {
        double mx = rmx / s, my = rmy / s;
        int tx = tabsX(), ty = panelY() + 8;
        for (int i = 0; i < TABS.length; i++) {
            if (Math.hypot(mx - tx, my - (ty + i * 30)) <= 13) {
                tab = i;
                confirmUnlink = false;
                minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_HIT, 1.6F));
                return true;
            }
        }
        Net.Hud h = ClientState.hud;
        int px = panelX(), py = panelY();
        if (h != null) switch (tab) {
            case 0 -> { if (in(mx, my, px + 14, py + 70, PW - 28, 18)) { minecraft.setScreen(new InventoryScreen(minecraft.player)); return true; } }
            case 1 -> {
                WeaponClass wc = WeaponClass.byId(h.weaponClass());
                if (wc != null) {
                    int y = py + 38;
                    for (SkillDef s : Skills.forClass(wc)) {
                        for (int k = 0; k < 3; k++) {
                            int bx = px + 12 + PW - 24 - 3 * 15 + k * 15, by = y + 5;
                            if (in(mx, my, bx, by, 13, 13)) {
                                PacketDistributor.sendToServer(new Net.Action(Net.Action.SLOT, k + ":" + s.id()));
                                return true;
                            }
                        }
                        y += 29;
                    }
                }
            }
            case 2 -> {
                if (in(mx, my, px + 140, py + 127, 66, 18) && !invite.getValue().isBlank()) {
                    PacketDistributor.sendToServer(new Net.Action(Net.Action.INVITE, invite.getValue().trim()));
                    invite.setValue("");
                    return true;
                }
                if (!h.invite().isEmpty() && in(mx, my, px + 14, py + 162, 90, 18)) { PacketDistributor.sendToServer(new Net.Action(Net.Action.ACCEPT, "")); return true; }
                if (!h.party().isEmpty() && in(mx, my, px + 116, py + 162, 90, 18)) { PacketDistributor.sendToServer(new Net.Action(Net.Action.LEAVE, "")); return true; }
            }
            case 3 -> {
                for (int i = 0; i < Floors.MAX; i++) {
                    if (in(mx, my, floorCellX(i), floorCellY(i), 32, 24)) {
                        PacketDistributor.sendToServer(new Net.Action(Net.Action.WARP, String.valueOf(i + 1)));
                        onClose();
                        return true;
                    }
                }
            }
            case 5 -> {
                if (in(mx, my, px + 14, py + 90, PW - 28, 18)) {
                    if (!confirmUnlink) confirmUnlink = true;
                    else { PacketDistributor.sendToServer(new Net.Action(Net.Action.UNLINK, "")); onClose(); }
                    return true;
                }
            }
            default -> { }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) { return super.mouseReleased(mx / s, my / s, button); }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) { return super.mouseDragged(mx / s, my / s, button, dx / s, dy / s); }

    @Override
    public void resize(net.minecraft.client.Minecraft mc, int w, int h) {
        String keep = invite == null ? "" : invite.getValue();
        super.resize(mc, w, h);
        invite.setValue(keep);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (!invite.isFocused() && SpireClient.MENU.matches(key, scan)) { onClose(); return true; }
        if (key == GLFW.GLFW_KEY_ESCAPE) { onClose(); return true; }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public void onClose() {
        if (minecraft != null && minecraft.player != null) {
            Gesture.close(minecraft.player.getId());
            PacketDistributor.sendToServer(new Net.Key(4));
        }
        super.onClose();
    }
}
