package com.bhhorses.mixin;

import com.bhhorses.client.RiderPose;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Seats riders properly. Done around the renderer's own call and undone once it has drawn, so the model is never left
 * changed for the first-person hand or for anyone else drawn with it. BH Combat poses the model after this and wins.
 */
@Mixin(LivingEntityRenderer.class)
public abstract class RiderPoseMixin {

    @Shadow
    protected EntityModel<?> model;

    @WrapOperation(
            method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/EntityModel;setupAnim(Lnet/minecraft/world/entity/Entity;FFFFF)V"))
    private void bhhorses$sit(EntityModel<?> posed, Entity entity, float limbSwing, float limbSwingAmount, float age, float headYaw,
                              float headPitch, Operation<Void> original, @Local(argsOnly = true, ordinal = 1) float partial) {
        original.call(posed, entity, limbSwing, limbSwingAmount, age, headYaw, headPitch);
        if (posed instanceof HumanoidModel<?> humanoid && entity instanceof LivingEntity rider) {
            RiderPose.apply(humanoid, rider, headYaw, partial);
        }
    }

    @Inject(
            method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("RETURN"))
    private void bhhorses$standUp(LivingEntity entity, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light, CallbackInfo ci) {
        if (model instanceof HumanoidModel<?> humanoid) {
            RiderPose.undo(humanoid);
        }
    }
}
