package com.buildzero.playertwo.client;

import com.buildzero.playertwo.PlayerTwoEntity;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Normally: head held at a tilt, arms that barely swing.
 * During an encounter: the head swells and shakes, and both arms snap forward, reaching for you.
 */
public class PlayerTwoModel extends PlayerModel<PlayerTwoEntity> {

    public PlayerTwoModel(ModelPart root, boolean slim) {
        super(root, slim);
    }

    @Override
    public void setupAnim(PlayerTwoEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks,
                          float netHeadYaw, float headPitch) {
        super.setupAnim(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
        float scale;
        if (entity.isRevealed()) {
            int seed = (int) (ageInTicks * 4.0F) + entity.getId() * 17;
            this.head.yRot += FaceLayer.noise(seed, 3) * 0.35F;
            this.head.xRot += FaceLayer.noise(seed, 4) * 0.25F;
            this.head.zRot = FaceLayer.noise(seed, 5) * 0.45F;
            this.rightArm.xRot = -1.55F + FaceLayer.noise(seed, 6) * 0.15F;
            this.leftArm.xRot = -1.55F + FaceLayer.noise(seed, 7) * 0.15F;
            this.rightArm.yRot = -0.12F;
            this.leftArm.yRot = 0.12F;
            this.rightArm.zRot = 0.0F;
            this.leftArm.zRot = 0.0F;
            scale = 1.35F;
        } else {
            this.head.zRot = 0.24F + Mth.sin(ageInTicks * 0.05F) * 0.03F;
            this.rightArm.xRot *= 0.15F;
            this.leftArm.xRot *= 0.15F;
            this.rightArm.zRot = 0.0F;
            this.leftArm.zRot = 0.0F;
            scale = 1.0F;
        }
        this.head.xScale = scale;
        this.head.yScale = scale;
        this.head.zScale = scale;
        this.hat.copyFrom(this.head);
        this.hat.xScale = scale;
        this.hat.yScale = scale;
        this.hat.zScale = scale;
        this.rightSleeve.copyFrom(this.rightArm);
        this.leftSleeve.copyFrom(this.leftArm);
    }
}
