# World Clock add-on

A first Pocket Slate add-on for Minecraft 1.21.1. The shared [example module](src/main/java/example/phoneaddon/ExamplePhoneModule.java) implements `PhoneModule` and registers two entries.

- **World Clock** is a portrait app. Its screen reads the current theme and uses `context.home()` to return to the screen that opened it.
- **World Seconds** is a live widget linked to World Clock. It displays the loaded world's game time in seconds and opens the app when clicked.

## Build and try it

Build Pocket Slate for the same loader first. From the Pocket Slate repository root, run the command for your loader.

| Loader | Command | Output directory |
| --- | --- | --- |
| Fabric | `.\gradlew.bat -p examples/phone-addon remapJar` | `examples/phone-addon/build/libs/` |
| NeoForge | `.\gradlew.bat -p examples/phone-addon/neoforge jar` | `examples/phone-addon/neoforge/build/libs/` |

On Linux and macOS, use `./gradlew`. Both projects accept `-PphoneJar=<absolute path>` for a custom phone build. Use the remapped JAR on Fabric.

Place the example JAR in the client's `mods/` directory along with Pocket Slate and Inlay Web for the same loader. The full launcher is required to browse and pin the example widget. Open **All Apps** to find **World Clock**. In home-screen edit mode, select an empty slot and add **World Seconds**.

## Use it as a template

1. Give the app and widget stable, unique resource IDs under your mod ID. The widget links to the app by its resource ID.
2. Add translations and an icon to your mod resources. Register the app through `registerApps` and the widget through `registerWidgets`.
3. Connect the module to your loader. On Fabric, the [mod manifest](src/main/resources/fabric.mod.json) declares the `retroconsole_media:phone_apps` entrypoint. On NeoForge, the [client entrypoint](neoforge/src/main/java/example/phoneaddon/neoforge/ExamplePhoneAddon.java) listens for `RegisterPhoneModulesEvent` on its mod bus.
4. Keep widget content callbacks fast. They run on the client thread. Read already available data and perform network or file operations outside the callback.

[Browse the Pocket Slate API](../../src/main/java/com/retroconsolemedia/api/client).
