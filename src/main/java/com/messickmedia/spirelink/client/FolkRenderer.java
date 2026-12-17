package com.messickmedia.spirelink.client;

import com.messickmedia.spirelink.SpireLink;
import com.messickmedia.spirelink.entity.Folk;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public class FolkRenderer extends MobRenderer<Folk, FolkModel> {
    private static final ResourceLocation[] TEX = new ResourceLocation[Folk.VARIANTS];
    private static final ResourceLocation MERCHANT = SpireLink.id("textures/entity/folk/merchant.png");
    private static final ResourceLocation GUARD = SpireLink.id("textures/entity/folk/guard.png");
    static {
        for (int i = 0; i < TEX.length; i++) TEX[i] = SpireLink.id("textures/entity/folk/folk_" + i + ".png");
    }

    public FolkRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new FolkModel(ctx.bakeLayer(FolkModel.LAYER)), 0.45F);
    }

    @Override
    public ResourceLocation getTextureLocation(Folk e) {
        return e.role() == Folk.MERCHANT ? MERCHANT : e.role() == Folk.GUARD ? GUARD : TEX[Math.floorMod(e.variant(), TEX.length)];
    }
}
