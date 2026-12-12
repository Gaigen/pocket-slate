package com.retroconsolemedia.client;

import com.retroconsolemedia.PhoneItem;
import com.retroconsolemedia.api.client.PhoneOrientation;
import com.retroconsoleweb.ChromiumRuntime;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

final class PhoneChromiumSetupScreen extends PhonePanelScreen implements PhoneOverlayScreen {
    private final ItemStack handset;
    private final UUID handsetId;
    private final Runnable openPhone;
    private Button prepare;
    private int contentX;
    private int contentY;
    private int contentWidth;

    PhoneChromiumSetupScreen(PhoneOrientation orientation, PhonePreferences preferences,
                             InteractionHand hand, ItemStack handset, Runnable openPhone) {
        super(text("title"), orientation, preferences);
        appHand = hand;
        this.handset = handset;
        handsetId = PhoneItem.handsetId(handset);
        this.openPhone = openPhone;
    }

    @Override
    protected void init() {
        super.init();
        contentWidth = Math.min(256, panelWidth - 28);
        contentX = (width - contentWidth) / 2;
        contentY = panelY + Math.max(39, (panelHeight - 80) / 2);
        prepare = addRenderableWidget(footer(text("download"), contentX,
                Math.min(panelY + panelHeight - 29, contentY + 53), contentWidth, ChromiumRuntime::prepare));
        updateButton(ChromiumRuntime.status());
    }

    @Override
    public void tick() {
        var player = minecraft.player;
        if (player == null || !player.isAlive() || !matches(player.getItemInHand(appHand))) {
            onClose();
            return;
        }

        var progress = ChromiumRuntime.status();
        if (!progress.needsPreparation()) {
            openPhone.run();
        } else {
            updateButton(progress);
        }
    }

    private boolean matches(ItemStack stack) {
        return stack.getItem() instanceof PhoneItem
                && (stack == handset || handsetId != null && handsetId.equals(PhoneItem.handsetId(stack)));
    }

    private void updateButton(ChromiumRuntime.Progress progress) {
        boolean failed = progress.state() == ChromiumRuntime.State.FAILED;
        prepare.visible = prepare.active = failed || progress.state() == ChromiumRuntime.State.WAITING;
        prepare.setMessage(text(failed ? "retry" : "download"));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        var progress = ChromiumRuntime.status();
        var colours = theme().home();
        switch (progress.state()) {
            case WAITING -> {
                graphics.textWithWordWrap(font, text("description"), contentX, contentY, contentWidth, colours.text());
                graphics.text(font, text("size", megabytes(progress.total())),
                        contentX, contentY + 33, colours.mutedText(), false);
            }
            case DOWNLOADING, EXTRACTING -> {
                boolean extracting = progress.state() == ChromiumRuntime.State.EXTRACTING;
                graphics.text(font, text(extracting ? "extracting" : "progress"),
                        contentX, contentY, colours.text(), false);
                int barY = contentY + 17;
                graphics.fill(contentX, barY, contentX + contentWidth, barY + 5, colours.card());
                int filled = (int) (contentWidth * progress.received() / progress.total());
                graphics.fill(contentX, barY, contentX + filled, barY + 5, theme().primary().focus());
                graphics.text(font, text("received", megabytes(progress.received()), megabytes(progress.total())),
                        contentX, barY + 12, colours.mutedText(), false);
            }
            case FAILED -> graphics.textWithWordWrap(font, text("failed"), contentX, contentY, contentWidth, colours.text());
            default -> { }
        }
    }

    private static long megabytes(long bytes) {
        return Math.round(bytes / 1_000_000.0);
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("screen.retroconsole_media.chromium." + key, args);
    }
}
