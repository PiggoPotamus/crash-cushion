<p align="center">
   <img src="src/main/resources/assets/crashcushion/icon.png" alt="Crash Cushion Logo" width="150">
</p>

<h1 align="center">Crash Cushion</h1>

<p align="center">
   <strong>A client-side anticrash mod for Minecraft: Java Edition.</strong>
</p>

<div align="center">

[![Downloads](https://img.shields.io/badge/Downloads-GitHub%20Releases-2ea043?logo=github)](https://github.com/PiggoPotamus/crash-cushion/releases)
[![Discord](https://img.shields.io/badge/Discord-Join-5865F2?logo=discord)](https://discord.gg/WGV6eHpdBA)

</div>

---

Crash Cushion is a Fabric "anticrash" mod that stops things that would crash, freeze or badly lag your Minecraft client.

This is a beta, so expect some bugs. Report them on [Discord](https://discord.gg/WGV6eHpdBA).

## Installing

You need [Fabric Loader](https://fabricmc.net/use/installer/) and [Fabric API](https://modrinth.com/mod/fabric-api). Download the Crash Cushion jar for your Minecraft version from the [Releases page](https://github.com/PiggoPotamus/crash-cushion/releases) and put it in your `mods` folder.

## Crash patches

The list of crashes this mod patches is huge, including things like huge text components, too many entities, and millions of particles. This mod aims to patch as many crashes as possible.

It even patches niche crashes that commands on a vanilla server can't cause, because a malicious modded server can craft any packet and send it to you.

## Other features

- Hold Esc for 3 seconds to disconnect, allowing you to bypass softlocks like dying every tick or popup spam. Also works while a server's resource pack is loading.
- Patches some packets that would otherwise kick you, like items with too much data.
- Notifications in the HUD when something is blocked.
- Configurable settings via `/crashcushion`.
- Optimises rendering text displays on 26.3+.
- Disconnects you if the game freezes for 4 seconds, or your FPS is consistently low. You can turn this off. The disconnect screen says why.
- Adds a disconnect button while joining a server.
- Tries to recover from freezes and crashes by dropping whatever caused them, like a packet, an entity or a single frame, and keeps you in the world. If it still keeps crashing, it takes you back to the menu instead of closing the game. This is experimental and needs 26.3+.
- Lets you join servers again after the game runs out of memory. In vanilla you get stuck on "Joining world..." until you restart.
- Lets you toggle dialogs from the server via `/toggledialogs` or via a button in a dialog screen.

## Commands

- `/crashcushion` opens the settings, which are also in Mod Menu. The Less strict, Normal and Stricter limits presets are a quick way to change the main limits. The button at the top right shows the advanced settings.
- `/toggledialogs` turns server dialogs on or off.

## Versions

1.21.11, 26.1 to 26.1.2, 26.2, 26.3, 26.4 and 26.4.1.

## Other mods

Compatible with other anticrash mods. If one of them has the same protections, the stricter one wins.

Also works with popular rendering and performance mods like Sodium, Iris, ImmediatelyFast, Entity Culling and Lithium.

We recommend using this mod alongside [Packet Fixer](https://modrinth.com/mod/packet-fixer) to reduce kicks, and [ScalableLux](https://modrinth.com/mod/scalablelux) for less lag from big light changes.

## Something is missing?

If mobs, signs, text or particles don't show up, a limit may be too low for that place. Open `/crashcushion`, press Presets and choose Less strict limits. For players, raise "Max players shown" instead. You can also search the settings for what is missing.

## Reporting bugs

Include the Minecraft version, mod list, and how to reproduce it. You don't have to write a formal report on GitHub, a simple explanation in the Discord is fine. You can also report additional crashes for us to fix.

## Contributing

Contributions are welcome, including AI-assisted ones, but please test them first and don't try to increase the scope of this mod.

## License

[GPL-3.0-only](LICENSE)
