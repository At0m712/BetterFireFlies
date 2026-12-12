package com.atom.firefly.client;

import com.atom.firefly.Constants;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

public class FireflyModel extends EntityModel<FireflyRenderer.FireflyRenderState> {

    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(Constants.id("firefly"), "main");

    private static final float WING_FLAP_SPEED = 1.2F;
    private static final float WING_FLAP_AMPLITUDE = 0.6F;

    private final ModelPart leftWing;
    private final ModelPart rightWing;

    public FireflyModel(ModelPart root) {
        super(root);
        this.leftWing = root.getChild("left_wing");
        this.rightWing = root.getChild("right_wing");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();

        // Keep the opaque abdomen in the solid pass so non-emissive faces (like the top shell) render properly.
        partdefinition.addOrReplaceChild("back_emissive", CubeListBuilder.create()
                        .texOffs(0, 14).addBox(-4.0F, -5.0F, -1.0F, 5.0F, 5.0F, 5.0F, CubeDeformation.NONE),
                PartPose.offset(1.0F, 21.0F, 4.0F));

        partdefinition.addOrReplaceChild("FrontLeftLeg", CubeListBuilder.create()
                        .texOffs(12, 24).addBox(1.0F, -3.0F, -2.0F, 0.0F, 2.0F, 1.0F, CubeDeformation.NONE)
                        .texOffs(14, 24).addBox(1.0F, -2.0F, -1.0F, 0.0F, 2.0F, 1.0F, CubeDeformation.NONE),
                PartPose.offset(1.0F, 24.0F, -4.0F));

        partdefinition.addOrReplaceChild("BackLeftLeg", CubeListBuilder.create()
                        .texOffs(18, 24).addBox(1.0F, -3.0F, -2.0F, 0.0F, 2.0F, 1.0F, CubeDeformation.NONE)
                        .texOffs(16, 24).addBox(1.0F, -2.0F, -1.0F, 0.0F, 2.0F, 1.0F, CubeDeformation.NONE),
                PartPose.offset(1.0F, 24.0F, 3.0F));

        partdefinition.addOrReplaceChild("BackLeftLeg2", CubeListBuilder.create()
                        .texOffs(18, 24).addBox(1.0F, -3.0F, -2.0F, 0.0F, 2.0F, 1.0F, CubeDeformation.NONE)
                        .texOffs(16, 24).addBox(1.0F, -2.0F, -1.0F, 0.0F, 2.0F, 1.0F, CubeDeformation.NONE),
                PartPose.offset(1.0F, 24.0F, -1.0F));

        partdefinition.addOrReplaceChild("FrontRightLeg", CubeListBuilder.create()
                        .texOffs(24, 20).addBox(1.0F, -3.0F, -2.0F, 0.0F, 2.0F, 1.0F, CubeDeformation.NONE)
                        .texOffs(20, 24).addBox(1.0F, -2.0F, -1.0F, 0.0F, 2.0F, 1.0F, CubeDeformation.NONE),
                PartPose.offset(-4.0F, 24.0F, -4.0F));

        partdefinition.addOrReplaceChild("BackRightLeg", CubeListBuilder.create()
                        .texOffs(22, 24).addBox(1.0F, -3.0F, -2.0F, 0.0F, 2.0F, 1.0F, CubeDeformation.NONE)
                        .texOffs(24, 23).addBox(1.0F, -2.0F, -1.0F, 0.0F, 2.0F, 1.0F, CubeDeformation.NONE),
                PartPose.offset(-4.0F, 24.0F, 3.0F));

        partdefinition.addOrReplaceChild("BackRightLeg2", CubeListBuilder.create()
                        .texOffs(22, 24).addBox(1.0F, -3.0F, -2.0F, 0.0F, 2.0F, 1.0F, CubeDeformation.NONE)
                        .texOffs(24, 23).addBox(1.0F, -2.0F, -1.0F, 0.0F, 2.0F, 1.0F, CubeDeformation.NONE),
                PartPose.offset(-4.0F, 24.0F, -1.0F));

        partdefinition.addOrReplaceChild("AntenneDroite", CubeListBuilder.create()
                        .texOffs(24, 20).addBox(1.0F, -3.0F, -1.0F, 0.0F, 1.0F, 1.0F, CubeDeformation.NONE)
                        .texOffs(24, 20).addBox(1.0F, -3.0F, -2.0F, 0.0F, 1.0F, 1.0F, CubeDeformation.NONE)
                        .texOffs(20, 24).addBox(1.0F, -2.0F, -1.0F, 0.0F, 2.0F, 1.0F, CubeDeformation.NONE),
                PartPose.offset(-4.0F, 17.0F, -6.0F));

        partdefinition.addOrReplaceChild("AntenneGauche", CubeListBuilder.create()
                        .texOffs(20, 24).addBox(1.0F, 0.0F, 0.0F, 0.0F, 2.0F, 1.0F, CubeDeformation.NONE)
                        .texOffs(24, 20).addBox(1.0F, -1.0F, 0.0F, 0.0F, 1.0F, 1.0F, CubeDeformation.NONE)
                        .texOffs(24, 20).addBox(1.0F, -1.0F, -1.0F, 0.0F, 1.0F, 1.0F, CubeDeformation.NONE),
                PartPose.offset(1.0F, 15.0F, -7.0F));

        partdefinition.addOrReplaceChild("left_wing", CubeListBuilder.create()
                        .texOffs(26, 20).addBox(0.0F, -2.0F, -1.0F, 0.0F, 2.0F, 1.0F, CubeDeformation.NONE)
                        .texOffs(20, 20).addBox(0.0F, -3.0F, 0.0F, 0.0F, 3.0F, 1.0F, CubeDeformation.NONE)
                        .texOffs(22, 20).addBox(0.0F, -4.0F, 1.0F, 0.0F, 3.0F, 1.0F, CubeDeformation.NONE)
                        .texOffs(0, 24).addBox(0.0F, -4.0F, 2.0F, 0.0F, 3.0F, 1.0F, CubeDeformation.NONE)
                        .texOffs(2, 24).addBox(0.0F, -5.0F, 3.0F, 0.0F, 3.0F, 1.0F, CubeDeformation.NONE)
                        .texOffs(26, 23).addBox(0.0F, -5.0F, 4.0F, 0.0F, 2.0F, 1.0F, CubeDeformation.NONE),
                PartPose.offset(2.0F, 16.0F, -1.0F));

        partdefinition.addOrReplaceChild("right_wing", CubeListBuilder.create()
                        .texOffs(4, 24).addBox(0.0F, -5.0F, 3.0F, 0.0F, 3.0F, 1.0F, CubeDeformation.NONE)
                        .texOffs(6, 24).addBox(0.0F, -4.0F, 2.0F, 0.0F, 3.0F, 1.0F, CubeDeformation.NONE)
                        .texOffs(8, 24).addBox(0.0F, -4.0F, 1.0F, 0.0F, 3.0F, 1.0F, CubeDeformation.NONE)
                        .texOffs(10, 24).addBox(0.0F, -3.0F, 0.0F, 0.0F, 3.0F, 1.0F, CubeDeformation.NONE)
                        .texOffs(26, 23).addBox(0.0F, -5.0F, 4.0F, 0.0F, 2.0F, 1.0F, CubeDeformation.NONE)
                        .texOffs(24, 26).addBox(0.0F, -2.0F, -1.0F, 0.0F, 2.0F, 1.0F, CubeDeformation.NONE),
                PartPose.offset(-3.0F, 16.0F, -1.0F));

        partdefinition.addOrReplaceChild("bb_main", CubeListBuilder.create()
                        .texOffs(20, 14).addBox(-3.0F, -7.0F, -8.0F, 5.0F, 4.0F, 2.0F, CubeDeformation.NONE)
                        .texOffs(0, 0).addBox(-3.0F, -8.0F, -6.0F, 5.0F, 5.0F, 9.0F, CubeDeformation.NONE),
                PartPose.offset(0.0F, 24.0F, 0.0F));

        return LayerDefinition.create(meshdefinition, 64, 64);
    }

    /**
     * Slight inflation (0.05F) prevents Z-fighting with the solid abdomen underneath.
     */
    public static ModelPart bakeGlowPart() {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild(
                "back_emissive",
                CubeListBuilder.create()
                        .texOffs(0, 14)
                        .addBox(-4.0F, -5.0F, -1.0F, 5.0F, 5.0F, 5.0F, new CubeDeformation(0.05F)),
                PartPose.offset(1.0F, 21.0F, 4.0F)
        );
        return LayerDefinition.create(mesh, 64, 64).bakeRoot();
    }

    @Override
    public void setupAnim(FireflyRenderer.FireflyRenderState state) {
        float angle = Mth.sin(state.ageInTicks * WING_FLAP_SPEED) * WING_FLAP_AMPLITUDE;
        this.leftWing.zRot = angle;
        this.rightWing.zRot = -angle;
    }

    public static class GlowModel extends EntityModel<FireflyRenderer.FireflyRenderState> {

        public GlowModel(ModelPart glowRoot) {
            super(glowRoot);
        }

        @Override
        public void setupAnim(FireflyRenderer.FireflyRenderState state) {}
    }
}