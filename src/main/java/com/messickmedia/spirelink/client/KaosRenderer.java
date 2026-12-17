package com.messickmedia.spirelink.client;

import com.messickmedia.spirelink.SpireLink;
import com.messickmedia.spirelink.entity.Kaos;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Kaos at 1.6x scale, dressed in the floor's armour, with soul-fire that burns brighter once he is enraged. */
public class KaosRenderer extends MobRenderer<Kaos, KaosModel> {
    public KaosRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new KaosModel(ctx.bakeLayer(KaosModel.LAYER)), 1.4F);
        addLayer(new SoulFire(this));
    }

    static ResourceLocation tex(Kaos k) {
        return SpireLink.id("textures/entity/kaos_" + k.theme().id() + ".png");
    }

    @Override
    public ResourceLocation getTextureLocation(Kaos k) {
        return tex(k);
    }

    @Override
    protected void scale(Kaos k, PoseStack ps, float partial) {
        ps.scale(1.6F, 1.6F, 1.6F);
    }

    @Override
    public void render(Kaos k, float yaw, float partial, PoseStack ps, MultiBufferSource buf, int light) {
        getModel().theme(k.theme().id());
        super.render(k, yaw, partial, ps, buf, light);
    }

    @Override
    protected RenderType getRenderType(Kaos k, boolean visible, boolean translucent, boolean glowing) {
        return RenderType.entityCutoutNoCull(tex(k));
    }

    static final class SoulFire extends RenderLayer<Kaos, KaosModel> {
        SoulFire(RenderLayerParent<Kaos, KaosModel> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack ps, MultiBufferSource buf, int light, Kaos k, float limbSwing, float limbSwingAmount, float partial, float age, float netHeadYaw, float headPitch) {
            ResourceLocation glow = SpireLink.id("textures/entity/kaos_" + k.theme().id() + "_glow.png");
            float pulse = k.enraged() ? 0.75F + 0.25F * Mth.sin(age * 0.5F) : 0.85F + 0.15F * Mth.sin(age * 0.12F);
            int c = Math.round(255 * pulse);
            getParentModel().renderToBuffer(ps, buf.getBuffer(RenderType.eyes(glow)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    0xFF000000 | (c << 16) | (c << 8) | c);
        }
    }
}
