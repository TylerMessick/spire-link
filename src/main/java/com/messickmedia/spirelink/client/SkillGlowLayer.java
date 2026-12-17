package com.messickmedia.spirelink.client;

import com.messickmedia.spirelink.SpireLink;
import com.messickmedia.spirelink.item.SpireWeapon;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoItemRenderer;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

import javax.annotation.Nullable;

/** The blade's glow lines light while a sword skill gathers or runs; holding longer floods the whole blade with light. */
public class SkillGlowLayer extends GeoRenderLayer<SpireWeapon> {
    public SkillGlowLayer(GeoRenderer<SpireWeapon> renderer) {
        super(renderer);
    }

    @Override
    public void render(PoseStack poseStack, SpireWeapon animatable, BakedGeoModel bakedModel, @Nullable RenderType renderType, MultiBufferSource bufferSource,
                       @Nullable VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay) {
        if (!(getRenderer() instanceof GeoItemRenderer<?> items)) return;
        float k = ClientState.weaponGlow(items.getCurrentItemStack(), partialTick);
        if (k <= 0.02F) return;
        float over = ClientState.overcharge(items.getCurrentItemStack(), partialTick);
        if (over > 0.02F) {
            // the whole blade fills with light as the hold goes on; at 30 s every texel burns
            float pulse = 0.85F + 0.15F * (float) Math.sin((ClientState.now() + partialTick) * (0.3 + over));
            int a = Math.round(255 * Math.min(1, over * pulse));
            int full = 0xFF000000 | (a << 16) | (a << 8) | a;
            ResourceLocation body = SpireLink.id("textures/item/" + animatable.spec().id() + ".png");
            RenderType burn = RenderType.eyes(body);
            getRenderer().reRender(bakedModel, poseStack, bufferSource, animatable, burn, bufferSource.getBuffer(burn), partialTick,
                    LightTexture.FULL_BRIGHT, packedOverlay, full);
        }
        // a quick shimmer while it is fully lit
        float shimmer = k >= 1 ? 0.88F + 0.12F * (float) Math.sin((ClientState.now() + partialTick) * 1.3) : k;
        int c = Math.round(255 * shimmer);
        int colour = 0xFF000000 | (c << 16) | (c << 8) | c;
        ResourceLocation tex = SpireLink.id("textures/item/" + animatable.spec().id() + "_glowmask.png");
        RenderType glow = RenderType.eyes(tex);
        getRenderer().reRender(bakedModel, poseStack, bufferSource, animatable, glow, bufferSource.getBuffer(glow), partialTick,
                LightTexture.FULL_BRIGHT, packedOverlay, colour);
    }
}
