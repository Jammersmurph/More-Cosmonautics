# Project guidance

## Scope
- This is More Cosmonautics, a NeoForge addon for Create: Cosmonautics.
- Target Minecraft 1.21.1, NeoForge 21.1.265, Java 21.
- Cosmonautics in the test pack is 26.08.307; its mod ID is `rocketnautics`.
- `/home/jameson/Repos/CreateVC` is the reference modpack, not this addon's source.
- Do not copy or redistribute upstream mod JARs/source/assets without checking permissions.
- The core uses NeoForge APIs. Optional Deep Air integration resolves public methods
  reflectively; do not make CI depend on local Prism files.
- Movement and gravity overrides are scoped to exactly `rocketnautics:deep_space`.
- Artificial gravity is server-authoritative and synchronized in player entity data.
- Do not query Deep Air's compartment cache from our client code.
- Gravity generators initialize Deep Seas' incremental scanner on the server with
  a lower-priority driver lease than oxygen devices. Never grant oxygen/breathability.
- Camera orientation is mouse-only (no added roll keys). Use a swimming pose and
  centered body rendering, with view-only quaternion synchronization.
- Preserve Cosmonautics' native travel/input, jump/sneak and equipment controls.
  Do not introduce custom acceleration, a speed cap, or camera-relative translation.
- Camera Sync and Player Tilt are compile-only public API dependencies. Do not copy
  Astronautics or Player Tilt implementations/assets or add competing camera rotations.
- Keep client-only mixins/classes off the dedicated-server loading path.
- Reference Create Propulsion 2.0 has pressure effects, extra drag, and speed caps
  disabled already. Do not introduce global thrust multipliers/config changes.
- CosmoWarp's only additional location rule is DEPARTURE in `rocketnautics:deep_space`.
  Destinations are unrestricted, including Earth/surface locations. Never block
  registering/copying surface points or require landing on return.
- The hologram navigation chart reads the server's live Cosmonautics universe,
  including datapack planets with loaded linked dimensions. Players select X/Z;
  charted Y comes only from server `chartArrivalHeight` (default 1000). Never
  accept client-supplied Y or silently reposition previously recorded points.

## Branches and releases
- Work on `dev` unless the user requests otherwise.
- Pushes to `main` build a normal GitHub release marked Latest.
- Pushes to `dev` build a prerelease, never replacing Latest.
- Both channels use the shared publish workflow and unique per-run versions.
- Do not push or publish additional changes without user authorization.

## Local testing
- Test instance: `/home/jameson/.local/share/PrismLauncher/instances/CreateVC-dev-cosmo/minecraft/`.
- When the user wants to test a change, build and update this addon in that instance,
  then launch it using Prism Launcher in **online mode**.
- Use `./scripts/test-local.sh` (requires a signed-in selected Prism account).
- If authentication needs user interaction, ask the user; never fall back to offline.
- Only singleplayer testing for now. Do not join servers or use `--server`.
- Do not open/change an existing world without permission. Let the user pick a world.
- Close the game before replacing the addon. Preserve other mods, configs and saves.
- A successful build is not an in-game test. Verify startup using `logs/latest.log`,
  and report gameplay testing separately.
