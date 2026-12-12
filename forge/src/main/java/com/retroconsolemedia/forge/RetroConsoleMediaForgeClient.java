package com.retroconsolemedia.forge;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.retroconsolemedia.RetroConsoleMedia;
import com.retroconsolemedia.api.forge.RegisterPhoneModulesEvent;
import com.retroconsolemedia.client.PhoneRemoteClient;
import com.retroconsolemedia.client.PhoneScreenShareClient;
import com.retroconsolemedia.client.PhoneWeatherClient;
import com.retroconsolemedia.client.RetroConsoleMediaClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.ModLoader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.GameShuttingDownEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

import java.io.IOException;
import java.util.ArrayList;

@Mod.EventBusSubscriber(modid = RetroConsoleMedia.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class RetroConsoleMediaForgeClient {
    @SubscribeEvent
    public static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(RetroConsoleMediaClient.HELD_POINTER);
    }

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            var modules = new ArrayList<RetroConsoleMediaClient.Module>();
            ModLoader.get().postEvent(new RegisterPhoneModulesEvent((provider, module) ->
                    modules.add(new RetroConsoleMediaClient.Module(provider, module))));
            var client = new RetroConsoleMediaClient(ModList.get().isLoaded("retroconsole_web"), modules);
            MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent tick) -> {
                if (tick.phase == TickEvent.Phase.END) client.tick(Minecraft.getInstance());
            });
            MinecraftForge.EVENT_BUS.addListener((GameShuttingDownEvent ignored) -> client.close(Minecraft.getInstance()));
            MinecraftForge.EVENT_BUS.addListener((PlayerInteractEvent.RightClickItem click) -> {
                var result = client.use(click.getEntity(), click.getLevel(), click.getHand()).getResult();
                if (result.consumesAction()) {
                    click.setCancellationResult(result);
                    click.setCanceled(true);
                }
            });
            PhoneRemoteClient.setNetwork(PhoneForgeNetwork::canSend, PhoneForgeNetwork::sendToServer);
            PhoneScreenShareClient.setNetwork(type -> PhoneForgeNetwork.canSend(), PhoneForgeNetwork::sendToServer);
            MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut ignored) -> {
                PhoneScreenShareClient.disconnect();
                PhoneRemoteClient.disconnect();
                PhoneWeatherClient.disconnect();
            });
        });
    }

    @SubscribeEvent
    public static void registerShaders(RegisterShadersEvent event) {
        try {
            var shader = new ShaderInstance(event.getResourceProvider(), RetroConsoleMediaClient.VIEWFINDER_SHADER,
                    DefaultVertexFormat.POSITION_TEX);
            event.registerShader(shader, RetroConsoleMediaClient::setViewfinderShader);
        } catch (IOException error) {
            throw new IllegalStateException("Could not load the phone viewfinder shader", error);
        }
    }
}
