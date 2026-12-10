package com.retroconsolemedia.neoforge;

import com.retroconsolemedia.PhoneItem;
import com.retroconsolemedia.PhoneSharing;
import com.retroconsolemedia.client.PhoneScreenShareClient;
import com.retroconsolemedia.RetroConsoleMedia;
import com.retroconsolemedia.ServerPhonePackets;
import com.retroconsolemedia.client.PhoneRemoteClient;
import com.retroconsolemedia.client.PhoneWeatherClient;
import com.retroconsolemedia.remote.PhoneRemote;
import com.retroconsolemedia.weather.PhoneWeather;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(RetroConsoleMedia.MOD_ID)
public final class RetroConsoleMediaNeoForge {
    private final DeferredRegister.Blocks blocks = DeferredRegister.createBlocks(RetroConsoleMedia.MOD_ID);
    private final DeferredRegister.Items items = DeferredRegister.createItems(RetroConsoleMedia.MOD_ID);
    private final DeferredRegister<BlockEntityType<?>> blockEntities =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, RetroConsoleMedia.MOD_ID);
    private final DeferredRegister<CreativeModeTab> tabs =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, RetroConsoleMedia.MOD_ID);

    public RetroConsoleMediaNeoForge(IEventBus modBus) {
        blocks.register(PhoneRemote.RECEIVER_ID.getPath(), PhoneRemote::createReceiverBlock);
        var receiverItem = items.register(PhoneRemote.RECEIVER_ID.getPath(), PhoneRemote::createReceiverItem);
        var handset = items.register("phone", () -> new PhoneItem(new Item.Properties().stacksTo(1)));
        tabs.register(RetroConsoleMedia.DEVICE_TAB.getPath(), () -> CreativeModeTab.builder()
                .title(RetroConsoleMedia.DEVICE_TAB_TITLE)
                .icon(() -> handset.get().getDefaultInstance())
                .displayItems((parameters, output) -> {
                    output.accept(handset.get());
                    output.accept(receiverItem.get());
                }).build());
        blockEntities.register(PhoneRemote.RECEIVER_ID.getPath(), PhoneRemote::createReceiverType);
        blocks.register(modBus);
        items.register(modBus);
        blockEntities.register(modBus);
        tabs.register(modBus);

        modBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey().equals(CreativeModeTabs.TOOLS_AND_UTILITIES)) event.accept(handset.get());
            if (event.getTabKey().equals(CreativeModeTabs.REDSTONE_BLOCKS)) event.accept(receiverItem.get());
        });
        var packets = new ServerPhonePackets() {
            @Override
            public boolean canSend(ServerPlayer player, CustomPacketPayload.Type<?> type) {
                return NetworkRegistry.hasChannel(player.connection, type.id());
            }

            @Override
            public void send(ServerPlayer player, CustomPacketPayload payload) {
                PacketDistributor.sendToPlayer(player, payload);
            }
        };
        PhoneRemote.setNetwork(packets);
        modBus.addListener((RegisterPayloadHandlersEvent event) -> registerPackets(event, packets));
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> {
            PhoneWeather.tick(event.getServer(), packets);
            PhoneRemote.tick(event.getServer());
            PhoneSharing.tick(event.getServer(), packets);
        });
    }

    private void registerPackets(RegisterPayloadHandlersEvent event, ServerPhonePackets packets) {
        var registrar = event.registrar("1").optional();
        registrar.playToClient(PhoneSharing.Audience.TYPE, PhoneSharing.Audience.CODEC,
                (payload, context) -> PhoneScreenShareClient.audience());
        registrar.playToClient(PhoneSharing.Display.TYPE, PhoneSharing.Display.CODEC,
                (payload, context) -> PhoneScreenShareClient.receive(payload));
        registrar.playToServer(PhoneSharing.Upload.TYPE, PhoneSharing.Upload.CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) PhoneSharing.frame(player, payload, packets);
        });
        registrar.playToServer(PhoneSharing.Note.TYPE, PhoneSharing.Note.CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) PhoneSharing.note(player, payload);
        });
        registrar.playToClient(PhoneWeather.Cycle.TYPE, PhoneWeather.Cycle.CODEC,
                (payload, context) -> PhoneWeatherClient.receive(payload));
        registrar.playToClient(PhoneRemote.Snapshot.TYPE, PhoneRemote.Snapshot.CODEC,
                (payload, context) -> PhoneRemoteClient.receive(payload));
        registrar.playToServer(PhoneRemote.Command.TYPE, PhoneRemote.Command.CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) PhoneRemote.handle(player, payload);
        });
    }
}
