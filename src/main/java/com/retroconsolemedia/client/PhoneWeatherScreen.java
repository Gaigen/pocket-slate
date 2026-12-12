package com.retroconsolemedia.client;

import com.retroconsolemedia.api.client.PhoneAppContext;
import com.retroconsolemedia.api.client.PhoneOrientation;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

final class PhoneWeatherScreen extends PhoneAppScreen {
    PhoneWeatherScreen(PhoneAppContext context, PhonePreferences preferences) {
        super("app.weather", context, preferences);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractBackground(graphics, mouseX, mouseY, delta);
        var report = PhoneWeatherClient.read(minecraft);
        boolean wide = orientation == PhoneOrientation.LANDSCAPE;
        int available = panelY + panelHeight - 14 - top();
        int cardWidth = wide ? (contentWidth() - 6) / 2 : contentWidth();
        int cardHeight = wide ? Math.min(available, 72) : Math.min((available - 6) / 2, 72);
        drawCard(graphics, left(), top(), cardWidth, cardHeight,
                text("weather.now"), report.current(), report.biome());
        int forecastX = wide ? left() + cardWidth + 6 : left();
        int forecastY = wide ? top() : top() + cardHeight + 6;
        drawCard(graphics, forecastX, forecastY, cardWidth, cardHeight,
                text("weather.forecast"), report.next(), report.remaining());
    }

    private void drawCard(GuiGraphicsExtractor graphics, int x, int y, int width, int height,
                          Component heading, Component primary, Component detail) {
        if (height < 25 || width < 24) return;
        shape(graphics, x, y, width, height, palette().card());
        int center = x + width / 2;
        centered(graphics, heading, center, y + 6, width - 8, .9f, palette().mutedText());
        centered(graphics, primary, center, y + 18, width - 8, 1f, palette().text());
        if (height >= 42) centered(graphics, detail, center, y + 32, width - 8, .9f, palette().mutedText());
    }
}
