package com.bhhorses.client;

import com.bhhorses.client.rig.Pose;
import com.bhhorses.client.rig.RigAssets;
import com.bhhorses.client.rig.RigDrawing;
import com.bhhorses.client.rig.RigModel;
import com.bhhorses.data.Catalogs;
import com.bhhorses.data.GearType;
import com.bhhorses.data.HorseType;
import com.bhhorses.data.LookPart;
import com.bhhorses.gear.GearSlot;
import com.bhhorses.horse.BHHorse;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/** Draws a horse as its data says: the body, then hair and other parts, then whatever it wears. */
final class HorseRenderer extends EntityRenderer<BHHorse> {

    HorseRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.8F;
    }

    @Override
    public ResourceLocation getTextureLocation(BHHorse horse) {
        HorseType type = Catalogs.HORSES.get(horse.build().type());
        return type == null ? MissingTextureAtlasSprite.getLocation() : type.look().texture();
    }

    @Override
    protected float getShadowRadius(BHHorse horse) {
        return super.getShadowRadius(horse) * horse.getScale();
    }

    @Override
    public void render(BHHorse horse, float entityYaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
        HorseType type = Catalogs.HORSES.get(horse.build().type());
        RigModel body = type == null ? null : RigAssets.model(type.look().body());
        Minecraft game = Minecraft.getInstance();
        if (body != null && game.player != null && !horse.isInvisibleTo(game.player)) {
            draw(horse, type, body, partial, stack, buffers, light);
        }
        super.render(horse, entityYaw, partial, stack, buffers, light);
    }

    private static void draw(BHHorse horse, HorseType type, RigModel body, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
        float yaw = Mth.rotLerp(partial, horse.yBodyRotO, horse.yBodyRot);
        HorseAnimator animator = HorseAnimator.of(horse);
        Pose pose = animator.pose(horse, body, RigAssets.animations(type.look().animations()), partial, yaw);
        Matrix4f[] posed = pose.matrices();
        animator.drawn(posed);
        int overlay = OverlayTexture.pack(OverlayTexture.u(0.0F), OverlayTexture.v(horse.hurtTime > 0 || horse.deathTime > 0));

        stack.pushPose();
        stack.scale(horse.getScale(), horse.getScale(), horse.getScale());
        stack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
        if (horse.deathTime > 0) {
            float over = Mth.sqrt(Mth.clamp((horse.deathTime + partial - 1.0F) / 20.0F * 1.6F, 0.0F, 1.0F));
            stack.mulPose(Axis.ZP.rotationDegrees(over * 90.0F));
        }
        RigDrawing.draw(body, posed, stack, buffers.getBuffer(RenderType.entityCutout(type.look().texture())), light, overlay);
        for (LookPart part : type.look().parts()) {
            wear(part, body, posed, stack, buffers, light, overlay);
        }
        for (GearSlot slot : GearSlot.values()) {
            GearType gear = Catalogs.GEAR.get(horse.worn().get(slot));
            if (gear != null) {
                for (LookPart part : gear.look().on(type.look().body())) {
                    wear(part, body, posed, stack, buffers, light, overlay);
                }
            }
        }
        stack.popPose();
    }

    private static void wear(LookPart part, RigModel body, Matrix4f[] posed, PoseStack stack, MultiBufferSource buffers, int light, int overlay) {
        RigModel model = RigAssets.model(part.model());
        if (model != null) {
            RigDrawing.draw(model, RigDrawing.fit(model, body, posed), stack,
                    buffers.getBuffer(RenderType.entityCutout(part.texture())), light, overlay);
        }
    }
}
