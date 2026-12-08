package com.retroconsolemedia.mixin.client;

import com.retroconsolemedia.client.RetroConsoleMediaClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
abstract class PhoneWorldCaptureMixin {
    @Inject(method = "renderLevel", at = @At("RETURN"))
    private void retroconsoleMedia$captureWorld(CallbackInfo info) {
        RetroConsoleMediaClient.captureWorld(Minecraft.getInstance());
    }
}
