package com.messickmedia.spirelink.client;

import com.messickmedia.spirelink.SpireLink;
import com.messickmedia.spirelink.entity.Folk;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/** Hooded Spire villager: head under a deep hood, a long tunic with a skirt panel, a pack, and a stepping walk. */
public class FolkModel extends HierarchicalModel<Folk> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(SpireLink.id("folk"), "main");
    private final ModelPart root, head, body, rightArm, leftArm, rightLeg, leftLeg, pack;

    public FolkModel(ModelPart root) {
        this.root = root;
        this.head = root.getChild("head");
        this.body = root.getChild("body");
        this.pack = body.getChild("pack");
        this.rightArm = root.getChild("right_arm");
        this.leftArm = root.getChild("left_arm");
        this.rightLeg = root.getChild("right_leg");
        this.leftLeg = root.getChild("left_leg");
    }

    public static LayerDefinition create() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition r = mesh.getRoot();
        PartDefinition head = r.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4, -8, -4, 8, 8, 8)
                .texOffs(32, 0).addBox(-4.5F, -8.5F, -4.5F, 9, 9, 9, new CubeDeformation(0.05F)), PartPose.offset(0, 0, 0));
        head.addOrReplaceChild("hood_tip", CubeListBuilder.create().texOffs(72, 0).addBox(-2, -2, 0, 4, 3, 4), PartPose.offsetAndRotation(0, -7.5F, 3.5F, 0.5F, 0, 0));
        PartDefinition body = r.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 18).addBox(-4, 0, -2.5F, 8, 12, 5)
                .texOffs(26, 18).addBox(-4.5F, 9, -3, 9, 9, 6), PartPose.offset(0, 0, 0));
        body.addOrReplaceChild("pack", CubeListBuilder.create().texOffs(64, 36).addBox(-3, 1, 2.5F, 6, 7, 3), PartPose.ZERO);
        r.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(0, 36).addBox(-3, -2, -2, 4, 12, 4), PartPose.offset(-5, 2, 0));
        r.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(16, 36).addBox(-1, -2, -2, 4, 12, 4), PartPose.offset(5, 2, 0));
        r.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(32, 36).addBox(-2, 0, -2, 4, 12, 4), PartPose.offset(-2, 12, 0));
        r.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(48, 36).addBox(-2, 0, -2, 4, 12, 4), PartPose.offset(2, 12, 0));
        return LayerDefinition.create(mesh, 128, 64);
    }

    @Override public ModelPart root() { return root; }

    @Override
    public void setupAnim(Folk e, float limbSwing, float limbAmount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        head.yRot = yaw * Mth.DEG_TO_RAD;
        head.xRot = pitch * Mth.DEG_TO_RAD;
        float swing = Mth.cos(limbSwing * 0.6662F) * 1.2F * limbAmount;
        rightLeg.xRot = swing;
        leftLeg.xRot = -swing;
        rightArm.xRot = -swing * 0.8F;
        leftArm.xRot = swing * 0.8F;
        float breathe = Mth.sin(age * 0.08F) * 0.04F;
        rightArm.zRot = 0.06F + breathe;
        leftArm.zRot = -0.06F - breathe;
        body.y = Mth.abs(Mth.cos(limbSwing * 0.6662F)) * limbAmount * -0.6F;
        head.y = body.y;
        if (e.role() == Folk.MERCHANT) {
            // hands folded over the counter, a slow nod while idle
            rightArm.xRot = -0.75F + breathe;
            leftArm.xRot = -0.75F + breathe;
            rightArm.yRot = -0.35F;
            leftArm.yRot = 0.35F;
            head.xRot += Mth.sin(age * 0.05F) * 0.06F;
        }
        pack.visible = e.role() != Folk.GUARD;
    }
}
