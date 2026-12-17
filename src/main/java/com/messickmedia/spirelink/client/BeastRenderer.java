package com.messickmedia.spirelink.client;

import com.messickmedia.spirelink.SpireLink;
import com.messickmedia.spirelink.entity.Beast;
import com.messickmedia.spirelink.entity.BeastKind;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** Renders a beast with its painted hide and a full-bright glow layer (eyes, markings, cores). */
public class BeastRenderer extends MobRenderer<Beast, BeastModel> {
    private final BeastKind kind;
    private final ResourceLocation texture;

    public static ModelLayerLocation layer(BeastKind k) {
        return new ModelLayerLocation(SpireLink.id("beast_" + k.id), "main");
    }

    public BeastRenderer(EntityRendererProvider.Context ctx, BeastKind kind) {
        super(ctx, new BeastModel(ctx.bakeLayer(layer(kind)), kind), Math.min(2.4F, 0.25F + 0.4F * kind.scale));
        this.kind = kind;
        this.texture = SpireLink.id("textures/entity/beast/" + kind.id + ".png");
        addLayer(new Glow(this, SpireLink.id("textures/entity/beast/" + kind.id + "_glow.png")));
    }

    @Override public ResourceLocation getTextureLocation(Beast e) { return texture; }

    @Override
    protected void scale(Beast e, PoseStack ps, float pt) {
        ps.scale(kind.scale, kind.scale, kind.scale);
    }

    static final class Glow extends RenderLayer<Beast, BeastModel> {
        private final RenderType type;
        Glow(RenderLayerParent<Beast, BeastModel> p, ResourceLocation tex) { super(p); type = RenderType.eyes(tex); }

        @Override
        public void render(PoseStack ps, MultiBufferSource buf, int light, Beast e, float a, float b, float pt, float age, float y, float x) {
            if (e.isInvisible()) return;
            getParentModel().renderToBuffer(ps, buf.getBuffer(type), 0xF00000, OverlayTexture.NO_OVERLAY, -1);
        }
    }
}
