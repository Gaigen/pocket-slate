# World Clock add-on

World Clock is a Pocket Slate example add-on that you build from source. The shared [example module](src/main/java/example/phoneaddon/ExamplePhoneModule.java) implements `PhoneModule` and registers two entries.

- **World Clock** runs in portrait and landscape. It draws inside the handset, reads the current theme and shows the in-game time and day. It uses `context.home()` to return to the screen that opened it.
- The **World Clock** widget shows the in-game time and opens the app when clicked. The widget keeps the original `world_seconds` ID so existing placements still work.

## Build and try it

Check out the Pocket Slate tag for your Minecraft version and build Pocket Slate for your loader first. From the repository root, run `./gradlew` on Linux or macOS or `.\gradlew.bat` on Windows with the arguments below.

| Minecraft | Java | Source tag | Fabric arguments | Forge or NeoForge arguments |
| --- | --- | --- | --- | --- |
| 1.20.1 | 17 | [`v0.1.0-chromium.35-mc1.20.1`](https://github.com/Gaigen/pocket-slate/tree/v0.1.0-chromium.35-mc1.20.1/examples/phone-addon) | `-p examples/phone-addon remapJar` | Forge `-p examples/phone-addon/forge jar` |
| 1.21.1 | 21 | [`v0.1.0-chromium.35`](https://github.com/Gaigen/pocket-slate/tree/v0.1.0-chromium.35/examples/phone-addon) | `-p examples/phone-addon remapJar` | NeoForge `-p examples/phone-addon/neoforge jar` |
| 26.1.2 | 25 | [`v0.1.0-chromium.35-mc26.1.2`](https://github.com/Gaigen/pocket-slate/tree/v0.1.0-chromium.35-mc26.1.2/examples/phone-addon) | `-p examples/phone-addon jar` | NeoForge `-p examples/phone-addon/neoforge jar` |

The Fabric JAR is written to `examples/phone-addon/build/libs/`. Forge and NeoForge write theirs to the loader subdirectory's `build/libs/` directory. Add `-PphoneJar=<absolute path>` to use a custom Pocket Slate build.

Place the example JAR in the client's `mods/` directory along with Pocket Slate and Inlay Web for the same loader. The full launcher is required to browse and pin the example widget. Open **All Apps** to find **World Clock**. In home-screen edit mode, select an empty slot and add **World Clock**.

## Use it as a template

1. Give the app and widget stable, unique resource IDs under your mod ID. The widget links to the app by its resource ID.
2. Add translations and an icon to your mod resources. Register the app through `registerApps` and the widget through `registerWidgets`.
3. Connect the module to your loader. On Fabric, the [mod manifest](src/main/resources/fabric.mod.json) declares the `pocket_slate:phone_apps` entrypoint. On NeoForge, the [client entrypoint](neoforge/src/main/java/example/phoneaddon/neoforge/ExamplePhoneAddon.java) listens for `RegisterPhoneModulesEvent` on its mod bus.
4. Keep widget content callbacks fast. They run on the client thread. Read already available data and perform network or file operations outside the callback.

[Browse the Pocket Slate API](../../src/main/java/com/retroconsolemedia/api/client).
