package com.messickmedia.spirelink.client;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.geom.builders.CubeDeformation;

import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** Cube rigs for the Spire's beasts, carried over from Tyler's Jujutsu Craft creature generator (gen/creatures.py there). */
@SuppressWarnings("unused")
public final class BeastLayers {
    private BeastLayers() {}

    public static final List<String> PART_NAMES = List.of("antenna_l", "antenna_r", "arm2_l", "arm2_r", "arm_extra", "arm_l", "arm_r", "back_rock", "blade", "body", "boulder_l", "boulder_r", "claw_l", "claw_r", "core", "crest", "ear_l", "ear_r", "fist_l", "fist_r", "head", "horn_l", "horn_r", "hump", "jaw", "leg_bl", "leg_br", "leg_fl", "leg_fr", "leg_l", "leg_ml", "leg_mr", "leg_r", "lump", "orb_0", "orb_1", "orb_2", "orb_3", "petal_0", "petal_1", "petal_2", "petal_3", "plate_l", "plate_r", "ruff", "spikes", "tail", "talon_l", "talon_r", "tendril_a", "tendril_b", "tendril_c", "tendril_d", "tendril_e", "tendril_f", "tongue", "trunk", "trunk_tip", "tusk_l", "tusk_r", "wing_l", "wing_r");

    public static final Map<String, Supplier<LayerDefinition>> BY_ID = Map.ofEntries(
            Map.entry("gnat_swarmer", BeastLayers::gnat_swarmer),\n            Map.entry("hollow_crawler", BeastLayers::hollow_crawler),\n            Map.entry("pale_lurker", BeastLayers::pale_lurker),\n            Map.entry("rotmaw", BeastLayers::rotmaw),\n            Map.entry("bone_hound", BeastLayers::bone_hound),\n            Map.entry("weeping_hulk", BeastLayers::weeping_hulk),\n            Map.entry("gazer_cluster", BeastLayers::gazer_cluster)
    );

    public static LayerDefinition gnat_swarmer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition headP = root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-6F, -6F, -6F, 12F, 12F, 12F), PartPose.offset(0F, 10F, 0F));
        PartDefinition tendrilAP = headP.addOrReplaceChild("tendril_a", CubeListBuilder.create().texOffs(0, 24).addBox(-1F, 0F, -1F, 2F, 9F, 2F), PartPose.offset(-3.5F, 6F, -3.5F));
        PartDefinition tendrilBP = headP.addOrReplaceChild("tendril_b", CubeListBuilder.create().texOffs(8, 24).addBox(-1F, 0F, -1F, 2F, 9F, 2F), PartPose.offset(3.5F, 6F, -3.5F));
        PartDefinition tendrilCP = headP.addOrReplaceChild("tendril_c", CubeListBuilder.create().texOffs(48, 0).addBox(-1F, 0F, -1F, 2F, 11F, 2F), PartPose.offset(-3.5F, 6F, 3.5F));
        PartDefinition tendrilDP = headP.addOrReplaceChild("tendril_d", CubeListBuilder.create().texOffs(56, 0).addBox(-1F, 0F, -1F, 2F, 11F, 2F), PartPose.offset(3.5F, 6F, 3.5F));
        PartDefinition wingLP = headP.addOrReplaceChild("wing_l", CubeListBuilder.create().texOffs(16, 24).addBox(0F, -5F, -0.5F, 8F, 6F, 1F), PartPose.offset(6F, -3F, 1F));
        PartDefinition wingRP = headP.addOrReplaceChild("wing_r", CubeListBuilder.create().texOffs(34, 24).addBox(-8F, -5F, -0.5F, 8F, 6F, 1F), PartPose.offset(-6F, -3F, 1F));
        PartDefinition antennaLP = headP.addOrReplaceChild("antenna_l", CubeListBuilder.create().texOffs(52, 24).addBox(-0.5F, -5F, -0.5F, 1F, 5F, 1F), PartPose.offset(2F, -6F, -4F));
        PartDefinition antennaRP = headP.addOrReplaceChild("antenna_r", CubeListBuilder.create().texOffs(56, 24).addBox(-0.5F, -5F, -0.5F, 1F, 5F, 1F), PartPose.offset(-2F, -6F, -4F));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition hollow_crawler() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition bodyP = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-4F, -4F, -8F, 8F, 7F, 15F), PartPose.offset(0F, 13F, 1F));
        PartDefinition headP = bodyP.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 22).addBox(-3.5F, -4F, -6F, 7F, 7F, 6F).texOffs(0, 46).addBox(-2F, -1F, -9F, 4F, 3F, 3F), PartPose.offset(0F, -2F, -8F));
        PartDefinition tailP = bodyP.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(36, 35).addBox(-1F, -1F, 0F, 2F, 2F, 8F), PartPose.offset(0F, -3F, 7F));
        PartDefinition legFlP = bodyP.addOrReplaceChild("leg_fl", CubeListBuilder.create().texOffs(26, 22).addBox(-1.5F, 0F, -1.5F, 3F, 8F, 3F), PartPose.offset(-2.5F, 3F, -5F));
        PartDefinition legFrP = bodyP.addOrReplaceChild("leg_fr", CubeListBuilder.create().texOffs(38, 22).addBox(-1.5F, 0F, -1.5F, 3F, 8F, 3F), PartPose.offset(2.5F, 3F, -5F));
        PartDefinition legBlP = bodyP.addOrReplaceChild("leg_bl", CubeListBuilder.create().texOffs(50, 22).addBox(-1.5F, 0F, -1.5F, 3F, 8F, 3F), PartPose.offset(-2.5F, 3F, 5F));
        PartDefinition legBrP = bodyP.addOrReplaceChild("leg_br", CubeListBuilder.create().texOffs(0, 35).addBox(-1.5F, 0F, -1.5F, 3F, 8F, 3F), PartPose.offset(2.5F, 3F, 5F));
        PartDefinition legMlP = bodyP.addOrReplaceChild("leg_ml", CubeListBuilder.create().texOffs(12, 35).addBox(-1.5F, 0F, -1.5F, 3F, 8F, 3F), PartPose.offset(-2.5F, 3F, 0F));
        PartDefinition legMrP = bodyP.addOrReplaceChild("leg_mr", CubeListBuilder.create().texOffs(24, 35).addBox(-1.5F, 0F, -1.5F, 3F, 8F, 3F), PartPose.offset(2.5F, 3F, 0F));
        PartDefinition spikesP = bodyP.addOrReplaceChild("spikes", CubeListBuilder.create().texOffs(22, 46).addBox(-0.5F, -3F, -7F, 1F, 3F, 1F).texOffs(14, 46).addBox(-0.5F, -4F, -4F, 1F, 4F, 1F).texOffs(26, 46).addBox(-0.5F, -3F, -1F, 1F, 3F, 1F).texOffs(18, 46).addBox(-0.5F, -4F, 2F, 1F, 4F, 1F).texOffs(30, 46).addBox(-0.5F, -3F, 5F, 1F, 3F, 1F), PartPose.offset(0F, -4F, 0F));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition pale_lurker() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition bodyP = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 18).addBox(-4F, 0F, -2.5F, 8F, 11F, 5F), PartPose.offset(0F, 2F, 0F));
        PartDefinition headP = bodyP.addOrReplaceChild("head", CubeListBuilder.create().texOffs(24, 0).addBox(-4F, -8F, -4F, 8F, 8F, 8F), PartPose.offset(0F, 0F, -0.5F));
        PartDefinition armLP = bodyP.addOrReplaceChild("arm_l", CubeListBuilder.create().texOffs(0, 0).addBox(-1.5F, -1F, -1.5F, 3F, 15F, 3F), PartPose.offset(5.5F, 1.5F, 0F));
        PartDefinition armRP = bodyP.addOrReplaceChild("arm_r", CubeListBuilder.create().texOffs(12, 0).addBox(-1.5F, -1F, -1.5F, 3F, 15F, 3F), PartPose.offset(-5.5F, 1.5F, 0F));
        PartDefinition legLP = bodyP.addOrReplaceChild("leg_l", CubeListBuilder.create().texOffs(26, 18).addBox(-2F, 0F, -2F, 4F, 11F, 4F), PartPose.offset(2F, 11F, 0F));
        PartDefinition legRP = bodyP.addOrReplaceChild("leg_r", CubeListBuilder.create().texOffs(42, 18).addBox(-2F, 0F, -2F, 4F, 11F, 4F), PartPose.offset(-2F, 11F, 0F));
        PartDefinition clawLP = armLP.addOrReplaceChild("claw_l", CubeListBuilder.create().texOffs(0, 34).addBox(-1.5F, 0F, -2F, 3F, 5F, 4F), PartPose.offset(0F, 14F, 0F));
        PartDefinition clawRP = armRP.addOrReplaceChild("claw_r", CubeListBuilder.create().texOffs(14, 34).addBox(-1.5F, 0F, -2F, 3F, 5F, 4F), PartPose.offset(0F, 14F, 0F));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition rotmaw() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition headP = root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-6F, -6F, -6F, 12F, 12F, 12F), PartPose.offset(0F, 10F, 0F));
        PartDefinition tendrilAP = headP.addOrReplaceChild("tendril_a", CubeListBuilder.create().texOffs(56, 24).addBox(-1F, 0F, -1F, 2F, 9F, 2F), PartPose.offset(-3.5F, 6F, -3.5F));
        PartDefinition tendrilBP = headP.addOrReplaceChild("tendril_b", CubeListBuilder.create().texOffs(0, 38).addBox(-1F, 0F, -1F, 2F, 9F, 2F), PartPose.offset(3.5F, 6F, -3.5F));
        PartDefinition tendrilCP = headP.addOrReplaceChild("tendril_c", CubeListBuilder.create().texOffs(40, 24).addBox(-1F, 0F, -1F, 2F, 11F, 2F), PartPose.offset(-3.5F, 6F, 3.5F));
        PartDefinition tendrilDP = headP.addOrReplaceChild("tendril_d", CubeListBuilder.create().texOffs(48, 24).addBox(-1F, 0F, -1F, 2F, 11F, 2F), PartPose.offset(3.5F, 6F, 3.5F));
        PartDefinition jawP = headP.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(0, 24).addBox(-5F, 0F, -1F, 10F, 4F, 10F), PartPose.offset(0F, 5F, -6F));
        PartDefinition tongueP = jawP.addOrReplaceChild("tongue", CubeListBuilder.create().texOffs(8, 38).addBox(-2F, 0F, -5F, 4F, 1F, 6F), PartPose.offset(0F, 1F, 0F));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition bone_hound() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition bodyP = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-4F, -4F, -8F, 8F, 7F, 15F), PartPose.offset(0F, 13F, 1F));
        PartDefinition headP = bodyP.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 22).addBox(-3.5F, -4F, -6F, 7F, 7F, 6F).texOffs(32, 35).addBox(-2F, -1F, -9F, 4F, 3F, 3F), PartPose.offset(0F, -2F, -8F));
        PartDefinition tailP = bodyP.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(12, 35).addBox(-1F, -1F, 0F, 2F, 2F, 8F), PartPose.offset(0F, -3F, 7F));
        PartDefinition legFlP = bodyP.addOrReplaceChild("leg_fl", CubeListBuilder.create().texOffs(26, 22).addBox(-1.5F, 0F, -1.5F, 3F, 8F, 3F), PartPose.offset(-2.5F, 3F, -5F));
        PartDefinition legFrP = bodyP.addOrReplaceChild("leg_fr", CubeListBuilder.create().texOffs(38, 22).addBox(-1.5F, 0F, -1.5F, 3F, 8F, 3F), PartPose.offset(2.5F, 3F, -5F));
        PartDefinition legBlP = bodyP.addOrReplaceChild("leg_bl", CubeListBuilder.create().texOffs(50, 22).addBox(-1.5F, 0F, -1.5F, 3F, 8F, 3F), PartPose.offset(-2.5F, 3F, 5F));
        PartDefinition legBrP = bodyP.addOrReplaceChild("leg_br", CubeListBuilder.create().texOffs(0, 35).addBox(-1.5F, 0F, -1.5F, 3F, 8F, 3F), PartPose.offset(2.5F, 3F, 5F));
        PartDefinition spikesP = bodyP.addOrReplaceChild("spikes", CubeListBuilder.create().texOffs(58, 35).addBox(-0.5F, -4F, -7F, 1F, 4F, 1F).texOffs(46, 35).addBox(-0.5F, -5F, -4.5F, 1F, 5F, 1F).texOffs(0, 46).addBox(-0.5F, -4F, -2F, 1F, 4F, 1F).texOffs(50, 35).addBox(-0.5F, -5F, 0.5F, 1F, 5F, 1F).texOffs(4, 46).addBox(-0.5F, -4F, 3F, 1F, 4F, 1F).texOffs(54, 35).addBox(-0.5F, -5F, 5.5F, 1F, 5F, 1F), PartPose.offset(0F, -4F, 0F));
        PartDefinition hornLP = headP.addOrReplaceChild("horn_l", CubeListBuilder.create().texOffs(8, 46).addBox(-0.5F, -4F, -0.5F, 1F, 4F, 1F), PartPose.offset(2.5F, -4F, -4F));
        PartDefinition hornRP = headP.addOrReplaceChild("horn_r", CubeListBuilder.create().texOffs(12, 46).addBox(-0.5F, -4F, -0.5F, 1F, 4F, 1F), PartPose.offset(-2.5F, -4F, -4F));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition weeping_hulk() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition bodyP = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 18).addBox(-4F, 0F, -2.5F, 8F, 11F, 5F), PartPose.offset(0F, 2F, 0F));
        PartDefinition headP = bodyP.addOrReplaceChild("head", CubeListBuilder.create().texOffs(24, 0).addBox(-4F, -8F, -4F, 8F, 8F, 8F), PartPose.offset(0F, 0F, -0.5F));
        PartDefinition armLP = bodyP.addOrReplaceChild("arm_l", CubeListBuilder.create().texOffs(0, 0).addBox(-1.5F, -1F, -1.5F, 3F, 15F, 3F), PartPose.offset(5.5F, 1.5F, 0F));
        PartDefinition armRP = bodyP.addOrReplaceChild("arm_r", CubeListBuilder.create().texOffs(12, 0).addBox(-1.5F, -1F, -1.5F, 3F, 15F, 3F), PartPose.offset(-5.5F, 1.5F, 0F));
        PartDefinition legLP = bodyP.addOrReplaceChild("leg_l", CubeListBuilder.create().texOffs(26, 18).addBox(-2F, 0F, -2F, 4F, 11F, 4F), PartPose.offset(2F, 11F, 0F));
        PartDefinition legRP = bodyP.addOrReplaceChild("leg_r", CubeListBuilder.create().texOffs(42, 18).addBox(-2F, 0F, -2F, 4F, 11F, 4F), PartPose.offset(-2F, 11F, 0F));
        PartDefinition humpP = bodyP.addOrReplaceChild("hump", CubeListBuilder.create().texOffs(0, 34).addBox(-5F, -2F, 0F, 10F, 7F, 5F), PartPose.offset(0F, 1F, 1.5F));
        PartDefinition fistLP = armLP.addOrReplaceChild("fist_l", CubeListBuilder.create().texOffs(30, 34).addBox(-2.5F, 0F, -2.5F, 5F, 5F, 5F), PartPose.offset(0F, 13F, 0F));
        PartDefinition fistRP = armRP.addOrReplaceChild("fist_r", CubeListBuilder.create().texOffs(0, 46).addBox(-2.5F, 0F, -2.5F, 5F, 5F, 5F), PartPose.offset(0F, 13F, 0F));
        return LayerDefinition.create(mesh, 64, 64);
    }
    public static LayerDefinition gazer_cluster() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition headP = root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-6F, -6F, -6F, 12F, 12F, 12F), PartPose.offset(0F, 10F, 0F));
        PartDefinition tendrilAP = headP.addOrReplaceChild("tendril_a", CubeListBuilder.create().texOffs(0, 24).addBox(-1F, 0F, -1F, 2F, 9F, 2F), PartPose.offset(-3.5F, 6F, -3.5F));
        PartDefinition tendrilBP = headP.addOrReplaceChild("tendril_b", CubeListBuilder.create().texOffs(8, 24).addBox(-1F, 0F, -1F, 2F, 9F, 2F), PartPose.offset(3.5F, 6F, -3.5F));
        PartDefinition tendrilCP = headP.addOrReplaceChild("tendril_c", CubeListBuilder.create().texOffs(48, 0).addBox(-1F, 0F, -1F, 2F, 11F, 2F), PartPose.offset(-3.5F, 6F, 3.5F));
        PartDefinition tendrilDP = headP.addOrReplaceChild("tendril_d", CubeListBuilder.create().texOffs(56, 0).addBox(-1F, 0F, -1F, 2F, 11F, 2F), PartPose.offset(3.5F, 6F, 3.5F));
        PartDefinition orb0P = headP.addOrReplaceChild("orb_0", CubeListBuilder.create().texOffs(16, 24).addBox(-1.5F, -1.5F, -1.5F, 3F, 3F, 3F), PartPose.offset(9F, -2F, 0F));
        PartDefinition orb1P = headP.addOrReplaceChild("orb_1", CubeListBuilder.create().texOffs(28, 24).addBox(-1.5F, -1.5F, -1.5F, 3F, 3F, 3F), PartPose.offset(0F, 1F, 9F));
        PartDefinition orb2P = headP.addOrReplaceChild("orb_2", CubeListBuilder.create().texOffs(40, 24).addBox(-1.5F, -1.5F, -1.5F, 3F, 3F, 3F), PartPose.offset(-9F, -2F, 0F));
        PartDefinition orb3P = headP.addOrReplaceChild("orb_3", CubeListBuilder.create().texOffs(52, 24).addBox(-1.5F, -1.5F, -1.5F, 3F, 3F, 3F), PartPose.offset(0F, 1F, -9F));
        return LayerDefinition.create(mesh, 64, 64);
    }
}
