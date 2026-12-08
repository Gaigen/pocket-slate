package com.retroconsolemedia.api.client;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * A resizable home-screen readout. The phone renders it using the player's theme.
 * The supplier runs on the client thread while the widget is visible. Keep it cheap and side-effect free.
 * The linked app ID is optional and is resolved when the catalog is ready.
 */
public record PhoneWidget(ResourceLocation id, Component title, ResourceLocation appId, Supplier<Content> content) {
    public PhoneWidget(ResourceLocation id, Component title, Supplier<Content> content) {
        this(id, title, null, content);
    }

    public PhoneWidget {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(content, "content");
    }

    public record Content(Component value, Component detail) {
        public Content(Component value) {
            this(value, Component.empty());
        }

        public Content {
            Objects.requireNonNull(value, "value");
            Objects.requireNonNull(detail, "detail");
        }
    }
}
