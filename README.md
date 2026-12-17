# Pocket Slate

A handheld phone for Minecraft. Open apps in the full handset view or use them in your hands while you play.

Customize the home screen with themes, wallpapers, app shortcuts and resizable widgets. Built-in apps include Notes, Waypoints, Timer, Camera, Gallery, Drawing, Activity, Piano, Weather, Remote, and Calculator. Other mods can add apps and widgets through the [Pocket Slate Add-on API](docs/addon-api.md).

[Add-on map](docs/add-ons/README.md#add-on-map) · [Phone before and after Inlay Web](docs/add-ons/README.md#phone-before-and-after-inlay-web) · [Chromium setup](docs/add-ons/README.md#install-inlay-web)

## Install

| Minecraft | Java | Loaders | Download | Source |
| --- | --- | --- | --- | --- |
| 1.20.1 | 17 | Fabric, Forge | [0.1.0-chromium.36](https://github.com/Gaigen/pocket-slate/releases/tag/v0.1.0-chromium.36-mc1.20.1) | [mc/1.20.1](https://github.com/Gaigen/pocket-slate/tree/mc/1.20.1) |
| 1.21.1 | 21 | Fabric, NeoForge | [0.1.0-chromium.35](https://github.com/Gaigen/pocket-slate/releases/tag/v0.1.0-chromium.35) | [main](https://github.com/Gaigen/pocket-slate/tree/main) |
| 26.1.2 | 25 | Fabric, NeoForge | [0.1.0-chromium.35](https://github.com/Gaigen/pocket-slate/releases/tag/v0.1.0-chromium.35-mc26.1.2) | [mc/26.1.2](https://github.com/Gaigen/pocket-slate/tree/mc/26.1.2) |

Choose the build for your Minecraft version and loader. Fabric also requires Fabric API.

- **Client** · Install Pocket Slate for your loader. Add the matching [Inlay Web build](https://github.com/Gaigen/inlay-web#install) for the full phone interface. On Windows x64, Inlay Web `0.1.0-probe.24` offers a one-time **Download Chromium** button when you open the phone. The client downloads the runtime from the [Inlay Web runtime repository](https://github.com/Gaigen/inlay-web-runtime/releases) and verifies its SHA-256. Pocket Slate can also open a basic Minecraft interface on its own.
- **Dedicated server** · Install Pocket Slate for weather forecasts, signal receivers and multiplayer screen sharing. Remote controls act on receivers in loaded chunks. Nearby players can hear piano notes and see screens that the current app shares.

Install the matching [RetroConsole 0.4.0 build](https://github.com/Gaigen/retroconsole#download) to add **Games** to the launcher. Games opens your local RetroConsole library and saves directly on the phone.

## In game

Find the phone and signal receiver in the **Pocket Slate** creative tab. Pick up redstone to unlock their crafting recipes.

| Item | Materials |
| --- | --- |
| Phone | 4 copper ingots, 1 glass pane, 1 redstone dust, 1 Nether quartz |
| Signal Receiver | 5 copper ingots, 3 redstone dust, 1 Nether quartz |

Right-click with the phone to open it. Sneak and right-click to rotate it. With the phone in your main hand and your offhand empty, press **G** to control it in the world.

## Settings and saved data

Change appearance and home-screen layout through the phone's **Settings** and **Edit home screen** controls. Preferences and journal data are local to the Minecraft instance. The full launcher also uses the local Inlay Web browser profile for its layout and app state. Phone data and gallery selections are stored in `config/pocket-slate/`, and captures in `screenshots/pocket-slate/`. Older installations keep their existing storage locations.

Configure each Signal Receiver from **Remote**. Receivers support toggle, pulse, and proximity modes in loaded chunks. The base mod currently has no global server configuration file or app allowlist.

## Build

The commands below build the 1.21.1 source on `main` with Java 21. For a port, use the matching source branch and the build instructions in its README. By default, the build resolves the matching library JAR from a sibling checkout named `inlay-web`. Run the following in the indicated repositories.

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

See the [Add-on API v1](docs/addon-api.md) for compatibility and the [add-on roadmap](docs/addon-roadmap.md) for planned projects.

The [World Clock example](examples/phone-addon/README.md) can be built from source for all three Minecraft versions using the matching Pocket Slate tags. It registers an app with portrait and landscape layouts and a live home-screen widget. The widget shows in-game time and opens the app when clicked. The app reads the active theme and uses the launcher's handset frame.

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

Install the example JAR on the client alongside Pocket Slate and Inlay Web. Open **All Apps** and look for **World Clock**. To add its widget, edit the home screen and select an empty slot.

A held app that displays private content can override `PhoneHeldApp.sharesDisplay` and return `false`. Pocket Slate checks the display owner before capture and again before sending an encoded frame.

## Model source

The editable handset is in [Blockbench format](design/phone.bbmodel). Run `python tools/export_phone.py` to regenerate the geometry and textures. The [portrait](src/main/resources/assets/retroconsole_media/models/item/phone_portrait.json) and [landscape](src/main/resources/assets/retroconsole_media/models/item/phone_landscape.json) item models define the in-hand transforms.

## Credits

Pocket Slate is developed by **Gaigen**. The phone interface uses [Lucide icons](src/main/resources/assets/retroconsole_media/phone/lucide-LICENSE.txt).
