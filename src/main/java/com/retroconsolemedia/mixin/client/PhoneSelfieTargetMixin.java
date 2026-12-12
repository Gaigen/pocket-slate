package com.retroconsolemedia.mixin.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.retroconsolemedia.client.PhoneSelfieRender;
import com.retroconsolemedia.api.client.PhoneAppCanvas;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
abstract class PhoneSelfieTargetMixin {
    @Inject(method = "getMainRenderTarget", at = @At("HEAD"), cancellable = true)
    private void retroconsoleMedia$heldSelfieTarget(CallbackInfoReturnable<RenderTarget> info) {
        var target = PhoneAppCanvas.activeTarget();
        if (target == null) target = PhoneSelfieRender.activeTarget();
        if (target != null) info.setReturnValue(target);
    }
}
