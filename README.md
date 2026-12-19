# Schematic Mod (Fabric, Minecraft 1.21.11, client-side)

Load schematic files from a menu and see them as real blocks that stay fixed in the world.

## Use
- Press **K** to open the menu and **J** to hide/show the schematic (both rebindable under Controls > Schematic Mod).
- **Upload file(s)...** opens a file picker, or just **drag files onto the menu**. Files are copied to `.minecraft/schematics/`.
- Pick one from the list, press **Load selected at my position**. Its corner is placed at your feet.
- **Light** button cycles lighting: *Sim* (default, lights the structure itself: dark interiors, glowing lamps, day/night), *World* (uses the real world's light at that spot, good underground) and *Bright*.
- Nudge with X/Y/Z buttons (hold Shift = 10 blocks), **Move to me**, **Rotate 90°**, **Hide/Show**, **Unload**.
- Position, rotation and the loaded file are saved and restored next time you join a world.

- **Hide terrain** makes real blocks inside the ghost's box invisible (not with Sodium). **Quality** caps how many blocks are drawn per frame; lower it if you lag.
- The ghost builds itself with a bottom-up pop-in animation when loaded or shown, and collapses when hidden.

Formats: `.litematic`, `.schem` (Sponge v2/v3, WorldEdit), vanilla structure `.nbt`.
Not drawn: water/lava, chests, beds, signs and other special-rendered blocks. Purely visual: no collision, client only.

## Build
Push to GitHub. The Actions workflow builds it; download the jar from the run's artifacts (`schematic-mod`).
Local: `gradle build` with JDK 21, jar in `build/libs/`.
