package com.retroconsolemedia.client;

import net.minecraft.client.renderer.RenderPipelines;
import com.retroconsolemedia.RetroConsoleMedia;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

final class PhoneCompass {
    static final Identifier DIAL = texture("compass_dial");
    static final Identifier NEEDLE = texture("compass_needle");
    static final Identifier ARRIVAL = texture("compass_arrival");
    static final Identifier NOTE = texture("held_note");

    private PhoneCompass() {}

    private static Identifier texture(String name) {
        return Identifier.fromNamespaceAndPath(RetroConsoleMedia.MOD_ID, "textures/gui/phone/" + name + ".png");
    }

    static void render(GuiGraphicsExtractor graphics, int x, int y, int size, PhoneNavigation navigation, int tint) {
        PhoneDraw.blit(graphics, DIAL, x, y, size, size, 0, 0, 16, 16, 16, 16);
        if (!navigation.hasBearing() && !navigation.arrived()) return;
        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(x + size / 2f, y + size / 2f);
        if (navigation.hasBearing()) pose.rotate((float) Math.toRadians(navigation.angle()));
        pose.translate(-size / 2f, -size / 2f);
        graphics.blit(RenderPipelines.GUI_TEXTURED, navigation.arrived() ? ARRIVAL : NEEDLE,
                0, 0, 0, 0, size, size, size, size, tint | 0xFF000000);
        pose.popMatrix();
    }
}
