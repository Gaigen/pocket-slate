package com.retroconsolemedia.neoforge;

import com.retroconsolemedia.RetroConsoleMedia;
import com.retroconsolemedia.api.neoforge.RegisterPhoneModulesEvent;
import com.retroconsolemedia.client.PhoneRemoteClient;
import com.retroconsolemedia.client.PhoneScreenShareClient;
import com.retroconsolemedia.client.PhoneWeatherClient;
import com.retroconsolemedia.client.RetroConsoleMediaClient;
import com.retroconsolemedia.remote.PhoneRemote;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.ModLoader;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.GameShuttingDownEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

import java.util.ArrayList;

@Mod(value = RetroConsoleMedia.MOD_ID, dist = Dist.CLIENT)
public final class RetroConsoleMediaNeoForgeClient {
    public RetroConsoleMediaNeoForgeClient(IEventBus modBus) {
        modBus.addListener(this::setup);
        modBus.addListener((RegisterKeyMappingsEvent event) -> event.register(RetroConsoleMediaClient.HELD_POINTER));
    }

    private void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            var modules = new ArrayList<RetroConsoleMediaClient.Module>();
            ModLoader.postEvent(new RegisterPhoneModulesEvent((provider, module) ->
                    modules.add(new RetroConsoleMediaClient.Module(provider, module))));
            var client = new RetroConsoleMediaClient(ModList.get().isLoaded("retroconsole_web"), modules);
            NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post ignored) -> client.tick(Minecraft.getInstance()));
            NeoForge.EVENT_BUS.addListener((GameShuttingDownEvent ignored) -> client.close(Minecraft.getInstance()));
            NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.RightClickItem click) -> {
                var result = client.use(click.getEntity(), click.getLevel(), click.getHand());
                if (result.consumesAction()) {
                    click.setCancellationResult(result);
                    click.setCanceled(true);
                }
            });
            PhoneRemoteClient.setNetwork(() -> {
                var connection = Minecraft.getInstance().getConnection();
                return connection != null && NetworkRegistry.hasChannel(connection, PhoneRemote.Command.TYPE.id());
            }, RetroConsoleMediaNeoForgeClient::sendToServer);
            PhoneScreenShareClient.setNetwork(type -> {
                var connection = Minecraft.getInstance().getConnection();
                return connection != null && NetworkRegistry.hasChannel(connection, type.id());
            }, RetroConsoleMediaNeoForgeClient::sendToServer);
            NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut ignored) -> {
                PhoneScreenShareClient.disconnect();
                PhoneRemoteClient.disconnect();
                PhoneWeatherClient.disconnect();
            });
        });
    }

    private static void sendToServer(CustomPacketPayload payload) {
        var connection = Minecraft.getInstance().getConnection();
        if (connection != null) connection.send(new ServerboundCustomPayloadPacket(payload));
    }
}
