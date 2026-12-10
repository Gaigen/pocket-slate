# Pocket Slate Add-on API v1

The v1 contract starts with Pocket Slate `0.1.0-chromium.28` for Minecraft 1.21.1. Within this Minecraft version, compatibility updates will keep the documented public entrypoints and method signatures. Add-ons call the public types in `com.retroconsolemedia.api.client` and the NeoForge registration event in `com.retroconsolemedia.api.neoforge`. Other Pocket Slate packages are implementation details.

## Apps and widgets

Implement `PhoneModule` and register apps and widgets with stable IDs in your own mod namespace. On Fabric, declare the `pocket_slate:phone_apps` entrypoint. On NeoForge, register with `RegisterPhoneModulesEvent` on the client mod bus. The [World Clock example](../examples/phone-addon/README.md) shows both loaders.

- Use `PhoneAppContext` for the opening hand, orientation, current theme and return screen. Check for a window before drawing into the phone frame. The native fallback can supply no window.
- Use `PhoneAppWindow` for the frame, glass bounds and home gesture. Use `PhoneAppCanvas` to render app content into a texture. Close the canvas when its owner ends.
- Widgets use `PhoneWidget.Content` and can link to an app ID. The content supplier runs on the client thread while the widget is visible. Keep file access and network requests outside it.

## Apps that stay active in hand

- Implement `PhoneHeldApp` and register it with the module. Claim the display for the matching handset with `ownsDisplay`, including while the first frame is loading. Return a texture or a waiting status from `frame` and return a screen from `resume` when the player opens the held phone again.
- Use `PhoneHandset` to match the same handset after a stack update or a hand swap. Read its current orientation from the held stack. Close the app and release its resources when the original player stops holding the handset.
- For two-handed control, implement `PhoneAppView` on the app's screen. Use `context.handheld()` and `PhoneHandset.canInteractInHand` to check availability. Create a pointer with `PhoneAppView.createPointer` and return it only while rendering in hand. Map Minecraft GUI coordinates with `point` and ignore clicks outside the glass. Reset the pointer when the screen closes or is initialized again.
- Return false from `PhoneAppView.hidesHandsAndHud` for in-hand screens. An app drawing a separate panel on the model can provide its texture through `drawsHeldPanel` and `heldPanelTexture`.
- Use `PhoneAppView.Glass` on an expanded screen to associate it with the opening hand. Supply the GUI bounds of the content that may be captured. Return null if the expanded screen should not be captured. For private in-hand content, also return false from `PhoneHeldApp.sharesDisplay`. The app must claim the handset for the privacy check to apply.

Registration, rendering and app callbacks run on the client thread. Add-ons own their data, network protocol and cleanup. The v1 API covers the phone UI and interaction with the held handset.
