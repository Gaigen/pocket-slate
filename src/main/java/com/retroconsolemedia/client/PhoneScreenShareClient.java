package com.retroconsolemedia.client;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.retroconsolemedia.PhoneItem;
import com.retroconsolemedia.PhoneSharing;
import com.retroconsolemedia.RetroConsoleMedia;
import com.retroconsolemedia.api.client.PhoneAppView;
import com.retroconsolemedia.api.client.PhoneAppWindow;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.renderer.texture.DynamicTexture;
import com.retroconsolemedia.network.PhonePayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL30C;

import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** Captures the same glass rendered by the local UI and displays the latest frame received for another phone. */
public final class PhoneScreenShareClient {
    private static final long EXPIRY = 1_800_000_000L;
    private static final long INTERVAL = 125_000_000L;
    private static final int MAX_DISPLAYS = 32;
    private static final LinkedHashMap<Key, Incoming> DISPLAYS = new LinkedHashMap<>(16, .75f, true);
    private static Consumer<PhonePayload> send = ignored -> {};
    private static Predicate<PhonePayload.Type<?>> supported = ignored -> false;
    private static TextureTarget portraitTarget;
    private static TextureTarget landscapeTarget;
    private static long audienceUntil;
    private static long nextCapture;
    private static boolean encoding;
    private static InteractionHand nextHand = InteractionHand.MAIN_HAND;
    private static int generation;
    private static Player renderOwner;

    private PhoneScreenShareClient() {}

    public static void setNetwork(Predicate<PhonePayload.Type<?>> canSend, Consumer<PhonePayload> sender) {
        supported = canSend;
        send = sender;
    }

    public static Player renderOwner() {
        return renderOwner;
    }

    public static Player setRenderOwner(Player owner) {
        var previous = renderOwner;
        renderOwner = owner;
        return previous;
    }

    public static void audience() {
        audienceUntil = System.nanoTime() + EXPIRY;
    }

    static void note(InteractionHand hand, int pitch) {
        var player = Minecraft.getInstance().player;
        if (player == null || pitch < 60 || pitch > 72 || !supported.test(PhoneSharing.Note.TYPE)) return;
        var id = PhoneItem.handsetId(player.getItemInHand(hand));
        if (id != null) send.accept(new PhoneSharing.Note(hand, id, pitch));
    }

    public static void capture(Minecraft game) {
        long now = System.nanoTime();
        if (game.player == null || game.level == null || game.player.isSpectator() || !game.player.isAlive()
                || encoding || now >= audienceUntil || now < nextCapture || !supported.test(PhoneSharing.Upload.TYPE)) return;
        var sharing = game.screen instanceof PhoneAppView.Glass phone ? phone : null;
        boolean held = PhoneOverlayScreen.showsHeldDisplay(game);
        if (!held && sharing == null) return;
        var hand = chooseHand(game.player);
        boolean expanded = !held && hand == sharing.sharedHand();
        var bounds = expanded ? sharing.sharedGlass() : null;
        if (expanded && bounds == null) return;
        var handset = game.player.getItemInHand(hand);
        var id = PhoneItem.handsetId(handset);
        if (!(handset.getItem() instanceof PhoneItem) || id == null
                || !RetroConsoleMediaClient.sharesDisplay(game, handset)) return;

        boolean wide = PhoneItem.isLandscape(handset);
        int width = wide ? PhoneSharing.EDGE : PhoneSharing.SHORT_EDGE;
        int height = wide ? PhoneSharing.SHORT_EDGE : PhoneSharing.EDGE;
        nextCapture = now + INTERVAL;
        NativeImage pixels;
        try {
            var target = targetFor(wide, width, height);
            if (bounds == null) drawHeld(game, handset, target, wide);
            else if (!copyOpened(game, bounds, target)) return;
            pixels = Screenshot.takeScreenshot(target);
        } finally {
            game.getMainRenderTarget().bindWrite(true);
        }

        encoding = true;
        int connection = generation;
        CompletableFuture.supplyAsync(() -> encode(pixels), Util.ioPool()).whenComplete((image, failure) ->
                game.execute(() -> {
                    encoding = false;
                    if (connection != generation || image == null || game.player == null
                            || System.nanoTime() >= audienceUntil || !supported.test(PhoneSharing.Upload.TYPE)
                            || !id.equals(PhoneItem.handsetId(game.player.getItemInHand(hand)))
                            || !RetroConsoleMediaClient.sharesDisplay(game, game.player.getItemInHand(hand))) return;
                    send.accept(new PhoneSharing.Upload(hand, id, image));
                }));
    }

    private static InteractionHand chooseHand(Player player) {
        var other = nextHand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        var selected = player.getItemInHand(nextHand).getItem() instanceof PhoneItem ? nextHand : other;
        nextHand = other;
        return selected;
    }

    private static TextureTarget targetFor(boolean wide, int width, int height) {
        var target = wide ? landscapeTarget : portraitTarget;
        if (target != null) return target;
        target = new TextureTarget(width, height, true, Minecraft.ON_OSX);
        target.setClearColor(0, 0, 0, 1);
        if (wide) landscapeTarget = target;
        else portraitTarget = target;
        return target;
    }

    private static void drawHeld(Minecraft game, ItemStack handset, TextureTarget target, boolean wide) {
        int width = target.viewWidth;
        int height = target.viewHeight;
        var savedProjection = new Matrix4f(RenderSystem.getProjectionMatrix());
        var savedSorting = RenderSystem.getVertexSorting();
        var savedShader = RenderSystem.getShader();
        var modelView = RenderSystem.getModelViewStack();
        var buffers = game.renderBuffers().bufferSource();
        target.clear(Minecraft.ON_OSX);
        target.bindWrite(true);
        RenderSystem.disableScissor();
        RenderSystem.enableDepthTest();
        RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(0, width, height, 0, 1000, 21000),
                VertexSorting.ORTHOGRAPHIC_Z);
        modelView.pushPose();
        modelView.setIdentity();
        modelView.translate(0, 0, -11000);
        RenderSystem.applyModelViewMatrix();
        game.gameRenderer.lightTexture().turnOnLightLayer();
        try {
            var pose = new PoseStack();
            pose.scale((float) width / (wide ? PhoneHeldDisplay.GLASS_HEIGHT : PhoneHeldDisplay.GLASS_WIDTH),
                    (float) height / (wide ? PhoneHeldDisplay.GLASS_WIDTH : PhoneHeldDisplay.GLASS_HEIGHT), 1);
            PhoneHeldDisplay.drawGlass(game, handset, pose, buffers, false);
            buffers.endBatch();
        } finally {
            game.gameRenderer.lightTexture().turnOffLightLayer();
            modelView.popPose();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(savedProjection, savedSorting);
            RenderSystem.setShader(() -> savedShader);
        }
    }

    private static boolean copyOpened(Minecraft game, PhoneAppWindow.Bounds bounds, TextureTarget target) {
        var main = game.getMainRenderTarget();
        double scale = game.getWindow().getGuiScale();
        int left = (int) Math.ceil(bounds.x() * scale);
        int right = (int) Math.floor(bounds.right() * scale);
        int top = (int) Math.ceil(bounds.y() * scale);
        int bottom = (int) Math.floor(bounds.bottom() * scale);
        if (left < 0 || top < 0 || right > main.viewWidth || bottom > main.viewHeight || right <= left || bottom <= top) {
            return false;
        }
        RenderSystem.disableScissor();
        GlStateManager._glBindFramebuffer(GL30C.GL_READ_FRAMEBUFFER, main.frameBufferId);
        GlStateManager._glBindFramebuffer(GL30C.GL_DRAW_FRAMEBUFFER, target.frameBufferId);
        GL30C.glBlitFramebuffer(left, main.viewHeight - bottom, right, main.viewHeight - top,
                0, 0, target.viewWidth, target.viewHeight, GL11C.GL_COLOR_BUFFER_BIT, GL11C.GL_LINEAR);
        return true;
    }

    private static byte[] encode(NativeImage frame) {
        try (frame; var out = new ByteArrayOutputStream()) {
            var rgb = new BufferedImage(frame.getWidth(), frame.getHeight(), BufferedImage.TYPE_INT_RGB);
            for (int y = 0; y < rgb.getHeight(); y++) {
                for (int x = 0; x < rgb.getWidth(); x++) rgb.setRGB(x, y, swapRedBlue(frame.getPixelRGBA(x, y)));
            }
            if (!ImageIO.write(rgb, "JPEG", out) || out.size() > PhoneSharing.MAX_BYTES) return null;
            return out.toByteArray();
        } catch (IOException error) {
            return null;
        }
    }

    public static void receive(PhoneSharing.Display payload) {
        var game = Minecraft.getInstance();
        if (game.level == null || game.player == null || payload.player().equals(game.player.getUUID())) return;
        var key = new Key(payload.player(), payload.handset());
        var display = DISPLAYS.get(key);
        if (display == null) {
            if (DISPLAYS.size() >= MAX_DISPLAYS) {
                var entries = DISPLAYS.entrySet().iterator();
                var oldest = entries.next();
                entries.remove();
                oldest.getValue().close(game);
            }
            display = new Incoming();
            DISPLAYS.put(key, display);
        }
        display.pending = payload.image();
        display.lastReceived = System.nanoTime();
        decode(game, key, display);
    }

    private static void decode(Minecraft game, Key key, Incoming display) {
        if (display.decoding || display.pending == null) return;
        byte[] image = display.pending;
        display.pending = null;
        display.decoding = true;
        CompletableFuture.supplyAsync(() -> decode(image), Util.ioPool()).whenComplete((pixels, failure) -> game.execute(() -> {
            display.decoding = false;
            if (DISPLAYS.get(key) != display) return;
            if (pixels != null) display.update(game, pixels);
            decode(game, key, display);
        }));
    }

    private static BufferedImage decode(byte[] image) {
        if (image.length < 4 || image.length > PhoneSharing.MAX_BYTES || image[0] != (byte) 0xff || image[1] != (byte) 0xd8) return null;
        try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(image))) {
            var readers = ImageIO.getImageReadersByFormatName("JPEG");
            if (!readers.hasNext()) return null;
            var reader = readers.next();
            try {
                reader.setInput(input, true, true);
                int w = reader.getWidth(0), h = reader.getHeight(0);
                if (!(w == PhoneSharing.EDGE && h == PhoneSharing.SHORT_EDGE
                        || w == PhoneSharing.SHORT_EDGE && h == PhoneSharing.EDGE)) return null;
                return reader.read(0);
            } finally {
                reader.dispose();
            }
        } catch (IOException | RuntimeException error) {
            return null;
        }
    }

    static ResourceLocation texture(Minecraft game, Player owner, ItemStack phone) {
        var id = PhoneItem.handsetId(phone);
        if (game.player == null || id == null || owner.distanceToSqr(game.player) > PhoneSharing.RANGE * PhoneSharing.RANGE) return null;
        var display = DISPLAYS.get(new Key(owner.getUUID(), id));
        if (display == null || display.texture == null || System.nanoTime() - display.lastReceived > EXPIRY) return null;
        return (display.width > display.height) == PhoneItem.isLandscape(phone) ? display.location : null;
    }

    static void tick(Minecraft game) {
        long now = System.nanoTime();
        var entries = DISPLAYS.values().iterator();
        while (entries.hasNext()) {
            var display = entries.next();
            if (now - display.lastReceived <= EXPIRY) continue;
            entries.remove();
            display.close(game);
        }
    }

    public static void disconnect() {
        generation++;
        audienceUntil = 0;
        nextCapture = 0;
        var game = Minecraft.getInstance();
        DISPLAYS.values().forEach(display -> display.close(game));
        DISPLAYS.clear();
        if (portraitTarget != null) portraitTarget.destroyBuffers();
        if (landscapeTarget != null) landscapeTarget.destroyBuffers();
        portraitTarget = null;
        landscapeTarget = null;
    }

    private static int swapRedBlue(int pixel) {
        return 0xff000000 | (pixel & 0xff) << 16 | (pixel & 0xff00) | ((pixel >>> 16) & 0xff);
    }

    private record Key(UUID owner, UUID handset) {}

    private static final class Incoming {
        private DynamicTexture texture;
        private ResourceLocation location;
        private int width, height;
        private long lastReceived;
        private byte[] pending;
        private boolean decoding;

        void update(Minecraft game, BufferedImage image) {
            if (texture == null || width != image.getWidth() || height != image.getHeight()) {
                close(game);
                width = image.getWidth();
                height = image.getHeight();
                texture = new DynamicTexture(width, height, false);
                location = game.getTextureManager().register("remote_phone", texture);
                texture.setFilter(true, false);
            }
            var pixels = texture.getPixels();
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) pixels.setPixelRGBA(x, y, swapRedBlue(image.getRGB(x, y)));
            }
            texture.upload();
        }

        void close(Minecraft game) {
            if (location != null) game.getTextureManager().release(location);
            location = null;
            texture = null;
        }
    }
}
