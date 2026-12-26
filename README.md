<p align="center">
   <img src="src/main/resources/assets/crashcushion/icon.png" alt="Crash Cushion Logo" width="150">
</p>

<h1 align="center">Crash Cushion</h1>

<p align="center">
   <strong>A client-side anticrash mod for Minecraft: Java Edition.</strong>
</p>

<div align="center">

[![GitHub Source](https://img.shields.io/badge/Source-181717?style=for-the-badge&logo=GitHub&label=GitHub)](https://github.com/PiggoPotamus/crash-cushion)
[![Discord Join](https://img.shields.io/badge/Join-5865F2?style=for-the-badge&logo=Discord&label=Discord)](https://discord.gg/WGV6eHpdBA)

</div>

---

Crash Cushion is a Fabric "anticrash" mod that stops things that would crash, freeze or badly lag your Minecraft client.

This is a beta, so expect some bugs. Report them on [Discord](https://discord.gg/WGV6eHpdBA).

## Installing

You need [Fabric Loader](https://fabricmc.net/use/installer/) and [Fabric API](https://modrinth.com/mod/fabric-api). Download the Crash Cushion jar for your Minecraft version from the [Releases page](https://github.com/PiggoPotamus/crash-cushion/releases) and put it in your `mods` folder.

## Crash patches

The list of crashes this mod patches is huge, including things like huge text components, too many entities, and millions of particles. This mod aims to patch every crash that could occur in a vanilla client.

It even patches crashes that commands on a vanilla server can't cause, because a malicious modded server can craft any packet and send it to you.

## Other features

- Notifications in the HUD when something is blocked.
- Configurable settings via `/crashcushion`.
- Optimises rendering text displays on 26.3+.
- Disconnects you if the game freezes for 4 seconds.
- Disconnects you when you are "softlocked", e.g. dying or changing dimension so fast that you can't open a menu to quit.
- Hold Esc for 3 seconds to disconnect, even if a server keeps opening or closing screens.
- Adds a disconnect button while joining a server.
- Tries to recover from freezes and crashes and keep you in the world. This is experimental and needs 26.3+.
- Lets you join servers again after the game runs out of memory. In vanilla you get stuck on "Joining world..." until you restart.
- Lets you toggle dialogs from the server via `/toggledialogs` or via buttons in a dialog screen.

## Commands

- `/crashcushion` opens the settings, which are also in Mod Menu. The Light, Normal and Strict presets are a quick way to change the main limits.
- `/toggledialogs` turns server dialogs on or off.

## Versions

1.21.11, 26.1 to 26.1.2, 26.2, 26.3, 26.4 and 26.4.1.

## Other mods

Compatible with other anticrash mods. If one of them has the same protections, the stricter one wins. "Edit other mods' settings" turns off the duplicates in Lumen Tooltips, CrashFixer and NoClientExploits on the next launch. It's off by default and backs up their configs first.

Also works with popular rendering and performance mods like Sodium, Iris, ImmediatelyFast, Entity Culling and Lithium.

We recommend using this mod alongside [Lumen Tooltips](https://modrinth.com/mod/tooltips), [Item Editor](https://modrinth.com/mod/item-editor) and [Packet Fixer](https://modrinth.com/mod/packet-fixer).

## Reporting bugs

Include the Minecraft version and how to reproduce it. You don't have to write a formal report on GitHub, a simple explanation in the Discord is fine. You can also report additional crashes for us to fix.

## Contributing

Contributions are welcome, including AI-assisted ones, but please test them first and don't try to increase the scope of this mod.

## License

[GPL-3.0-only](LICENSE)
