package com.retroconsolemedia.client;

import com.mojang.math.Axis;
import com.retroconsolemedia.RetroConsoleMedia;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

final class PhoneCompass {
    static final ResourceLocation DIAL = texture("compass_dial");
    static final ResourceLocation NEEDLE = texture("compass_needle");
    static final ResourceLocation ARRIVAL = texture("compass_arrival");
    static final ResourceLocation NOTE = texture("held_note");

    private PhoneCompass() {}

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(RetroConsoleMedia.MOD_ID, "textures/gui/phone/" + name + ".png");
    }

    static void render(GuiGraphics graphics, int x, int y, int size, PhoneNavigation navigation, int tint) {
        graphics.blit(DIAL, x, y, size, size, 0, 0, 16, 16, 16, 16);
        if (!navigation.hasBearing() && !navigation.arrived()) return;
        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(x + size / 2f, y + size / 2f, 0);
        if (navigation.hasBearing()) pose.mulPose(Axis.ZP.rotationDegrees(navigation.angle()));
        pose.translate(-size / 2f, -size / 2f, 0);
        graphics.setColor((tint >> 16 & 255) / 255f, (tint >> 8 & 255) / 255f, (tint & 255) / 255f, 1);
        graphics.blit(navigation.arrived() ? ARRIVAL : NEEDLE, 0, 0, size, size, 0, 0, 16, 16, 16, 16);
        graphics.setColor(1, 1, 1, 1);
        pose.popPose();
    }
}
