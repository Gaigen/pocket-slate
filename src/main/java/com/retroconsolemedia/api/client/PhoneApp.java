package com.retroconsolemedia.api.client;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

/** An app's launcher entry. Use a square PNG texture with a transparent background for its icon. */
public record PhoneApp(Identifier id, Component title, Identifier icon,
                       Set<PhoneOrientation> orientations, Function<PhoneAppContext, Screen> open) {
    public PhoneApp(Identifier id, Component title, Identifier icon,
                    Function<PhoneAppContext, Screen> open) {
        this(id, title, icon, Set.of(PhoneOrientation.PORTRAIT, PhoneOrientation.LANDSCAPE), open);
    }

    public PhoneApp {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(icon, "icon");
        orientations = Set.copyOf(orientations);
        if (orientations.isEmpty()) throw new IllegalArgumentException("An app requires an orientation");
        Objects.requireNonNull(open, "open");
    }
}
