# Pocket Slate

A modular phone for Minecraft 1.21.1 on Fabric and NeoForge.

Hold the phone in either hand or use both hands when your offhand is empty. The phone supports portrait and landscape layouts, themes, wallpapers, and a customizable home screen. Built-in apps include Notes, Waypoints, Timer, Camera, Gallery, Drawing, Activity, Piano, Weather, Remote, and Calculator.

## Install

- On the **client**, use Java 21 and the phone JAR for your loader. Fabric also requires Fabric API. Install Inlay Web `0.1.0-probe.9` for the full phone UI. The library downloads Chromium on first use. A basic Minecraft UI is available without the library.
- On a **dedicated server**, install the phone JAR for server weather forecasts, signal receivers, and multiplayer screen sharing. The remote controls receivers in loaded chunks. Nearby players can see the held screen and hear piano notes.

Find the phone in the Tools & Utilities creative tab. Right-click to open it. Sneak and right-click to rotate it. Press **G** to control the held phone while your offhand is empty.

New installations store phone data in `config/pocket-slate/` and captures in `screenshots/pocket-slate/`. Existing installations keep using their saved data and gallery.

## Build

Use Java 21. By default, the build resolves the matching library JAR from a sibling checkout named `inlay-web`. Run the following in the indicated repositories.

```powershell
# In inlay-web
.\gradlew.bat remapJar
.\gradlew.bat -p neoforge jar

# In pocket-slate
.\gradlew.bat remapJar
.\gradlew.bat -p neoforge jar
```

On Linux and macOS, use `./gradlew`. Fabric JARs are written to `build/libs/` and NeoForge JARs to `neoforge/build/libs/`. To use another library build, pass `-PwebJar=<absolute path to the matching JAR>`.

Use `runClient` in the relevant Gradle project to start a development client. The NeoForge run stages Inlay Web in `neoforge/runs/client/mods/`. Fabric Loom puts it on the development runtime classpath.

## Add-on example

The [World Clock example](examples/phone-addon/README.md) runs on **Fabric and NeoForge**. It registers a portrait app and a live home-screen widget. The widget shows the current world's elapsed game time and opens the app when clicked. The app reads the active theme and returns to the screen that launched it.

- [Shared app and widget code](examples/phone-addon/src/main/java/example/phoneaddon/ExamplePhoneModule.java)
- [Fabric entrypoint](examples/phone-addon/src/main/resources/fabric.mod.json)
- [NeoForge entrypoint](examples/phone-addon/neoforge/src/main/java/example/phoneaddon/neoforge/ExamplePhoneAddon.java)
- [Public client API](src/main/java/com/retroconsolemedia/api/client)

The Fabric manifest declares the module entrypoint.

```json
{
  "entrypoints": {
    "pocket_slate:phone_apps": ["example.phoneaddon.ExamplePhoneModule"]
  }
}
```

On NeoForge, register the same module on your client mod bus.

```java
modBus.addListener((RegisterPhoneModulesEvent event) ->
        event.register("phone_addon_example", ExamplePhoneModule::new));
```


Build the phone for your loader, then run one of these commands from the repository root.

```powershell
.\gradlew.bat -p examples/phone-addon remapJar
.\gradlew.bat -p examples/phone-addon/neoforge jar
```

Install the example JAR on the client alongside Pocket Slate and Inlay Web. Open **All Apps** and look for **World Clock**. To add the **World Seconds** widget, edit the home screen and select an empty slot.

A held app that displays private content can override `PhoneHeldApp.sharesDisplay` and return `false`. Pocket Slate checks the display owner before capture and again before sending an encoded frame.

## Model source

The editable handset is in [Blockbench format](design/phone.bbmodel). Run `python tools/export_phone.py` to regenerate the geometry and textures. The [portrait](src/main/resources/assets/retroconsole_media/models/item/phone_portrait.json) and [landscape](src/main/resources/assets/retroconsole_media/models/item/phone_landscape.json) item models define the in-hand transforms.
