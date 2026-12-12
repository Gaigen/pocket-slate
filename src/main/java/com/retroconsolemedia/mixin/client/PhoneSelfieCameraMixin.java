package com.retroconsolemedia.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.retroconsolemedia.client.PhoneOverlayScreen;
import com.retroconsolemedia.client.PhoneSelfieRender;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(Camera.class)
abstract class PhoneSelfieCameraMixin {
    @WrapOperation(method = "alignWithEntity", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/Options;getCameraType()Lnet/minecraft/client/CameraType;"))
    private CameraType retroconsoleMedia$heldCameraView(Options options, Operation<CameraType> original) {
        return PhoneSelfieRender.isHeldCamera((Camera) (Object) this) ? CameraType.THIRD_PERSON_FRONT : original.call(options);
    }

    @ModifyArg(method = "alignWithEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;getMaxZoom(F)F"))
    private float retroconsoleMedia$phoneSelfieDistance(float distance) {
        boolean selfie = PhoneSelfieRender.isHeldCamera((Camera) (Object) this)
                || Minecraft.getInstance().screen instanceof PhoneOverlayScreen phone && phone.phoneSelfie();
        return selfie ? distance * .46f : distance;
    }
}
