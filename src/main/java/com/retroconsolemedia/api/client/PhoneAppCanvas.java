package com.retroconsolemedia.api.client;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11C;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/** Renders the active screen into the glass, with GUI coordinates independent of window scale. */
public final class PhoneAppCanvas {
    private static final int SCALE = 2;
    private static final AtomicInteger NEXT_TEXTURE = new AtomicInteger();

    private final ResourceLocation texture = new ResourceLocation("retroconsole_media", "app_canvas/" + NEXT_TEXTURE.incrementAndGet());
    private TextureTarget target;

    public ResourceLocation texture() {
        return target == null ? null : texture;
    }

    public void render(Minecraft game, GuiGraphics outer, int width, int height, Consumer<GuiGraphics> draw) {
        render(game, outer, width, height, width * SCALE, height * SCALE, draw);
    }

    /** Renders logical app coordinates at the physical resolution of the destination glass. */
    public void render(Minecraft game, GuiGraphics outer, int width, int height, int pixelWidth, int pixelHeight,
                       Consumer<GuiGraphics> draw) {
        outer.flush();
        var projection = new Matrix4f(RenderSystem.getProjectionMatrix());
        var sorting = RenderSystem.getVertexSorting();
        var modelView = RenderSystem.getModelViewStack();
        try {
            resize(game, pixelWidth, pixelHeight);
            target.clear(Minecraft.ON_OSX);
            target.bindWrite(true);
            RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(0, width, height, 0, 1000, 21000),
                    VertexSorting.ORTHOGRAPHIC_Z);
            modelView.pushPose();
            modelView.setIdentity();
            modelView.translate(0, 0, -11000);
            RenderSystem.applyModelViewMatrix();
            try {
                var graphics = new CanvasGraphics(game, outer, width, height);
                draw.accept(graphics);
                graphics.flush();
                sealAlpha();
            } finally {
                modelView.popPose();
                RenderSystem.applyModelViewMatrix();
            }
        } finally {
            RenderSystem.disableScissor();
            RenderSystem.setProjectionMatrix(projection, sorting);
            game.getMainRenderTarget().bindWrite(true);
        }
    }

    private static void sealAlpha() {
        // GUI blends can replace destination alpha even over an opaque background.
        // The resulting app canvas is a filled display when sampled in the world.
        RenderSystem.disableScissor();
        RenderSystem.colorMask(false, false, false, true);
        try {
            RenderSystem.clearColor(0, 0, 0, 1);
            RenderSystem.clear(GL11C.GL_COLOR_BUFFER_BIT, Minecraft.ON_OSX);
        } finally {
            RenderSystem.colorMask(true, true, true, true);
        }
    }

    /** Draws the same glass texture inside the expanded handset. */
    public void draw(GuiGraphics graphics, PhoneAppWindow.Bounds bounds) {
        if (target == null) return;
        graphics.flush();
        graphics.blit(texture, bounds.x(), bounds.y(), bounds.width(), bounds.height(), 0, target.height,
                target.width, -target.height, target.width, target.height);
    }

    private void resize(Minecraft game, int width, int height) {
        if (target == null) {
            target = new TextureTarget(width, height, true, Minecraft.ON_OSX);
            target.setClearColor(0, 0, 0, 1);
            game.getTextureManager().register(texture, new AbstractTexture() {
                @Override public int getId() { return target.getColorTextureId(); }
                // World render types otherwise switch the canvas back to nearest sampling.
                @Override public void setFilter(boolean blur, boolean mipmap) { super.setFilter(true, false); }
                @Override public void releaseId() {}
                @Override public void load(ResourceManager resources) {}
            });
        } else if (target.width != width || target.height != height) {
            target.resize(width, height, Minecraft.ON_OSX);
        } else {
            return;
        }
        target.setFilterMode(GL11C.GL_LINEAR);
    }

    public void close(Minecraft game) {
        if (target == null) return;
        game.getTextureManager().release(texture);
        target.destroyBuffers();
        target = null;
    }

    private static final class CanvasGraphics extends GuiGraphics {
        private final int width;
        private final int height;

        CanvasGraphics(Minecraft game, GuiGraphics outer, int width, int height) {
            super(game, outer.bufferSource());
            this.width = width;
            this.height = height;

        }

        @Override public int guiWidth() { return width; }
        @Override public int guiHeight() { return height; }
    }
}
