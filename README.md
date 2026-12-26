# LocalAssist — Minecraft Java 26.3 (Fabric)

LocalAssist is a client-side Fabric mod loaded by the normal Minecraft launcher; it is not a replacement client. Open its dark click GUI with **Right Shift**. The mod has no single-player/LAN gate, so it can be loaded while connecting to a server with friends. This does not make client-side changes authoritative: servers may reject or correct movement/reach changes and server rules or anti-cheat may prohibit use. Get the server owner's and players' agreement first.

## Implemented modules

All module toggles start disabled on a fresh installation. The current GUI has search, Movement/Visual/Combat/Utility categories, descriptions, enable switches, and save/load actions. Right Shift is registered as a normal Minecraft key mapping and can be rebound in Controls. The registered Left Alt Target Assist hold key is also rebindable there.

- **Movement:** Flight (sets local flight ability flags), Speed, High Jump, Sprint, No Fall, Step, and Safe Walk. No Fall uses local damage suppression and a grounded packet flag; remote servers can still correct or reject it.
- **Visual:** Fullbright; Block ESP for nearby loaded chests (including trapped chests), hoppers, all shulker colors, ender chests, pistons (including sticky pistons), dispensers, droppers, furnaces, and barrels; X-Ray for ore-named blocks and ancient debris. Block ESP draws through-wall boxes, optional tracers, block names, and distances. Its source API exposes category toggles/colors, label/tracer switches, and scan radius.
- **Combat:** Target Assist selects and outlines a nearby Player or Villager, has NEAREST/LOWEST_HEALTH/LOOKING_AT priorities and a configurable range, and draws a Target HUD. While enabled, hold its configurable key (Left Alt by default) for aim assistance. Auto Clicker attacks the crosshair entity while the attack key is held (1–20 CPS, default 8). Reach adjusts the local entity-interaction range attribute (1–6 blocks, default 4.5); a server still validates interactions.
- **Utility:** Freecam and Auto Tool. Freecam moves a detached local camera; Auto Tool chooses a hotbar tool for the currently targeted block while attack is held.

## Current limitations

This is a working source foundation, not a completion of every item in the original feature list. **Hitbox, Inventory Walk, Fast Place, and Fast Break are not implemented and do not appear as toggles.** Block ESP groups normal/trapped chests together and pistons/sticky pistons together instead of offering a separate toggle for each individual block. Feature-specific sliders, color pickers, and settings are exposed only through source APIs where noted; they are not yet controls in the click GUI. Only module enabled states are currently persisted to `.minecraft/config/localassist.json`; values such as ESP colors, target range/priority, and CPS are not saved in that file. There are no per-module activation keybinds.

## Requirements

- Minecraft Java Edition **26.3**
- Fabric Loader **0.20.1+**
- Fabric API **0.170.0+26.3**
- Java **25** (JDK)

## Build and install

From this directory, run:

```sh
./gradlew build
```

The distributable mod JAR will be in `build/libs/` (choose the JAR without `-sources`) and belongs in the `mods` folder of a Fabric 26.3 profile.

**Build status in this workspace:** compilation has not been verified. The attempted Gradle build stopped during project configuration because the available runtime is Java 21, while this Minecraft/Fabric 26.3 toolchain requires Java 25. Install/use a Java 25 JDK and rerun the command before treating the generated JAR as validated.

This project is based on Fabric's official 26.3 example configuration. See [`DEVELOPMENT_NOTES.md`](DEVELOPMENT_NOTES.md) for upstream version references and current API notes.
