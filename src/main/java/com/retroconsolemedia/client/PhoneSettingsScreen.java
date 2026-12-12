package com.retroconsolemedia.client;

import com.retroconsolemedia.api.client.PhoneAppContext;
import com.retroconsolemedia.api.client.PhoneOrientation;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

import java.util.function.BooleanSupplier;

final class PhoneSettingsScreen extends PhoneAppScreen {
    private final Section section;

    PhoneSettingsScreen(PhoneAppContext context, PhonePreferences preferences) {
        this(context, preferences, Section.THEMES);
    }

    private PhoneSettingsScreen(PhoneAppContext context, PhonePreferences preferences, Section section) {
        super("app.settings", context, preferences);
        this.section = section;
    }

    @Override
    protected void init() {
        super.init();
        var sections = Section.values();
        int remainingWidth = contentWidth() - 6;
        int remainingWeight = 0;
        for (var entry : sections) remainingWeight += tabWeight(entry);
        int tabX = left();
        for (var entry : sections) {
            int weight = tabWeight(entry);
            int tab = remainingWidth * weight / remainingWeight;
            action(entry.label, tabX, top(), tab, section == entry ? Tone.PRIMARY : Tone.SOFT,
                    () -> minecraft.setScreen(new PhoneSettingsScreen(context, preferences, entry)));
            remainingWidth -= tab;
            remainingWeight -= weight;
            tabX += tab + 3;
        }

        int y = top() + 30;
        switch (section) {
            case THEMES -> {
                for (var preset : PhoneThemes.values()) {
                    addChoice(y, preset.title(), () -> preferences.themePreset() == preset,
                            () -> preferences.select(preset), (graphics, x, top) -> {
                                shape(graphics, x, top, 19, 13, preset.palette.content().background());
                                shape(graphics, x + 3, top + 3, 5, 7, preset.palette.content().card());
                                shape(graphics, x + 11, top + 3, 5, 7, preset.palette.primary().fill());
                            });
                    y += 27;
                }
            }
            case ACCENTS -> {
                for (var accent : PhonePreferences.Accent.values()) {
                    addChoice(y, accent.title(), () -> preferences.accent() == accent,
                            () -> preferences.select(accent),
                            (graphics, x, top) -> shape(graphics, x, top, 19, 13, accent.colour));
                    y += 27;
                }
            }
            case WALLPAPERS -> {
                for (var wallpaper : PhonePreferences.Wallpaper.values()) {
                    addChoice(y, wallpaper.title(), () -> preferences.wallpaper() == wallpaper,
                            () -> preferences.select(wallpaper),
                            (graphics, x, top) -> PhoneDraw.blit(graphics, wallpaper.texture(PhoneOrientation.LANDSCAPE),
                                    x, top, 19, 13, 0, 0, 144, 88, 144, 88));
                    y += 27;
                }
            }
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractBackground(graphics, mouseX, mouseY, delta);
        int y = top() + 111;
        int height = bottom() - y + 8;
        if (section == Section.WALLPAPERS && height >= 23) {
            PhoneDraw.blit(graphics, preferences.wallpaper().texture(PhoneOrientation.LANDSCAPE), left(), y,
                    contentWidth(), height, 0, 0, 144, 88, 144, 88);
        }
    }

    private int tabWeight(Section entry) {
        return font.width(text(entry.label)) + 11;
    }

    private void addChoice(int y, Component label, BooleanSupplier selected, BooleanSupplier save, Preview preview) {
        addRenderableWidget(new ChoiceButton(y, label, selected, () -> {
            if (save.getAsBoolean()) {
                status = null;
            } else {
                showSaveFailure();
            }
        }, preview));
    }

    private final class ChoiceButton extends Button {
        private final BooleanSupplier selected;
        private final Preview preview;

        ChoiceButton(int y, Component label, BooleanSupplier selected, Runnable change, Preview preview) {
            super(left(), y, contentWidth(), 23, label, button -> change.run(), DEFAULT_NARRATION);
            this.selected = selected;
            this.preview = preview;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
            int x = getX();
            int y = getY();
            boolean current = selected.getAsBoolean();
            boolean focused = isHoveredOrFocused();
            shape(graphics, x, y, width, height, current || focused ? palette().subdued() : palette().card());
            preview.draw(graphics, x + 5, y + 5);
            graphics.text(font, fit(getMessage(), width - 49), x + 30, y + 8, palette().text(), false);
            if (current) graphics.text(font, "✓", x + width - 14, y + 8, palette().text(), false);
            if (focused && isFocused()) graphics.fill(x + 2, y + 4, x + 3, y + height - 4, theme().primary().focus());
        }
    }

    private enum Section {
        THEMES("theme.tab"), ACCENTS("accent.tab"), WALLPAPERS("wallpaper.tab");

        final String label;

        Section(String label) {
            this.label = label;
        }
    }

    private interface Preview {
        void draw(GuiGraphicsExtractor graphics, int x, int y);
    }
}
