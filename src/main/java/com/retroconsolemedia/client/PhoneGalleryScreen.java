package com.retroconsolemedia.client;

import com.retroconsolemedia.api.client.PhoneAppContext;
import com.retroconsolemedia.api.client.PhoneOrientation;
import com.retroconsolemedia.client.PhonePhotos.Photo;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

final class PhoneGalleryScreen extends PhoneAppScreen {
    private final PhonePhotos photos;
    private int page;
    private int pageCount;
    private boolean empty;

    PhoneGalleryScreen(PhoneAppContext context, PhonePreferences preferences, PhonePhotos photos) {
        super("app.gallery", context, preferences);
        this.photos = photos;
    }

    @Override
    protected void init() {
        super.init();
        PhoneHeldDisplay.showGallery();
        var library = photos.photos();
        empty = library.isEmpty();
        int columns = orientation == PhoneOrientation.LANDSCAPE ? 3 : 2;
        int gap = 5;
        int cellWidth = (contentWidth() - gap * (columns - 1)) / columns;
        int cellHeight = Math.min(49, Math.max(30, cellWidth * 3 / 4));
        int rows = Math.max(1, (bottom() - top() - 8) / (cellHeight + gap));
        if (library.size() > rows * columns) rows = Math.max(1, (bottom() - top() - 29) / (cellHeight + gap));
        int capacity = rows * columns;
        pageCount = Math.max(1, (library.size() + capacity - 1) / capacity);
        page = Math.min(page, pageCount - 1);
        for (int slot = 0; slot < capacity && slot + page * capacity < library.size(); slot++) {
            var photo = library.get(slot + page * capacity);
            int x = left() + slot % columns * (cellWidth + gap);
            int y = top() + slot / columns * (cellHeight + gap);
            addRenderableWidget(new Thumbnail(x, y, cellWidth, cellHeight, photo));
        }

        if (pageCount > 1) {
            var previous = action(Component.literal("←"), left(), bottom() - 24, 21, Tone.SOFT, () -> turn(-1));
            var next = action(Component.literal("→"), left() + contentWidth() - 21, bottom() - 24, 21, Tone.SOFT,
                    () -> turn(1));
            previous.active = page > 0;
            next.active = page < pageCount - 1;
        }
        primary("camera.open", () -> minecraft.setScreen(new PhoneCameraScreen(context.withHome(this), preferences, photos)));
    }

    PhonePhotoScreen view(Photo photo) {
        return new PhonePhotoScreen(context.withHome(this), preferences, photos, photo);
    }

    private boolean turn(int amount) {
        int next = Math.clamp(page + amount, 0, pageCount - 1);
        if (page == next) return false;
        page = next;
        rebuildWidgets();
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        return vertical != 0 && turn(vertical > 0 ? -1 : 1) || super.mouseScrolled(x, y, horizontal, vertical);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractBackground(graphics, mouseX, mouseY, delta);
        if (empty) {
            graphics.textWithWordWrap(font, text("gallery.empty"), left() + 4, top() + 6, contentWidth() - 8, palette().mutedText());
        }
        if (pageCount > 1) {
            centered(graphics, Component.literal((page + 1) + " / " + pageCount), panelX + panelWidth / 2,
                    bottom() - 17, contentWidth() - 52, 0.9f, palette().mutedText());
        }
    }

    private final class Thumbnail extends Button {
        private final Photo photo;

        Thumbnail(int x, int y, int width, int height, Photo photo) {
            super(x, y, width, height, text("gallery.photo_at", photo.date()), button -> minecraft.setScreen(view(photo)),
                    DEFAULT_NARRATION);
            this.photo = photo;
            setTooltip(Tooltip.create(getMessage()));
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
            int band = isHoveredOrFocused() ? theme().primary().focus() : palette().card();
            shape(graphics, getX(), getY(), width, height, band);
            var preview = photos.preview(minecraft, photo);
            if (preview != null) {
                preview.draw(graphics, getX() + 2, getY() + 2, width - 4, height - 4, true);
            } else {
                centered(graphics, text("gallery.unavailable"), getX() + width / 2, getY() + height / 2 - 4,
                        width - 4, 0.85f, palette().text());
            }
        }
    }
}
