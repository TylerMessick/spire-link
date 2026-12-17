package com.messickmedia.spirelink.client;

import com.messickmedia.spirelink.entity.Beast;
import com.messickmedia.spirelink.entity.BeastKind;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;

/** One model class for every beast; the animation is procedural per rig (carried over from Jujutsu Craft's creatures). */
public class BeastModel extends HierarchicalModel<Beast> {
    private final ModelPart root;
    private final BeastKind kind;
    private final Map<String, ModelPart> parts = new HashMap<>();

    public BeastModel(ModelPart root, BeastKind kind) {
        this.root = root;
        this.kind = kind;
        for (String n : BeastLayers.PART_NAMES) {
            ModelPart p = find(root, n);
            if (p != null) parts.put(n, p);
        }
    }

    @Nullable
    private static ModelPart find(ModelPart p, String name) {
        if (p.hasChild(name)) return p.getChild(name);
        for (String n : BeastLayers.PART_NAMES) if (p.hasChild(n)) {
            ModelPart r = find(p.getChild(n), name);
            if (r != null) return r;
        }
        return null;
    }

    @Override public ModelPart root() { return root; }

    private void rot(String name, float x, float y, float z) {
        ModelPart p = parts.get(name);
        if (p == null) return;
        p.xRot += x; p.yRot += y; p.zRot += z;
    }

    private static float ease(float t) {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    @Override
    public void setupAnim(Beast e, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        root().getAllParts().forEach(ModelPart::resetPose);
        float age = ageInTicks + e.getId() * 7;
        float amt = Math.min(1, limbSwingAmount * 1.6F);
        float ph = limbSwing * 0.6662F, s = Mth.sin(ph), co = Mth.cos(ph);
        float atk = (ageInTicks - e.attackAnimStart) / 20F;
        float aw = atk >= 0 && atk < 1.2F ? ease(atk / 0.25F) * (1 - ease((atk - 0.55F) / 0.4F)) : 0;
        float strike = atk >= 0 && atk < 1.2F ? ease((atk - 0.22F) / 0.1F) * (1 - ease((atk - 0.6F) / 0.4F)) : 0;
        float yaw = netHeadYaw * Mth.DEG_TO_RAD, pitch = headPitch * Mth.DEG_TO_RAD;
        switch (kind.rig) {
            case QUADRUPED -> {
                float sw = 0.9F * amt;
                rot("leg_fl", co * sw - aw, 0, 0); rot("leg_br", co * sw, 0, 0);
                rot("leg_fr", -co * sw - aw, 0, 0); rot("leg_bl", -co * sw, 0, 0);
                rot("leg_ml", -co * sw * 0.8F, 0, 0); rot("leg_mr", co * sw * 0.8F, 0, 0);
                rot("head", pitch * 0.6F + Mth.sin(age * 0.08F) * 0.05F + s * 0.06F * amt - 0.5F * aw + 0.7F * strike, yaw * 0.7F, 0);
                rot("tail", 0.35F, Mth.sin(age * 0.15F) * 0.35F, 0);
                rot("body", -0.4F * aw + 0.25F * strike, 0, 0);
                rot("ear_l", 0, 0, -(0.15F + 0.1F * Mth.sin(age * 0.2F)));
                rot("ear_r", 0, 0, 0.15F + 0.1F * Mth.sin(age * 0.2F + 1));
                rot("spikes", 0.04F * Mth.sin(age * 0.3F), 0, 0);
                root.y -= (Math.abs(s) * 0.03F * amt + 0.25F * strike) * 16;
            }
            case BIPED -> {
                float sw = 0.8F * amt, up = -2.7F * aw + 3.4F * strike;
                rot("leg_l", co * sw, 0, 0); rot("leg_r", -co * sw, 0, 0);
                rot("arm_l", -co * sw * 0.8F + up, 0, 0.06F + 0.04F * Mth.sin(age * 0.09F));
                rot("arm_r", co * sw * 0.8F + up, 0, -0.06F - 0.04F * Mth.sin(age * 0.09F));
                rot("arm2_l", co * sw * 0.6F + up * 0.8F, 0, 0.35F);
                rot("arm2_r", -co * sw * 0.6F + up * 0.8F, 0, -0.35F);
                rot("arm_extra", 0.3F * Mth.sin(age * 0.13F), 0, 0.6F - 0.2F * Mth.sin(age * 0.2F));
                rot("body", -0.2F * aw + 0.35F * strike, 0, 0);
                float hunch = kind == BeastKind.PALE_LURKER ? 0.35F : kind == BeastKind.WEEPING_HULK ? 0.2F : 0;
                ModelPart body = parts.get("body");
                if (body != null) body.xRot += hunch;
                rot("head", pitch - hunch + 0.04F * Mth.sin(age * 0.06F) - 0.2F * aw, yaw, 0);
                root.y -= Math.abs(s) * 0.02F * amt * 16;
            }
            case FLOATER -> {
                rot("head", pitch * 0.5F + 0.08F * Mth.sin(age * 0.12F) - 0.35F * aw + 0.4F * strike, yaw * 0.6F + 0.3F * Mth.sin(age * 0.03F), 0);
                String[] tendrils = {"tendril_a", "tendril_b", "tendril_c", "tendril_d", "tendril_e", "tendril_f"};
                for (int i = 0; i < tendrils.length; i++) rot(tendrils[i], 0.35F * Mth.sin(age * 0.15F + i * 1.3F), 0, 0.25F * Mth.cos(age * 0.12F + i * 2.1F));
                rot("jaw", 0.25F + 0.15F * Mth.sin(age * 0.1F) + 0.6F * aw, 0, 0);
                rot("tongue", -0.2F * Mth.sin(age * 0.25F), 0, 0);
                float buzz = Mth.sin(age * 3.1F);
                rot("wing_l", 0, 0.5F * buzz, -0.3F);
                rot("wing_r", 0, -0.5F * buzz, 0.3F);
                rot("antenna_l", 0, 0, -0.3F + 0.15F * Mth.sin(age * 0.4F));
                rot("antenna_r", 0, 0, 0.3F - 0.15F * Mth.sin(age * 0.4F));
                for (int i = 0; i < 4; i++) {
                    ModelPart orb = parts.get("orb_" + i);
                    if (orb != null) {
                        float a = age * 0.06F + i * Mth.HALF_PI;
                        orb.x = Mth.cos(a) * 9; orb.z = Mth.sin(a) * 9; orb.y += Mth.sin(age * 0.1F + i) * 2; orb.yRot = -a;
                    }
                    float sgn = i < 2 ? 1 : -1;
                    rot("petal_" + i, sgn * (0.35F + 0.2F * Mth.sin(age * 0.08F + i)), 0, (i % 2 == 1 ? -1 : 1) * (0.35F + 0.15F * Mth.sin(age * 0.08F + i)));
                }
                root.y -= 0.18F * Mth.sin(age * 0.09F) * 16;
            }
        }
    }
}
