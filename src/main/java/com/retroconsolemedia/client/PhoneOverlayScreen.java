package com.retroconsolemedia.client;

import com.retroconsolemedia.api.client.PhoneAppView;
import com.retroconsolemedia.api.client.PhoneHandset;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

/** Supplies rendering and grip behavior for a phone screen. */
public interface PhoneOverlayScreen extends PhoneAppView {
    default boolean hidesHandsAndHud() { return true; }

    default boolean phoneSelfie() { return false; }

    default PhoneHeldPointer heldPointer() { return null; }

    /** The active native panel, if this screen draws its UI on the held model. */
    default boolean drawsHeldPanel() { return false; }

    /** OpenGL texture with its origin at the bottom left. */
    default ResourceLocation heldPanelTexture() { return null; }

    static boolean showsHeldDisplay(Minecraft game) {
        return game.screen == null || game.screen instanceof PhoneAppView phone && !phone.hidesHandsAndHud();
    }

    static boolean canInteractWithHeldPhone(Minecraft game) {
        return PhoneHandset.canInteractInHand(game);
    }
}
