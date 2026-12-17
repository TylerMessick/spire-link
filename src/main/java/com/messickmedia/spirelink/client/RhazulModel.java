package com.messickmedia.spirelink.client;

import com.messickmedia.spirelink.SpireLink;
import com.messickmedia.spirelink.entity.Rhazul;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

import java.util.HashMap;
import java.util.Map;

/** Rhazul's rig (generated in RhazulParts) and his animation; preview/lib/rhazul.js mirrors setupAnim. */
public class RhazulModel extends EntityModel<Rhazul> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(SpireLink.id("rhazul"), "main");

    private final ModelPart root;
    private final Map<String, ModelPart> parts = new HashMap<>();
    private final ModelPart body, neck, head, jaw, t1, t2, t3, lfL, lfR, lbL, lbR, wfL, wfR, wbL, wbR;
    private float partial;

    public RhazulModel(ModelPart root) {
        this.root = root;
        collect(root);
        body = p("body"); neck = p("neck"); head = p("head"); jaw = p("jaw");
        t1 = p("tail1"); t2 = p("tail2"); t3 = p("tail3");
        lfL = p("legf_l"); lfR = p("legf_r"); lbL = p("legb_l"); lbR = p("legb_r");
        wfL = p("lowf_l"); wfR = p("lowf_r"); wbL = p("lowb_l"); wbR = p("lowb_r");
    }

    private void collect(ModelPart part) {
        for (String n : RhazulParts.NAMES) if (part.hasChild(n)) { ModelPart c = part.getChild(n); parts.put(n, c); collect(c); }
    }

    private ModelPart p(String n) {
        ModelPart m = parts.get(n);
        if (m == null) throw new IllegalStateException("Rhazul rig is missing " + n);
        return m;
    }

    @Override
    public void prepareMobModel(Rhazul e, float a, float b, float pt) { partial = pt; }

    private static float clamp01(float x) { return Mth.clamp(x, 0, 1); }
    private static float ease(float x) { x = clamp01(x); return x * x * (3 - 2 * x); }
    private static float seg(float t, float a, float b) { return clamp01((t - a) / (b - a)); }

    @Override
    public void setupAnim(Rhazul e, float walk, float amt, float t, float netHeadYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float mt = e.moveTime(partial);
        float breath = Mth.sin(t * 0.06F);
        body.y += 0.4F * breath; neck.xRot += 0.03F * breath;
        head.yRot += 0.08F * Mth.sin(t * 0.03F) + netHeadYaw * Mth.DEG_TO_RAD * 0.4F;
        jaw.xRot = 0.06F + 0.04F * Mth.sin(t * 0.1F);
        t1.yRot += 0.15F * Mth.sin(t * 0.05F); t2.yRot += 0.2F * Mth.sin(t * 0.05F - 0.6F); t3.yRot += 0.25F * Mth.sin(t * 0.05F - 1.2F);
        float sw = Mth.sin(walk * 0.5F) * amt;
        lfL.xRot += sw * 0.6F; lbR.xRot += sw * 0.6F; lfR.xRot -= sw * 0.6F; lbL.xRot -= sw * 0.6F;
        wfL.xRot += Math.max(0, -sw) * 0.5F; wbR.xRot += Math.max(0, -sw) * 0.5F; wfR.xRot += Math.max(0, sw) * 0.5F; wbL.xRot += Math.max(0, sw) * 0.5F;
        body.y += Math.abs(Mth.cos(walk * 0.5F)) * amt * 0.8F; body.zRot += sw * 0.04F;
        switch (e.move()) {
            case Rhazul.STOMP -> {
                float rear = ease(seg(mt, 0, 18)) * (1 - ease(seg(mt, 18, 21)));
                float slam = ease(seg(mt, 18, 21)) * (1 - ease(seg(mt, 21, 36)));
                body.xRot += -0.5F * rear + 0.12F * slam; body.y += -3 * rear + 1.5F * slam;
                lfL.y += -6 * rear; lfR.y += -6 * rear; lfL.z += 2 * rear; lfR.z += 2 * rear;
                lfL.xRot += -1.1F * rear + 0.3F * slam; lfR.xRot += -1.1F * rear + 0.3F * slam;
                wfL.xRot += 0.9F * rear; wfR.xRot += 0.9F * rear;
                lbL.xRot += 0.45F * rear; lbR.xRot += 0.45F * rear;
                neck.xRot += -0.35F * rear + 0.3F * slam; jaw.xRot += 0.5F * slam;
            }
            case Rhazul.CHARGE -> {
                float lower = ease(seg(mt, 0, 14)) * (1 - ease(seg(mt, 30, 34)));
                float g = mt > 14 && mt < 30 ? Mth.sin(mt * 1.1F) : 0;
                lfL.xRot += 0.9F * g; lfR.xRot += 0.9F * g; lbL.xRot -= 0.9F * g; lbR.xRot -= 0.9F * g;
                wfL.xRot += Math.max(0, -g) * 0.8F; wfR.xRot += Math.max(0, -g) * 0.8F; wbL.xRot += Math.max(0, g) * 0.8F; wbR.xRot += Math.max(0, g) * 0.8F;
                neck.xRot += 0.45F * lower; head.xRot += 0.2F * lower; body.xRot += 0.08F * lower;
                if (mt < 14) lfR.xRot += Mth.sin(mt * 0.9F) * 0.5F;
                body.y += Math.abs(g) * 1.2F;
            }
            case Rhazul.BREATH -> {
                float rise = ease(seg(mt, 0, 10)) * (1 - ease(seg(mt, 10, 14)));
                float fire = ease(seg(mt, 10, 14)) * (1 - ease(seg(mt, 38, 44)));
                neck.xRot += -0.4F * rise + 0.25F * fire; jaw.xRot += 0.75F * fire; body.xRot += -0.1F * rise;
                head.yRot += Mth.lerp(seg(mt, 14, 38), -0.6F, 0.6F) * fire;
                neck.yRot += Mth.lerp(seg(mt, 14, 38), -0.3F, 0.3F) * fire;
            }
            case Rhazul.TAIL -> {
                float wind = ease(seg(mt, 0, 10)) * (1 - ease(seg(mt, 10, 14)));
                float whip = ease(seg(mt, 10, 14)) * (1 - ease(seg(mt, 14, 26)));
                body.yRot += 0.5F * wind - 0.7F * whip;
                t1.yRot += -0.8F * wind + 1.2F * whip; t2.yRot += -0.5F * wind + 0.9F * whip; t3.yRot += -0.4F * wind + 0.8F * whip;
            }
            case Rhazul.ERUPT -> {
                float r = ease(seg(mt, 0, 8)) * (1 - ease(seg(mt, 32, 40)));
                neck.xRot -= 0.6F * r; head.xRot -= 0.3F * r; jaw.xRot += 0.85F * r; body.xRot -= 0.15F * r; t1.xRot -= 0.4F * r;
                body.zRot += Mth.sin(mt * 2.5F) * 0.03F * r;
            }
            case Rhazul.STAGGER -> {
                float k = Mth.sin(seg(mt, 0, 24) * Mth.PI);
                body.zRot += 0.25F * k; neck.xRot += 0.4F * k; head.yRot += 0.3F * k; jaw.xRot += 0.3F * k; body.y += 2 * k;
            }
            default -> { }
        }
    }

    @Override
    public void renderToBuffer(PoseStack ps, VertexConsumer buf, int light, int overlay, int colour) {
        root.render(ps, buf, light, overlay, colour);
    }
}
