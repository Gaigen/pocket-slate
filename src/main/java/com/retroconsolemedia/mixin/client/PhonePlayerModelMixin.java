package com.retroconsolemedia.mixin.client;

import com.retroconsolemedia.PhoneItem;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
abstract class PhonePlayerModelMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void retroconsoleMedia$poseWithPhone(LivingEntity entity, float limbSwing, float limbSwingAmount,
                                                 float age, float headYaw, float headPitch, CallbackInfo info) {
        if (!(entity instanceof Player) || !PhoneItem.usesBothHands(entity)) {
            return;
        }

        var model = (PlayerModel<?>) (Object) this;
        boolean landscape = PhoneItem.isLandscape(entity.getMainHandItem());
        float inward = landscape ? 0.19f : 0.48f;
        model.rightArm.xRot = -1.16f;
        model.leftArm.xRot = -1.16f;
        model.rightArm.yRot = 0;
        model.leftArm.yRot = 0;
        model.rightArm.zRot = -inward;
        model.leftArm.zRot = inward;
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftSleeve.copyFrom(model.leftArm);
    }
}
