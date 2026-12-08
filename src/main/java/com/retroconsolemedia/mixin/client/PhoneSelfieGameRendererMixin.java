package com.retroconsolemedia.mixin.client;

import com.retroconsolemedia.client.PhoneSelfieRender;
import com.retroconsolemedia.client.PhoneScreenShareClient;
import com.retroconsolemedia.client.RetroConsoleMediaClient;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class PhoneSelfieGameRendererMixin {
    @Shadow @Final private Minecraft minecraft;

    @Inject(method = "render", at = @At("TAIL"))
    private void retroconsoleMedia$renderHeldSelfie(DeltaTracker tracker, boolean renderLevel, CallbackInfo info) {
        if (renderLevel) {
            PhoneSelfieRender.render(minecraft, tracker);
            PhoneScreenShareClient.capture(minecraft);
            RetroConsoleMediaClient.renderHeldApps(minecraft);
        }
    }
}
