package com.retroconsolemedia.client;

import com.retroconsolemedia.api.client.PhoneAppWindow;
import net.minecraft.world.InteractionHand;

/** Location of the rendered glass while a phone app is open. */
public interface PhoneSharedScreen {
    InteractionHand sharedHand();

    /** Screen coordinates of the glass, or null when the screen uses the held model. */
    PhoneAppWindow.Bounds sharedGlass();
}