package com.retroconsolemedia.client;

import com.retroconsolemedia.PhoneItem;
import com.retroconsolemedia.remote.PhoneRemote;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public final class PhoneRemoteClient {
    private static List<PhoneRemote.Entry> snapshot = List.of();
    private static BooleanSupplier canSend = () -> false;
    private static Consumer<PhoneRemote.Command> sender = command -> {};

    private PhoneRemoteClient() {}

    public static void setNetwork(BooleanSupplier available, Consumer<PhoneRemote.Command> send) {
        canSend = available;
        sender = send;
    }

    public static void receive(PhoneRemote.Snapshot payload) {
        snapshot = payload.entries();
    }

    public static void disconnect() {
        snapshot = List.of();
    }

    static InteractionHand heldHand(Minecraft game) {
        if (game.player != null && game.player.getMainHandItem().getItem() instanceof PhoneItem) return InteractionHand.MAIN_HAND;
        return InteractionHand.OFF_HAND;
    }

    static View view(Minecraft game, InteractionHand hand) {
        if (game.player == null || hand == null || !canSend.getAsBoolean()) return new View(false, List.of());
        var entries = new ArrayList<Device>();
        for (var link : PhoneRemote.links(game.player.getItemInHand(hand))) {
            var status = snapshot.stream().filter(entry -> entry.id().equals(link.id())).findFirst().orElse(null);
            var position = link.pos();
            var label = Component.translatable("screen.retroconsole_media.remote.device",
                    position.getX(), position.getY(), position.getZ());
            entries.add(new Device(link.id().toString(), label.getString(),
                    status == null ? "WAITING" : status.availability().name(),
                    status == null ? PhoneRemote.Mode.TOGGLE : status.mode(), status != null && status.powered()));
        }
        return new View(true, entries);
    }

    static boolean command(Minecraft game, InteractionHand hand, UUID id, PhoneRemote.Action action) {
        if (game.player == null || !canSend.getAsBoolean()
                || PhoneRemote.links(game.player.getItemInHand(hand)).stream().noneMatch(link -> link.id().equals(id))) return false;
        sender.accept(new PhoneRemote.Command(hand, id, action));
        return true;
    }

    record View(boolean supported, List<Device> devices) {}
    record Device(String id, String label, String availability, PhoneRemote.Mode mode, boolean powered) {}
}
