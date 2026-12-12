package com.retroconsolemedia.network;

import net.minecraft.network.FriendlyByteBuf;
import java.util.function.BiConsumer;
import java.util.function.Function;

public record PhoneCodec<T extends PhonePayload>(BiConsumer<T, FriendlyByteBuf> writer,
                                                 Function<FriendlyByteBuf, T> reader) {
    public static <T extends PhonePayload> PhoneCodec<T> of(BiConsumer<T, FriendlyByteBuf> writer,
                                                            Function<FriendlyByteBuf, T> reader) {
        return new PhoneCodec<>(writer, reader);
    }

    public static <T extends PhonePayload> PhoneCodec<T> unit(T instance) {
        return new PhoneCodec<>((packet, buffer) -> {}, buffer -> instance);
    }

    public T decode(FriendlyByteBuf buffer) {
        return reader.apply(buffer);
    }

    public void encode(T packet, FriendlyByteBuf buffer) {
        writer.accept(packet, buffer);
    }
}
