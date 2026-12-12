package com.retroconsolemedia.client;

import com.retroconsolemedia.api.client.PhoneAppContext;
import com.retroconsolemedia.api.client.PhoneTheme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.network.chat.Component;

abstract class PhoneAppScreen extends PhonePanelScreen {

    protected final PhoneAppContext context;
    private boolean headerHasAction;

    PhoneAppScreen(String title, PhoneAppContext context, PhonePreferences preferences) {
        super(text(title), context.orientation(), preferences);
        this.context = context;
        this.appHand = context.hand();
    }

    static Component text(String key, Object... args) {
        return Component.translatable("screen.retroconsole_media." + key, args);
    }

    @Override
    protected void init() {
        super.init();
        headerHasAction = false;
        addRenderableWidget(new ActionButton(left() - 3, panelY + 11, 20, 20, text("back"), "‹",
                Tone.TEXT, this::onClose));
    }

    @Override
    protected void paintDisplay(GuiGraphicsExtractor graphics) {
        graphics.fill(panelX + 7, panelY + 8, panelX + panelWidth - 7, panelY + panelHeight - 8, palette().background());
    }

    @Override
    protected boolean showTitleBar() {
        return false;
    }

    protected final PhoneTheme.Surface palette() {
        return theme().content();
    }

    protected final int left() {
        return panelX + 15;
    }

    protected final int contentWidth() {
        return panelWidth - 30;
    }

    protected final int top() {
        return panelY + 42;
    }

    protected final int bottom() {
        return panelY + panelHeight - 38;
    }

    protected final Button primary(String key, Runnable action) {
        return action(text(key), left(), bottom(), contentWidth(), Tone.PRIMARY, action);
    }

    protected final Button action(String key, int x, int y, int width, Tone tone, Runnable action) {
        return action(text(key), x, y, width, tone, action);
    }

    protected final Button action(Component title, int x, int y, int width, Tone tone, Runnable action) {
        return addRenderableWidget(new ActionButton(x, y, width, 20, title, null, tone, action));
    }

    protected final Button headerAction(String key, Runnable action) {
        headerHasAction = true;
        return action(key, left() + contentWidth() - 58, panelY + 11, 59, Tone.TEXT, action);
    }

    protected final EditBox input(String key, int y, int limit, String value) {
        return input(key, left(), y, contentWidth(), limit, value);
    }

    protected final EditBox input(String key, int x, int y, int width, int limit, String value) {
        var label = text(key);
        var field = new EditBox(font, x + 7, y + 6, width - 14, 10, label) {
            @Override
            public void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
                drawField(graphics, getX() - 7, getY() - 6, getWidth() + 14, 22, isFocused());
                setTextColor(palette().text());
                setTextColorUneditable(palette().mutedText());
                PhoneTextRenderer.withoutShadow(() -> super.extractWidgetRenderState(graphics, mouseX, mouseY, delta));
            }
        };
        field.setBordered(false);
        field.setMaxLength(limit);
        field.setValue(value);
        field.setHint(label.copy().withColor(palette().mutedText()));
        return addRenderableWidget(field);
    }

    protected final void confirmDelete(Runnable delete) {
        minecraft.setScreen(new ConfirmScreen(confirmed -> {
            minecraft.setScreen(this);
            if (confirmed) delete.run();
        }, text("records.delete"), text("records.delete_confirm"), text("records.delete"), text("back")));
    }

    protected final void drawField(GuiGraphicsExtractor graphics, int x, int y, int width, int height, boolean focused) {
        if (focused) {
            shape(graphics, x, y, width, height, theme().primary().focus());
            shape(graphics, x + 1, y + 1, width - 2, height - 2, palette().card());
        } else {
            shape(graphics, x, y, width, height, palette().card());
        }
    }

    protected static void shape(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int colour) {
        PhoneTileButton.drawRoundedRect(graphics, x, y, width, height, colour);
    }

    protected final String fit(Component message, int width) {
        String label = message.getString();
        if (font.width(label) <= width) return label;
        return font.plainSubstrByWidth(label, Math.max(0, width - font.width("…"))) + "…";
    }

    protected final void centered(GuiGraphicsExtractor graphics, Component message, int center, int y, int width,
                                  float scale, int colour) {
        String label = fit(message, (int) (width / scale));
        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(center, y);
        pose.scale(scale, scale);
        graphics.text(font, label, -font.width(label) / 2, 0, colour, false);
        pose.popMatrix();
    }

    protected final void pinWidget(String key) {
        switch (preferences.pinWidget(key)) {
            case SAVED -> status = text("records.pinned");
            case NO_SPACE -> status = text("home.no_space");
            case WRITE_FAILED -> showSaveFailure();
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractBackground(graphics, mouseX, mouseY, delta);
        graphics.text(font, fit(title, contentWidth() - (headerHasAction ? 82 : 25)), left() + 21, panelY + 17, palette().text(), false);
        graphics.fill(left(), panelY + 34, left() + contentWidth(), panelY + 35, palette().subdued());
        if (status != null) {
            centered(graphics, status, panelX + panelWidth / 2, bottom() + 22, contentWidth(), 0.9f, palette().mutedText());
        }
    }

    @Override
    public void onClose() {
        minecraft.setScreen(context.home());
    }

    protected enum Tone {
        PRIMARY, SOFT, TEXT
    }

    private final class ActionButton extends Button {
        private final String glyph;
        private final Tone tone;

        ActionButton(int x, int y, int width, int height, Component label, String glyph, Tone tone, Runnable action) {
            super(x, y, width, height, label, button -> action.run(), DEFAULT_NARRATION);
            this.glyph = glyph;
            this.tone = tone;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
            int x = getX();
            int y = getY();
            boolean primary = tone == Tone.PRIMARY;
            boolean highlight = active && isHoveredOrFocused();
            if (primary || tone == Tone.SOFT || highlight) {
                int surface = primary && active ? (highlight ? theme().primary().hover() : theme().primary().fill()) : palette().subdued();
                shape(graphics, x, y, width, height, surface);
            }
            if (highlight && isFocused()) {
                graphics.fill(x + 4, y + height - 2, x + width - 4, y + height - 1, primary ? theme().primary().text() : theme().primary().focus());
            }

            var label = glyph == null ? getMessage() : Component.literal(glyph);
            float scale = glyph == null ? 1f : 1.25f;
            int colour = primary && active ? theme().primary().text() : (active ? palette().text() : palette().mutedText());
            centered(graphics, label, x + width / 2, y + (height - (int) (8 * scale)) / 2,
                    width - 7, scale, colour);
        }
    }
}
