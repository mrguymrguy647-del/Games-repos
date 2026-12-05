package com.buildzero.playertwo.client;

import com.buildzero.playertwo.PlayerTwoEntity;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/** A player model that holds its head at a tilt and barely swings its arms. */
public class PlayerTwoModel extends PlayerModel<PlayerTwoEntity> {

    public PlayerTwoModel(ModelPart root, boolean slim) {
        super(root, slim);
    }

    @Override
    public void setupAnim(PlayerTwoEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks,
                          float netHeadYaw, float headPitch) {
        super.setupAnim(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
        if (entity.isRevealed()) {
            this.head.zRot = 0.0F;
        } else {
            this.head.zRot = 0.24F + Mth.sin(ageInTicks * 0.05F) * 0.03F;
            this.rightArm.xRot *= 0.15F;
            this.leftArm.xRot *= 0.15F;
            this.rightArm.zRot = 0.0F;
            this.leftArm.zRot = 0.0F;
        }
        this.hat.copyFrom(this.head);
        this.rightSleeve.copyFrom(this.rightArm);
        this.leftSleeve.copyFrom(this.leftArm);
    }
}
