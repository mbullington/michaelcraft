# Michaelcraft

Personal kitchen-sink mod for a Minecraft 1.12.2 / Cleanroom modpack.

> **Note:** This is a personal, unlicensed, heavily AI-assisted experimental project — shared here out of curiosity, not as a supported public mod release.

## Submods

| Submod | Description |
|--------|-------------|
| adventure | Compass HUD, Gravestone (saves inventory on death), Recall Idol (teleport to spawn), Lodestone (magnetizes compasses) |
| scripts | JavaScript-based scripting (GraalVM) for recipes & loot tables — loads `.minecraft/scripts/*.js` |
| ping | World pinging (press V) |
| resourcepacks | Auto-enable resource packs from JSON config |
| nocreepergrief | Prevents creeper explosions from destroying blocks |
| novillages | Disables villages/villagers, makes emerald ore spawn like diamond (more frequent, 3-5 drops) |
| nowither | Removes Wither boss and Wither Skeletons |
| betterdragon | Enhanced dragon fight: faster, respawning crystals, better loot, no credits |
| postprocessing | Post-processing effects (bloom, SSAO, contact shadows, sun shafts, tonemapping, CMAA2) — see [POSTPROCESSING.md](POSTPROCESSING.md) |
| misc | Debug sword (30x damage), Hazard block (decorative), Chorus Elevator (vertical teleportation) |
| modindicator | Shows which mod an item comes from in the tooltip |
| example | Example submod template |

## Places I copied / References

To steal a term from the Android ROM community, this is a [kang](https://forums.androidcentral.com/threads/what-is-a-kang-rom.152554/). A lot of the code is custom, and some submods were inspired by or adapted from existing mods and references:

- [Paxi](https://github.com/YUNG-GANG/Paxi) — inspiration for `resourcepacks`
- [Extended Shaders](https://github.com/FirEmerald/Extended-Shaders) — reference for 1.12.2 shader integration
- [LiMi (Lightweight Mod Indicator)](https://gist.github.com/Vazkii/2608fe308a46a16172e0) by Vazkii — basis for `modindicator`
- Post-processing papers & techniques are credited in [POSTPROCESSING.md](POSTPROCESSING.md#acknowledgements)

Because of the mix of sources, this repo is intentionally unlicensed and not meant for redistribution.

