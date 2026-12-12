package com.retroconsolemedia;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public final class RetroConsoleMedia {
    public static final String MOD_ID = "retroconsole_media";
    public static final Identifier DEVICE_TAB = Identifier.fromNamespaceAndPath(MOD_ID, "devices");
    public static final Component DEVICE_TAB_TITLE = Component.translatable("itemGroup.retroconsole_media.devices");

    private RetroConsoleMedia() {}
}
