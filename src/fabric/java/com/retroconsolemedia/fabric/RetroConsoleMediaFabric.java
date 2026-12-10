package com.retroconsolemedia.fabric;

import com.retroconsolemedia.PhoneItem;
import com.retroconsolemedia.PhoneSharing;
import com.retroconsolemedia.RetroConsoleMedia;
import com.retroconsolemedia.ServerPhonePackets;
import com.retroconsolemedia.remote.PhoneRemote;
import com.retroconsolemedia.weather.PhoneWeather;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;

public final class RetroConsoleMediaFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        Registry.register(BuiltInRegistries.BLOCK, PhoneRemote.RECEIVER_ID, PhoneRemote.createReceiverBlock());
        var receiverItem = Registry.register(BuiltInRegistries.ITEM, PhoneRemote.RECEIVER_ID, PhoneRemote.createReceiverItem());
        Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, PhoneRemote.RECEIVER_ID, PhoneRemote.createReceiverType());
        var phone = Registry.register(BuiltInRegistries.ITEM,
                ResourceLocation.fromNamespaceAndPath(RetroConsoleMedia.MOD_ID, "phone"),
                new PhoneItem(new Item.Properties().stacksTo(1)));
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(contents -> contents.accept(phone));
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.REDSTONE_BLOCKS).register(contents -> contents.accept(receiverItem));
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, RetroConsoleMedia.DEVICE_TAB, FabricItemGroup.builder()
                .title(RetroConsoleMedia.DEVICE_TAB_TITLE)
                .icon(phone::getDefaultInstance)
                .displayItems((parameters, output) -> {
                    output.accept(phone);
                    output.accept(receiverItem);
                }).build());

        var packets = new ServerPhonePackets() {
            @Override
            public boolean canSend(ServerPlayer player, CustomPacketPayload.Type<?> type) {
                return ServerPlayNetworking.canSend(player, type);
            }

            @Override
            public void send(ServerPlayer player, CustomPacketPayload payload) {
                ServerPlayNetworking.send(player, payload);
            }
        };
        PhoneRemote.setNetwork(packets);
        PayloadTypeRegistry.playS2C().register(PhoneSharing.Audience.TYPE, PhoneSharing.Audience.CODEC);
        PayloadTypeRegistry.playS2C().register(PhoneSharing.Display.TYPE, PhoneSharing.Display.CODEC);
        PayloadTypeRegistry.playC2S().register(PhoneSharing.Upload.TYPE, PhoneSharing.Upload.CODEC);
        PayloadTypeRegistry.playC2S().register(PhoneSharing.Note.TYPE, PhoneSharing.Note.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(PhoneSharing.Upload.TYPE,
                (payload, context) -> PhoneSharing.frame(context.player(), payload, packets));
        ServerPlayNetworking.registerGlobalReceiver(PhoneSharing.Note.TYPE,
                (payload, context) -> PhoneSharing.note(context.player(), payload));
        PayloadTypeRegistry.playS2C().register(PhoneWeather.Cycle.TYPE, PhoneWeather.Cycle.CODEC);
        PayloadTypeRegistry.playS2C().register(PhoneRemote.Snapshot.TYPE, PhoneRemote.Snapshot.CODEC);
        PayloadTypeRegistry.playC2S().register(PhoneRemote.Command.TYPE, PhoneRemote.Command.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(PhoneRemote.Command.TYPE, (command, context) -> PhoneRemote.handle(context.player(), command));
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            PhoneWeather.tick(server, packets);
            PhoneRemote.tick(server);
            PhoneSharing.tick(server, packets);
        });
    }
}
