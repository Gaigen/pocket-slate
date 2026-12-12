package com.retroconsolemedia.api.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/** Renders the active screen into the glass, with GUI coordinates independent of window scale. */
public final class PhoneAppCanvas {
    private static final int SCALE = 2;
    private static final AtomicInteger NEXT_TEXTURE = new AtomicInteger();
    private static RenderTarget activeTarget;

    private final Identifier texture = Identifier.fromNamespaceAndPath("retroconsole_media", "app_canvas/" + NEXT_TEXTURE.incrementAndGet());
    private final GuiRenderState renderState = new GuiRenderState();
    private TextureTarget target;
    private CanvasTexture binding;
    private GuiRenderer renderer;
    private FogRenderer fog;

    public Identifier texture() {
        return target == null ? null : texture;
    }

    public static RenderTarget activeTarget() {
        return RenderSystem.isOnRenderThread() ? activeTarget : null;
    }

    public void render(Minecraft game, GuiGraphicsExtractor outer, int width, int height, Consumer<GuiGraphicsExtractor> draw) {
        render(game, outer, width, height, width * SCALE, height * SCALE, draw);
    }

    /** Renders logical app coordinates at the physical resolution of the destination glass. */
    public void render(Minecraft game, GuiGraphicsExtractor outer, int width, int height, int pixelWidth, int pixelHeight,
                       Consumer<GuiGraphicsExtractor> draw) {
        if (width <= 0 || height <= 0 || pixelWidth <= 0 || pixelHeight <= 0) return;
        resize(game, pixelWidth, pixelHeight);
        if (renderer == null) {
            renderer = new GuiRenderer(renderState, game.renderBuffers().bufferSource(),
                    game.gameRenderer.getSubmitNodeStorage(), game.gameRenderer.getFeatureRenderDispatcher(), List.of());
            fog = new FogRenderer();
        }
        var window = game.gameRenderer.getGameRenderState().windowRenderState;
        int previousWidth = window.width, previousHeight = window.height, previousScale = window.guiScale;
        var previousTarget = activeTarget;
        var projection = RenderSystem.getProjectionMatrixBuffer();
        var projectionType = RenderSystem.getProjectionType();
        try {
            activeTarget = target;
            window.width = pixelWidth;
            window.height = pixelHeight;
            window.guiScale = 1;
            RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(
                    target.getColorTexture(), 0xFF000000, target.getDepthTexture(), 1);
            renderState.reset();
            var graphics = new CanvasGraphics(game, renderState, width, height);
            graphics.pose().scale(pixelWidth / (float) width, pixelHeight / (float) height);
            draw.accept(graphics);
            renderer.render(fog.getBuffer(FogRenderer.FogMode.NONE));
            renderer.endFrame();
        } finally {
            activeTarget = previousTarget;
            window.width = previousWidth;
            window.height = previousHeight;
            window.guiScale = previousScale;
            RenderSystem.setProjectionMatrix(projection, projectionType);
        }
    }

    public void draw(GuiGraphicsExtractor graphics, PhoneAppWindow.Bounds bounds) {
        if (target == null) return;
        graphics.blit(texture, bounds.x(), bounds.y(), bounds.right(), bounds.bottom(), 0, 1, 1, 0);
    }

    private void resize(Minecraft game, int width, int height) {
        if (target == null) {
            target = new TextureTarget(texture.toString(), width, height, true);
            binding = new CanvasTexture(target);
            game.getTextureManager().register(texture, binding);
        } else if (target.width != width || target.height != height) {
            target.resize(width, height);
            binding.update(target);
        }
    }

    public void close(Minecraft game) {
        if (renderer != null) {
            renderer.close();
            fog.close();
            renderer = null;
            fog = null;
        }
        if (target != null) {
            game.getTextureManager().release(texture);
            target.destroyBuffers();
            target = null;
            binding = null;
        }
    }

    private static final class CanvasTexture extends AbstractTexture {
        CanvasTexture(RenderTarget target) {
            sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
            update(target);
        }

        void update(RenderTarget target) {
            texture = target.getColorTexture();
            textureView = target.getColorTextureView();
        }

        @Override public void close() {
            // The render target owns the color texture and view.
        }
    }

    private static final class CanvasGraphics extends GuiGraphicsExtractor {
        private final int width;
        private final int height;

        CanvasGraphics(Minecraft game, GuiRenderState state, int width, int height) {
            super(game, state, 0, 0);
            this.width = width;
            this.height = height;
        }

        @Override public int guiWidth() { return width; }
        @Override public int guiHeight() { return height; }
    }
}
