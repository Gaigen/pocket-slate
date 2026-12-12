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
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import com.retroconsolemedia.network.PhonePackets;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import com.retroconsolemedia.network.PhonePayload;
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
                new ResourceLocation(RetroConsoleMedia.MOD_ID, "phone"),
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
            public boolean canSend(ServerPlayer player, PhonePayload.Type<?> type) {
                return ServerPlayNetworking.canSend(player, type.id());
            }

            @Override
            public void send(ServerPlayer player, PhonePayload payload) {
                var buffer = PacketByteBufs.create();
                PhonePackets.encode(payload, buffer);
                ServerPlayNetworking.send(player, payload.type().id(), buffer);
            }
        };
        PhoneRemote.setNetwork(packets);
        ServerPlayNetworking.registerGlobalReceiver(PhoneSharing.Upload.TYPE.id(), (server, player, handler, buffer, responseSender) -> {
            var payload = PhoneSharing.Upload.CODEC.decode(buffer);
            server.execute(() -> PhoneSharing.frame(player, payload, packets));
        });
        ServerPlayNetworking.registerGlobalReceiver(PhoneSharing.Note.TYPE.id(), (server, player, handler, buffer, responseSender) -> {
            var payload = PhoneSharing.Note.CODEC.decode(buffer);
            server.execute(() -> PhoneSharing.note(player, payload));
        });
        ServerPlayNetworking.registerGlobalReceiver(PhoneRemote.Command.TYPE.id(), (server, player, handler, buffer, responseSender) -> {
            var payload = PhoneRemote.Command.CODEC.decode(buffer);
            server.execute(() -> PhoneRemote.handle(player, payload));
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            PhoneWeather.tick(server, packets);
            PhoneRemote.tick(server);
            PhoneSharing.tick(server, packets);
        });
    }
}
