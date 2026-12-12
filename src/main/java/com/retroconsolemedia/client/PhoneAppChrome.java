package com.retroconsolemedia.client;

import com.retroconsolemedia.api.client.PhoneAppWindow;
import com.retroconsolemedia.api.client.PhoneOrientation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Draws the native app frame independently of the launcher document. */
final class PhoneAppChrome implements PhoneAppWindow {
    private final PhoneOrientation orientation;
    private final PhonePreferences preferences;
    private final LauncherFrame launcher;

    PhoneAppChrome(PhoneOrientation orientation, PhonePreferences preferences) {
        this(orientation, preferences, null);
    }

    PhoneAppChrome(PhoneOrientation orientation, PhonePreferences preferences, LauncherFrame launcher) {
        this.orientation = orientation;
        this.preferences = preferences;
        this.launcher = launcher;
    }

    @Override
    public boolean drawLauncher(GuiGraphicsExtractor graphics, int width, int height) {
        return drawLauncherFrame(graphics, width, height, false);
    }

    @Override
    public boolean drawAppLayout(GuiGraphicsExtractor graphics, int width, int height) {
        return drawLauncherFrame(graphics, width, height, true);
    }

    private boolean drawLauncherFrame(GuiGraphicsExtractor graphics, int width, int height, boolean showIndicators) {
        if (launcher == null) return PhoneAppWindow.super.drawLauncher(graphics, width, height);
        graphics.fill(0, 0, width, height, 0x58000000);
        return launcher.draw(graphics, layout(width, height).canvas(), orientation, this, showIndicators);
    }

    interface LauncherFrame {
        boolean draw(GuiGraphicsExtractor graphics, Bounds canvas, PhoneOrientation orientation,
                     PhoneAppChrome view, boolean showIndicators);
    }

    @Override
    public Bounds viewport(int width, int height) {
        var layout = layout(width, height);
        return layout.area(10, 48, layout.designWidth() - 10, layout.designHeight() - 35);
    }

    @Override
    public Bounds glass(int width, int height) {
        var layout = layout(width, height);
        return layout.area(13, 23, layout.designWidth() - 13, layout.designHeight() - 14);
    }

    @Override
    public boolean homeGesture(int width, int height, double x, double y) {
        var layout = layout(width, height);
        int middle = layout.designWidth() / 2;
        return layout.area(middle - 44, layout.designHeight() - 35, middle + 44, layout.designHeight() - 11)
                .contains(x, y);
    }

    @Override
    public void draw(GuiGraphicsExtractor graphics, int width, int height) {
        var layout = layout(width, height);
        int w = layout.designWidth(), h = layout.designHeight();
        var casing = preferences.caseColour();
        var theme = preferences.theme().content();
        graphics.fill(0, 0, width, height, 0x58000000);
        rounded(graphics, layout.handset(), layout.designPixels(10), casing.edge);
        rounded(graphics, layout.area(3, 3, w - 3, h - 4), layout.designPixels(8), casing.body);
        rounded(graphics, layout.area(10, 20, w - 10, h - 11), layout.designPixels(3), theme.background());

        int middle = w / 2;
        fill(graphics, layout.area(middle - w / 13, 10, middle + w / 13, 13), casing.edge);
        fill(graphics, layout.area(w - 18, 10, w - 15, 13), 0xFFE8A55D);
        fill(graphics, layout.area(middle - 22, h - 24, middle + 22, h - 21), theme.mutedText());

        int batteryX = w - 35;
        outline(graphics, layout.area(batteryX, 30, batteryX + 13, 38), theme.text());
        fill(graphics, layout.area(batteryX + 3, 32, batteryX + 10, 36), theme.text());
        fill(graphics, layout.area(batteryX + 14, 33, batteryX + 16, 36), theme.text());

        var game = Minecraft.getInstance();
        var time = game.level != null && !preferences.usesLocalClock() ? PhoneClockScreen.worldTime(game) : PhoneTile.clockTime();
        var label = layout.area(23, 29, w - 40, 45);
        graphics.pose().pushMatrix();
        graphics.pose().translate(label.x(), label.y());
        float textScale = Math.min(1.3f, Math.max(.25f, label.height() / 12f));
        graphics.pose().scale(textScale, textScale);
        graphics.text(game.font, time, 0, 0, theme.text(), false);
        graphics.pose().popMatrix();
    }

    private static void rounded(GuiGraphicsExtractor graphics, Bounds bounds, int radius, int colour) {
        int step = Math.max(1, radius / 2);
        graphics.fill(bounds.x() + radius, bounds.y(), bounds.right() - radius, bounds.bottom(), colour);
        graphics.fill(bounds.x() + step, bounds.y() + step, bounds.right() - step, bounds.bottom() - step, colour);
        graphics.fill(bounds.x(), bounds.y() + radius, bounds.right(), bounds.bottom() - radius, colour);
    }

    private static void fill(GuiGraphicsExtractor graphics, Bounds area, int colour) {
        graphics.fill(area.x(), area.y(), area.right(), area.bottom(), colour);
    }

    private static void outline(GuiGraphicsExtractor graphics, Bounds area, int colour) {
        graphics.outline(area.x(), area.y(), area.width(), area.height(), colour);
    }

    private Layout layout(int width, int height) {
        return layout(orientation, width, height);
    }

    static Layout layout(PhoneOrientation orientation, int width, int height) {
        boolean landscape = orientation == PhoneOrientation.LANDSCAPE;
        int handsetW = landscape ? PhoneBrowserSession.WEB_WIDTH : PhoneBrowserSession.PORTRAIT_WIDTH;
        int handsetH = landscape ? PhoneBrowserSession.LANDSCAPE_HEIGHT : PhoneBrowserSession.WEB_HEIGHT;
        double availableHeight = height * (landscape ? .72 : .90);
        double fit = Math.min(width * .96 / handsetW, availableHeight / handsetH);
        double scale = Math.max(0, fit);
        return new Layout(centered(width, height, PhoneBrowserSession.WEB_WIDTH, PhoneBrowserSession.WEB_HEIGHT, scale),
                centered(width, height, handsetW, handsetH, scale), handsetW, handsetH);
    }

    private static Bounds centered(int width, int height, int w, int h, double scale) {
        int scaledW = Math.max(1, (int) Math.round(w * scale));
        int scaledH = Math.max(1, (int) Math.round(h * scale));
        return new Bounds((width - scaledW) / 2, (height - scaledH) / 2, scaledW, scaledH);
    }

    record Layout(Bounds canvas, Bounds handset, int designWidth, int designHeight) {
        Bounds area(int left, int top, int right, int bottom) {
            double sx = (double) handset.width() / designWidth;
            double sy = (double) handset.height() / designHeight;
            int x = handset.x() + (int) Math.round(left * sx);
            int y = handset.y() + (int) Math.round(top * sy);
            return new Bounds(x, y, Math.max(1, handset.x() + (int) Math.round(right * sx) - x),
                    Math.max(1, handset.y() + (int) Math.round(bottom * sy) - y));
        }

        int designPixels(int size) {
            return Math.max(1, Math.round((float) size * handset.width() / designWidth));
        }
    }
}
