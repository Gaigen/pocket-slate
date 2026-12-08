package com.retroconsolemedia.api.client;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.InteractionHand;

import java.util.Objects;
import java.util.function.Supplier;

/** Opening context for an app. Set the current screen to home when the app closes. */
public record PhoneAppContext(Screen home, PhoneOrientation orientation, Supplier<PhoneTheme> themeSource,
                              PhoneAppWindow window, InteractionHand hand, boolean handheld) {
    public PhoneAppContext(Screen home, PhoneOrientation orientation) {
        this(home, orientation, () -> PhoneTheme.DEFAULT);
    }

    public PhoneAppContext(Screen home, PhoneOrientation orientation, Supplier<PhoneTheme> themeSource) {
        this(home, orientation, themeSource, null, InteractionHand.MAIN_HAND);
    }

    public PhoneAppContext(Screen home, PhoneOrientation orientation, Supplier<PhoneTheme> themeSource,
                           PhoneAppWindow window) {
        this(home, orientation, themeSource, window, InteractionHand.MAIN_HAND);
    }

    public PhoneAppContext(Screen home, PhoneOrientation orientation, Supplier<PhoneTheme> themeSource,
                           PhoneAppWindow window, InteractionHand hand) {
        this(home, orientation, themeSource, window, hand, false);
    }

    public PhoneAppContext {
        Objects.requireNonNull(hand, "hand");
        Objects.requireNonNull(themeSource, "themeSource");
    }

    /** Read this while drawing so the app follows the current theme. */
    public PhoneTheme theme() {
        return themeSource.get();
    }

    public PhoneAppContext withHandheld(boolean inHand) {
        return new PhoneAppContext(home, orientation, themeSource, window, hand, inHand);
    }

    /** Preserve orientation, theme and handset when opening a child screen. */
    public PhoneAppContext withHome(Screen parent) {
        return new PhoneAppContext(parent, orientation, themeSource, window, hand, handheld);
    }
}
