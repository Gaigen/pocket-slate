package com.retroconsolemedia.client;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

import java.util.Locale;

final class PhoneTimer {
    private static final SystemToast.SystemToastIds TOAST = SystemToast.SystemToastIds.PERIODIC_NOTIFICATION;
    private State state = State.IDLE;
    private long deadline;
    private long pausedTime;
    private boolean customSound;

    State state() {
        return state;
    }

    void start(int seconds) {
        deadline = Util.getMillis() + seconds * 1000L;
        state = State.RUNNING;
    }

    void pause() {
        if (state != State.RUNNING) return;
        pausedTime = remainingMillis();
        if (pausedTime > 0) state = State.PAUSED;
    }

    void resume() {
        if (state != State.PAUSED) return;
        deadline = Util.getMillis() + pausedTime;
        state = State.RUNNING;
    }

    void reset() {
        state = State.IDLE;
    }

    String display() {
        long seconds = (remainingMillis() + 999) / 1000;
        return String.format(Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60);
    }

    long remainingMillis() {
        return switch (state) {
            case RUNNING -> Math.max(0, deadline - Util.getMillis());
            case PAUSED -> pausedTime;
            case IDLE, DONE -> 0;
        };
    }

    void useCustomSound(boolean enabled) {
        customSound = enabled;
    }

    void tick(Minecraft minecraft) {
        if (state != State.RUNNING || remainingMillis() > 0) return;
        state = State.DONE;
        SystemToast.addOrUpdate(minecraft.getToasts(), TOAST, PhoneAppScreen.text("clock.timer"),
                PhoneAppScreen.text("clock.finished"));
        if (!customSound) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 1));
    }

    enum State {
        IDLE, RUNNING, PAUSED, DONE
    }
}
