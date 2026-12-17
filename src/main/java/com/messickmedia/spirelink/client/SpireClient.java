package com.messickmedia.spirelink.client;

import com.messickmedia.spirelink.SpireLink;
import com.messickmedia.spirelink.combat.WeaponClass;
import com.messickmedia.spirelink.item.SpireWeapon;
import com.messickmedia.spirelink.net.Net;
import com.messickmedia.spirelink.registry.ModRegistries;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Quaternionf;
import org.lwjgl.glfw.GLFW;

/** Client wiring: keys, HUD, renderers, weapon models, the menu gesture, rolls and the world effects. */
@Mod(value = SpireLink.MODID, dist = Dist.CLIENT)
public class SpireClient {
    private static final String CAT = "key.categories.spirelink";
    public static final KeyMapping SKILL1 = key("skill1", GLFW.GLFW_KEY_R);
    public static final KeyMapping SKILL2 = key("skill2", GLFW.GLFW_KEY_G);
    public static final KeyMapping SKILL3 = key("skill3", GLFW.GLFW_KEY_V);
    public static final KeyMapping MENU = key("menu", GLFW.GLFW_KEY_M);
    public static final KeyMapping ROLL = key("roll", GLFW.GLFW_KEY_LEFT_ALT);

    private static final boolean[] skillDown = new boolean[3];
    private static boolean useWasDown;
    private static int menuOpenAt = -1;

    private static KeyMapping key(String name, int code) {
        return new KeyMapping("key.spirelink." + name, InputConstants.Type.KEYSYM, code, CAT);
    }

    public SpireClient(IEventBus modBus, ModContainer container) {
        modBus.addListener(SpireClient::keys);
        modBus.addListener(SpireClient::renderers);
        modBus.addListener(SpireClient::layers);
        modBus.addListener(SpireClient::hud);
        NeoForge.EVENT_BUS.addListener(SpireClient::tick);
        NeoForge.EVENT_BUS.addListener(FxClient::render);
        NeoForge.EVENT_BUS.addListener(SpireClient::hideVanilla);
        NeoForge.EVENT_BUS.addListener(SpireClient::rollPre);
        NeoForge.EVENT_BUS.addListener(SpireClient::rollPost);
        NeoForge.EVENT_BUS.addListener(SpireClient::camera);
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> { FxClient.clear(); ClientState.clear(); });

        SpireWeapon.RENDERER = WeaponRenderer::provider;
        Net.Sink.hud = ClientState::accept;
        Net.Sink.boss = ClientState::accept;
        Net.Sink.fx = FxClient::handle;
        Net.Sink.gesture = Gesture::accept;
        Net.Sink.screen = ClientState::screen;
        Net.Sink.roll = ClientState::roll;
        Net.Sink.shop = s -> net.minecraft.client.Minecraft.getInstance().setScreen(new ShopScreen(s, net.minecraft.client.Minecraft.getInstance().screen instanceof ShopScreen));
        Net.Sink.gain = ClientState::gain;
    }

    static void keys(RegisterKeyMappingsEvent e) {
        for (KeyMapping k : new KeyMapping[]{SKILL1, SKILL2, SKILL3, MENU, ROLL}) e.register(k);
    }

    static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(ModRegistries.KAOS.get(), KaosRenderer::new);
        e.registerEntityRenderer(ModRegistries.FOLK.get(), FolkRenderer::new);
        e.registerEntityRenderer(ModRegistries.RHAZUL.get(), RhazulRenderer::new);
        for (com.messickmedia.spirelink.entity.BeastKind k : com.messickmedia.spirelink.entity.BeastKind.values())
            e.registerEntityRenderer(ModRegistries.beast(k), ctx -> new BeastRenderer(ctx, k));
        FiendRenderers.register(e);
    }

    static void layers(EntityRenderersEvent.RegisterLayerDefinitions e) {
        e.registerLayerDefinition(KaosModel.LAYER, KaosParts::create);
        e.registerLayerDefinition(FolkModel.LAYER, FolkModel::create);
        e.registerLayerDefinition(RhazulModel.LAYER, RhazulParts::create);
        for (com.messickmedia.spirelink.entity.BeastKind k : com.messickmedia.spirelink.entity.BeastKind.values())
            e.registerLayerDefinition(BeastRenderer.layer(k), BeastLayers.BY_ID.get(k.base));
    }

    static void hud(RegisterGuiLayersEvent e) {
        e.registerAboveAll(SpireLink.id("hud"), Hud::render);
    }

    /** In the Spire the link plate replaces hearts, hunger, armour and the vanilla experience bar. */
    static void hideVanilla(RenderGuiLayerEvent.Pre e) {
        if (!ClientState.inSpire()) return;
        var n = e.getName();
        if (n.equals(VanillaGuiLayers.PLAYER_HEALTH) || n.equals(VanillaGuiLayers.FOOD_LEVEL) || n.equals(VanillaGuiLayers.ARMOR_LEVEL)
                || n.equals(VanillaGuiLayers.EXPERIENCE_BAR) || n.equals(VanillaGuiLayers.EXPERIENCE_LEVEL) || n.equals(VanillaGuiLayers.BOSS_OVERLAY)) e.setCanceled(true);
    }

    static void tick(ClientTickEvent.Post e) {
        FxClient.tick();
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if (menuOpenAt >= 0 && mc.player.tickCount >= menuOpenAt) {
            menuOpenAt = -1;
            if (mc.screen == null) mc.setScreen(new LinkMenuScreen(true));
        }
        if (mc.screen != null) {
            useWasDown = false;
            for (int i = 0; i < 3; i++) if (skillDown[i]) { skillDown[i] = false; PacketDistributor.sendToServer(new Net.Key(10 + i)); }
            return;
        }
        // sword skills: press to start gathering, hold to build power (up to 30 s), release to strike
        KeyMapping[] sk = {SKILL1, SKILL2, SKILL3};
        for (int i = 0; i < 3; i++) {
            while (sk[i].consumeClick()) { }
            boolean held = sk[i].isDown();
            if (held && !skillDown[i]) PacketDistributor.sendToServer(new Net.Key(i));
            if (!held && skillDown[i]) PacketDistributor.sendToServer(new Net.Key(10 + i));
            skillDown[i] = held;
        }
        while (MENU.consumeClick()) openMenu(mc);
        while (ROLL.consumeClick()) {
            var in = mc.player.input;
            int dir;
            if (Math.abs(in.forwardImpulse) >= Math.abs(in.leftImpulse) && in.forwardImpulse != 0) dir = in.forwardImpulse > 0 ? 0 : 1;
            else if (in.leftImpulse != 0) dir = in.leftImpulse > 0 ? 2 : 3;
            else dir = 1; // no direction: a back-step
            PacketDistributor.sendToServer(new Net.Key(6 + dir));
        }
        // right-click with a weapon in hand opens a parry window
        boolean down = mc.options.keyUse.isDown();
        if (down && !useWasDown && WeaponClass.of(mc.player.getMainHandItem()) != null) PacketDistributor.sendToServer(new Net.Key(5));
        useWasDown = down;
    }

    /** Third person: raise two fingers, swipe, the panel unfolds, then the menu opens. First person: open at once. */
    private static void openMenu(Minecraft mc) {
        PacketDistributor.sendToServer(new Net.Key(3));
        Gesture.start(mc.player.getId());
        if (mc.options.getCameraType().isFirstPerson()) mc.setScreen(new LinkMenuScreen(false));
        else menuOpenAt = mc.player.tickCount + Gesture.SWIPE;
    }

    // ------------------------------------------------------------------ rolls

    static void rollPre(RenderPlayerEvent.Pre e) {
        Player p = e.getEntity();
        float t = ClientState.rollProgress(p.getId(), e.getPartialTick());
        PoseStack ps = e.getPoseStack();
        ps.pushPose();
        if (t < 0) return;
        Float yaw = ClientState.rolls.get(p.getId());
        if (yaw == null) return;
        float dx = -Mth.sin(yaw), dz = Mth.cos(yaw);
        float angle = t * Mth.TWO_PI;
        ps.translate(0, 0.55, 0);
        ps.mulPose(new Quaternionf().rotateAxis(angle, dz, 0, -dx));
        ps.translate(0, -0.55, 0);
        ps.scale(1, 1 - 0.25F * Mth.sin(t * Mth.PI), 1);
    }

    static void rollPost(RenderPlayerEvent.Post e) {
        e.getPoseStack().popPose();
    }

    /** First person: the view dips and tilts through a roll instead of spinning. */
    static void camera(ViewportEvent.ComputeCameraAngles e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !mc.options.getCameraType().isFirstPerson()) return;
        float t = ClientState.rollProgress(mc.player.getId(), (float) e.getPartialTick());
        if (t < 0) return;
        float s = Mth.sin(t * Mth.PI);
        e.setPitch(e.getPitch() + 22 * s);
        e.setRoll(e.getRoll() + 9 * s);
    }
}
