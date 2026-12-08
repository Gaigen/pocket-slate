package com.retroconsolemedia.neoforge;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.retroconsolemedia.RetroConsoleMedia;
import com.retroconsolemedia.api.neoforge.RegisterPhoneModulesEvent;
import com.retroconsolemedia.client.PhoneRemoteClient;
import com.retroconsolemedia.client.PhoneScreenShareClient;
import com.retroconsolemedia.client.PhoneWeatherClient;
import com.retroconsolemedia.client.RetroConsoleMediaClient;
import com.retroconsolemedia.remote.PhoneRemote;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.ModLoader;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.GameShuttingDownEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

import java.io.IOException;
import java.util.ArrayList;

@Mod(value = RetroConsoleMedia.MOD_ID, dist = Dist.CLIENT)
public final class RetroConsoleMediaNeoForgeClient {
    public RetroConsoleMediaNeoForgeClient(IEventBus modBus) {
        modBus.addListener(this::setup);
        modBus.addListener(this::registerShaders);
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
                var result = client.use(click.getEntity(), click.getLevel(), click.getHand()).getResult();
                if (result.consumesAction()) {
                    click.setCancellationResult(result);
                    click.setCanceled(true);
                }
            });
            PhoneRemoteClient.setNetwork(() -> {
                var connection = Minecraft.getInstance().getConnection();
                return connection != null && NetworkRegistry.hasChannel(connection, PhoneRemote.Command.TYPE.id());
            }, PacketDistributor::sendToServer);
            PhoneScreenShareClient.setNetwork(type -> {
                var connection = Minecraft.getInstance().getConnection();
                return connection != null && NetworkRegistry.hasChannel(connection, type.id());
            }, PacketDistributor::sendToServer);
            NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut ignored) -> {
                PhoneScreenShareClient.disconnect();
                PhoneRemoteClient.disconnect();
                PhoneWeatherClient.disconnect();
            });
        });
    }

    private void registerShaders(RegisterShadersEvent event) {
        try {
            var shader = new ShaderInstance(event.getResourceProvider(), RetroConsoleMediaClient.VIEWFINDER_SHADER,
                    DefaultVertexFormat.POSITION_TEX);
            event.registerShader(shader, RetroConsoleMediaClient::setViewfinderShader);
        } catch (IOException error) {
            throw new IllegalStateException("Could not load the phone viewfinder shader", error);
        }
    }
}
