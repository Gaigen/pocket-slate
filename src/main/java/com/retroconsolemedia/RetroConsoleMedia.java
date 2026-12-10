package com.retroconsolemedia;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public final class RetroConsoleMedia {
    public static final String MOD_ID = "retroconsole_media";
    public static final ResourceLocation DEVICE_TAB = ResourceLocation.fromNamespaceAndPath(MOD_ID, "devices");
    public static final Component DEVICE_TAB_TITLE = Component.translatable("itemGroup.retroconsole_media.devices");

    private RetroConsoleMedia() {}
}
