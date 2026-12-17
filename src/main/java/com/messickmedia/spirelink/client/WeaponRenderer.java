package com.messickmedia.spirelink.client;

import com.messickmedia.spirelink.SpireLink;
import com.messickmedia.spirelink.item.SpireWeapon;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import software.bernie.geckolib.animatable.client.GeoRenderProvider;
import software.bernie.geckolib.model.DefaultedItemGeoModel;
import software.bernie.geckolib.renderer.GeoItemRenderer;

/** GeckoLib renderer for a Spire weapon: its own model, texture and idle animation, plus the skill-only glow. */
public class WeaponRenderer extends GeoItemRenderer<SpireWeapon> {
    public WeaponRenderer(String id) {
        super(new DefaultedItemGeoModel<>(SpireLink.id(id)));
        addRenderLayer(new SkillGlowLayer(this));
    }

    public static GeoRenderProvider provider(SpireWeapon weapon) {
        return new GeoRenderProvider() {
            private WeaponRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getGeoItemRenderer() {
                if (renderer == null) renderer = new WeaponRenderer(weapon.spec().id());
                return renderer;
            }
        };
    }
}
