package com.retroconsolemedia.forge;

import com.retroconsolemedia.PhoneItem;
import com.retroconsolemedia.PhoneSharing;
import com.retroconsolemedia.RetroConsoleMedia;
import com.retroconsolemedia.ServerPhonePackets;
import com.retroconsolemedia.remote.PhoneRemote;
import com.retroconsolemedia.weather.PhoneWeather;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.registries.DeferredRegister;

@Mod(RetroConsoleMedia.MOD_ID)
public final class RetroConsoleMediaForge {
    private final DeferredRegister<Block> blocks = DeferredRegister.create(Registries.BLOCK, RetroConsoleMedia.MOD_ID);
    private final DeferredRegister<Item> items = DeferredRegister.create(Registries.ITEM, RetroConsoleMedia.MOD_ID);
    private final DeferredRegister<BlockEntityType<?>> blockEntities =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, RetroConsoleMedia.MOD_ID);
    private final DeferredRegister<CreativeModeTab> tabs =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, RetroConsoleMedia.MOD_ID);

    public RetroConsoleMediaForge() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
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
        ServerPhonePackets packets = PhoneForgeNetwork.register();
        PhoneRemote.setNetwork(packets);
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ServerTickEvent event) -> {
            if (event.phase != TickEvent.Phase.END) return;
            PhoneWeather.tick(event.getServer(), packets);
            PhoneRemote.tick(event.getServer());
            PhoneSharing.tick(event.getServer(), packets);
        });
    }
}
