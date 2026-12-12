package com.retroconsolemedia.api.client;

import com.retroconsolemedia.client.PhoneHeldPointer;
import com.retroconsolemedia.client.RetroConsoleMediaClient;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

import java.util.function.Predicate;

/** Optional behavior for an app's Minecraft screen. */
public interface PhoneAppView {
    default boolean hidesHandsAndHud() { return true; }

    /** Return the pointer created by {@link #createPointer} while the app uses the held model. */
    default Pointer heldPointer() { return null; }

    /** Return true when the active screen draws its own panel on the held model. */
    default boolean drawsHeldPanel() { return false; }

    /** Panel texture with a bottom-left origin, or null until the first frame is ready. */
    default Identifier heldPanelTexture() { return null; }

    /** Creates a pointer that is projected onto the glass only for matching phone stacks. */
    static Pointer createPointer(Predicate<ItemStack> matches) {
        return createPointer(matches, false);
    }

    /** Creates a pointer with the optional menu button drawn over a running app. */
    static Pointer createPointer(Predicate<ItemStack> matches, boolean menuButton) {
        return new PhoneHeldPointer(matches, menuButton);
    }

    /** Tests the configured key for switching an expanded app to the held model. */
    static boolean isHeldControlKey(KeyEvent event) {
        return RetroConsoleMediaClient.HELD_POINTER.matches(event);
    }

    interface Pointer {
        boolean matches(ItemStack stack);

        /** Maps GUI coordinates to glass coordinates. Returns null before the projection is ready. */
        Point point(double x, double y, int guiWidth, int guiHeight);

        /** Clears the projection. Call when the screen closes or is initialized again. */
        void reset();

        /** Tests the same menu button that is drawn over the held app. */
        default boolean hitsMenuButton(double x, double y, int guiWidth, int guiHeight) { return false; }
    }

    /** Coordinates are normalized. The top left of the glass is (0, 0). */
    interface Point {
        float x();
        float y();

        default boolean inside() { return x() >= 0 && x() < 1 && y() >= 0 && y() < 1; }
    }

    /** Associates an expanded screen with its handset. Sharing also respects PhoneHeldApp.sharesDisplay. */
    interface Glass {
        InteractionHand sharedHand();

        /** GUI bounds for capture. Return null to skip capture of the expanded app. */
        PhoneAppWindow.Bounds sharedGlass();
    }
}
