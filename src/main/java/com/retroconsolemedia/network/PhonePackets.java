package com.retroconsolemedia.network;

import com.retroconsolemedia.PhoneSharing;
import com.retroconsolemedia.remote.PhoneRemote;
import com.retroconsolemedia.weather.PhoneWeather;
import net.minecraft.network.FriendlyByteBuf;
import java.util.Map;

public final class PhonePackets {
    private static final Map<PhonePayload.Type<?>, PhoneCodec<?>> CODECS = Map.of(
            PhoneSharing.Audience.TYPE, PhoneSharing.Audience.CODEC,
            PhoneSharing.Display.TYPE, PhoneSharing.Display.CODEC,
            PhoneSharing.Upload.TYPE, PhoneSharing.Upload.CODEC,
            PhoneSharing.Note.TYPE, PhoneSharing.Note.CODEC,
            PhoneWeather.Cycle.TYPE, PhoneWeather.Cycle.CODEC,
            PhoneRemote.Snapshot.TYPE, PhoneRemote.Snapshot.CODEC,
            PhoneRemote.Command.TYPE, PhoneRemote.Command.CODEC);

    private PhonePackets() {}

    @SuppressWarnings("unchecked")
    public static void encode(PhonePayload payload, FriendlyByteBuf buffer) {
        var codec = (PhoneCodec<PhonePayload>) CODECS.get(payload.type());
        if (codec == null) throw new IllegalArgumentException("Unregistered phone payload " + payload.type().id());
        codec.encode(payload, buffer);
    }
}
