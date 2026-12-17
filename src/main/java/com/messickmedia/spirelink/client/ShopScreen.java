package com.messickmedia.spirelink.client;

import com.messickmedia.spirelink.net.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/** A village merchant's stall: two columns of wares with point prices, your balance, click to buy. */
public class ShopScreen extends Screen {
    private static final int PW = 312, PH = 222, ROW = 22, COLS = 2;
    private static final int CYAN = 0xFF8FE3FF, GOLD = 0xFFFFD45A;
    private final Net.Shop shop;
    private float s = 1;
    private final long opened;

    public ShopScreen(Net.Shop shop, boolean refresh) {
        super(Component.translatable("shop.spirelink.title"));
        this.shop = shop;
        this.opened = refresh ? 0 : System.currentTimeMillis();
    }

    @Override
    protected void init() {
        s = Math.max(0.4F, Math.min(1.25F, Math.min((width - 12) / (float) (PW + 16), (height - 12) / (float) (PH + 16))));
    }

    private int px() { return Math.round((width / s - PW) / 2); }
    private int py() { return Math.round((height / s - PH) / 2); }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        renderTransparentBackground(g);
        float mx = mouseX / s, my = mouseY / s;
        float open = Math.min(1, (System.currentTimeMillis() - opened) / 160F);
        g.pose().pushPose();
        g.pose().scale(s, s, 1);
        int x0 = px(), y0 = py(), ph = Math.round(PH * open);
        g.fill(x0, y0, x0 + PW, y0 + ph, 0xE60B111C);
        g.fill(x0, y0, x0 + PW, y0 + 1, CYAN);
        g.fill(x0, y0 + ph - 1, x0 + PW, y0 + ph, 0x808FE3FF);
        if (open >= 1) {
            g.drawString(font, Component.translatable(shop.merchant(), shop.floor()), x0 + 12, y0 + 8, 0xFFF4F8FF, true);
            String bal = String.format("%,d P", shop.points());
            int bw = font.width(bal);
            g.fill(x0 + PW - bw - 30, y0 + 6, x0 + PW - 10, y0 + 18, 0x60201A08);
            g.fill(x0 + PW - bw - 25, y0 + 9, x0 + PW - bw - 19, y0 + 15, GOLD);
            g.drawString(font, bal, x0 + PW - bw - 14, y0 + 8, 0xFFFFE08A, true);
            g.fill(x0 + 12, y0 + 21, x0 + PW - 12, y0 + 22, 0x408FE3FF);
            ItemStack hover = ItemStack.EMPTY;
            int colW = (PW - 30) / COLS;
            for (int i = 0; i < shop.items().size(); i++) {
                int cx = x0 + 12 + (i % COLS) * (colW + 6), cy = y0 + 28 + (i / COLS) * ROW;
                ItemStack it = shop.items().get(i);
                int price = shop.prices().get(i);
                boolean afford = shop.points() >= price || (minecraft.player != null && minecraft.player.getAbilities().instabuild);
                boolean over = mx >= cx && mx < cx + colW && my >= cy && my < cy + ROW - 2;
                g.fill(cx, cy, cx + colW, cy + ROW - 2, over ? 0x408FE3FF : 0x26FFFFFF);
                if (over) { g.fill(cx, cy, cx + 1, cy + ROW - 2, CYAN); hover = it; }
                g.renderItem(it, cx + 2, cy + 2);
                g.renderItemDecorations(font, it, cx + 2, cy + 2);
                g.pose().pushPose();
                g.pose().scale(0.75F, 0.75F, 1);
                String name = font.plainSubstrByWidth(it.getHoverName().getString(), Math.round((colW - 62) / 0.75F));
                g.drawString(font, name, Math.round((cx + 21) / 0.75F), Math.round((cy + 7) / 0.75F), 0xFFE6EEF8, false);
                g.pose().popPose();
                String ps = price + " P";
                g.drawString(font, ps, cx + colW - 4 - font.width(ps), cy + 6, afford ? 0xFFFFD86A : 0xFFFF7A7A, false);
            }
            g.drawString(font, Component.translatable("shop.spirelink.hint"), x0 + 12, y0 + PH - 14, 0xFF9AA8BC, false);
            g.pose().popPose();
            if (!hover.isEmpty()) g.renderTooltip(font, hover, mouseX, mouseY);
            return;
        }
        g.pose().popPose();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        double mx = mouseX / s, my = mouseY / s;
        int x0 = px(), y0 = py(), colW = (PW - 30) / COLS;
        for (int i = 0; i < shop.items().size(); i++) {
            int cx = x0 + 12 + (i % COLS) * (colW + 6), cy = y0 + 28 + (i / COLS) * ROW;
            if (mx >= cx && mx < cx + colW && my >= cy && my < cy + ROW - 2) {
                PacketDistributor.sendToServer(new Net.Action(Net.Action.BUY, String.valueOf(i)));
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
