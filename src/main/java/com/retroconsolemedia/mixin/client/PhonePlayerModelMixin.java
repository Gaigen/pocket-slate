package com.retroconsolemedia.mixin.client;

import com.retroconsolemedia.PhoneItem;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
abstract class PhonePlayerModelMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
    private void retroconsoleMedia$poseWithPhone(AvatarRenderState state, CallbackInfo info) {
        if (!(state.getMainHandItemStack().getItem() instanceof PhoneItem)
                || !state.getUseItemStackForArm(state.mainArm.getOpposite()).isEmpty() || state.isVisuallySwimming || state.isFallFlying) return;
        var model = (PlayerModel) (Object) this;
        boolean landscape = PhoneItem.isLandscape(state.getMainHandItemStack());
        float inward = landscape ? 0.19f : 0.48f;
        model.rightArm.xRot = -1.16f;
        model.leftArm.xRot = -1.16f;
        model.rightArm.yRot = 0;
        model.leftArm.yRot = 0;
        model.rightArm.zRot = -inward;
        model.leftArm.zRot = inward;
    }
}
