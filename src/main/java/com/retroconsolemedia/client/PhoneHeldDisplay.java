package com.retroconsolemedia.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.retroconsolemedia.PhoneItem;
import com.retroconsolemedia.RetroConsoleMedia;
import com.retroconsolemedia.api.client.PhoneAppView;
import com.retroconsolemedia.api.client.PhoneAppWindow;
import com.retroconsolemedia.api.client.PhoneTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

public final class PhoneHeldDisplay {
    private static final ResourceLocation WHITE = new ResourceLocation(
            RetroConsoleMedia.MOD_ID, "textures/gui/phone/display_pixel.png");
    // Match the glass in phone_body.json, with a small inset and a positive depth offset.
    static final int GLASS_WIDTH = 98;
    static final int GLASS_HEIGHT = 176;
    private static final float UNIT = 1f / 256;

    private static PhonePreferences preferences;
    private static PhoneJournal journal;
    private static PhoneTimer timer;
    private static PhonePhotos photos;
    private static PhoneBrowserSession browser;
    private static Page page = Page.HOME;
    private static UUID openedNote;
    private static UUID openedWaypoint;
    private static UUID openedPhoto;
    private static NotePreview notePreview;

    private PhoneHeldDisplay() {}

    static void initialize(PhonePreferences phonePreferences, PhoneJournal phoneJournal, PhoneTimer phoneTimer, PhonePhotos phonePhotos) {
        preferences = phonePreferences;
        journal = phoneJournal;
        timer = phoneTimer;
        photos = phonePhotos;
    }

    static void useBrowser(PhoneBrowserSession session) {
        browser = session;
    }

    static void showTimer() {
        page = Page.TIMER;
    }

    static void showNotes() {
        page = Page.NOTES;
    }

    static void showNote(UUID note) {
        openedNote = note;
        showNotes();
    }

    static void showWaypoints() {
        page = Page.WAYPOINTS;
    }

    static void showWaypoint(UUID point) {
        openedWaypoint = point;
        showWaypoints();
    }

    static void showGallery() {
        page = Page.PHOTO;
    }

    static void showPhoto(UUID id) {
        openedPhoto = id;
        showGallery();
    }

    static Component currentAppLabel() {
        return PhoneAppScreen.text(switch (page) {
            case HOME -> "home";
            case NOTES -> "app.notes";
            case TIMER -> "clock.timer";
            case WAYPOINTS -> "held.compass";
            case PHOTO -> "app.gallery";
        });
    }

    public static void render(Minecraft game, ItemStack stack, PoseStack pose, MultiBufferSource buffers, boolean rotateLeft,
                              boolean projectPointer) {
        if (journal == null || !PhoneOverlayScreen.showsHeldDisplay(game) || game.player == null || game.player.isSpectator()
                || game.getCameraEntity() != game.player) return;

        boolean wide = PhoneItem.isLandscape(stack);
        int width = wide ? GLASS_HEIGHT : GLASS_WIDTH;
        int height = wide ? GLASS_WIDTH : GLASS_HEIGHT;
        pose.pushPose();
        positionGlass(pose, wide, rotateLeft, width, height);
        drawGlass(game, stack, pose, buffers, projectPointer);
        pose.popPose();
    }

    public static void renderOther(Minecraft game, net.minecraft.world.entity.player.Player owner, ItemStack stack,
                                   PoseStack pose, MultiBufferSource buffers, boolean rotateLeft) {
        var texture = PhoneScreenShareClient.texture(game, owner, stack);
        if (texture == null) return;
        boolean wide = PhoneItem.isLandscape(stack);
        int width = wide ? GLASS_HEIGHT : GLASS_WIDTH;
        int height = wide ? GLASS_WIDTH : GLASS_HEIGHT;
        pose.pushPose();
        positionGlass(pose, wide, rotateLeft, width, height);
        quad(pose, buffers, RenderType.text(texture), width, height, 0xFFFFFFFF, 0, 0, 1, 1);
        pose.popPose();
    }

    private static void positionGlass(PoseStack pose, boolean wide, boolean leftHand, int width, int height) {
        pose.translate(8f / 16, 7.98f / 16, 8.83f / 16);
        if (wide) pose.mulPose(Axis.ZP.rotationDegrees(leftHand ? -90 : 90));
        pose.scale(UNIT, -UNIT, UNIT);
        pose.translate(-width / 2f, -height / 2f, 0);
    }

    static void drawGlass(Minecraft game, ItemStack stack, PoseStack pose, MultiBufferSource buffers,
                          boolean projectPointer) {
        boolean wide = PhoneItem.isLandscape(stack);
        int width = wide ? GLASS_HEIGHT : GLASS_WIDTH;
        int height = wide ? GLASS_WIDTH : GLASS_HEIGHT;
        var overlay = game.screen instanceof PhoneAppView screen ? screen : null;
        var pointer = overlay != null && overlay.heldPointer() instanceof PhoneHeldPointer projected
                && projected.matches(stack) ? projected : null;
        if (pointer != null) {
            if (overlay.drawsHeldPanel()) {
                var texture = overlay.heldPanelTexture();
                quad(pose, buffers, WHITE, width, height, preferences.theme().content().background());
                pose.pushPose();
                pose.translate(0, 0, .2f);
                if (projectPointer) pointer.updateProjection(pose, width, height);
                if (texture != null) {
                    quad(pose, buffers, RenderType.text(texture), width, height, 0xFFFFFFFF, 0, 1, 1, 0);
                }
                pose.popPose();
                return;
            }
            if (projectPointer) pointer.updateProjection(pose, width, height);
        }
        var appFrame = RetroConsoleMediaClient.heldFrame(game, stack);
        if (appFrame != null) {
            quad(pose, buffers, WHITE, width, height, 0xFF0C110F);
            if (appFrame.texture() != null) {
                float aspect = appFrame.aspect();
                float frameWidth = Math.min(width, height * aspect);
                float frameHeight = Math.min(height, width / aspect);
                pose.pushPose();
                pose.translate((width - frameWidth) / 2f, (height - frameHeight) / 2f, .2f);
                pose.scale(frameWidth, frameHeight, 1);
                int top = appFrame.flippedY() ? 1 : 0;
                quad(pose, buffers, RenderType.text(appFrame.texture()), 1, 1, 0xFFFFFFFF, 0, top, 1, 1 - top);
                pose.popPose();
            } else if (appFrame.status() != null) {
                pose.pushPose();
                pose.translate(0, 0, .2f);
                centered(game.font, pose, buffers, appFrame.status().getString(), width / 2, height / 2 - 4,
                        width - 18, 1f, 0xFFF0F2E0);
                pose.popPose();
            }
            if (pointer != null && pointer.menuButton() != null) drawAppMenu(pose, buffers, pointer.menuButton());
            return;
        }
        if (browser != null && browser.usesWebDisplay(stack)) {
            var frame = browser.heldTexture(stack);
            if (frame != null) {
                var camera = browser.heldCamera(stack);
                if (camera != null && camera.displayedLayout() != null) {
                    drawViewfinder(pose, buffers, frame, camera, width, height);
                }
                // The text shader samples the lightmap without applying directional light to the display.
                quad(pose, buffers, RenderType.text(frame.texture()), width, height, 0xFFFFFFFF,
                        frame.u0(), frame.v0(), frame.u1(), frame.v1());
            }
            return;
        }

        quad(pose, buffers, WHITE, width, height, switch (page) {
            case HOME, WAYPOINTS, PHOTO -> display().background();
            case NOTES -> display().card();
            case TIMER -> display().subdued();
        });

        switch (page) {
            case HOME -> renderHome(game.font, pose, buffers, width, height);
            case NOTES -> renderNote(game.font, pose, buffers, width, height);
            case TIMER -> renderTimer(game.font, pose, buffers, width, height);
            case WAYPOINTS -> renderWaypoints(game, pose, buffers, width, height, wide);
            case PHOTO -> renderPhoto(game, pose, buffers, width, height);
        }
    }

    private static void drawAppMenu(PoseStack pose, MultiBufferSource buffers, PhoneAppWindow.Bounds box) {
        pose.pushPose();
        pose.translate(box.x(), box.y(), .4f);
        quad(pose, buffers, WHITE, box.width(), box.height(), 0xFF2F4339);
        pose.translate(4, 4, .1f);
        for (int line = 0; line < 3; line++) {
            quad(pose, buffers, WHITE, box.width() - 8, 1, 0xFFF0F2E0);
            pose.translate(0, 3, 0);
        }
        pose.popPose();
    }

    private static void renderHome(Font font, PoseStack pose, MultiBufferSource buffers, int width, int height) {
        centered(font, pose, buffers, currentAppLabel().getString(), width / 2, 11, width - 14, 1.05f, display().mutedText());
        centered(font, pose, buffers, PhoneTile.clockTime().getString(), width / 2, height / 2 - 11,
                width - 14, 2.25f, display().text());
        centered(font, pose, buffers, PhoneAppScreen.text("held.open_app").getString(), width / 2,
                height - 23, width - 14, 0.9f, display().mutedText());
    }

    private static void renderTimer(Font font, PoseStack pose, MultiBufferSource buffers, int width, int height) {
        centered(font, pose, buffers, currentAppLabel().getString(), width / 2, 12, width - 14, 1.1f, display().mutedText());
        centered(font, pose, buffers, timer.display(), width / 2, height / 2 - 13, width - 14, 2.8f, display().text());
        var label = PhoneAppScreen.text(switch (timer.state()) {
            case IDLE -> "held.timer_ready";
            case RUNNING -> "held.timer_running";
            case PAUSED -> "clock.pause";
            case DONE -> "clock.finished";
        });
        centered(font, pose, buffers, label.getString(), width / 2, height - 26, width - 14, 1.02f, display().mutedText());
    }

    private static void renderNote(Font font, PoseStack pose, MultiBufferSource buffers, int width, int height) {
        int inset = 9;
        pose.pushPose();
        pose.translate(inset, 9, 0.35f);
        quad(pose, buffers, PhoneCompass.NOTE, 13, 13, 0xFFFFFFFF);
        pose.popPose();
        text(font, pose, buffers, currentAppLabel().getString(), inset + 17, 11, width - 32, 0.93f, display().mutedText(), false);

        var note = journal.note(openedNote);
        if (note == null) note = journal.pinnedNote();
        if (note == null) {
            centered(font, pose, buffers, PhoneAppScreen.text("held.open_note").getString(), width / 2,
                    height / 2, width - 16, 1.1f, display().text());
            return;
        }

        int contentWidth = width - 2 * inset;
        float titleScale = net.minecraft.util.Mth.clamp((float) contentWidth / Math.max(1, font.width(note.title())), 0.87f, 1.25f);
        text(font, pose, buffers, note.title(), inset, 31, contentWidth, titleScale, display().text(), false);
        int y = 52;
        int maxRows = Math.max(1, (height - y - 5) / 11);
        for (String line : previewLines(note, font, contentWidth, maxRows)) {
            text(font, pose, buffers, line, inset, y, contentWidth, 1f, display().text(), false);
            y += 11;
        }
    }

    private static List<String> previewLines(PhoneJournal.Note note, Font font, int width, int maxRows) {
        if (notePreview == null || !notePreview.note().equals(note) || notePreview.font() != font
                || notePreview.width() != width || notePreview.rows() != maxRows) {
            var lines = note.body().lines().flatMap(line -> {
                if (line.isBlank()) return Stream.of("");
                String plain = line.startsWith("[x] ") ? "✓ " + line.substring(4)
                        : line.startsWith("[ ] ") ? "○ " + line.substring(4) : line;
                return font.getSplitter().splitLines(plain, width, Style.EMPTY).stream().map(FormattedText::getString);
            }).limit(maxRows + 1L).toList();
            if (lines.size() > maxRows) {
                var preview = new ArrayList<>(lines.subList(0, maxRows));
                int last = maxRows - 1;
                preview.set(last, font.plainSubstrByWidth(preview.get(last), width - font.width("…")).stripTrailing() + "…");
                lines = List.copyOf(preview);
            }
            notePreview = new NotePreview(note, font, width, maxRows, lines);
        }
        return notePreview.lines();
    }

    private static void renderWaypoints(Minecraft game, PoseStack pose, MultiBufferSource buffers,
                                        int width, int height, boolean wide) {
        String world = PhoneJournal.world(game);
        var point = journal.pinnedWaypoint(world);
        if (point == null) {
            var preview = journal.waypoint(openedWaypoint);
            centered(game.font, pose, buffers, currentAppLabel().getString(), width / 2, 12, width - 14, 1.05f, display().mutedText());
            if (preview != null && preview.world().equals(world)) {
                centered(game.font, pose, buffers, preview.title(), width / 2, height / 2 - 17, width - 14, 1.1f, display().text());
                centered(game.font, pose, buffers, preview.coordinates().getString(), width / 2, height / 2,
                        width - 14, 1f, display().text());
            }
            centered(game.font, pose, buffers, PhoneAppScreen.text("held.route_off").getString(),
                    width / 2, height - 23, width - 14, 0.91f, display().mutedText());
            return;
        }

        int graphicX = wide ? 43 : width / 2;
        int graphicY = wide ? height / 2 : height / 2 - 13;
        int textLeft = wide ? 80 : 6;
        int textWidth = width - textLeft - (wide ? 9 : 6);
        int textX = textLeft + textWidth / 2;
        var navigation = PhoneNavigation.toward(point, game, game.getFrameTime());
        renderCompass(pose, buffers, graphicX, graphicY, wide ? 54 : 66, navigation);
        float titleScale = net.minecraft.util.Mth.clamp((float) textWidth / Math.max(1, game.font.width(point.title())), 0.88f, 1.15f);
        centered(game.font, pose, buffers, point.title(), textX, wide ? height / 2 - 16 : 10,
                textWidth, titleScale, display().text());
        centered(game.font, pose, buffers, navigation.label().getString(), textX, wide ? height / 2 + 5 : height - 38,
                textWidth, 1.5f, display().text());
    }

    private static void renderPhoto(Minecraft game, PoseStack pose, MultiBufferSource buffers, int width, int height) {
        var photo = photos.find(openedPhoto);
        if (photo == null) photo = photos.latest();
        var preview = photos.preview(game, photo);
        if (preview == null) {
            centered(game.font, pose, buffers, currentAppLabel().getString(), width / 2, 10,
                    width - 14, 1.05f, display().mutedText());
            String label = PhoneAppScreen.text(photo == null ? "gallery.empty_short" : "gallery.unavailable").getString();
            centered(game.font, pose, buffers, label, width / 2, height / 2, width - 14, 1f, display().text());
            return;
        }

        float scale = Math.max((float) width / preview.width(), (float) height / preview.height());
        float uInset = Math.max(0, (1 - width / (scale * preview.width())) / 2);
        float vInset = Math.max(0, (1 - height / (scale * preview.height())) / 2);
        pose.pushPose();
        pose.translate(0, 0, 0.35f);
        quad(pose, buffers, preview.texture(), width, height, 0xFFFFFFFF, uInset, vInset);
        pose.popPose();
    }

    private static void renderCompass(PoseStack pose, MultiBufferSource buffers, int x, int y, int size,
                                      PhoneNavigation navigation) {
        pose.pushPose();
        pose.translate(x, y, 0.35f);
        pose.pushPose();
        pose.translate(-size / 2f, -size / 2f, 0);
        quad(pose, buffers, PhoneCompass.DIAL, size, size, 0xFFFFFFFF);
        pose.popPose();
        if (navigation.hasBearing() || navigation.arrived()) {
            pose.translate(0, 0, 0.25f);
            if (navigation.hasBearing()) pose.mulPose(Axis.ZP.rotationDegrees(navigation.angle()));
            pose.translate(-size / 2f, -size / 2f, 0);
            var icon = navigation.arrived() ? PhoneCompass.ARRIVAL : PhoneCompass.NEEDLE;
            quad(pose, buffers, icon, size, size, display().text());
        }
        pose.popPose();
    }

    private static PhoneTheme.Surface display() {
        return preferences.theme().display();
    }

    private static void centered(Font font, PoseStack pose, MultiBufferSource buffers, String value,
                                 int x, int y, int width, float scale, int colour) {
        text(font, pose, buffers, value, x, y, width, scale, colour, true);
    }

    private static void text(Font font, PoseStack pose, MultiBufferSource buffers, String value,
                             int x, int y, int width, float scale, int colour, boolean centered) {
        int max = (int) (width / scale);
        if (font.width(value) > max) value = font.plainSubstrByWidth(value, max - font.width("…")) + "…";
        pose.pushPose();
        pose.translate(x, y, 0.75f);
        pose.scale(scale, scale, 1);
        font.drawInBatch(value, centered ? -font.width(value) / 2f : 0, 0, colour, false, pose.last().pose(), buffers,
                Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    private static void drawViewfinder(PoseStack pose, MultiBufferSource buffers,
                                       com.retroconsoleweb.BrowserSurface.TextureRegion glass,
                                       PhoneWebCamera camera, int width, int height) {
        var layout = camera.displayedLayout();
        float left = glass.u0() * PhoneBrowserSession.WEB_WIDTH;
        float top = glass.v0() * PhoneBrowserSession.WEB_HEIGHT;
        float right = glass.u1() * PhoneBrowserSession.WEB_WIDTH;
        float bottom = glass.v1() * PhoneBrowserSession.WEB_HEIGHT;
        float x0 = Math.max(left, layout.x());
        float y0 = Math.max(top, layout.y());
        float x1 = Math.min(right, layout.x() + layout.width());
        float y1 = Math.min(bottom, layout.y() + layout.height());
        if (x1 <= x0 || y1 <= y0) return;

        var consumer = buffers.getBuffer(RenderType.text(camera.texture()));
        pose.pushPose();
        pose.translate((x0 - left) * width / (right - left), (y0 - top) * height / (bottom - top), -.2f);
        var transform = pose.last();
        float cropWidth = (x1 - x0) * width / (right - left);
        float cropHeight = (y1 - y0) * height / (bottom - top);
        float u0 = (x0 - layout.x()) / layout.width();
        float u1 = (x1 - layout.x()) / layout.width();
        float v0 = 1 - (y0 - layout.y()) / layout.height();
        float v1 = 1 - (y1 - layout.y()) / layout.height();
        vertex(consumer, transform, 0, cropHeight, u0, v1, 0xFFFFFFFF);
        vertex(consumer, transform, cropWidth, cropHeight, u1, v1, 0xFFFFFFFF);
        vertex(consumer, transform, cropWidth, 0, u1, v0, 0xFFFFFFFF);
        vertex(consumer, transform, 0, 0, u0, v0, 0xFFFFFFFF);
        pose.popPose();
    }

    private static void quad(PoseStack pose, MultiBufferSource buffers, ResourceLocation texture,
                             int width, int height, int colour) {
        quad(pose, buffers, texture, width, height, colour, 0, 0);
    }

    private static void quad(PoseStack pose, MultiBufferSource buffers, ResourceLocation texture,
                             int width, int height, int colour, float insetU, float insetV) {
        quad(pose, buffers, RenderType.entityCutoutNoCull(texture), width, height, colour,
                insetU, insetV, 1 - insetU, 1 - insetV);
    }

    private static void quad(PoseStack pose, MultiBufferSource buffers, RenderType type,
                             int width, int height, int colour, float u0, float v0, float u1, float v1) {
        var consumer = buffers.getBuffer(type);
        var transform = pose.last();
        vertex(consumer, transform, 0, height, u0, v1, colour);
        vertex(consumer, transform, width, height, u1, v1, colour);
        vertex(consumer, transform, width, 0, u1, v0, colour);
        vertex(consumer, transform, 0, 0, u0, v0, colour);
    }

    private static void vertex(VertexConsumer out, PoseStack.Pose pose, float x, float y, float u, float v, int colour) {
        out.vertex(pose.pose(), x, y, 0).color(colour).uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                .normal(pose.normal(), 0, 0, 1).endVertex();
    }

    private enum Page {
        HOME, NOTES, TIMER, WAYPOINTS, PHOTO
    }

    private record NotePreview(PhoneJournal.Note note, Font font, int width, int rows, List<String> lines) {}
}
