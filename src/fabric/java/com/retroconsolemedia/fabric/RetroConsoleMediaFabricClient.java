package com.retroconsolemedia.fabric;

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
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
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
        KeyMappingHelper.registerKeyMapping(RetroConsoleMediaClient.HELD_POINTER);
        var client = new RetroConsoleMediaClient(loader.isModLoaded("retroconsole_web"), modules);
        ClientTickEvents.END_CLIENT_TICK.register(client::tick);
        ClientLifecycleEvents.CLIENT_STOPPING.register(client::close);
        UseItemCallback.EVENT.register(client::use);
        PhoneRemoteClient.setNetwork(() -> ClientPlayNetworking.canSend(PhoneRemote.Command.TYPE), ClientPlayNetworking::send);
        ClientPlayNetworking.registerGlobalReceiver(PhoneRemote.Snapshot.TYPE, (payload, context) -> PhoneRemoteClient.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(PhoneWeather.Cycle.TYPE, (payload, context) -> PhoneWeatherClient.receive(payload));
        PhoneScreenShareClient.setNetwork(ClientPlayNetworking::canSend, ClientPlayNetworking::send);
        ClientPlayNetworking.registerGlobalReceiver(PhoneSharing.Audience.TYPE, (payload, context) -> PhoneScreenShareClient.audience());
        ClientPlayNetworking.registerGlobalReceiver(PhoneSharing.Display.TYPE, (payload, context) -> PhoneScreenShareClient.receive(payload));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, minecraft) -> {
            PhoneScreenShareClient.disconnect();
            PhoneRemoteClient.disconnect();
            PhoneWeatherClient.disconnect();
        });
    }
}
