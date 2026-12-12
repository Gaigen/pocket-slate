package com.retroconsolemedia.client;

import com.retroconsolemedia.api.client.PhoneAppContext;
import com.retroconsolemedia.client.PhonePhotos.Photo;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

final class PhonePhotoScreen extends PhoneAppScreen {
    private final PhonePhotos photos;
    private final Photo photo;

    PhonePhotoScreen(PhoneAppContext context, PhonePreferences preferences, PhonePhotos photos, Photo photo) {
        super("gallery.photo", context, preferences);
        this.photos = photos;
        this.photo = photo;
    }

    @Override
    protected void init() {
        super.init();
        PhoneHeldDisplay.showPhoto(photo.id());
        primary("records.pin", () -> {
            if (photos.pin(photo)) pinWidget(PhoneTile.PHOTO_WIDGET);
            else showSaveFailure();
        });
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractBackground(graphics, mouseX, mouseY, delta);
        int available = bottom() - top() - 23;
        int center = panelX + panelWidth / 2;
        var preview = photos.preview(minecraft, photo);
        int imageHeight = preview == null ? 46
                : Math.max(12, Math.min(available, (contentWidth() - 6) * preview.height() / preview.width() + 6));
        int imageY = top() + Math.max(0, available - imageHeight) / 2;
        shape(graphics, left(), imageY, contentWidth(), imageHeight, palette().card());
        if (preview != null) {
            preview.draw(graphics, left() + 3, imageY + 3, contentWidth() - 6, imageHeight - 6, false);
        } else {
            centered(graphics, text("gallery.unavailable"), center, imageY + imageHeight / 2 - 4,
                    contentWidth() - 10, 0.9f, palette().mutedText());
        }
        centered(graphics, Component.literal(photo.date()), center, imageY + imageHeight + 8,
                contentWidth(), 0.9f, palette().mutedText());
    }
}
