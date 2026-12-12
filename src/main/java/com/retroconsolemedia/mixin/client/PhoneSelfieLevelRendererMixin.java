package com.retroconsolemedia.mixin.client;

import com.retroconsolemedia.client.PhoneSelfieRender;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.PostChain;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelRenderer.class)
abstract class PhoneSelfieLevelRendererMixin {
    @Inject(method = "getTransparencyChain", at = @At("HEAD"), cancellable = true)
    private void retroconsoleMedia$directPhoneLayers(CallbackInfoReturnable<PostChain> info) {
        if (PhoneSelfieRender.activeTarget() != null) info.setReturnValue(null);
    }

    @Inject(method = "shouldShowEntityOutlines", at = @At("HEAD"), cancellable = true)
    private void retroconsoleMedia$phoneOutlines(CallbackInfoReturnable<Boolean> info) {
        if (PhoneSelfieRender.activeTarget() != null) info.setReturnValue(false);
    }
}
