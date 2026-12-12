package com.retroconsolemedia.client;

import com.retroconsolemedia.api.client.PhoneApp;
import com.retroconsolemedia.api.client.PhoneAppContext;
import com.retroconsolemedia.api.client.PhoneAppWindow;
import com.retroconsolemedia.api.client.PhoneOrientation;
import com.retroconsolemedia.api.client.PhoneTheme;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;

import java.util.Objects;

abstract class PhonePanelScreen extends Screen implements PhoneSharedScreen {

    protected final PhoneOrientation orientation;
    protected final PhonePreferences preferences;
    protected InteractionHand appHand = InteractionHand.MAIN_HAND;
    protected Component status;
    protected int panelX;
    protected int panelY;
    protected int panelWidth;
    protected int panelHeight;

    PhonePanelScreen(Component title, PhoneOrientation orientation, PhonePreferences preferences) {
        super(title);
        this.orientation = orientation;
        this.preferences = preferences;
    }

    @Override
    protected void init() {
        var frame = bounds(orientation, width, height);
        panelX = frame.x();
        panelY = frame.y();
        panelWidth = frame.width();
        panelHeight = frame.height();
    }

    private static PhoneAppWindow.Bounds bounds(PhoneOrientation orientation, int w, int h) {
        boolean landscape = orientation == PhoneOrientation.LANDSCAPE;
        int height = Math.min(h - 20, landscape ? 200 : 290);
        int width = Math.min(w - 20, landscape ? Math.min(338, height * 18 / 10) : Math.max(146, height * 65 / 100));
        return new PhoneAppWindow.Bounds((w - width) / 2, (h - height) / 2, width, height);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, delta);
    }

    @Override
    public void renderBackground(GuiGraphics graphics) {
        super.renderBackground(graphics);
        var frame = new PhoneAppWindow.Bounds(panelX, panelY, panelWidth, panelHeight);
        paintCase(graphics, frame);
        paintDisplay(graphics);
        paintDetails(graphics, frame);
        if (showTitleBar()) {
            graphics.drawString(font, title, panelX + 14, panelY + 18, theme().home().text(), false);
            graphics.fill(panelX + 14, panelY + 29, frame.right() - 14, panelY + 30, theme().home().card());
        }
    }

    private static void paintCase(GuiGraphics graphics, PhoneAppWindow.Bounds frame) {
        int x = frame.x(), y = frame.y(), right = frame.right(), bottom = frame.bottom();
        graphics.fill(x + 4, y - 2, right - 4, bottom + 2, 0xFF606B61);
        graphics.fill(x, y + 3, right, bottom - 3, 0xFF606B61);
        graphics.fill(x + 3, y + 3, right - 3, bottom - 3, 0xFF191E1C);
    }

    private void paintDetails(GuiGraphics graphics, PhoneAppWindow.Bounds frame) {
        int right = frame.right(), bottom = frame.bottom(), center = frame.x() + frame.width() / 2;
        graphics.fill(right - 20, frame.y() + 5, right - 17, frame.y() + 7, preferences.accent().colour);
        graphics.fill(center - 9, bottom - 6, center + 9, bottom - 5, theme().home().mutedText());
    }

    @Override
    public InteractionHand sharedHand() { return appHand; }

    @Override
    public PhoneAppWindow.Bounds sharedGlass() {
        return new PhoneAppWindow.Bounds(panelX + 7, panelY + 8, panelWidth - 14, panelHeight - 16);
    }

    protected void paintDisplay(GuiGraphics graphics) {
        int right = panelX + panelWidth;
        int bottom = panelY + panelHeight;
        int textureWidth = orientation == PhoneOrientation.LANDSCAPE ? 144 : 88;
        int textureHeight = orientation == PhoneOrientation.LANDSCAPE ? 88 : 144;
        graphics.blit(preferences.wallpaper().texture(orientation), panelX + 7, panelY + 8,
                panelWidth - 14, panelHeight - 16, 0, 0, textureWidth, textureHeight, textureWidth, textureHeight);
        graphics.fill(panelX + 7, panelY + 8, right - 7, bottom - 8, theme().home().background());
    }

    protected final PhoneTheme theme() {
        return preferences.theme();
    }

    protected boolean showTitleBar() {
        return true;
    }

    protected final Font phoneFont() {
        return font;
    }

    final PhoneAppContext appContext(PhoneOrientation mode) {
        return new PhoneAppContext(this, mode, preferences::theme, new PhoneAppChrome(mode, preferences), appHand);
    }

    protected final void openApp(PhoneApp app) {
        var mode = app.orientations().contains(orientation) ? orientation : app.orientations().iterator().next();
        status = null;
        try {
            var next = Objects.requireNonNull(app.open().apply(appContext(mode)), "Phone app screen");
            minecraft.setScreen(next);
        } catch (RuntimeException | LinkageError error) {
            PhoneApps.LOGGER.warn("Could not open phone app {}", app.id(), error);
            status = Component.translatable("screen.retroconsole_media.app.error");
        }
    }

    protected final void showSaveFailure() {
        status = Component.translatable("screen.retroconsole_media.save.error");
    }

    protected final void renderStatus(GuiGraphics graphics, int y) {
        if (status != null) graphics.drawCenteredString(font, status, width / 2, y, theme().home().text());
    }

    protected final Button footer(String label, int x, int y, int width, Runnable action) {
        return footer(Component.translatable("screen.retroconsole_media." + label), x, y, width, action);
    }

    protected final Button footer(Component label, int x, int y, int width, Runnable action) {
        return new FooterButton(x, y, width, label, action);
    }

    private final class FooterButton extends Button {
        FooterButton(int x, int y, int width, Component title, Runnable action) {
            super(x, y, width, 19, title, button -> action.run(), DEFAULT_NARRATION);
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
            int x = getX();
            int y = getY();
            int edge = active && isHoveredOrFocused() ? preferences.accent().colour : theme().home().card();
            graphics.fill(x, y, x + width, y + height, edge);
            graphics.fill(x + 1, y + 1, x + width - 1, y + height - 1, active ? theme().home().card() : theme().home().subdued());
            String label = getMessage().getString();
            if (font.width(label) > width - 6) {
                label = font.plainSubstrByWidth(label, Math.max(0, width - 6 - font.width("…"))) + "…";
            }
            graphics.drawCenteredString(font, label, x + width / 2, y + 5, active ? theme().home().text() : theme().home().mutedText());
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
