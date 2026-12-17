package com.messickmedia.spirelink.client;

import com.messickmedia.spirelink.SpireLink;
import com.messickmedia.spirelink.entity.Kaos;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

import java.util.HashMap;
import java.util.Map;

/** Kaos's rig (generated in KaosParts) and his animation. preview/lib/kaos.js kaosPose() mirrors setupAnim line for line. */
public class KaosModel extends EntityModel<Kaos> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(SpireLink.id("kaos"), "main");

    private final ModelPart root;
    private final Map<String, ModelPart> parts = new HashMap<>();
    private final ModelPart hips, torso, head, jaw, armR, armL, foreR, foreL, weapon, thighR, thighL, shinR, shinL, orb;
    private final ModelPart[] cape = new ModelPart[4];
    private float partial;

    public KaosModel(ModelPart root) {
        this.root = root;
        collect(root);
        hips = p("hips"); torso = p("torso"); head = p("head"); jaw = p("jaw");
        armR = p("arm_r"); armL = p("arm_l"); foreR = p("fore_r"); foreL = p("fore_l"); weapon = p("weapon");
        thighR = p("thigh_r"); thighL = p("thigh_l"); shinR = p("shin_r"); shinL = p("shin_l"); orb = p("soul_orb");
        for (int i = 0; i < 4; i++) cape[i] = p("cape" + i);
    }

    private void collect(ModelPart part) {
        for (String n : KaosParts.NAMES) {
            if (part.hasChild(n)) {
                ModelPart c = part.getChild(n);
                parts.put(n, c);
                collect(c);
            }
        }
    }

    private ModelPart p(String n) {
        ModelPart m = parts.get(n);
        if (m == null) throw new IllegalStateException("Kaos rig is missing " + n);
        return m;
    }

    public void theme(String theme) {
        String[] shown = KaosParts.THEME_ORNAMENTS.getOrDefault(theme, new String[0]);
        for (String o : KaosParts.ORNAMENTS) {
            boolean vis = false;
            for (String s : shown) if (s.equals(o)) vis = true;
            ModelPart m = parts.get(o);
            if (m != null) m.visible = vis;
        }
    }

    @Override
    public void prepareMobModel(Kaos e, float limbSwing, float limbSwingAmount, float partialTick) {
        this.partial = partialTick;
    }

    private static float clamp01(float x) { return Mth.clamp(x, 0, 1); }
    private static float ease(float x) { x = clamp01(x); return x * x * (3 - 2 * x); }
    private static float seg(float t, float a, float b) { return clamp01((t - a) / (b - a)); }

    @Override
    public void setupAnim(Kaos e, float walk, float walkAmt, float t, float netHeadYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float mt = e.moveTime(partial);
        boolean enraged = e.enraged();
        float breath = Mth.sin(t * 0.07F);
        torso.xRot += 0.04F * breath; head.xRot -= 0.03F * breath;
        jaw.xRot = 0.05F + 0.04F * Mth.sin(t * 0.11F) + (enraged ? 0.12F * Math.abs(Mth.sin(t * 0.9F)) : 0);
        armR.xRot += -0.2F; armR.zRot += 0.12F; foreR.xRot += -0.5F;
        armL.xRot += 0.05F * breath - 0.1F; armL.zRot += -0.18F; foreL.xRot += -0.45F;
        orb.yRot = t * 0.08F; orb.xRot = t * 0.05F;
        for (int i = 0; i < 4; i++) cape[i].xRot = 0.12F + 0.06F * Mth.sin(t * 0.09F + i * 0.9F) + walkAmt * 0.35F;
        head.yRot += netHeadYaw * Mth.DEG_TO_RAD * 0.6F;
        head.xRot += headPitch * Mth.DEG_TO_RAD * 0.5F;
        float sw = Mth.sin(walk * 0.6662F) * walkAmt;
        thighR.xRot += sw * 0.7F; thighL.xRot -= sw * 0.7F;
        shinR.xRot += Math.max(0, -sw) * 0.7F; shinL.xRot += Math.max(0, sw) * 0.7F;
        hips.y += Math.abs(Mth.cos(walk * 0.6662F)) * walkAmt * 1.0F;
        armL.xRot -= sw * 0.4F; torso.yRot += sw * 0.08F;
        float spin = 0;
        switch (e.move()) {
            case Kaos.CLEAVE -> {
                float raise = ease(seg(mt, 0, 18)) * (1 - ease(seg(mt, 18, 22)));
                float strike = ease(seg(mt, 18, 22)) * (1 - ease(seg(mt, 22, 32)));
                armR.xRot += -2.7F * raise + 1.0F * strike; armR.zRot += 0.35F * raise;
                foreR.xRot += 0.4F * raise - 0.2F * strike;
                torso.yRot += 0.45F * raise - 0.4F * strike; torso.xRot += -0.15F * raise + 0.35F * strike;
                head.xRot += -0.1F * raise + 0.15F * strike; jaw.xRot += 0.45F * strike;
                weapon.xRot += 0.5F * raise;
                armL.zRot += -0.5F * raise; armL.xRot += 0.3F * strike;
                thighR.xRot += 0.35F * strike; thighL.xRot += -0.4F * strike;
            }
            case Kaos.SLAM -> {
                float up = ease(seg(mt, 0, 22)) * (1 - ease(seg(mt, 22, 25)));
                float down = ease(seg(mt, 22, 25)) * (1 - ease(seg(mt, 25, 38)));
                armR.xRot += -3.0F * up + 0.75F * down; foreR.xRot += -0.25F * up;
                armL.xRot += -3.0F * up + 0.75F * down; foreL.xRot += -0.25F * up;
                armR.zRot += -0.25F * up; armL.zRot += 0.4F * up;
                hips.y += -1.5F * up + 3.5F * down;
                thighR.xRot += -0.9F * down; thighL.xRot += -0.9F * down; shinR.xRot += 1.3F * down; shinL.xRot += 1.3F * down;
                torso.xRot += -0.25F * up + 0.55F * down; head.xRot += -0.45F * up + 0.1F * down; jaw.xRot += 0.55F * down;
                weapon.xRot += 0.6F * up - 0.2F * down;
            }
            case Kaos.CHARGE -> {
                float crouch = ease(seg(mt, 0, 14)) * (1 - ease(seg(mt, 24, 28)));
                float dash = mt > 14 && mt < 26 ? 1 : 0;
                torso.xRot += 0.55F * crouch; hips.y += 1.5F * crouch; head.xRot += -0.45F * crouch;
                armR.xRot += 0.35F * crouch; armR.zRot += 0.95F * crouch; weapon.xRot += -0.35F * crouch;
                armL.xRot += -0.6F * crouch;
                float run = Mth.sin(mt * 1.3F) * dash;
                thighR.xRot += -0.3F * crouch + run * 0.95F; thighL.xRot += -0.3F * crouch - run * 0.95F;
                shinR.xRot += 0.5F * crouch + Math.max(0, -run) * 0.9F; shinL.xRot += 0.5F * crouch + Math.max(0, run) * 0.9F;
                for (int i = 0; i < 4; i++) cape[i].xRot += 0.7F * dash;
            }
            case Kaos.ROAR -> {
                float r = ease(seg(mt, 0, 8)) * (1 - ease(seg(mt, 26, 32)));
                head.xRot += -0.75F * r; jaw.xRot += 0.8F * r; torso.xRot += -0.3F * r;
                armR.zRot += 1.1F * r; armL.zRot += -1.2F * r; armR.xRot += -0.3F * r; armL.xRot += -0.5F * r;
                foreL.xRot += -0.6F * r;
                torso.zRot += Mth.sin(mt * 2.2F) * 0.04F * r;
                for (int i = 0; i < 4; i++) cape[i].xRot += 0.4F * r * (0.6F + 0.4F * Mth.sin(mt * 1.7F + i));
            }
            case Kaos.FRENZY -> {
                float io = ease(seg(mt, 0, 6)) * (1 - ease(seg(mt, 34, 40)));
                spin = ease(seg(mt, 4, 34)) * Mth.PI * 6;
                armR.xRot += -1.45F * io; armR.zRot += 0.35F * io; foreR.xRot += 0.45F * io;
                armL.zRot += -1.25F * io; hips.y += 1.2F * io; torso.xRot += 0.15F * io;
                weapon.xRot += -0.35F * io;
                for (int i = 0; i < 4; i++) cape[i].xRot += 0.9F * io;
            }
            case Kaos.STAGGER -> {
                float k = Mth.sin(seg(mt, 0, 24) * Mth.PI);
                torso.xRot += -0.45F * k; head.xRot += 0.5F * k; armR.xRot += 0.4F * k; armL.xRot += 0.4F * k;
                hips.y += 2 * k; thighR.xRot += -0.5F * k; shinR.xRot += 0.8F * k;
            }
            default -> { }
        }
        // the frenzy spins the whole body around the hips; legs come along
        hips.yRot += spin;
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer, int light, int overlay, int colour) {
        root.render(poseStack, buffer, light, overlay, colour);
    }
}
