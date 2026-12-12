package com.retroconsolemedia.client;

import com.mojang.blaze3d.ProjectionType;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ProjectionMatrixBuffer;
import net.minecraft.client.renderer.fog.FogRenderer;

/** Renders the handheld front view from its own camera. */
public final class PhoneSelfieRender {
    private static final long FRAME_INTERVAL_NS = 1_000_000_000L / 30;
    private static final int MAX_EDGE = 960;
    private static PhoneBrowserSession session;
    private static TextureTarget buffer;
    private static ProjectionMatrixBuffer projection;
    private static FogRenderer fog;
    private static Camera camera;
    private static RenderTarget activeTarget;
    private static long nextFrame;

    private PhoneSelfieRender() {}

    static void attach(PhoneBrowserSession browser) {
        session = browser;
    }

    static void tick(Minecraft game) {
        if (camera != null && game.player != null && camera.entity() == game.player) camera.tick();
    }

    public static boolean isHeldCamera(Camera candidate) {
        return candidate == camera && activeTarget != null;
    }

    public static RenderTarget activeTarget() {
        return RenderSystem.isOnRenderThread() ? activeTarget : null;
    }

    public static void render(Minecraft game, DeltaTracker tracker) {
        if (session == null || game.level == null || game.player == null || !session.wantsHeldSelfie(game)) return;
        long now = System.nanoTime();
        if (now < nextFrame) return;
        nextFrame = now + FRAME_INTERVAL_NS;

        var main = game.getMainRenderTarget();
        if (main.width <= 0 || main.height <= 0) return;
        float scale = Math.min(1f, (float) MAX_EDGE / Math.max(main.width, main.height));
        int width = Math.max(1, Math.round(main.width * scale));
        int height = Math.max(1, Math.round(main.height * scale));
        if (buffer == null) {
            buffer = new TextureTarget("Phone selfie", width, height, true);
            projection = new ProjectionMatrixBuffer("Phone selfie");
            fog = new FogRenderer();
        } else if (buffer.width != width || buffer.height != height) {
            buffer.resize(width, height);
        }
        if (camera == null || camera.entity() != game.player) {
            camera = new Camera();
            camera.setLevel(game.level);
            camera.setEntity(game.player);
            camera.tick();
        }

        var renderer = game.gameRenderer;
        var levelRenderer = game.levelRenderer;
        var state = renderer.getGameRenderState().levelRenderState;
        var cameraState = state.cameraRenderState;
        var previousProjection = RenderSystem.getProjectionMatrixBuffer();
        var previousType = RenderSystem.getProjectionType();
        var previousFog = RenderSystem.getShaderFog();
        activeTarget = buffer;
        try (var gizmos = levelRenderer.collectPerFrameGizmos()) {
            camera.update(tracker);
            camera.extractRenderState(cameraState, camera.getCameraEntityPartialTicks(tracker));
            cameraState.fogType = camera.getFluidInCamera();
            cameraState.fogData = fog.setupFog(camera, game.options.getEffectiveRenderDistance(), tracker, 0, game.level);
            levelRenderer.update(camera);
            levelRenderer.extractLevel(tracker, camera, tracker.getGameTimeDeltaPartialTick(false));
            RenderSystem.setProjectionMatrix(projection.getBuffer(cameraState.projectionMatrix), ProjectionType.PERSPECTIVE);
            fog.updateBuffer(cameraState.fogData);
            levelRenderer.renderLevel(GraphicsResourceAllocator.UNPOOLED, tracker, false, cameraState,
                    cameraState.viewRotationMatrix, fog.getBuffer(FogRenderer.FogMode.WORLD),
                    cameraState.fogData.color, true, state.chunkSectionsToRender);
        } finally {
            activeTarget = null;
            fog.endFrame();
            RenderSystem.setProjectionMatrix(previousProjection, previousType);
            RenderSystem.setShaderFog(previousFog);
            renderer.getSubmitNodeStorage().endFrame();
        }
    }

    static void close() {
        session = null;
        camera = null;
        nextFrame = 0;
        if (buffer != null) buffer.destroyBuffers();
        if (projection != null) projection.close();
        if (fog != null) fog.close();
        buffer = null;
        projection = null;
        fog = null;
    }
}
