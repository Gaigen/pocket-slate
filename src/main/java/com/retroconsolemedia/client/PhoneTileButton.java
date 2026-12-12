package com.retroconsolemedia.client;

import com.retroconsolemedia.client.PhoneHomeLayout.WidgetSize;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;


final class PhoneTileButton extends AbstractButton {

    private final PhonePanelScreen phone;
    private final Identifier icon;
    private final PhoneTile.Widget widget;
    private final WidgetSize widgetSize;
    private final boolean selected;
    private final boolean showLabel;
    private final Runnable action;
    private Component shortcutTitle;

    PhoneTileButton(PhonePanelScreen phone, int x, int y, int width, int height,
                    PhoneTile tile, boolean selected, boolean showLabel, Runnable action) {
        this(phone, x, y, width, height, tile, selected, showLabel, WidgetSize.SMALL, action);
    }

    PhoneTileButton(PhonePanelScreen phone, int x, int y, int width, int height,
                    PhoneTile tile, boolean selected, boolean showLabel, WidgetSize widgetSize, Runnable action) {
        this(phone, x, y, width, height,
                tile == null ? Component.translatable("screen.retroconsole_media.home.add") : tile.label(),
                tile == null ? null : tile.icon(), tile == null ? null : tile.widget(), selected, showLabel, widgetSize,
                action);
    }

    PhoneTileButton(PhonePanelScreen phone, int x, int y, int width, int height,
                    Component label, Identifier icon, Runnable action) {
        this(phone, x, y, width, height, label, icon, null, false, false, WidgetSize.SMALL, action);
    }

    private PhoneTileButton(PhonePanelScreen phone, int x, int y, int width, int height,
                            Component label, Identifier icon, PhoneTile.Widget widget,
                            boolean selected, boolean showLabel, WidgetSize widgetSize, Runnable action) {
        super(x, y, width, height, label);
        this.phone = phone;
        this.icon = icon;
        this.widget = widget;
        this.widgetSize = widgetSize;
        this.selected = selected;
        this.showLabel = showLabel;
        this.action = action;
        if (icon != null || widget != null) setTooltip(Tooltip.create(label));
    }

    @Override
    public void onPress(net.minecraft.client.input.InputWithModifiers input) {
        action.run();
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        var font = phone.phoneFont();
        int x = getX();
        int y = getY();
        boolean highlighted = selected || active && isHoveredOrFocused();
        if (widget != null) {
            renderWidgetTile(graphics, font, x, y, highlighted);
            return;
        }

        int size = Math.min(24, Math.min(width - 5, height - (showLabel ? 11 : 3)));
        int iconX = x + (width - size) / 2;
        int iconY = y + (height - size - (showLabel ? 10 : 0)) / 2;
        if (icon == null) {
            int edge = highlighted ? phone.preferences.accent().colour : phone.theme().home().mutedText() & 0x70FFFFFF;
            drawRoundedRect(graphics, iconX, iconY, size, size, edge);
            drawRoundedRect(graphics, iconX + 1, iconY + 1, size - 2, size - 2, phone.theme().home().subdued());
            return;
        }

        drawTile(graphics, iconX, iconY, size, size, phone.theme().home().card(), highlighted);
        int art = Math.min(18, size - 4);
        PhoneDraw.blit(graphics, icon, iconX + (size - art) / 2, iconY + (size - art) / 2,
                art, art, 0, 0, 16, 16, 16, 16);

        if (showLabel) {
            renderFittedText(graphics, font, getMessage(), x + width / 2f, iconY + size + 2,
                    width - 2, 1f, 0.66f, phone.theme().home().text());
        }
    }

    private void renderWidgetTile(GuiGraphicsExtractor graphics, Font font, int x, int y, boolean highlighted) {
        drawTile(graphics, x + 1, y + 1, width - 2, height - 2, phone.theme().home().subdued(), highlighted);

        var content = widget.content().get();
        if (content.photo() != null || content.shortcut()) {
            if (!content.primary().equals(shortcutTitle)) {
                shortcutTitle = content.primary();
                setTooltip(Tooltip.create(shortcutTitle));
            }
        }
        if (content.photo() != null) {
            content.photo().draw(graphics, x + 3, y + 3, width - 6, height - 6, true);
            return;
        }
        if (content.shortcut()) {
            float scale = height >= 44 ? 1.25f : 1f;
            renderFittedText(graphics, font, shortcutTitle, x + width / 2f, y + (height - (int) (8 * scale)) / 2,
                    width - 7, scale, 0.77f, phone.theme().home().text());
            return;
        }
        if (content.navigation() != null) {
            renderNavigation(graphics, font, x, y, content);
            return;
        }

        int details = widgetSize == WidgetSize.SMALL ? 0
                : Math.min(content.details().size(), Math.max(0, (height - 13) / 10));
        if (details > 0) {
            int lineY = y + (height - 10 * (details + 1)) / 2;
            renderFittedText(graphics, font, content.primary(), x + width / 2f, lineY,
                    width - 6, 1f, 0.8f, phone.preferences.accent().colour);
            for (int i = 0; i < details; i++) {
                lineY += 10;
                renderFittedText(graphics, font, content.details().get(i), x + width / 2f, lineY,
                        width - 6, 1f, 0.8f, phone.theme().home().text());
            }
            return;
        }

        Component text = content.primary();
        float preferredScale = height >= 44 ? 1.5f : 1f;
        int labelY = y + height / 2 + (int) (preferredScale * 4);
        renderFittedText(graphics, font, text, x + width / 2f, labelY - (int) (preferredScale * 10),
                width - 4, preferredScale, 0.7f, phone.preferences.accent().colour);
        renderFittedText(graphics, font, getMessage(), x + width / 2f, labelY,
                width - 4, 1f, 0.8f, phone.theme().home().text());
    }

    private void renderNavigation(GuiGraphicsExtractor graphics, Font font, int x, int y, PhoneTile.Readout content) {
        var course = content.navigation();
        int colour = phone.theme().home().text();
        if (width < 44) {
            int size = Math.min(20, height - 12);
            PhoneCompass.render(graphics, x + (width - size) / 2, y + 2, size, course, phone.theme().display().text());
            renderFittedText(graphics, font, course.label(), x + width / 2f, y + size + 3, width - 5, 0.9f, 0.7f, colour);
        } else {
            int size = Math.min(24, height - 4);
            PhoneCompass.render(graphics, x + 3, y + (height - size) / 2, size, course, phone.theme().display().text());
            int textWidth = width - size - 7;
            float center = x + size + 4 + textWidth / 2f;
            renderFittedText(graphics, font, course.label(), center, y + height / 2 - 9, textWidth, 1f, 0.72f, colour);
            renderFittedText(graphics, font, content.details().getFirst(), center,
                    y + height / 2 + 2, textWidth, 0.86f, 0.72f, colour);
        }
    }

    private static void renderFittedText(GuiGraphicsExtractor graphics, Font font, Component message, float x, int y,
                                         int width, float preferredScale, float minScale, int colour) {
        float scale = Math.max(minScale, Math.min(preferredScale, (float) width / Math.max(1, font.width(message))));
        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(scale, scale);
        graphics.centeredText(font, fit(font, message, Math.round(width / scale)), 0, 0, colour);
        pose.popMatrix();
    }

    private static String fit(Font font, Component component, int width) {
        String text = component.getString();
        if (font.width(text) <= width) return text;
        return font.plainSubstrByWidth(text, Math.max(0, width - font.width("…"))) + "…";
    }

    private void drawTile(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int colour, boolean highlighted) {
        if (highlighted) {
            drawRoundedRect(graphics, x, y, width, height, phone.preferences.accent().colour);
            drawRoundedRect(graphics, x + 1, y + 1, width - 2, height - 2, colour);
        } else {
            drawRoundedRect(graphics, x, y, width, height, colour);
        }
    }

    static void drawRoundedRect(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int colour) {
        if (width <= 0 || height <= 0) return;
        if (width < 5 || height < 5) {
            graphics.fill(x, y, x + width, y + height, colour);
            return;
        }
        int right = x + width;
        int bottom = y + height;
        graphics.fill(x + 2, y, right - 2, y + 1, colour);
        graphics.fill(x + 1, y + 1, right - 1, y + 2, colour);
        graphics.fill(x, y + 2, right, bottom - 2, colour);
        graphics.fill(x + 1, bottom - 2, right - 1, bottom - 1, colour);
        graphics.fill(x + 2, bottom - 1, right - 2, bottom, colour);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
