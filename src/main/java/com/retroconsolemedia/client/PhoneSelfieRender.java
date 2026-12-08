package com.retroconsolemedia.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/** Renders the handheld front view without moving the player's gameplay camera. */
public final class PhoneSelfieRender {
    private static final long FRAME_INTERVAL_NS = 1_000_000_000L / 30;
    private static final int MAX_EDGE = 960;
    private static PhoneBrowserSession session;
    private static TextureTarget buffer;
    private static RenderTarget activeTarget;
    private static final Camera camera = new Camera();
    private static long nextFrame;

    private PhoneSelfieRender() {}

    static void attach(PhoneBrowserSession browser) {
        session = browser;
    }

    static void tick(Minecraft game) {
        if (game.player == null || camera.getEntity() != game.player) camera.reset();
        else camera.tick();
    }

    public static RenderTarget activeTarget() {
        return RenderSystem.isOnRenderThread() ? activeTarget : null;
    }

    public static void render(Minecraft game, DeltaTracker tracker) {
        if (session == null || !session.wantsHeldSelfie(game)) return;
        long now = System.nanoTime();
        if (now < nextFrame) return;
        nextFrame = now + FRAME_INTERVAL_NS;

        var main = game.getMainRenderTarget();
        if (main.viewWidth <= 0 || main.viewHeight <= 0) return;
        float scale = Math.min(1f, (float) MAX_EDGE / Math.max(main.viewWidth, main.viewHeight));
        int width = Math.max(1, Math.round(main.viewWidth * scale));
        int height = Math.max(1, Math.round(main.viewHeight * scale));
        var renderer = game.gameRenderer;
        var shader = RenderSystem.getShader();
        RenderSystem.backupProjectionMatrix();
        try {
            if (buffer == null) buffer = new TextureTarget(width, height, true, Minecraft.ON_OSX);
            else if (buffer.width != width || buffer.height != height) buffer.resize(width, height, Minecraft.ON_OSX);
            buffer.clear(Minecraft.ON_OSX);
            buffer.bindWrite(true);
            activeTarget = buffer;

            camera.setup(game.level, game.player, true, true, tracker.getGameTimeDeltaPartialTick(true));
            var rotation = new Matrix4f().rotation(camera.rotation().conjugate(new Quaternionf()));
            var projection = renderer.getProjectionMatrix(game.options.fov().get());
            renderer.resetProjectionMatrix(projection);
            game.levelRenderer.prepareCullFrustum(camera.getPosition(), rotation, projection);
            game.levelRenderer.renderLevel(tracker, false, camera, renderer, renderer.lightTexture(), rotation, projection);
        } finally {
            activeTarget = null;
            main.bindWrite(true);
            RenderSystem.restoreProjectionMatrix();
            RenderSystem.setShader(() -> shader);
        }
    }

    static void close() {
        session = null;
        camera.reset();
        if (buffer != null) buffer.destroyBuffers();
        buffer = null;
    }
}
