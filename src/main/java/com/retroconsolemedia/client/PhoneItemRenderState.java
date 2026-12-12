package com.retroconsolemedia.client;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public interface PhoneItemRenderState {
    void setPhone(ItemStack stack, Player owner);
}
