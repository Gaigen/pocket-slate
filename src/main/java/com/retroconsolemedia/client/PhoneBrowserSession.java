package com.retroconsolemedia.client;

import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.retroconsolemedia.PhoneItem;
import com.retroconsolemedia.api.client.PhoneAppContext;
import com.retroconsolemedia.api.client.PhoneAppView;
import com.retroconsolemedia.api.client.PhoneAppWindow.Bounds;
import com.retroconsolemedia.api.client.PhoneOrientation;
import com.retroconsoleweb.BrowserSurface;
import com.retroconsoleweb.ChromiumRuntime;
import net.minecraft.util.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

/** Keeps the phone's browser ready while the player switches between the world and the UI. */
final class PhoneBrowserSession {
    static final int WEB_WIDTH = 552;
    static final int WEB_HEIGHT = 536;
    static final int PORTRAIT_WIDTH = 292;
    static final int LANDSCAPE_HEIGHT = 320;
    static final int DEVICE_SCALE = 2;
    private static final int MAX_EXPANDED_SCALE = 5;
    private static final long OPEN_LAYOUT_TIMEOUT_MS = 2_000;

    static void fitLauncherRaster(BrowserSurface surface, int width, int height) {
        double guiScale = Minecraft.getInstance().getWindow().getGuiScale();
        double scale = Math.max((double) width / WEB_WIDTH, (double) height / WEB_HEIGHT) * guiScale;
        surface.resizeScale(Math.clamp((int) Math.ceil(scale), DEVICE_SCALE, MAX_EXPANDED_SCALE));
    }

    private final PhonePreferences preferences;
    private final PhoneJournal journal;
    private final PhoneTimer timer;
    private final PhonePhotos photos;
    private final PhoneApps.Registry registry;
    private final PhoneActivity activity = new PhoneActivity();
    private final List<Handset> handsets = new ArrayList<>(2);
    private PhoneTimer.State lastTimer = PhoneTimer.State.IDLE;
    private Handset lastOpened;
    private PendingOpen pending;
    private PendingHeld pendingHeld;
    private Path page;
    private boolean interactiveRuntime = true;
    private boolean started;
    private boolean unavailable;
    private boolean stopped;

    PhoneBrowserSession(PhonePreferences preferences, PhoneJournal journal, PhoneTimer timer, PhonePhotos photos,
                        PhoneApps.Registry registry) {
        this.preferences = preferences;
        this.journal = journal;
        this.timer = timer;
        this.photos = photos;
        this.registry = registry;
    }

    void tick(Minecraft minecraft) {
        activity.tick(minecraft);
        if (runtimeNeedsPreparation()) return;
        var player = minecraft.player;
        var main = player == null ? ItemStack.EMPTY : player.getMainHandItem();
        var off = player == null ? ItemStack.EMPTY : player.getOffhandItem();
        boolean showInHand = PhoneOverlayScreen.showsHeldDisplay(minecraft);
        var expandedHand = !showInHand && minecraft.screen instanceof PhoneAppView.Glass phone ? phone.sharedHand() : null;
        boolean renderHeld = player != null && !player.isSpectator() && minecraft.getCameraEntity() == player
                && (showInHand || expandedHand != null);

        var panelPointer = minecraft.screen instanceof PhoneAppView screen && screen.drawsHeldPanel()
                ? screen.heldPointer() : null;
        if (isPhone(main) || isPhone(off)) preload(minecraft);
        if (!unavailable) {
            var mainPhone = getOrCreate(main, off);
            var offPhone = getOrCreate(off, main);
            for (var handset : handsets) {
                var hand = handset == mainPhone ? InteractionHand.MAIN_HAND
                        : handset == offPhone ? InteractionHand.OFF_HAND : null;
                var stack = handset == mainPhone ? main : off;
                boolean showBrowser = renderHeld && hand != null && hand != expandedHand
                        && registry.displayOwner(minecraft, stack) == null
                        && (panelPointer == null || !panelPointer.matches(stack));
                boolean interactive = minecraft.screen instanceof PhoneBrowserScreen browser
                        && browser.hasHeldPointer() && browser.uses(handset.surface);
                handset.tick(hand, stack, showBrowser, interactive);
            }
        }

        if (lastTimer != PhoneTimer.State.DONE && timer.state() == PhoneTimer.State.DONE) {
            if (lastOpened != null && lastOpened.ready()) {
                lastOpened.surface.sendLocalEvent("phone-timer-finished", JsonNull.INSTANCE);
            }
        }
        lastTimer = timer.state();

        if (pending == null) {
            advanceHeldPointer(minecraft);
            return;
        }
        if (player == null || !player.isAlive() || player.isSpectator() || minecraft.screen != null) {
            cancelPending();
            return;
        }
        var held = player.getItemInHand(pending.hand);
        if (!pending.handset.matches(held) || orientation(held) != pending.fallback.orientation) {
            cancelPending();
            return;
        }
        advanceOpen(minecraft, held);
    }

    void open(Minecraft minecraft, InteractionHand hand, PhoneHomeScreen nativeHome) {
        pendingHeld = null;
        if (runtimeNeedsPreparation()) {
            minecraft.setScreen(new PhoneChromiumSetupScreen(nativeHome.orientation, preferences, hand,
                    minecraft.player.getItemInHand(hand), () -> {
                        minecraft.setScreen(null);
                        open(minecraft, hand, nativeHome);
                    }));
            return;
        }
        preload(minecraft);
        if (unavailable) {
            registry.open(minecraft, nativeHome.appContext(nativeHome.orientation));
            return;
        }
        var handset = getOrCreate(minecraft.player.getItemInHand(hand),
                minecraft.player.getItemInHand(hand == InteractionHand.MAIN_HAND
                        ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND));
        if (pending != null && pending.handset == handset && pending.hand == hand
                && pending.fallback.orientation == nativeHome.orientation) return;
        cancelPending();
        pending = new PendingOpen(handset, hand, nativeHome);
        if (!handset.ready() && !handset.failed()) {
            minecraft.gui.setOverlayMessage(Component.translatable("screen.retroconsole_media.browser.loading"), false);
        }
        advanceOpen(minecraft, minecraft.player.getItemInHand(hand));
    }

    void openHeldPointer(Minecraft minecraft) {
        if (pending != null || minecraft.screen != null || !PhoneOverlayScreen.canInteractWithHeldPhone(minecraft)) return;
        var stack = minecraft.player.getMainHandItem();
        var handset = find(stack);
        if (handset == null) return;
        pendingHeld = new PendingHeld(handset, Util.getMillis() + OPEN_LAYOUT_TIMEOUT_MS);
        advanceHeldPointer(minecraft);
    }

    private void advanceHeldPointer(Minecraft minecraft) {
        var request = pendingHeld;
        if (request == null) return;
        if (Util.getMillis() >= request.deadline() || minecraft.screen != null
                || !PhoneOverlayScreen.canInteractWithHeldPhone(minecraft)) {
            pendingHeld = null;
            return;
        }
        var stack = minecraft.player.getMainHandItem();
        var handset = request.handset();
        if (find(stack) != handset || handset.failed()) {
            pendingHeld = null;
            return;
        }
        if (!handset.ready()) return;
        var orientation = orientation(stack);
        var home = new PhoneBrowserScreen(handset.surface, handset.camera, orientation,
                InteractionHand.MAIN_HAND, new PhoneHeldPointer(handset::matches));
        var context = new PhoneAppContext(home, orientation, preferences::theme,
                new PhoneAppChrome(orientation, preferences, handset::drawAppFrame), InteractionHand.MAIN_HAND, true);
        var owner = registry.displayOwner(minecraft, stack);
        var runningApp = registry.resume(minecraft, context, owner);
        if (runningApp == null && (owner != null || !handset.heldLayoutReady || handset.heldOrientation != orientation)) return;
        pendingHeld = null;
        if (runningApp == null) lastOpened = handset;
        minecraft.setScreen(runningApp == null ? home : runningApp);
    }

    private void advanceOpen(Minecraft minecraft, ItemStack held) {
        var request = pending;
        var handset = request.handset;
        var orientation = request.fallback.orientation;
        if (unavailable || handset.failed() || request.home != null && Util.getMillis() >= request.deadline) {
            cancelPending();
            registry.open(minecraft, request.fallback.appContext(orientation));
            return;
        }

        if (request.home == null) {
            if (!handset.ready()) return;
            var home = new PhoneBrowserScreen(handset.surface, handset.camera, orientation, request.hand);
            if (registry.displayOwner(minecraft, held) != null) {
                showBrowser(minecraft, request, home);
                return;
            }
            request.heldFrame = handset.heldTexture(orientation);
            request.home = home;
            request.deadline = Util.getMillis() + OPEN_LAYOUT_TIMEOUT_MS;
            home.prepare(minecraft);
        }

        if (!request.layoutAcknowledged) return;
        handset.surface.updateTexture();
        if (handset.ready()) {
            request.home.finishPreparation();
            showBrowser(minecraft, request, request.home);
        }
    }

    private void showBrowser(Minecraft minecraft, PendingOpen request, PhoneBrowserScreen home) {
        pending = null;
        var handset = request.handset;
        handset.updateHeld(null, false);
        var orientation = home.orientation();
        registry.open(minecraft, new PhoneAppContext(home, orientation, preferences::theme,
                new PhoneAppChrome(orientation, preferences, handset::drawAppFrame), request.hand));
        if (minecraft.screen == home) lastOpened = handset;
    }

    private Handset getOrCreate(ItemStack stack, ItemStack other) {
        if (!isPhone(stack)) return null;
        var handset = find(stack);
        if (handset != null) {
            handset.stack = stack;
            return handset;
        }
        if (handsets.size() == 2) {
            var previous = handsets.getFirst();
            if (previous.matches(other)) previous = handsets.getLast();
            handsets.remove(previous);
            if (pending != null && pending.handset == previous) cancelPending();
            if (lastOpened == previous) lastOpened = null;
            previous.close();
        }
        handset = new Handset(stack);
        handsets.add(handset);
        return handset;
    }

    private Handset find(ItemStack stack) {
        if (!isPhone(stack)) return null;
        for (var handset : handsets) {
            if (handset.matches(stack)) return handset;
        }
        return null;
    }

    boolean usesWebDisplay(ItemStack stack) {
        var handset = find(stack);
        return !unavailable && !stopped && (handset == null || !handset.failed());
    }

    BrowserSurface.TextureRegion heldTexture(ItemStack stack) {
        var handset = find(stack);
        return handset == null ? null : handset.heldTexture(orientation(stack));
    }

    PhoneWebCamera heldCamera(ItemStack stack) {
        var handset = find(stack);
        return handset != null && handset.heldLayoutReady ? handset.camera : null;
    }

    void captureWorld(Minecraft minecraft) {
        for (var handset : handsets) {
            handset.camera.capture(minecraft, handset.heldLayoutReady);
        }
    }

    boolean wantsHeldSelfie(Minecraft minecraft) {
        var player = minecraft.player;
        if (stopped || minecraft.level == null || player == null || player.isSpectator()
                || minecraft.getCameraEntity() != player) return false;
        for (var handset : handsets) {
            if (handset.heldLayoutReady && handset.heldIn != null
                    && handset.matches(player.getItemInHand(handset.heldIn)) && handset.camera.wantsSelfie()) return true;
        }
        return false;
    }

    private boolean runtimeNeedsPreparation() {
        if (!interactiveRuntime) return false;
        try {
            return ChromiumRuntime.needsPreparation();
        } catch (NoClassDefFoundError | NoSuchMethodError oldInlayWeb) {
            interactiveRuntime = false;
            return false;
        }
    }

    private void preload(Minecraft minecraft) {
        if (started) return;
        started = true;
        var target = PhoneStorage.location(minecraft.gameDirectory.toPath(), "pocket-slate/web/index.html",
                "retroconsole-web/local/phone/index.html");
        CompletableFuture.runAsync(() -> preparePage(target)).whenComplete((finished, failure) ->
                minecraft.execute(() -> {
                    if (stopped) return;
                    if (failure != null) {
                        unavailable = true;
                        PhoneApps.LOGGER.error("Could not load the packaged phone page", failure);
                    } else {
                        page = target;
                    }
                }));
    }

    private static void preparePage(Path page) {
        try (var markup = PhoneBrowserSession.class.getResourceAsStream("/assets/retroconsole_media/phone/index.html");
             var english = PhoneBrowserSession.class.getResourceAsStream("/assets/retroconsole_media/phone/english.js")) {
            Files.createDirectories(page.getParent());
            String html = new String(Objects.requireNonNull(markup, "Packaged phone page").readAllBytes(), StandardCharsets.UTF_8);
            String messages = new String(Objects.requireNonNull(english, "Packaged English translations").readAllBytes(),
                    StandardCharsets.UTF_8);
            Files.writeString(page, html.replace("<!-- Packaged English translations -->", "<script>\n" + messages + "</script>"));
        } catch (IOException error) {
            throw new CompletionException(error);
        }
    }

    private static boolean isPhone(ItemStack stack) {
        return stack.getItem() instanceof PhoneItem;
    }

    static Glass glass(PhoneOrientation orientation) {
        boolean landscape = orientation == PhoneOrientation.LANDSCAPE;
        int width = landscape ? WEB_WIDTH : PORTRAIT_WIDTH;
        int height = landscape ? LANDSCAPE_HEIGHT : WEB_HEIGHT;
        // The texture and mouse both stop inside the rounded glass corners.
        return new Glass((WEB_WIDTH - width) / 2 + 13, (WEB_HEIGHT - height) / 2 + 23, width - 26, height - 37);
    }

    record Glass(int x, int y, int width, int height) {}

    static PhoneOrientation orientation(ItemStack stack) {
        return PhoneItem.isLandscape(stack) ? PhoneOrientation.LANDSCAPE : PhoneOrientation.PORTRAIT;
    }

    private void cancelPending() {
        if (pending != null && pending.home != null) {
            // The browser may already have switched layouts. Ask for the held layout again.
            pending.handset.heldOrientation = null;
            pending.handset.heldLayoutReady = false;
        }
        pending = null;
    }

    private record PendingHeld(Handset handset, long deadline) {}

    private static final class PendingOpen {
        private final Handset handset;
        private final InteractionHand hand;
        private final PhoneHomeScreen fallback;
        private PhoneBrowserScreen home;
        private BrowserSurface.TextureRegion heldFrame;
        private long deadline;
        private boolean layoutAcknowledged;

        private PendingOpen(Handset handset, InteractionHand hand, PhoneHomeScreen fallback) {
            this.handset = handset;
            this.hand = hand;
            this.fallback = fallback;
        }
    }

    void close() {
        stopped = true;
        pendingHeld = null;
        for (var handset : handsets) handset.close();
        handsets.clear();
    }

    private final class Handset {
        private ItemStack stack;
        private UUID id;
        private final PhoneWebCamera camera = new PhoneWebCamera();
        private BrowserSurface surface;
        private InteractionHand heldIn;
        private PhoneOrientation heldOrientation;
        private int heldLayoutId;
        private boolean heldLayoutReady;
        private PhoneAppChrome appFrame;
        private int appFrameLayoutId;
        private boolean appFrameReady;
        private boolean appFrameShowsIndicators;
        private PhoneOrientation drawnAppOrientation;
        private boolean appFrameTurned;

        Handset(ItemStack stack) {
            this.stack = stack;
            this.id = PhoneItem.handsetId(stack);
        }

        boolean matches(ItemStack candidate) {
            return candidate == stack || id != null && id.equals(PhoneItem.handsetId(candidate));
        }

        boolean ready() {
            return surface != null && surface.ready();
        }

        boolean failed() {
            return surface != null && surface.failed();
        }

        void tick(InteractionHand hand, ItemStack held, boolean showInHand, boolean interactive) {
            heldIn = hand;
            if (hand != null) {
                if (id == null) id = PhoneItem.handsetId(held);
                if (surface == null && page != null) {
                    var apps = new PhoneWebApps(preferences, journal, timer, photos, registry, camera, activity,
                            this::acceptHeldLayout, screen -> screen.uses(surface), () -> heldIn,
                            this::drawAppFrame, this::acceptAppFrameLayout, this::acceptOpeningLayout);
                    surface = BrowserSurface.openLocal(page, WEB_WIDTH, WEB_HEIGHT, DEVICE_SCALE, apps::query);
                }
            }
            if (preparingOpen()) return;
            if (surface != null && !ready()) surface.updateTexture();
            updateHeld(hand != null && showInHand ? orientation(held) : null, interactive);
        }

        void updateHeld(PhoneOrientation orientation, boolean interactive) {
            if (!ready() || heldOrientation == orientation) return;
            heldOrientation = orientation;
            heldLayoutReady = false;
            int id = ++heldLayoutId;
            if (orientation == null) {
                surface.sendLocalEvent("phone-holstered", JsonNull.INSTANCE);
                return;
            }
            surface.resizeScale(DEVICE_SCALE);
            var layout = new JsonObject();
            layout.addProperty("layoutId", id);
            layout.addProperty("landscape", orientation == PhoneOrientation.LANDSCAPE);
            layout.addProperty("interactive", interactive);
            surface.sendLocalEvent("phone-held", layout);
        }

        boolean drawAppFrame(GuiGraphicsExtractor graphics, Bounds canvas, PhoneOrientation orientation,
                             PhoneAppChrome view, boolean showIndicators) {
            if (appFrame != view || appFrameShowsIndicators != showIndicators) {
                appFrame = view;
                appFrameShowsIndicators = showIndicators;
                appFrameReady = false;
                appFrameTurned = drawnAppOrientation != null && orientation != drawnAppOrientation;
                var layout = new JsonObject();
                layout.addProperty("layoutId", ++appFrameLayoutId);
                layout.addProperty("landscape", orientation == PhoneOrientation.LANDSCAPE);
                layout.addProperty("showIndicators", showIndicators);
                surface.sendLocalEvent("phone-app-frame", layout);
            }
            if (!appFrameReady) return false;
            fitLauncherRaster(surface, canvas.width(), canvas.height());
            surface.updateTexture();
            if (!surface.ready()) return false;
            surface.draw(graphics, canvas.x(), canvas.y(), canvas.width(), canvas.height());
            drawnAppOrientation = orientation;
            return true;
        }

        boolean acceptAppFrameLayout(int id) {
            if (appFrame == null || id != appFrameLayoutId) return false;
            if (!appFrameReady && appFrameTurned) {
                try {
                    // The layout acknowledgement can arrive before Chromium's first paint of the new frame.
                    surface.invalidateFrame();
                } catch (NoSuchMethodError oldInlayWeb) {
                    // Older optional Inlay Web builds used the layout acknowledgement alone.
                }
            }
            appFrameReady = true;
            return true;
        }

        boolean acceptHeldLayout(int id) {
            if (heldOrientation == null || id != heldLayoutId) return false;
            heldLayoutReady = true;
            return true;
        }

        private boolean preparingOpen() {
            return pending != null && pending.handset == this && pending.home != null;
        }

        private boolean acceptOpeningLayout(int id) {
            if (!preparingOpen() || !pending.home.matchesLayout(id)) return false;
            if (!pending.layoutAcknowledged) {
                try {
                    // Wait for a paint after the layout acknowledgement, keeping the previous held texture.
                    surface.invalidateFrame();
                } catch (NoSuchMethodError oldInlayWeb) {
                    // Older supported Inlay Web builds acknowledge only the layout.
                }
                pending.layoutAcknowledged = true;
            }
            return true;
        }

        BrowserSurface.TextureRegion heldTexture(PhoneOrientation orientation) {
            if (!heldLayoutReady || heldOrientation != orientation) return null;
            if (preparingOpen()) return pending.heldFrame;
            var glass = glass(orientation);
            return surface.textureRegion(glass.x(), glass.y(), glass.width(), glass.height());
        }

        void close() {
            if (surface != null) surface.close();
            camera.close(Minecraft.getInstance());
        }
    }
}
