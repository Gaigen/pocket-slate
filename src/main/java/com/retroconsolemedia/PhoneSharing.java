package com.retroconsolemedia;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;
import java.util.WeakHashMap;

/** Relays the current phone display to players within the same part of the world. */
public final class PhoneSharing {
    public static final int EDGE = 256;
    public static final int SHORT_EDGE = 144;
    public static final int MAX_BYTES = 32 * 1024;
    public static final int RANGE = 16;
    private static final WeakHashMap<ServerPlayer, Budget> BUDGETS = new WeakHashMap<>();

    private PhoneSharing() {}

    public static void tick(MinecraftServer server, ServerPhonePackets network) {
        if (server.getTickCount() % 10 != 0) return;
        for (var player : server.getPlayerList().getPlayers()) {
            if (!network.canSend(player, Audience.TYPE)) continue;
            boolean listening = player.isAlive() && !player.isSpectator()
                    && (isPhone(player.getMainHandItem()) || isPhone(player.getOffhandItem()))
                    && player.serverLevel().players().stream().anyMatch(viewer -> nearby(player, viewer)
                            && network.canSend(viewer, Display.TYPE));
            if (listening) network.send(player, new Audience());
        }
    }

    public static void frame(ServerPlayer owner, Upload upload, ServerPhonePackets network) {
        if (upload.image.length < 4 || upload.image.length > MAX_BYTES
                || upload.image[0] != (byte) 0xff || upload.image[1] != (byte) 0xd8
                || !holds(owner, upload.hand, upload.handset)) return;
        var budget = BUDGETS.computeIfAbsent(owner, ignored -> new Budget());
        if (!budget.frame(owner.server.getTickCount())) return;
        var display = new Display(owner.getUUID(), upload.handset, upload.image);
        for (var viewer : owner.serverLevel().players()) {
            if (nearby(owner, viewer) && network.canSend(viewer, Display.TYPE)) network.send(viewer, display);
        }
    }

    public static void note(ServerPlayer owner, Note note) {
        if (note.pitch < 60 || note.pitch > 72 || !holds(owner, note.hand, note.handset)) return;
        var budget = BUDGETS.computeIfAbsent(owner, ignored -> new Budget());
        if (!budget.note(owner.server.getTickCount())) return;
        float pitch = (float) Math.pow(2, (note.pitch - 66) / 12.0);
        owner.serverLevel().playSound(owner, owner.getX(), owner.getY() + 1.2, owner.getZ(),
                SoundEvents.NOTE_BLOCK_HARP.value(), SoundSource.PLAYERS, .85f, pitch);
    }

    private static boolean nearby(ServerPlayer owner, ServerPlayer viewer) {
        return viewer != owner && owner.distanceToSqr(viewer) <= RANGE * RANGE && !owner.isInvisibleTo(viewer);
    }

    private static boolean holds(ServerPlayer owner, InteractionHand hand, UUID handset) {
        var stack = owner.getItemInHand(hand);
        return owner.isAlive() && !owner.isSpectator() && isPhone(stack) && handset.equals(PhoneItem.handsetId(stack));
    }

    private static boolean isPhone(ItemStack stack) {
        return stack.getItem() instanceof PhoneItem;
    }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> id(String key) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(RetroConsoleMedia.MOD_ID, key));
    }

    private static final class Budget {
        private int frameTick = Integer.MIN_VALUE / 2;
        private int noteTick = Integer.MIN_VALUE / 2;
        private int notes;

        boolean frame(int tick) {
            if (tick - frameTick < 2) return false;
            frameTick = tick;
            return true;
        }

        boolean note(int tick) {
            if (tick - noteTick >= 20) {
                noteTick = tick;
                notes = 0;
            }
            return ++notes <= 28;
        }
    }

    public record Audience() implements CustomPacketPayload {
        public static final Type<Audience> TYPE = id("phone_audience");
        public static final StreamCodec<FriendlyByteBuf, Audience> CODEC = StreamCodec.unit(new Audience());
        @Override public Type<Audience> type() { return TYPE; }
    }

    public record Upload(InteractionHand hand, UUID handset, byte[] image) implements CustomPacketPayload {
        public static final Type<Upload> TYPE = id("phone_frame_upload");
        public static final StreamCodec<FriendlyByteBuf, Upload> CODEC = StreamCodec.ofMember(Upload::write, Upload::new);

        private Upload(FriendlyByteBuf in) { this(in.readEnum(InteractionHand.class), in.readUUID(), in.readByteArray(MAX_BYTES)); }
        private void write(FriendlyByteBuf out) { out.writeEnum(hand).writeUUID(handset).writeByteArray(image); }
        @Override public Type<Upload> type() { return TYPE; }
    }

    public record Display(UUID player, UUID handset, byte[] image) implements CustomPacketPayload {
        public static final Type<Display> TYPE = id("phone_frame_display");
        public static final StreamCodec<FriendlyByteBuf, Display> CODEC = StreamCodec.ofMember(Display::write, Display::new);

        private Display(FriendlyByteBuf in) { this(in.readUUID(), in.readUUID(), in.readByteArray(MAX_BYTES)); }
        private void write(FriendlyByteBuf out) { out.writeUUID(player).writeUUID(handset).writeByteArray(image); }
        @Override public Type<Display> type() { return TYPE; }
    }

    public record Note(InteractionHand hand, UUID handset, int pitch) implements CustomPacketPayload {
        public static final Type<Note> TYPE = id("phone_piano_note");
        public static final StreamCodec<FriendlyByteBuf, Note> CODEC = StreamCodec.ofMember(Note::write, Note::new);

        private Note(FriendlyByteBuf in) { this(in.readEnum(InteractionHand.class), in.readUUID(), in.readUnsignedByte()); }
        private void write(FriendlyByteBuf out) { out.writeEnum(hand).writeUUID(handset).writeByte(pitch); }
        @Override public Type<Note> type() { return TYPE; }
    }
}