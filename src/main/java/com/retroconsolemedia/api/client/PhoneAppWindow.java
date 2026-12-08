package com.retroconsolemedia.api.client;

import net.minecraft.client.gui.GuiGraphics;

/** The display area and handset used by the launcher that opened an app. */
public interface PhoneAppWindow {
    Bounds viewport(int screenWidth, int screenHeight);

    void draw(GuiGraphics graphics, int screenWidth, int screenHeight);

    default Bounds glass(int screenWidth, int screenHeight) {
        return viewport(screenWidth, screenHeight);
    }

    default boolean homeGesture(int screenWidth, int screenHeight, double x, double y) {
        var panel = viewport(screenWidth, screenHeight);
        return y >= panel.bottom() && y < panel.bottom() + 15 && Math.abs(x - screenWidth / 2.0) < 39;
    }

    record Bounds(int x, int y, int width, int height) {
        public int right() { return x + width; }
        public int bottom() { return y + height; }

        public boolean contains(double mouseX, double mouseY) {
            return mouseX >= x && mouseX < right() && mouseY >= y && mouseY < bottom();
        }
    }
}
