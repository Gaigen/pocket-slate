package com.retroconsolemedia.client;

import com.retroconsolemedia.api.client.PhoneAppContext;
import com.retroconsolemedia.api.client.PhoneAppWindow;
import net.minecraft.world.InteractionHand;
import com.retroconsolemedia.api.client.PhoneOrientation;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public final class PhoneCameraScreen extends Screen implements PhoneOverlayScreen, PhoneSharedScreen {
    private final PhoneAppContext context;
    private final PhonePreferences preferences;
    private final PhonePhotos photos;
    private Button shutter;
    private Button formatButton;
    private PhoneOrientation format;
    private boolean saving;
    private Component status;

    PhoneCameraScreen(PhoneAppContext context, PhonePreferences preferences, PhonePhotos photos) {
        super(PhoneAppScreen.text("app.camera"));
        this.context = context;
        this.preferences = preferences;
        this.photos = photos;
        this.format = context.orientation();
    }

    @Override
    protected void init() {
        formatButton = addRenderableWidget(new CameraButton(width - 62, 1, 53, formatLabel(), false, this::toggleFormat));
        formatButton.setTooltip(Tooltip.create(PhoneAppScreen.text("camera.format")));
        formatButton.active = !saving;
        int buttonY = height - 31;
        addRenderableWidget(new CameraButton(width / 2 - 91, buttonY, 47, PhoneAppScreen.text("back"), false, this::onClose));
        shutter = addRenderableWidget(new CameraButton(width / 2 - 38, buttonY, 76, PhoneAppScreen.text("camera.take"),
                true, this::takePhoto));
        shutter.active = !saving && minecraft.level != null;
        addRenderableWidget(new CameraButton(width / 2 + 44, buttonY, 57, PhoneAppScreen.text("app.gallery"),
                false, () -> minecraft.setScreen(gallery())));
    }

    private Component formatLabel() {
        return Component.literal(format == PhoneOrientation.LANDSCAPE ? "16:9" : "9:16");
    }

    private void toggleFormat() {
        format = format == PhoneOrientation.LANDSCAPE ? PhoneOrientation.PORTRAIT : PhoneOrientation.LANDSCAPE;
        formatButton.setMessage(formatLabel());
    }

    @Override public InteractionHand sharedHand() { return context.hand(); }

    @Override public PhoneAppWindow.Bounds sharedGlass() {
        var picture = frame();
        return new PhoneAppWindow.Bounds(picture.x(), picture.y(), picture.width(), picture.height());
    }

    private PhoneCameraFrame frame() {
        return PhoneCameraFrame.layout(width, height, format);
    }

    private PhoneGalleryScreen gallery() {
        return context.home() instanceof PhoneGalleryScreen existing
                ? existing : new PhoneGalleryScreen(context, preferences, photos);
    }

    private void takePhoto() {
        if (saving) return;
        saving = photos.request(minecraft, this, frame(), photo -> {
            saving = false;
            if (photo == null) {
                status = PhoneAppScreen.text("camera.failed");
                shutter.active = true;
                formatButton.active = true;
            } else {
                var gallery = gallery();
                minecraft.setScreen(gallery.view(photo));
            }
        });
        shutter.active = !saving;
        formatButton.active = !saving;
        status = PhoneAppScreen.text(saving ? "camera.saving" : "camera.failed");
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, delta);
    }

    @Override
    public void renderBackground(GuiGraphics graphics) {
        var palette = context.theme().display();
        int colour = palette.text();
        int ink = palette.background() & 0x00FFFFFF | 0xD9000000;
        graphics.fill(0, 0, width, 22, ink);
        graphics.fill(0, height - 47, width, height, ink);
        var hint = status == null ? PhoneAppScreen.text("camera.aim") : status;
        graphics.drawCenteredString(font, title, width / 2, 8, colour);
        graphics.drawCenteredString(font, hint, width / 2, height - 43, colour);

        var frame = frame();
        int left = frame.x();
        int right = left + frame.width();
        int top = frame.y();
        int bottom = top + frame.height();
        int mask = palette.background() & 0x00FFFFFF | 0xAF000000;
        graphics.fill(0, 22, width, top, mask);
        graphics.fill(0, bottom, width, height - 47, mask);
        graphics.fill(0, top, left, bottom, mask);
        graphics.fill(right, top, width, bottom, mask);
        int length = 11;
        for (int x : new int[]{left, right - length}) {
            graphics.fill(x, top, x + length, top + 1, colour);
            graphics.fill(x, bottom - 1, x + length, bottom, colour);
        }
        for (int x : new int[]{left, right - 1}) {
            graphics.fill(x, top, x + 1, top + length, colour);
            graphics.fill(x, bottom - length, x + 1, bottom, colour);
        }
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (super.mouseDragged(x, y, button, dx, dy)) return true;
        if (button != 0 || saving || minecraft.player == null) return false;
        minecraft.player.turn(dx * 3.2, dy * 3.2);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (key == GLFW.GLFW_KEY_ENTER && !saving && minecraft.level != null) {
            takePhoto();
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    @Override
    public void removed() {
        photos.cancel(this);
        super.removed();
    }

    @Override
    public void onClose() {
        minecraft.setScreen(context.home());
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private final class CameraButton extends Button {
        private final boolean primary;

        CameraButton(int x, int y, int width, Component label, boolean primary, Runnable click) {
            super(x, y, width, 22, label, button -> click.run(), DEFAULT_NARRATION);
            this.primary = primary;
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
            var theme = context.theme();
            var palette = theme.display();
            boolean highlighted = active && isHoveredOrFocused();
            int fill = primary && active
                    ? (highlighted ? theme.primary().hover() : theme.primary().fill())
                    : (highlighted ? palette.subdued() : palette.card());
            int text = primary && active ? theme.primary().text() : (active ? palette.text() : palette.mutedText());
            PhoneTileButton.drawRoundedRect(graphics, getX(), getY(), width, height, fill);
            graphics.drawString(font, getMessage(), getX() + (width - font.width(getMessage())) / 2, getY() + 7, text, false);
        }
    }
}
