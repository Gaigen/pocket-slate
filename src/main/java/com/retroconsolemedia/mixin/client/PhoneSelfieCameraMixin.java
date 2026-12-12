package com.retroconsolemedia.mixin.client;

import com.retroconsolemedia.client.PhoneOverlayScreen;
import com.retroconsolemedia.client.PhoneSelfieRender;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(Camera.class)
abstract class PhoneSelfieCameraMixin {
    @ModifyArg(method = "setup", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;getMaxZoom(D)D"))
    private double retroconsoleMedia$phoneSelfieDistance(double distance) {
        boolean selfie = PhoneSelfieRender.activeTarget() != null
                || Minecraft.getInstance().screen instanceof PhoneOverlayScreen phone && phone.phoneSelfie();
        return selfie ? distance * .46 : distance;
    }
}
