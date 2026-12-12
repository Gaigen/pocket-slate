package com.retroconsolemedia.fabric;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.retroconsolemedia.PhoneSharing;
import com.retroconsolemedia.api.client.PhoneModule;
import com.retroconsolemedia.client.PhoneScreenShareClient;
import com.retroconsolemedia.client.PhoneRemoteClient;
import com.retroconsolemedia.client.PhoneWeatherClient;
import com.retroconsolemedia.client.RetroConsoleMediaClient;
import com.retroconsolemedia.remote.PhoneRemote;
import com.retroconsolemedia.weather.PhoneWeather;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import com.retroconsolemedia.network.PhonePackets;
import com.retroconsolemedia.network.PhonePayload;
import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.loader.api.FabricLoader;

import java.util.HashSet;
import java.util.List;
import java.util.stream.Stream;

public final class RetroConsoleMediaFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        var loader = FabricLoader.getInstance();
        var registered = new HashSet<List<String>>();
        var modules = Stream.concat(loader.getEntrypointContainers(PhoneModule.ENTRYPOINT, PhoneModule.class).stream(),
                        loader.getEntrypointContainers(PhoneModule.LEGACY_ENTRYPOINT, PhoneModule.class).stream())
                .filter(module -> registered.add(List.of(module.getProvider().getMetadata().getId(), module.getDefinition())))
                .map(module -> new RetroConsoleMediaClient.Module(module.getProvider().getMetadata().getId(), module::getEntrypoint))
                .toList();
        KeyBindingHelper.registerKeyBinding(RetroConsoleMediaClient.HELD_POINTER);
        var client = new RetroConsoleMediaClient(loader.isModLoaded("retroconsole_web"), modules);
        ClientTickEvents.END_CLIENT_TICK.register(client::tick);
        ClientLifecycleEvents.CLIENT_STOPPING.register(client::close);
        UseItemCallback.EVENT.register(client::use);
        CoreShaderRegistrationCallback.EVENT.register(context -> context.register(
                RetroConsoleMediaClient.VIEWFINDER_SHADER, DefaultVertexFormat.POSITION_TEX, RetroConsoleMediaClient::setViewfinderShader));
        PhoneRemoteClient.setNetwork(() -> ClientPlayNetworking.canSend(PhoneRemote.Command.TYPE.id()), RetroConsoleMediaFabricClient::send);
        ClientPlayNetworking.registerGlobalReceiver(PhoneRemote.Snapshot.TYPE.id(), (game, handler, buffer, responseSender) -> {
            var payload = PhoneRemote.Snapshot.CODEC.decode(buffer);
            game.execute(() -> PhoneRemoteClient.receive(payload));
        });
        ClientPlayNetworking.registerGlobalReceiver(PhoneWeather.Cycle.TYPE.id(), (game, handler, buffer, responseSender) -> {
            var payload = PhoneWeather.Cycle.CODEC.decode(buffer);
            game.execute(() -> PhoneWeatherClient.receive(payload));
        });
        PhoneScreenShareClient.setNetwork(type -> ClientPlayNetworking.canSend(type.id()), RetroConsoleMediaFabricClient::send);
        ClientPlayNetworking.registerGlobalReceiver(PhoneSharing.Audience.TYPE.id(), (game, handler, buffer, responseSender) -> {
            var payload = PhoneSharing.Audience.CODEC.decode(buffer);
            game.execute(() -> PhoneScreenShareClient.audience());
        });
        ClientPlayNetworking.registerGlobalReceiver(PhoneSharing.Display.TYPE.id(), (game, handler, buffer, responseSender) -> {
            var payload = PhoneSharing.Display.CODEC.decode(buffer);
            game.execute(() -> PhoneScreenShareClient.receive(payload));
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, minecraft) -> {
            PhoneScreenShareClient.disconnect();
            PhoneRemoteClient.disconnect();
            PhoneWeatherClient.disconnect();
        });
    }

    private static void send(PhonePayload payload) {
        var buffer = PacketByteBufs.create();
        PhonePackets.encode(payload, buffer);
        ClientPlayNetworking.send(payload.type().id(), buffer);
    }
}
