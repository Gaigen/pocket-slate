package com.retroconsolemedia.mixin.client;

import com.retroconsolemedia.api.client.PhoneAppView;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
abstract class PhoneCameraHudMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void retroconsoleMedia$hideHudInViewfinder(GuiGraphics graphics, DeltaTracker time, CallbackInfo info) {
        if (Minecraft.getInstance().screen instanceof PhoneAppView phone && phone.hidesHandsAndHud()) info.cancel();
    }

    @Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
    private void retroconsoleMedia$keepCrosshairOffPhone(GuiGraphics graphics, DeltaTracker time, CallbackInfo info) {
        if (Minecraft.getInstance().screen instanceof PhoneAppView phone && phone.drawsHeldPanel()) info.cancel();
    }
}
