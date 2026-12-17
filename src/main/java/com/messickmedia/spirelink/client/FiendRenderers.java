package com.messickmedia.spirelink.client;

import com.messickmedia.spirelink.SpireLink;
import com.messickmedia.spirelink.entity.Fiends;
import com.messickmedia.spirelink.registry.ModRegistries;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.CreeperModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PhantomModel;
import net.minecraft.client.model.RavagerModel;
import net.minecraft.client.model.SkeletonModel;
import net.minecraft.client.model.SpiderModel;
import net.minecraft.client.model.WitchModel;
import net.minecraft.client.model.ZombieModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Fiends keep the exact vanilla model of the creature they came from; only the hide and the glowing eyes are new. */
public final class FiendRenderers {
    private FiendRenderers() {}

    static ResourceLocation tex(String n) { return SpireLink.id("textures/entity/fiend/" + n + ".png"); }
    static ResourceLocation eyes(String n) { return SpireLink.id("textures/entity/fiend/" + n + "_eyes.png"); }

    static class GlowEyes<T extends Entity, M extends EntityModel<T>> extends EyesLayer<T, M> {
        private final RenderType type;
        GlowEyes(RenderLayerParent<T, M> parent, ResourceLocation t) { super(parent); type = RenderType.eyes(t); }
        @Override public RenderType renderType() { return type; }
    }

    static class Humanoid<T extends Mob, M extends HumanoidModel<T>> extends HumanoidMobRenderer<T, M> {
        private final ResourceLocation texture;
        Humanoid(EntityRendererProvider.Context ctx, M model, float shadow, String name) {
            super(ctx, model, shadow);
            texture = tex(name);
            addLayer(new GlowEyes<>(this, eyes(name)));
        }
        @Override public ResourceLocation getTextureLocation(T e) { return texture; }
    }

    static class Simple<T extends Mob, M extends EntityModel<T>> extends MobRenderer<T, M> {
        private final ResourceLocation texture;
        Simple(EntityRendererProvider.Context ctx, M model, float shadow, String name) {
            super(ctx, model, shadow);
            texture = tex(name);
            addLayer(new GlowEyes<>(this, eyes(name)));
        }
        @Override public ResourceLocation getTextureLocation(T e) { return texture; }
    }

    static class Fuse extends Simple<Fiends.EmberFuse, CreeperModel<Fiends.EmberFuse>> {
        Fuse(EntityRendererProvider.Context ctx) { super(ctx, new CreeperModel<>(ctx.bakeLayer(ModelLayers.CREEPER)), 0.5F, "ember_fuse"); }
        @Override protected void scale(Fiends.EmberFuse e, PoseStack ps, float pt) {
            float f = e.getSwelling(pt);
            float wobble = 1.0F + Mth.sin(f * 100.0F) * f * 0.01F;
            f = Mth.clamp(f, 0, 1); f *= f; f *= f;
            ps.scale((1 + f * 0.4F) * wobble, (1 + f * 0.1F) / wobble, (1 + f * 0.4F) * wobble);
        }
        @Override protected float getWhiteOverlayProgress(Fiends.EmberFuse e, float pt) {
            float f = e.getSwelling(pt);
            return (int) (f * 10.0F) % 2 == 0 ? 0.0F : Mth.clamp(f, 0.5F, 1.0F);
        }
    }

    static class Wraith extends Simple<Fiends.DuskWraith, PhantomModel<Fiends.DuskWraith>> {
        Wraith(EntityRendererProvider.Context ctx) { super(ctx, new PhantomModel<>(ctx.bakeLayer(ModelLayers.PHANTOM)), 0.75F, "dusk_wraith"); }
        @Override protected void scale(Fiends.DuskWraith e, PoseStack ps, float pt) { ps.translate(0.0F, 1.3125F, 0.1875F); }
    }

    /** The vanilla ravager model is typed to Ravager itself, so this one renderer is registered through a raw type. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void registerRavager(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer((net.minecraft.world.entity.EntityType) ModRegistries.TOLLING_RAVAGER.get(),
                (net.minecraft.client.renderer.entity.EntityRendererProvider) ctx -> new Simple<net.minecraft.world.entity.monster.Ravager, RavagerModel>(ctx,
                        new RavagerModel(ctx.bakeLayer(ModelLayers.RAVAGER)), 1.2F, "tolling_ravager"));
    }

    public static void register(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(ModRegistries.HOLLOW_GHOUL.get(), ctx -> new Humanoid<Fiends.HollowGhoul, ZombieModel<Fiends.HollowGhoul>>(ctx, new ZombieModel<>(ctx.bakeLayer(ModelLayers.ZOMBIE)), 0.5F, "hollow_ghoul"));
        e.registerEntityRenderer(ModRegistries.GRAVE_CALLER.get(), ctx -> new Humanoid<Fiends.GraveCaller, ZombieModel<Fiends.GraveCaller>>(ctx, new ZombieModel<>(ctx.bakeLayer(ModelLayers.ZOMBIE)), 0.6F, "grave_caller"));
        e.registerEntityRenderer(ModRegistries.SILK_STALKER.get(), ctx -> new Simple<Fiends.SilkStalker, SpiderModel<Fiends.SilkStalker>>(ctx, new SpiderModel<>(ctx.bakeLayer(ModelLayers.SPIDER)), 0.9F, "silk_stalker"));
        e.registerEntityRenderer(ModRegistries.HOLLOW_ARCHER.get(), ctx -> new Humanoid<Fiends.HollowArcher, SkeletonModel<Fiends.HollowArcher>>(ctx, new SkeletonModel<>(ctx.bakeLayer(ModelLayers.STRAY)), 0.6F, "hollow_archer"));
        e.registerEntityRenderer(ModRegistries.EMBER_FUSE.get(), Fuse::new);
        e.registerEntityRenderer(ModRegistries.DUSK_WRAITH.get(), Wraith::new);
        e.registerEntityRenderer(ModRegistries.HEX_VESSEL.get(), ctx -> new Simple<Fiends.HexVessel, WitchModel<Fiends.HexVessel>>(ctx, new WitchModel<>(ctx.bakeLayer(ModelLayers.WITCH)), 0.6F, "hex_vessel"));
        registerRavager(e);
    }
}
