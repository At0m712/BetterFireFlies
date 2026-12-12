package com.atom.firefly.client;

import com.atom.firefly.Constants;
import com.atom.firefly.config.FireflyConfig;
import com.atom.firefly.world.FireflyEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

public class FireflyRenderer extends EntityRenderer<FireflyEntity, FireflyRenderer.FireflyRenderState> {

    private static final int FULL_BRIGHT = 0xF000F0;

    private static final Identifier TEXTURE = Constants.id("textures/entity/firefly_texture.png");
    private static final Identifier GLOW_TEXTURE = Constants.id("textures/entity/firefly_glow.png");

    private static final RenderType SOLID_RENDER_TYPE = RenderTypes.entityCutout(TEXTURE);
    private static final RenderType GLOW_RENDER_TYPE = RenderTypes.eyes(GLOW_TEXTURE);

    private final FireflyModel model;
    private final FireflyModel.GlowModel glowModel;

    public FireflyRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.model = new FireflyModel(context.bakeLayer(FireflyModel.LAYER_LOCATION));
        this.glowModel = new FireflyModel.GlowModel(FireflyModel.bakeGlowPart());
    }

    @Override
    public FireflyRenderState createRenderState() {
        return new FireflyRenderState();
    }

    @Override
    public void extractRenderState(FireflyEntity entity, FireflyRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.ageInTicks = entity.tickCount + partialTick;
        state.yRot = Mth.rotLerp(partialTick, entity.yRotO, entity.getYRot());
        state.xRot = Mth.lerp(partialTick, entity.xRotO, entity.getXRot());

        float pulseSpeed = FireflyConfig.get().pulseSpeed;
        float pulse = pulseSpeed <= 0.0F
                ? 1.0F
                : 0.85F + 0.15F * (0.5F + 0.5F * Mth.sin(state.ageInTicks * 0.08F * pulseSpeed + entity.getWanderPhase()));

        int rgb = entity.getVariant().getColorRGB();
        int r = Math.clamp((int) (((rgb >> 16) & 0xFF) * pulse), 0, 255);
        int g = Math.clamp((int) (((rgb >> 8) & 0xFF) * pulse), 0, 255);
        int b = Math.clamp((int) ((rgb & 0xFF) * pulse), 0, 255);
        state.glowColor = 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    @Override
    public void submit(FireflyRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.scale(-0.3F, -0.3F, 0.3F);
        poseStack.rotateDegrees(Axis.YP, state.yRot);
        poseStack.rotateDegrees(Axis.XP, state.xRot);

        this.model.setupAnim(state);

        collector.submitModel(
                this.model, state, poseStack, SOLID_RENDER_TYPE,
                state.lightCoords, OverlayTexture.NO_OVERLAY, EntityRenderState.NO_OUTLINE
        );
        collector.submitModel(
                this.glowModel, state, poseStack, GLOW_RENDER_TYPE,
                FULL_BRIGHT, OverlayTexture.NO_OVERLAY, state.glowColor, null, EntityRenderState.NO_OUTLINE
        );

        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }

    public static class FireflyRenderState extends EntityRenderState {
        public float ageInTicks;
        public float yRot;
        public float xRot;
        public int glowColor = -1;
    }
}