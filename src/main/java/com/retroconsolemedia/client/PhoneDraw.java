package com.retroconsolemedia.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

final class PhoneDraw {
    private PhoneDraw() {}

    static void blit(GuiGraphicsExtractor graphics, Identifier texture, int x, int y, int width, int height,
                     float u, float v, int regionWidth, int regionHeight, int textureWidth, int textureHeight) {
        graphics.blit(texture, x, y, x + width, y + height, u / textureWidth,
                (u + regionWidth) / textureWidth, v / textureHeight, (v + regionHeight) / textureHeight);
    }
}
