package com.retroconsolemedia.api.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** An app that can keep running while its handset is held in the world. */
public interface PhoneHeldApp {
    void tick(Minecraft minecraft);

    Screen resume(Minecraft minecraft, PhoneAppContext context);

    /** Claim the handset while the app owns its display, including before the first frame. */
    default boolean ownsDisplay(Minecraft minecraft, ItemStack handset) { return false; }

    Frame frame(Minecraft minecraft, ItemStack handset);

    /** Updates a held display while the player is in the world with no GUI open. */
    default void renderDisplay(Minecraft minecraft) {}

    /** Return false for a display with content that must stay on the local client. */
    default boolean sharesDisplay(Minecraft minecraft, ItemStack handset) { return true; }

    default void close(Minecraft minecraft) {}

    /** A live texture, or a status to show while the app has no frame to draw. */
    record Frame(ResourceLocation texture, float aspect, Component status, boolean flippedY) {
        public Frame(ResourceLocation texture, float aspect, Component status) {
            this(texture, aspect, status, false);
        }

        public Frame(ResourceLocation texture, float aspect) {
            this(texture, aspect, null);
        }

        public static Frame waiting(Component status) {
            return new Frame(null, 1, status);
        }
    }
}
