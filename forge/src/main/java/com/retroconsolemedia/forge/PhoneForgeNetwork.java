package com.retroconsolemedia.forge;

import com.retroconsolemedia.PhoneSharing;
import com.retroconsolemedia.RetroConsoleMedia;
import com.retroconsolemedia.ServerPhonePackets;
import com.retroconsolemedia.client.PhoneRemoteClient;
import com.retroconsolemedia.client.PhoneScreenShareClient;
import com.retroconsolemedia.client.PhoneWeatherClient;
import com.retroconsolemedia.network.PhoneCodec;
import com.retroconsolemedia.network.PhonePayload;
import com.retroconsolemedia.remote.PhoneRemote;
import com.retroconsolemedia.weather.PhoneWeather;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.BiConsumer;

final class PhoneForgeNetwork {
    private static final String VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(RetroConsoleMedia.MOD_ID, "phone"), () -> VERSION,
            NetworkRegistry.acceptMissingOr(VERSION), NetworkRegistry.acceptMissingOr(VERSION));
    private static final ServerPhonePackets SERVER = new ServerPhonePackets() {
        @Override public boolean canSend(ServerPlayer player, PhonePayload.Type<?> type) {
            return CHANNEL.isRemotePresent(player.connection.connection);
        }

        @Override public void send(ServerPlayer player, PhonePayload payload) {
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), payload);
        }
    };

    private PhoneForgeNetwork() {}

    static ServerPhonePackets register() {
        add(0, PhoneSharing.Audience.class, PhoneSharing.Audience.CODEC, NetworkDirection.PLAY_TO_CLIENT,
                (packet, ctx) -> PhoneScreenShareClient.audience());
        add(1, PhoneSharing.Display.class, PhoneSharing.Display.CODEC, NetworkDirection.PLAY_TO_CLIENT,
                (packet, ctx) -> PhoneScreenShareClient.receive(packet));
        add(2, PhoneWeather.Cycle.class, PhoneWeather.Cycle.CODEC, NetworkDirection.PLAY_TO_CLIENT,
                (packet, ctx) -> PhoneWeatherClient.receive(packet));
        add(3, PhoneRemote.Snapshot.class, PhoneRemote.Snapshot.CODEC, NetworkDirection.PLAY_TO_CLIENT,
                (packet, ctx) -> PhoneRemoteClient.receive(packet));
        add(4, PhoneSharing.Upload.class, PhoneSharing.Upload.CODEC, NetworkDirection.PLAY_TO_SERVER,
                (packet, ctx) -> PhoneSharing.frame(ctx.getSender(), packet, SERVER));
        add(5, PhoneSharing.Note.class, PhoneSharing.Note.CODEC, NetworkDirection.PLAY_TO_SERVER,
                (packet, ctx) -> PhoneSharing.note(ctx.getSender(), packet));
        add(6, PhoneRemote.Command.class, PhoneRemote.Command.CODEC, NetworkDirection.PLAY_TO_SERVER,
                (packet, ctx) -> PhoneRemote.handle(ctx.getSender(), packet));
        return SERVER;
    }

    private static <T extends PhonePayload> void add(int id, Class<T> type, PhoneCodec<T> codec,
                                                     NetworkDirection direction, BiConsumer<T, NetworkEvent.Context> receiver) {
        CHANNEL.messageBuilder(type, id, direction)
                .encoder(codec::encode)
                .decoder(codec::decode)
                .consumerMainThread((packet, context) -> receiver.accept(packet, context.get()))
                .add();
    }

    static boolean canSend() {
        var connection = Minecraft.getInstance().getConnection();
        return connection != null && CHANNEL.isRemotePresent(connection.getConnection());
    }

    static void sendToServer(PhonePayload payload) {
        CHANNEL.sendToServer(payload);
    }
}
