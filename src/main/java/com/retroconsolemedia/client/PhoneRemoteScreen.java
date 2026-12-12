package com.retroconsolemedia.client;

import com.retroconsolemedia.api.client.PhoneAppContext;
import com.retroconsolemedia.remote.PhoneRemote;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

final class PhoneRemoteScreen extends PhoneListScreen {
    private InteractionHand hand;

    PhoneRemoteScreen(PhoneAppContext context, PhonePreferences preferences) {
        super("app.remote", context, preferences);
    }

    @Override
    protected void init() {
        hand = PhoneRemoteClient.heldHand(minecraft);
        super.init();
    }

    @Override
    protected List<Row> rows() {
        return PhoneRemoteClient.view(minecraft, hand).devices().stream().map(device ->
                new Row(Component.literal(device.label()), state(device), () ->
                        minecraft.setScreen(new Controls(UUID.fromString(device.id()))))).toList();
    }

    @Override
    protected String emptyMessage() {
        return PhoneRemoteClient.view(minecraft, hand).supported() ? "remote.empty" : "remote.unsupported";
    }

    private static Component state(PhoneRemoteClient.Device device) {
        String suffix = device.availability().equals("READY") ? device.powered() ? "on" : "off"
                : device.availability().toLowerCase(Locale.ROOT);
        return text("remote." + suffix);
    }

    private final class Controls extends PhoneAppScreen {
        private final UUID id;
        private Button mode;
        private Button activate;

        Controls(UUID id) {
            super("app.remote", PhoneRemoteScreen.this.context.withHome(PhoneRemoteScreen.this),
                    PhoneRemoteScreen.this.preferences);
            this.id = id;
        }

        @Override
        protected void init() {
            super.init();
            mode = action("remote.mode.toggle", left(), top() + 38, contentWidth(), Tone.SOFT, () -> {
                var current = device();
                if (current == null) return;
                PhoneRemote.Action action = switch (current.mode()) {
                    case TOGGLE -> PhoneRemote.Action.PULSE;
                    case PULSE -> PhoneRemote.Action.PROXIMITY;
                    case PROXIMITY -> PhoneRemote.Action.TOGGLE;
                };
                PhoneRemoteClient.command(minecraft, hand, id, action);
            });
            activate = primary("remote.activate", () ->
                    PhoneRemoteClient.command(minecraft, hand, id, PhoneRemote.Action.ACTIVATE));
            headerAction("remote.unlink", () -> {
                if (PhoneRemoteClient.command(minecraft, hand, id, PhoneRemote.Action.UNLINK)) onClose();
            });
            tick();
        }

        @Override
        public void tick() {
            var device = device();
            boolean ready = device != null && device.availability().equals("READY");
            mode.active = ready;
            activate.active = ready && device.mode() != PhoneRemote.Mode.PROXIMITY;
            if (device != null) {
                mode.setMessage(text("remote.mode." + device.mode().name().toLowerCase(Locale.ROOT)));
                activate.setMessage(text(switch (device.mode()) {
                    case TOGGLE -> device.powered() ? "remote.switch_off" : "remote.switch_on";
                    case PULSE -> "remote.activate";
                    case PROXIMITY -> "remote.mode.proximity";
                }));
            }
        }

        @Override
        public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
            super.extractBackground(graphics, mouseX, mouseY, delta);
            var device = device();
            if (device == null) return;
            int center = panelX + panelWidth / 2;
            centered(graphics, Component.literal(device.label()), center, top() + 4, contentWidth(), 1, palette().text());
            centered(graphics, state(device), center, top() + 18, contentWidth(), 1, palette().mutedText());
        }

        private PhoneRemoteClient.Device device() {
            return PhoneRemoteClient.view(minecraft, hand).devices().stream()
                    .filter(device -> device.id().equals(id.toString())).findFirst().orElse(null);
        }
    }
}
