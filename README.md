<p align="center">
   <img src="src/main/resources/assets/crashcushion/icon.png" alt="Crash Cushion Logo" width="150">
</p>

<h1 align="center">Crash Cushion</h1>

<p align="center">
   <strong>A client-side anticrash mod for Minecraft: Java Edition.</strong>
</p>

<div align="center">

[![Modrinth](https://img.shields.io/badge/Modrinth-Download-1bd96a?logo=modrinth)](https://modrinth.com/mod/crashcushion)
[![Downloads](https://img.shields.io/badge/Downloads-GitHub%20Releases-2ea043?logo=github)](https://github.com/PiggoPotamus/crash-cushion/releases)
[![Discord](https://img.shields.io/badge/Discord-Join-5865F2?logo=discord)](https://discord.gg/WGV6eHpdBA)

</div>

---

Crash Cushion is a Fabric "anticrash" mod that stops things that would crash, freeze or badly lag your Minecraft client.


## Installing

You need [Fabric Loader](https://fabricmc.net/use/installer/) and [Fabric API](https://modrinth.com/mod/fabric-api). Download the Crash Cushion jar for your Minecraft version from the [Releases page](https://github.com/PiggoPotamus/crash-cushion/releases) and put it in your `mods` folder.

## Crash patches

Crash Cushion patches 134 known ways to crash, freeze, badly lag or kick your client:
- 89 work on a vanilla server, using commands, items, blocks or mobs. They include things like extremely long text, broken bundles, gigantic slimes, particle spam and chunkbans.
- 28 require a special server that sends malicious packets like negative world borders or impossible food levels.
- 17 come from resource packs, like packs that unpack to gigabytes.


## Other features

- Hold Esc for 3 seconds to disconnect, allowing you to bypass softlocks like dying every tick or popup spam.
- Patches some packets that would otherwise kick you, like items with too much data.
- Notifications in the HUD when something is blocked.
- Configurable settings via `/crashcushion` or [Mod Menu](https://modrinth.com/mod/modmenu).
- Optimises rendering text displays on 26.3+.
- Disconnects you if the game freezes for 4 seconds, or your FPS is consistently low (toggleable).
- Tries to recover from freezes and crashes by dropping whatever caused them, like a packet, entity, or single frame. 26.3+ only.
- Lets you join servers again after the game runs out of memory. In vanilla you get stuck on "Joining world..." until you restart.
- Button to toggle receiving dialogs, including within the dialog menu itself.
- Option to ignore server resource packs (off by default).


## Versions

1.21.11 to 26.4.1.

## Other mods

Compatible with other anticrash mods. If one of them has the same protections, the stricter one wins.

Also works with popular performance mods like Sodium, Iris, ImmediatelyFast, Entity Culling and Lithium.

We recommend using this mod alongside [Packet Fixer](https://modrinth.com/mod/packet-fixer) to reduce kicks, and [ScalableLux](https://modrinth.com/mod/scalablelux) for less lag from big light changes.

## Reporting bugs

Include the Minecraft version, mod list, and how to reproduce it. You don't have to write a formal report on GitHub, a simple explanation in the [Discord](https://discord.gg/WGV6eHpdBA) is fine. You can also report additional crashes for us to fix.

## Contributing

Contributions are welcome, but please test them first and don't try to increase the scope of this mod.

## License

[GPL-3.0-only](LICENSE)
