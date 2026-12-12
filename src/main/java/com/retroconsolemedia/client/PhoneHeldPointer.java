package com.retroconsolemedia.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.systems.RenderSystem;
import com.retroconsolemedia.api.client.PhoneAppView;
import com.retroconsolemedia.api.client.PhoneAppWindow;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

import java.util.function.Predicate;

/** Maps the native mouse cursor onto the glass quad drawn by the first-person item renderer. */
public final class PhoneHeldPointer implements PhoneAppView.Pointer {
    private final Predicate<ItemStack> matches;
    private Matrix4f clipToGlass;
    private final boolean menuButton;
    private boolean centered;
    private int glassWidth;
    private int glassHeight;
    private float nearClip;

    PhoneHeldPointer(Predicate<ItemStack> matches) {
        this(matches, false);
    }

    public PhoneHeldPointer(Predicate<ItemStack> matches, boolean menuButton) {
        this.matches = matches;
        this.menuButton = menuButton;
    }

    @Override public void reset() {
        clipToGlass = null;
        centered = false;
    }

    PhoneAppWindow.Bounds menuButton() {
        int size = Math.min(glassWidth, glassHeight) / 6;
        return menuButton && size > 0 ? new PhoneAppWindow.Bounds(glassWidth - size - 4, 4, size, size) : null;
    }

    @Override public boolean hitsMenuButton(double x, double y, int width, int height) {
        var menu = menuButton();
        var point = point(x, y, width, height);
        return menu != null && point != null && menu.contains(point.x() * glassWidth, point.y() * glassHeight);
    }

    @Override public boolean matches(ItemStack stack) {
        return matches.test(stack);
    }

    void updateProjection(PoseStack pose, int width, int height) {
        glassWidth = width;
        glassHeight = height;
        var game = Minecraft.getInstance();
        var state = game.gameRenderer.getGameRenderState();
        var windowState = state.windowRenderState;
        if (windowState.width <= 0 || windowState.height <= 0) return;
        boolean zeroToOne = RenderSystem.getDevice().isZZeroToOne();
        nearClip = zeroToOne ? 0f : -1f;
        var glassToClip = new Matrix4f().perspective((float) Math.toRadians(state.levelRenderState.cameraRenderState.hudFov),
                        windowState.width / (float) windowState.height, 0.05f, 100f, zeroToOne)
                .mul(RenderSystem.getModelViewMatrix())
                .mul(pose.last().pose())
                .scale(width, height, 1);
        clipToGlass = glassToClip.invert(new Matrix4f());
        if (centered) return;
        var center = glassToClip.transformProject(new Vector3f(.5f, .5f, 0));
        if (!center.isFinite()) return;
        var window = Minecraft.getInstance().getWindow();
        GLFW.glfwSetCursorPos(window.handle(),
                (center.x + 1) * .5 * window.getScreenWidth(),
                (1 - center.y) * .5 * window.getScreenHeight());
        centered = true;
    }

    @Override public Point point(double x, double y, int width, int height) {
        if (clipToGlass == null) return null;
        float ndcX = (float) (x * 2 / width - 1);
        float ndcY = (float) (1 - y * 2 / height);
        var near = clipToGlass.transformProject(ndcX, ndcY, nearClip, new Vector3f());
        var far = clipToGlass.transformProject(ndcX, ndcY, .5f, new Vector3f());
        var intersection = near.lerp(far, near.z / (near.z - far.z));
        return intersection.isFinite() ? new Point(intersection.x, intersection.y) : null;
    }

    public record Point(float x, float y) implements PhoneAppView.Point {
        public boolean inside() { return x >= 0 && x < 1 && y >= 0 && y < 1; }
    }
}
