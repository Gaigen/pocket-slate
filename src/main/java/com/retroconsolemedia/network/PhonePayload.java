package com.retroconsolemedia.network;

import net.minecraft.resources.ResourceLocation;

public interface PhonePayload {
    Type<?> type();

    record Type<T extends PhonePayload>(ResourceLocation id) {}
}
