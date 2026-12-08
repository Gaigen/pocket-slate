package com.retroconsolemedia.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.retroconsolemedia.api.client.PhoneOrientation;

record PhoneCameraFrame(int x, int y, int width, int height, int viewportWidth, int viewportHeight,
                        PhoneOrientation format) {
    static PhoneCameraFrame layout(int width, int height, PhoneOrientation format) {
        int firstY = 27;
        int availableWidth = Math.max(1, width - 18);
        int availableHeight = Math.max(1, height - firstY - 52);
        int ratioWidth = horizontal(format) ? 16 : 9;
        int ratioHeight = horizontal(format) ? 9 : 16;
        float scale = Math.min((float) availableWidth / ratioWidth, (float) availableHeight / ratioHeight);
        int frameWidth = Math.max(1, Math.round(scale * ratioWidth));
        int frameHeight = Math.max(1, Math.round(scale * ratioHeight));
        return new PhoneCameraFrame((width - frameWidth) / 2, firstY + (availableHeight - frameHeight) / 2,
                frameWidth, frameHeight, width, height, format);
    }

    NativeImage extract(NativeImage source) {
        int ratioWidth = horizontal(format) ? 16 : 9;
        int ratioHeight = horizontal(format) ? 9 : 16;
        int left = Math.round((float) x * source.getWidth() / viewportWidth);
        int top = Math.round((float) y * source.getHeight() / viewportHeight);
        int right = Math.round((float) (x + width) * source.getWidth() / viewportWidth);
        int bottom = Math.round((float) (y + height) * source.getHeight() / viewportHeight);
        int scale = Math.min((right - left) / ratioWidth, (bottom - top) / ratioHeight);
        if (scale < 1) throw new IllegalArgumentException("The viewfinder is too small to capture");
        int cropWidth = scale * ratioWidth;
        int cropHeight = scale * ratioHeight;
        var crop = new NativeImage(cropWidth, cropHeight, false);
        try {
            source.copyRect(crop, left + (right - left - cropWidth) / 2, top + (bottom - top - cropHeight) / 2,
                    0, 0, cropWidth, cropHeight, false, false);
            return crop;
        } catch (RuntimeException error) {
            crop.close();
            throw error;
        }
    }

    private static boolean horizontal(PhoneOrientation format) {
        return format == PhoneOrientation.LANDSCAPE;
    }
}
