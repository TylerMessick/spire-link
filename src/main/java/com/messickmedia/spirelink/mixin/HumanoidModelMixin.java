package com.messickmedia.spirelink.mixin;

import com.messickmedia.spirelink.client.Gesture;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While a player opens the link menu, their right arm raises two fingers and swipes down; the left hand holds the panel. */
@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin {
    @Shadow @Final public ModelPart rightArm;
    @Shadow @Final public ModelPart leftArm;
    @Shadow @Final public ModelPart head;

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"), require = 0)
    private void spirelink$gesture(LivingEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
        float[] pose = Gesture.armPose(entity.getId(), ageInTicks);
        if (pose == null) return;
        rightArm.xRot = pose[0];
        rightArm.yRot = pose[1];
        rightArm.zRot = pose[2];
        leftArm.xRot = pose[3];
        leftArm.yRot = pose[4];
        leftArm.zRot = pose[5];
        head.xRot = Math.max(head.xRot, 0.35F);
    }
}
