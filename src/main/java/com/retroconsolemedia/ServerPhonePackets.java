package com.retroconsolemedia;

import com.retroconsolemedia.network.PhonePayload;
import net.minecraft.server.level.ServerPlayer;

public interface ServerPhonePackets {
    boolean canSend(ServerPlayer player, PhonePayload.Type<?> type);

    void send(ServerPlayer player, PhonePayload payload);
}
