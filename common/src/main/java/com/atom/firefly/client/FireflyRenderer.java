package com.atom.firefly.client;

import com.atom.firefly.Constants;
import com.atom.firefly.config.FireflyConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class FireflyRenderer extends EntityRenderer<FireflyEntity> {
    private final FireflyModel model;

    private static final ResourceLocation TEXTURE = new ResourceLocation(Constants.MOD_ID, "textures/entity/firefly_texture.png");
    private static final ResourceLocation GLOW_TEXTURE = new ResourceLocation(Constants.MOD_ID, "textures/entity/firefly_glow.png");

    private static final RenderType SOLID_RENDER_TYPE = RenderType.entityCutoutNoCull(TEXTURE);
    private static final RenderType GLOW_RENDER_TYPE = RenderType.eyes(GLOW_TEXTURE);

    public FireflyRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.model = new FireflyModel(context.bakeLayer(FireflyModel.LAYER_LOCATION));
    }

    @Override
    public ResourceLocation getTextureLocation(FireflyEntity entity) {
        return TEXTURE;
    }

    @Override
    public void render(FireflyEntity entity, float entityYaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();

        poseStack.scale(-0.3F, -0.3F, 0.3F);

        float yaw = Mth.rotLerp(partialTick, entity.yRotO, entity.getYRot());
        float pitch = Mth.lerp(partialTick, entity.xRotO, entity.getXRot());
        poseStack.mulPose(Axis.YP.rotationDegrees(yaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(pitch));

        float ageInTicks = entity.tickCount + partialTick;
        this.model.setupAnim(entity, 0.0F, 0.0F, ageInTicks, 0.0F, 0.0F);

        VertexConsumer solidConsumer = buffer.getBuffer(SOLID_RENDER_TYPE);
        this.model.renderToBuffer(poseStack, solidConsumer, packedLight, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);

        float pulseSpeed = FireflyConfig.get().pulseSpeed;
        float pulse = pulseSpeed <= 0.0F
                ? 1.0F
                : 0.45F + 0.55F * (0.5F + 0.5F * Mth.sin(ageInTicks * 0.08F * pulseSpeed + entity.getWanderPhase()));

        int rgb = entity.getVariant().getColorRGB();
        float r = (((rgb >> 16) & 0xFF) / 255.0F) * pulse;
        float g = (((rgb >> 8) & 0xFF) / 255.0F) * pulse;
        float b = ((rgb & 0xFF) / 255.0F) * pulse;

        VertexConsumer eyesConsumer = buffer.getBuffer(GLOW_RENDER_TYPE);
        this.model.renderGlowToBuffer(poseStack, eyesConsumer, 15728880, OverlayTexture.NO_OVERLAY, r, g, b, 1.0F);

        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);
    }
}
