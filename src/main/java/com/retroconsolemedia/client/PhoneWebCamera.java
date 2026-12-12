package com.retroconsolemedia.client;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.retroconsolemedia.RetroConsoleMedia;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.lwjgl.opengl.GL11C;

import java.io.IOException;
import java.util.Base64;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/** Copies the latest world render into the viewfinder on the GPU. Only the shutter reads pixels back. */
final class PhoneWebCamera {
    private static final AtomicInteger NEXT_TEXTURE = new AtomicInteger();
    static final int MAX_PHOTO_EDGE = 2048;
    private static ShaderInstance shader;
    private final ResourceLocation texture = new ResourceLocation(
            RetroConsoleMedia.MOD_ID, "viewfinder/" + NEXT_TEXTURE.incrementAndGet());
    private TextureTarget feed;
    private boolean registered;
    private boolean active;
    private boolean hasFrame;
    private Layout layout;
    private CompletableFuture<Shot> pending;
    private Shot shot;
    private long renderedFrames;

    static void setShader(ShaderInstance program) {
        shader = program;
    }

    void select(boolean selected) {
        if (active == selected) return;
        active = selected;
        hasFrame = false;
        layout = null;
        if (pending != null) {
            pending.completeExceptionally(new IllegalStateException("Phone camera is closed"));
            pending = null;
        }
    }

    void layout(Layout next) {
        if (!active) return;
        if (layout != null && layout.selfie() != next.selfie()) hasFrame = false;
        layout = next;
    }

    ResourceLocation texture() {
        return texture;
    }

    Layout displayedLayout() {
        return active && hasFrame ? layout : null;
    }

    boolean wantsSelfie() {
        return active && layout != null && layout.selfie();
    }

    CompletableFuture<Shot> request(Minecraft game) {
        if (!active || !(game.screen instanceof PhoneBrowserScreen screen) || !screen.shows(this)
                || layout == null || pending != null) {
            return CompletableFuture.failedFuture(new IllegalStateException("Phone camera is unavailable"));
        }
        pending = new CompletableFuture<Shot>().orTimeout(3, TimeUnit.SECONDS);
        return pending;
    }

    void capture(Minecraft game, boolean held) {
        var current = layout;
        if (!active || current == null || shader == null || game.level == null) return;
        boolean opened = game.screen instanceof PhoneBrowserScreen screen && screen.shows(this);
        boolean frontPass = PhoneSelfieRender.activeTarget() != null;
        if (held ? current.selfie() != frontPass : !opened) return;
        var source = game.getMainRenderTarget();
        if (source.viewWidth <= 0 || source.viewHeight <= 0) return;

        float aspect = current.width() / current.height();
        float cropWidth = Math.min(source.viewWidth, source.viewHeight * aspect) / current.zoom();
        float cropHeight = cropWidth / aspect;
        float scale = Math.min(1f, MAX_PHOTO_EDGE / Math.max(cropWidth, cropHeight));
        int width = Math.max(1, Math.round(cropWidth * scale));
        int height = Math.max(1, Math.round(cropHeight * scale));
        var oldShader = RenderSystem.getShader();
        int oldTexture = RenderSystem.getShaderTexture(0);
        try {
            resize(game, width, height);
            feed.bindWrite(true);
            RenderSystem.disableDepthTest();
            RenderSystem.disableBlend();
            RenderSystem.setShaderTexture(0, source.getColorTextureId());
            RenderSystem.setShader(() -> shader);
            shader.safeGetUniform("Filter").set(current.filter());

            float u0 = (source.viewWidth - cropWidth) * .5f / source.width;
            float v0 = (source.viewHeight - cropHeight) * .5f / source.height;
            float u1 = (source.viewWidth + cropWidth) * .5f / source.width;
            float v1 = (source.viewHeight + cropHeight) * .5f / source.height;
            var quad = Tesselator.getInstance().getBuilder();
            quad.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
            quad.vertex(-1, -1, 0).uv(u0, v0).endVertex();
            quad.vertex(1, -1, 0).uv(u1, v0).endVertex();
            quad.vertex(1, 1, 0).uv(u1, v1).endVertex();
            quad.vertex(-1, 1, 0).uv(u0, v1).endVertex();
            BufferUploader.drawWithShader(quad.end());
            hasFrame = true;
            renderedFrames++;

            if (pending != null && opened) finishShutter(game);
        } finally {
            source.bindWrite(true);
            RenderSystem.setShaderTexture(0, oldTexture);
            RenderSystem.setShader(() -> oldShader);
            RenderSystem.enableDepthTest();
        }
    }

    private void resize(Minecraft game, int width, int height) {
        if (feed == null) {
            feed = new TextureTarget(width, height, false, Minecraft.ON_OSX);
        } else if (feed.width != width || feed.height != height) {
            feed.resize(width, height, Minecraft.ON_OSX);
        } else {
            return;
        }
        feed.setFilterMode(GL11C.GL_LINEAR);
        if (!registered) {
            game.getTextureManager().register(texture, new AbstractTexture() {
                @Override public void load(ResourceManager resources) {}
                @Override public int getId() { return feed.getColorTextureId(); }
                @Override public void releaseId() {}
            });
            registered = true;
        }
    }

    private void finishShutter(Minecraft game) {
        var request = pending;
        pending = null;
        if (request.isDone()) return;
        try {
            var image = Screenshot.takeScreenshot(feed);
            CompletableFuture.supplyAsync(() -> encode(image), Util.ioPool()).whenComplete((finished, failure) ->
                    game.execute(() -> {
                        if (failure != null) request.completeExceptionally(failure);
                        else if (!request.isDone()) {
                            shot = finished;
                            request.complete(finished);
                        }
                    }));
        } catch (RuntimeException error) {
            request.completeExceptionally(error);
        }
    }

    private static Shot encode(NativeImage frame) {
        try (frame) {
            byte[] png = frame.asByteArray();
            float scale = Math.min(1f, 960f / Math.max(frame.getWidth(), frame.getHeight()));
            byte[] preview = png;
            if (scale < 1f) {
                try (var resized = new NativeImage(Math.max(1, Math.round(frame.getWidth() * scale)),
                        Math.max(1, Math.round(frame.getHeight() * scale)), false)) {
                    frame.resizeSubRectTo(0, 0, frame.getWidth(), frame.getHeight(), resized);
                    preview = resized.asByteArray();
                }
            }
            return new Shot(UUID.randomUUID(), png, "data:image/png;base64," + Base64.getEncoder().encodeToString(preview));
        } catch (IOException error) {
            throw new IllegalStateException("Could not encode phone photo", error);
        }
    }

    Shot shot(UUID id) {
        if (shot == null || !shot.id().equals(id)) throw new IllegalArgumentException("Invalid phone photo");
        return shot;
    }

    void discard(UUID id) {
        if (shot != null && shot.id().equals(id)) shot = null;
    }

    void draw(GuiGraphics graphics, int left, int top, int width, int height) {
        var current = displayedLayout();
        if (current == null) return;
        int x0 = left + Math.round(current.x() * width / PhoneBrowserSession.WEB_WIDTH);
        int y0 = top + Math.round(current.y() * height / PhoneBrowserSession.WEB_HEIGHT);
        int x1 = left + Math.round((current.x() + current.width()) * width / PhoneBrowserSession.WEB_WIDTH);
        int y1 = top + Math.round((current.y() + current.height()) * height / PhoneBrowserSession.WEB_HEIGHT);
        graphics.blit(texture, x0, y0, x1 - x0, y1 - y0, 0, feed.height,
                feed.width, -feed.height, feed.width, feed.height);
    }

    void close(Minecraft game) {
        select(false);
        shot = null;
        if (registered) game.getTextureManager().release(texture);
        if (feed != null) feed.destroyBuffers();
        feed = null;
    }

    record Layout(float x, float y, float width, float height, int zoom, int filter, boolean selfie) {
        Layout {
            if (!Float.isFinite(x) || !Float.isFinite(y) || !Float.isFinite(width) || !Float.isFinite(height)
                    || x < 0 || y < 0 || width < 24 || height < 24
                    || x + width > PhoneBrowserSession.WEB_WIDTH || y + height > PhoneBrowserSession.WEB_HEIGHT
                    || zoom < 1 || zoom > 3 || filter < 0 || filter > 7) {
                throw new IllegalArgumentException("Invalid phone viewfinder layout");
            }
        }
    }

    record Shot(UUID id, byte[] png, String preview) {}
}
