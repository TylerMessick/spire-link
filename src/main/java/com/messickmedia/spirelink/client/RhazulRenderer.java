package com.messickmedia.spirelink.client;

import com.messickmedia.spirelink.SpireLink;
import com.messickmedia.spirelink.entity.Rhazul;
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

/** Rhazul at 1.5x, with molten seams that throb and flare while he breathes fire or erupts. */
public class RhazulRenderer extends MobRenderer<Rhazul, RhazulModel> {
    private static final ResourceLocation TEX = SpireLink.id("textures/entity/rhazul.png");
    private static final ResourceLocation GLOW = SpireLink.id("textures/entity/rhazul_glow.png");

    public RhazulRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new RhazulModel(ctx.bakeLayer(RhazulModel.LAYER)), 2.2F);
        addLayer(new Magma(this));
    }

    @Override public ResourceLocation getTextureLocation(Rhazul r) { return TEX; }

    @Override
    protected void scale(Rhazul r, PoseStack ps, float partial) {
        ps.scale(1.5F, 1.5F, 1.5F);
    }

    static final class Magma extends RenderLayer<Rhazul, RhazulModel> {
        Magma(RenderLayerParent<Rhazul, RhazulModel> p) { super(p); }

        @Override
        public void render(PoseStack ps, MultiBufferSource buf, int light, Rhazul r, float a, float b, float pt, float age, float y, float x) {
            boolean hot = r.move() == Rhazul.BREATH || r.move() == Rhazul.ERUPT;
            float k = hot ? 0.9F + 0.1F * Mth.sin(age * 0.8F) : 0.7F + 0.2F * Mth.sin(age * 0.08F) + 0.1F * r.phase() / 3F;
            int c = Math.round(255 * Mth.clamp(k, 0, 1));
            getParentModel().renderToBuffer(ps, buf.getBuffer(RenderType.eyes(GLOW)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0xFF000000 | (c << 16) | (c << 8) | c);
        }
    }
}
