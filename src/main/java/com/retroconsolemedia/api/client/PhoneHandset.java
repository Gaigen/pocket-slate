package com.retroconsolemedia.api.client;

import com.retroconsolemedia.PhoneItem;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

/** Identifies the physical handset used by an app, including when it moves between hands. */
public final class PhoneHandset {
    private final ItemStack openedStack;
    private UUID id;

    public PhoneHandset(ItemStack stack) {
        if (!isPhone(stack)) throw new IllegalArgumentException("Expected a Pocket Slate phone");
        openedStack = stack;
        id = PhoneItem.handsetId(stack);
    }

    public static boolean isPhone(ItemStack stack) {
        return stack.getItem() instanceof PhoneItem;
    }

    public static PhoneOrientation orientation(ItemStack stack) {
        return PhoneItem.isLandscape(stack) ? PhoneOrientation.LANDSCAPE : PhoneOrientation.PORTRAIT;
    }

    /** Whether the local player can currently enter or stay in two-handed phone control. */
    public static boolean canInteractInHand(Minecraft game) {
        var player = game.player;
        return player != null && player.isAlive() && !player.isSpectator() && !player.isInvisible()
                && !player.isScoping() && !player.isSleeping() && !game.options.hideGui
                && game.getCameraEntity() == player && game.options.getCameraType().isFirstPerson()
                && PhoneItem.usesBothHands(player);
    }

    /** Matches by the server-assigned handset identity, or by stack instance before it is assigned. */
    public boolean matches(ItemStack stack) {
        if (!isPhone(stack)) return false;
        if (id == null) id = PhoneItem.handsetId(openedStack);
        return stack == openedStack || id != null && id.equals(PhoneItem.handsetId(stack));
    }
}
