package com.retroconsolemedia.client;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.retroconsolemedia.RetroConsoleMedia;
import net.minecraft.util.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import java.util.OptionalInt;
import java.util.stream.IntStream;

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
    private static final Identifier SHADER = Identifier.fromNamespaceAndPath(
            RetroConsoleMedia.MOD_ID, "core/phone_viewfinder");
    private static final RenderPipeline[] FILTERS = IntStream.range(0, 8)
            .mapToObj(index -> RenderPipeline.builder()
                    .withLocation(Identifier.fromNamespaceAndPath(RetroConsoleMedia.MOD_ID, "pipeline/phone_viewfinder_" + index))
                    .withVertexShader(SHADER)
                    .withFragmentShader(SHADER)
                    .withShaderDefine("PHONE_FILTER", index)
                    .withSampler("Sampler0")
                    .withCull(false)
                    .withVertexFormat(DefaultVertexFormat.POSITION_TEX, VertexFormat.Mode.QUADS)
                    .build())
            .toArray(RenderPipeline[]::new);
    private final Identifier texture = Identifier.fromNamespaceAndPath(
            RetroConsoleMedia.MOD_ID, "viewfinder/" + NEXT_TEXTURE.incrementAndGet());
    private TextureTarget feed;
    private ViewfinderTexture binding;
    private GpuBuffer vertices;
    private Crop cachedCrop;
    private boolean active;
    private boolean hasFrame;
    private Layout layout;
    private CompletableFuture<Shot> pending;
    private Shot shot;
    private long renderedFrames;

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

    Identifier texture() {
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
        if (!active || current == null || game.level == null) return;
        boolean opened = game.screen instanceof PhoneBrowserScreen screen && screen.shows(this);
        boolean frontPass = PhoneSelfieRender.activeTarget() != null;
        if (held ? current.selfie() != frontPass : !opened) return;
        var source = game.getMainRenderTarget();
        if (source.width <= 0 || source.height <= 0) return;

        float aspect = current.width() / current.height();
        float cropWidth = Math.min(source.width, source.height * aspect) / current.zoom();
        float cropHeight = cropWidth / aspect;
        float scale = Math.min(1f, MAX_PHOTO_EDGE / Math.max(cropWidth, cropHeight));
        int width = Math.max(1, Math.round(cropWidth * scale));
        int height = Math.max(1, Math.round(cropHeight * scale));
        resize(game, width, height);
        updateVertices(new Crop((source.width - cropWidth) * .5f / source.width,
                (source.height - cropHeight) * .5f / source.height,
                (source.width + cropWidth) * .5f / source.width,
                (source.height + cropHeight) * .5f / source.height));
        var indexBuffer = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
        var sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        var index = indexBuffer.getBuffer(6);
        try (var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                () -> "Pocket Slate viewfinder", feed.getColorTextureView(), OptionalInt.empty())) {
            pass.setPipeline(FILTERS[current.filter()]);
            pass.bindTexture("Sampler0", source.getColorTextureView(), sampler);
            pass.setVertexBuffer(0, vertices);
            pass.setIndexBuffer(index, indexBuffer.type());
            pass.drawIndexed(0, 0, 6, 1);
        }
        hasFrame = true;
        renderedFrames++;
        if (pending != null && opened) finishShutter(game);
    }

    private void updateVertices(Crop crop) {
        if (crop.equals(cachedCrop)) return;
        var quad = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        quad.addVertex(-1, -1, 0).setUv(crop.u0(), crop.v0());
        quad.addVertex(1, -1, 0).setUv(crop.u1(), crop.v0());
        quad.addVertex(1, 1, 0).setUv(crop.u1(), crop.v1());
        quad.addVertex(-1, 1, 0).setUv(crop.u0(), crop.v1());
        try (var mesh = quad.buildOrThrow()) {
            var next = RenderSystem.getDevice().createBuffer(() -> "Pocket Slate viewfinder crop",
                    GpuBuffer.USAGE_VERTEX, mesh.vertexBuffer());
            if (vertices != null) vertices.close();
            vertices = next;
            cachedCrop = crop;
        }
    }

    private void resize(Minecraft game, int width, int height) {
        if (feed == null) {
            feed = new TextureTarget(texture.toString(), width, height, false);
            binding = new ViewfinderTexture();
            binding.update(feed);
            game.getTextureManager().register(texture, binding);
        } else if (feed.width != width || feed.height != height) {
            feed.resize(width, height);
            binding.update(feed);
        }
    }

    private void finishShutter(Minecraft game) {
        var request = pending;
        pending = null;
        if (request.isDone()) return;
        try {
            Screenshot.takeScreenshot(feed, image -> CompletableFuture.supplyAsync(() -> encode(image), Util.ioPool())
                    .whenComplete((finished, failure) -> game.execute(() -> {
                        if (failure != null) request.completeExceptionally(failure);
                        else if (!request.isDone()) {
                            shot = finished;
                            request.complete(finished);
                        }
                    })));
        } catch (RuntimeException error) {
            request.completeExceptionally(error);
        }
    }

    private static Shot encode(NativeImage frame) {
        try (frame) {
            byte[] png = png(frame);
            float scale = Math.min(1f, 960f / Math.max(frame.getWidth(), frame.getHeight()));
            byte[] preview = png;
            if (scale < 1f) {
                try (var resized = new NativeImage(Math.max(1, Math.round(frame.getWidth() * scale)),
                        Math.max(1, Math.round(frame.getHeight() * scale)), false)) {
                    frame.resizeSubRectTo(0, 0, frame.getWidth(), frame.getHeight(), resized);
                    preview = png(resized);
                }
            }
            return new Shot(UUID.randomUUID(), png, "data:image/png;base64," + Base64.getEncoder().encodeToString(preview));
        } catch (IOException error) {
            throw new IllegalStateException("Could not encode phone photo", error);
        }
    }

    private static byte[] png(NativeImage frame) throws IOException {
        var image = new java.awt.image.BufferedImage(frame.getWidth(), frame.getHeight(),
                java.awt.image.BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0, 0, frame.getWidth(), frame.getHeight(), frame.getPixels(), 0, frame.getWidth());
        var output = new java.io.ByteArrayOutputStream();
        if (!javax.imageio.ImageIO.write(image, "png", output)) throw new IOException("No PNG writer");
        return output.toByteArray();
    }

    Shot shot(UUID id) {
        if (shot == null || !shot.id().equals(id)) throw new IllegalArgumentException("Invalid phone photo");
        return shot;
    }

    void discard(UUID id) {
        if (shot != null && shot.id().equals(id)) shot = null;
    }

    void draw(GuiGraphicsExtractor graphics, int left, int top, int width, int height) {
        var current = displayedLayout();
        if (current == null) return;
        int x0 = left + Math.round(current.x() * width / PhoneBrowserSession.WEB_WIDTH);
        int y0 = top + Math.round(current.y() * height / PhoneBrowserSession.WEB_HEIGHT);
        int x1 = left + Math.round((current.x() + current.width()) * width / PhoneBrowserSession.WEB_WIDTH);
        int y1 = top + Math.round((current.y() + current.height()) * height / PhoneBrowserSession.WEB_HEIGHT);
        graphics.blit(texture, x0, y0, x1, y1, 0, 1, 1, 0);
    }

    void close(Minecraft game) {
        select(false);
        shot = null;
        if (feed != null) {
            game.getTextureManager().release(texture);
            feed.destroyBuffers();
            feed = null;
            binding = null;
        }
        if (vertices != null) {
            vertices.close();
            vertices = null;
            cachedCrop = null;
        }
    }

    private record Crop(float u0, float v0, float u1, float v1) {}

    private static final class ViewfinderTexture extends AbstractTexture {
        void update(TextureTarget target) {
            texture = target.getColorTexture();
            textureView = target.getColorTextureView();
            sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        }

        @Override public void close() {
            // The render target owns the color texture and view.
        }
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
