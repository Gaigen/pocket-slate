package com.retroconsolemedia.client;

import com.retroconsolemedia.api.client.PhoneAppContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

import java.util.Locale;
import java.util.function.Consumer;

final class PhoneClockScreen extends PhoneAppScreen {
    private final PhoneTimer timer;
    private String minutes = "05";
    private String seconds = "00";
    private EditBox minuteField;
    private EditBox secondField;
    private Button toggle;
    private Button reset;

    PhoneClockScreen(PhoneAppContext context, PhonePreferences preferences, PhoneTimer timer) {
        super("app.clock", context, preferences);
        this.timer = timer;
    }

    @Override
    protected void init() {
        super.init();
        PhoneHeldDisplay.showTimer();
        headerAction("records.pin_widget", () -> pinWidget(PhoneTile.TIMER_WIDGET));
        int half = (contentWidth() - 6) / 2;
        minuteField = timeField("clock.minutes", left(), half, minutes, value -> minutes = value);
        secondField = timeField("clock.seconds", left() + half + 6, half, seconds, value -> seconds = value);
        int resetWidth = 45;
        toggle = action("clock.start", left(), bottom(), contentWidth() - resetWidth - 5, Tone.PRIMARY, this::toggleTimer);
        reset = action("clock.reset", left() + contentWidth() - resetWidth, bottom(), resetWidth, Tone.SOFT, () -> {
            timer.reset();
            status = null;
            updateControls();
        });
        updateControls();
    }

    private int fieldY() {
        return Math.min(top() + 121, bottom() - 27);
    }

    private EditBox timeField(String key, int x, int width, String value, Consumer<String> change) {
        var field = input(key, x, fieldY(), width, 2, value);
        field.setResponder(candidate -> {
            String digits = candidate.replaceAll("[^0-9]", "");
            if (candidate.equals(digits)) change.accept(digits);
            else field.setValue(digits);
        });
        return field;
    }

    private void toggleTimer() {
        switch (timer.state()) {
            case RUNNING -> timer.pause();
            case PAUSED -> timer.resume();
            case IDLE, DONE -> {
                int enteredSeconds = valueOf(seconds);
                int total = valueOf(minutes) * 60 + enteredSeconds;
                if (total == 0 || enteredSeconds >= 60) {
                    status = text("clock.bad_duration");
                    return;
                }
                timer.start(total);
            }
        }
        status = null;
        updateControls();
    }

    private static int valueOf(String value) {
        return value.isEmpty() ? 0 : Integer.parseInt(value);
    }

    private void updateControls() {
        var state = timer.state();
        toggle.setMessage(text(switch (state) {
            case RUNNING -> "clock.pause";
            case PAUSED -> "clock.resume";
            case IDLE, DONE -> "clock.start";
        }));
        boolean editable = state == PhoneTimer.State.IDLE || state == PhoneTimer.State.DONE;
        minuteField.setEditable(editable);
        secondField.setEditable(editable);
        reset.active = state != PhoneTimer.State.IDLE;
    }

    @Override
    public void tick() {
        super.tick();
        updateControls();
    }

    static Component worldTime(Minecraft minecraft) {
        if (minecraft.level == null) return Component.literal("—");
        long ticks = Math.floorMod(Math.floorMod(minecraft.level.getDefaultClockTime(), 24000L) + 6000L, 24000L);
        long minutes = ticks * 60 / 1000;
        return Component.literal(String.format(Locale.ROOT, "%02d:%02d", minutes / 60, minutes % 60));
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractBackground(graphics, mouseX, mouseY, delta);
        int center = panelX + panelWidth / 2;
        int half = (contentWidth() - 6) / 2;
        timeCard(graphics, left(), half, text("clock.local_label"), PhoneTile.clockTime());
        timeCard(graphics, left() + half + 6, half, text("clock.world_label"), worldTime(minecraft));

        int timerY = top() + 38;
        int timerHeight = fieldY() - timerY - 16;
        shape(graphics, left(), timerY, contentWidth(), timerHeight, theme().display().subdued());
        var label = text(timer.state() == PhoneTimer.State.DONE ? "clock.finished" : "clock.timer");
        centered(graphics, label, center, timerY + 6, contentWidth() - 14, 0.9f, theme().display().mutedText());
        float scale = timerHeight >= 55 ? 2.25f : 1.6f;
        int digitsY = timerY + (timerHeight + 13 - (int) (9 * scale)) / 2;
        centered(graphics, Component.literal(timer.display()), center, digitsY, contentWidth() - 14, scale, theme().display().text());

        centered(graphics, text("clock.minutes"), left() + half / 2, fieldY() - 11, half, 0.9f, palette().mutedText());
        centered(graphics, text("clock.seconds"), left() + half + 6 + half / 2, fieldY() - 11, half, 0.9f, palette().mutedText());
    }

    private void timeCard(GuiGraphicsExtractor graphics, int x, int width, Component label, Component value) {
        shape(graphics, x, top(), width, 31, palette().card());
        centered(graphics, label, x + width / 2, top() + 5, width - 8, 0.85f, palette().mutedText());
        centered(graphics, value, x + width / 2, top() + 16, width - 8, 1.15f, palette().text());
    }
}
