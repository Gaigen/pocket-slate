# Pocket Slate add-ons

Give your Minecraft server phone calls, a bank, and a player marketplace. Add web and media apps to the phone, or play web video on RetroConsole TVs.

[See both phone interfaces](#phone-before-and-after-inlay-web) · [Add-on map](#add-on-map) · [Install Inlay Web](#install-inlay-web) · [Compatibility](#compatibility)

## Phone before and after Inlay Web

The **All apps** screen on the same Pocket Slate in Minecraft 1.21.1. Messenger, Bank and Delivery are installed in both captures.

| Before installing Inlay Web | After installing Inlay Web and Chromium |
| :---: | :---: |
| [![Pocket Slate app drawer using the native Minecraft interface](docs/phone-native.png)](docs/phone-native.png) | [![Pocket Slate app drawer using the full Inlay Web launcher](docs/phone-inlay.png)](docs/phone-inlay.png) |

The [Bank guide](https://github.com/Gaigen/pocket-slate-bank/blob/main/README.md#bank-before-and-after-inlay-web) shows what the Bank icon opens in each mode.

## Add-on map

[![Pocket Slate app map comparing the native phone and the full Inlay Web interface, with coloured labels for each add-on](docs/app-map.png)](docs/app-map.png)

The map covers the released apps for **Minecraft 1.21.1**. Colours show which mod adds each app. Each row compares what is available in the native phone and what becomes available with Inlay Web and Chromium.

<details>
<summary>Read the app map as text</summary>

| What adds it | Native phone | With Inlay Web and Chromium |
| --- | --- | --- |
| Pocket Slate | Notes, Camera, Gallery, Waypoints, Clock with timer, Settings, Weather, Remote | Notes, Camera, Gallery, Waypoints, Timer, Settings, Weather, Remote, Drawing, Activity, Piano and the bundled Calculator. Clock is a home-screen widget. |
| Messenger | Phone for contacts and numbers. Messages for text chat. | Phone adds voice calls and missed-call history. Messages adds gallery photos. |
| Bank | The Bank icon opens a setup message. | Cards, transfers, payment requests and server rewards. |
| Delivery | Server-configured parcel route. | Server route, player listings, trades, pickups and batch history. |
| Web & Media | The add-on requires Inlay Web. | Browser, YouTube, SoundCloud and TikTok. |
| RetroConsole | Games opens the local RetroConsole library. | Games opens the same library and saves from the full launcher. |
| Media Box | TV playback uses Inlay Web. | Plays video on a RetroConsole TV through an in-world block. |

</details>

| I want to… | Add-on to install on the client | Install on the dedicated server |
| --- | --- | --- |
| Call and message other players | [Messenger 0.1.1](https://github.com/Gaigen/pocket-slate-messenger/releases/tag/v0.1.1) · [Guide](https://github.com/Gaigen/pocket-slate-messenger#readme) | Pocket Slate + Messenger |
| Send money, request payments or set up rewards | [Bank 0.1.0](https://github.com/Gaigen/pocket-slate-bank/releases/tag/v0.1.0) · [Guide](https://github.com/Gaigen/pocket-slate-bank#readme) | Pocket Slate + Bank |
| Trade items or hire a courier | [Delivery with Bank integration](https://github.com/Gaigen/pocket-slate-delivery/actions/runs/49930338119#artifacts) · [Guide](https://github.com/Gaigen/pocket-slate-delivery#readme) | Pocket Slate + Delivery |
| Use the browser, YouTube, SoundCloud or TikTok on the phone | [Web & Media 0.1.37](https://github.com/Gaigen/pocket-slate-web-media/releases/tag/web-media-v0.1.37) | Pocket Slate |
| Play my RetroConsole games on the phone | [RetroConsole 0.4.0](https://github.com/Gaigen/retroconsole/releases) | Pocket Slate + RetroConsole |
| Play web video on an in-world TV | [Media Box 0.1.5](https://github.com/Gaigen/pocket-slate-web-media/releases/tag/media-box-v0.1.5) | RetroConsole + Media Box |

### What you get when you combine add-ons

| Install these together | Extra feature |
| --- | --- |
| Bank + Messenger | Send a Bank payment request in **Messages**. The recipient can open it in Bank from the conversation. |
| Delivery + Bank | Price trades and courier rewards in coins. Open the Bank receipt from a batch in **Delivery → History → Activity**. |
| Delivery + Messenger | Open a conversation with the person who posted a listing through **Message author**. |

Bank and Messenger downloads require access to their private GitHub repositories. The Delivery Actions ZIP contains both loader JARs. Use that build for coin trades and per-batch receipts. Build artifacts are available for a limited time, and new builds appear under [Delivery Actions](https://github.com/Gaigen/pocket-slate-delivery/actions/workflows/release.yml). The [first public Delivery release](https://github.com/Gaigen/pocket-slate-delivery/releases/tag/v0.1.0) supports parcel routes and item trades.

## Compatibility

| Minecraft | Loader | Java | Add-ons | Pocket Slate and Inlay Web |
| --- | --- | --- | --- | --- |
| 1.21.1 | Fabric or NeoForge | 21 | Messenger, Bank, Delivery, Web & Media, RetroConsole Games, Media Box | [Pocket Slate .35](https://github.com/Gaigen/pocket-slate/releases/tag/v0.1.0-chromium.35) · [Inlay Web .24](https://github.com/Gaigen/inlay-web/releases/tag/v0.1.0-probe.24) |
| 1.20.1 | Fabric or Forge | 17 | Messenger | [Pocket Slate .36](https://github.com/Gaigen/pocket-slate/releases/tag/v0.1.0-chromium.36-mc1.20.1) · [Inlay Web .24](https://github.com/Gaigen/inlay-web/releases/tag/v0.1.0-probe.24-mc1.20.1) |

Media Box uses RetroConsole 0.3.4 or newer and Inlay Web on the client. A Pocket Slate phone is optional for TV playback. [RetroConsole downloads](https://github.com/Gaigen/retroconsole/releases)

## Install Inlay Web

Inlay Web is the **client-side library** that draws the full Pocket Slate interface and Media Box video. Setup has two parts. Put the **Inlay Web mod JAR** in your instance's `mods` folder, then let the client set up the **Chromium runtime** when an app opens its setup screen. Install Inlay Web in every player's client that uses those features. A dedicated server runs the mods listed in the table above.

1. Pick the Inlay Web 0.1.0-probe.24 JAR for your Minecraft version and loader. For example, on 1.21.1 Fabric, use `inlay-web-0.1.0-probe.24+1.21.1-fabric.jar` and install Fabric API for 1.21.1. [Inlay Web for 1.21.1 Fabric or NeoForge](https://github.com/Gaigen/inlay-web/releases/tag/v0.1.0-probe.24) · [Inlay Web for 1.20.1 Fabric or Forge](https://github.com/Gaigen/inlay-web/releases/tag/v0.1.0-probe.24-mc1.20.1)
2. On **Windows x64**, start Minecraft and open the Pocket Slate phone. If the runtime is missing, choose **Download Chromium**. For a TV-only setup, open the Media Box interface and follow its setup prompt.
3. Wait for the download to finish, then open the phone or Media Box again. Inlay Web stores the verified Chromium runtime separately from your `mods` folder and reuses it across compatible apps.

<details>
<summary>Show the Download Chromium screen</summary>

![Pocket Slate setup screen with the Download Chromium button](docs/chromium-setup.png)

</details>

If you see Pocket Slate's basic Minecraft interface, check that Inlay Web is in the active client's `mods` folder and matches the Minecraft version and loader. If you need a manual runtime path or are on another operating system, use the platform instructions in the official guide. [Inlay Web setup and runtime guide](https://github.com/Gaigen/inlay-web#install)

## Install the multiplayer set on 1.21.1

1. Choose Fabric or NeoForge. Use Java 21 and add Fabric API for Minecraft 1.21.1 on Fabric.
2. Put Pocket Slate, Messenger, Bank and the matching Delivery JAR in the server and each player's `mods` folder. Choose the files that end in `+1.21.1-fabric.jar` or `+1.21.1-neoforge.jar`.
3. [Set up Inlay Web on each client](#install-inlay-web). Open Pocket Slate to find **Phone**, **Messages**, **Bank** and **Delivery**.

### Try the apps together

- **Send a bill in chat.** In Bank, choose **Requests → New request**, enter the player's Minecraft name and an amount, then choose **Send in Messages**. The recipient opens **Open payment request** in the chat and confirms in Bank. Both players need a Bank account and a Messenger number.
- **Buy materials in batches.** In Delivery, create a **Buying** listing for 1,000 planks at 0.05 coins each. Bank reserves 50 coins. Different players can supply part of the order, and you collect their items from **Pickups**. Open a batch in **History → Activity** to see its receipt.
- **Run an item-only market.** Install Delivery for trading and paying couriers with items. Add Messenger whenever you want **Message author** on listings.
