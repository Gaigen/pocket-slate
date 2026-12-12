package com.retroconsolemedia.remote;

import com.retroconsolemedia.PhoneItem;
import com.retroconsolemedia.RetroConsoleMedia;
import com.retroconsolemedia.ServerPhonePackets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import java.util.Set;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class PhoneRemote {
    public static final Identifier RECEIVER_ID = id("signal_receiver");
    private static final String LINKS_KEY = "retroconsole_media_receivers";
    private static final int MAX_LINKS = 8;
    private static SignalReceiverBlock receiverBlock;
    private static ServerPhonePackets packets;
    static BlockEntityType<SignalReceiver> RECEIVER_ENTITY;

    private PhoneRemote() {}

    public static SignalReceiverBlock createReceiverBlock() {
        receiverBlock = new SignalReceiverBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.COPPER_BLOCK)
                .setId(ResourceKey.create(Registries.BLOCK, RECEIVER_ID)));
        return receiverBlock;
    }

    public static SignalReceiverBlock receiverBlock() {
        return receiverBlock;
    }

    public static BlockItem createReceiverItem() {
        return new BlockItem(receiverBlock, new Item.Properties().setId(ResourceKey.create(Registries.ITEM, RECEIVER_ID)));
    }

    public static BlockEntityType<?> createReceiverType() {
        RECEIVER_ENTITY = new BlockEntityType<>(SignalReceiver::new, Set.of(receiverBlock));
        return RECEIVER_ENTITY;
    }

    public static void setNetwork(ServerPhonePackets transport) {
        packets = transport;
    }

    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % 15 != 0) return;
        for (var player : server.getPlayerList().getPlayers()) {
            if (isPhone(player.getMainHandItem()) || isPhone(player.getOffhandItem())) sendSnapshot(player);
        }
    }

    public static void pair(ServerPlayer player, ItemStack phone, BlockPos pos) {
        ServerLevel world = player.level();
        var chunk = loadedChunk(world, pos);
        if (player.isSpectator() || chunk == null || !world.mayInteract(player, pos)
                || !(chunk.getBlockEntity(pos, LevelChunk.EntityCreationType.CHECK) instanceof SignalReceiver receiver)) return;

        receiver.claim(player);
        if (!receiver.ownedBy(player)) {
            feedback(player, "not_owner");
            return;
        }
        var entries = new ArrayList<>(links(phone));
        if (entries.stream().anyMatch(link -> link.id().equals(receiver.id()))) {
            feedback(player, "already_paired");
            return;
        }
        if (entries.size() >= MAX_LINKS) {
            feedback(player, "limit");
            return;
        }
        entries.add(new Link(receiver.id(), world.dimension().identifier(), pos.immutable()));
        save(phone, entries);
        sendSnapshot(player);
        feedback(player, "paired");
    }

    static boolean hasInHand(ServerPlayer player, UUID receiver, BlockPos position) {
        var dimension = player.level().dimension().identifier();
        for (InteractionHand hand : InteractionHand.values()) {
            if (links(player.getItemInHand(hand)).stream().anyMatch(link ->
                    link.id().equals(receiver) && link.dimension().equals(dimension) && link.pos().equals(position))) return true;
        }
        return false;
    }

    public static List<Link> links(ItemStack phone) {
        if (!isPhone(phone)) return List.of();
        var tag = phone.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getListOrEmpty(LINKS_KEY);
        var links = new ArrayList<Link>();
        for (int i = 0; i < Math.min(tag.size(), MAX_LINKS); i++) {
            var entry = tag.getCompoundOrEmpty(i);
            var dimension = Identifier.tryParse(entry.getStringOr("Dimension", ""));
            var uuid = entry.read("Id", UUIDUtil.CODEC);
            var pos = entry.getLong("Pos");
            if (dimension != null && uuid.isPresent() && pos.isPresent()) {
                links.add(new Link(uuid.get(), dimension, BlockPos.of(pos.get())));
            }
        }
        return links;
    }

    private static void save(ItemStack phone, List<Link> links) {
        var entries = new ListTag();
        for (var link : links) {
            var entry = new CompoundTag();
            entry.store("Id", UUIDUtil.CODEC, link.id());
            entry.putString("Dimension", link.dimension().toString());
            entry.putLong("Pos", link.pos().asLong());
            entries.add(entry);
        }
        CustomData.update(DataComponents.CUSTOM_DATA, phone, tag -> tag.put(LINKS_KEY, entries));
    }

    public static void handle(ServerPlayer player, Command command) {
        if (player.isSpectator()) return;
        var phone = player.getItemInHand(command.hand());
        var entries = new ArrayList<>(links(phone));
        var target = entries.stream().filter(link -> link.id().equals(command.id())).findFirst().orElse(null);
        if (target == null) return;
        if (command.action() == Action.UNLINK) {
            entries.remove(target);
            save(phone, entries);
            sendSnapshot(player);
            return;
        }

        var world = player.level();
        var chunk = target.dimension().equals(world.dimension().identifier()) ? loadedChunk(world, target.pos()) : null;
        var receiver = receiver(player, target, chunk);
        if (receiver == null || !world.mayInteract(player, target.pos())) {
            feedback(player, "unavailable");
            sendSnapshot(player);
            return;
        }
        switch (command.action()) {
            case ACTIVATE -> receiver.activate(world);
            case TOGGLE -> receiver.configure(world, Mode.TOGGLE);
            case PULSE -> receiver.configure(world, Mode.PULSE);
            case PROXIMITY -> receiver.configure(world, Mode.PROXIMITY);
            case UNLINK -> {}
        }
        sendSnapshot(player);
    }

    private static void sendSnapshot(ServerPlayer player) {
        if (!packets.canSend(player, Snapshot.TYPE)) return;
        var world = player.level();
        Map<UUID, Entry> entries = new LinkedHashMap<>();
        for (InteractionHand hand : InteractionHand.values()) {
            for (var link : links(player.getItemInHand(hand))) {
                if (entries.containsKey(link.id())) continue;
                if (!link.dimension().equals(world.dimension().identifier())) {
                    entries.put(link.id(), new Entry(link.id(), Availability.OTHER_WORLD, Mode.TOGGLE, false));
                    continue;
                }

                var chunk = loadedChunk(world, link.pos());
                var target = receiver(player, link, chunk);
                var state = chunk == null ? Availability.UNLOADED
                        : target != null && world.mayInteract(player, link.pos()) ? Availability.READY : Availability.MISSING;
                entries.put(link.id(), new Entry(link.id(), state, target == null ? Mode.TOGGLE : target.mode(),
                        target != null && target.powered()));
            }
        }
        packets.send(player, new Snapshot(List.copyOf(entries.values())));
    }

    static LevelChunk loadedChunk(ServerLevel world, BlockPos pos) {
        return world.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()));
    }

    private static SignalReceiver receiver(ServerPlayer player, Link link, LevelChunk chunk) {
        if (chunk != null && chunk.getBlockEntity(link.pos(), LevelChunk.EntityCreationType.CHECK) instanceof SignalReceiver receiver
                && receiver.id().equals(link.id()) && receiver.ownedBy(player)) return receiver;
        return null;
    }

    private static boolean isPhone(ItemStack item) {
        return item.getItem() instanceof PhoneItem;
    }

    private static void feedback(ServerPlayer player, String key) {
        player.sendSystemMessage(Component.translatable("screen.retroconsole_media.remote." + key), true);
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(RetroConsoleMedia.MOD_ID, path);
    }

    public enum Mode { TOGGLE, PULSE, PROXIMITY }
    public enum Action { ACTIVATE, TOGGLE, PULSE, PROXIMITY, UNLINK }
    public enum Availability { READY, UNLOADED, OTHER_WORLD, MISSING }

    public record Link(UUID id, Identifier dimension, BlockPos pos) {}

    public record Entry(UUID id, Availability availability, Mode mode, boolean powered) {
        private Entry(FriendlyByteBuf buffer) {
            this(buffer.readUUID(), buffer.readEnum(Availability.class), buffer.readEnum(Mode.class), buffer.readBoolean());
        }

        private void write(FriendlyByteBuf buffer) {
            buffer.writeUUID(id);
            buffer.writeEnum(availability);
            buffer.writeEnum(mode);
            buffer.writeBoolean(powered);
        }
    }

    public record Command(InteractionHand hand, UUID id, Action action) implements CustomPacketPayload {
        public static final Type<Command> TYPE = new Type<>(PhoneRemote.id("receiver_command"));
        public static final StreamCodec<FriendlyByteBuf, Command> CODEC = StreamCodec.ofMember(Command::write, Command::new);

        private Command(FriendlyByteBuf buffer) {
            this(buffer.readEnum(InteractionHand.class), buffer.readUUID(), buffer.readEnum(Action.class));
        }

        private void write(FriendlyByteBuf buffer) {
            buffer.writeEnum(hand);
            buffer.writeUUID(id);
            buffer.writeEnum(action);
        }

        @Override
        public Type<Command> type() {
            return TYPE;
        }
    }

    public record Snapshot(List<Entry> entries) implements CustomPacketPayload {
        public static final Type<Snapshot> TYPE = new Type<>(PhoneRemote.id("receiver_snapshot"));
        public static final StreamCodec<FriendlyByteBuf, Snapshot> CODEC = StreamCodec.ofMember(Snapshot::write, Snapshot::new);

        private Snapshot(FriendlyByteBuf buffer) {
            this(buffer.readList(Entry::new));
        }

        private void write(FriendlyByteBuf buffer) {
            buffer.writeCollection(entries, (out, entry) -> entry.write(out));
        }

        @Override
        public Type<Snapshot> type() {
            return TYPE;
        }
    }
}
