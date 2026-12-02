# Project guidance

## Scope
- This is More Cosmonautics, a NeoForge addon for Create: Cosmonautics.
- Target Minecraft 1.21.1, NeoForge 21.1.265, Java 21.
- Cosmonautics in the test pack is 26.08.307; its mod ID is `rocketnautics`.
- `/home/jameson/Repos/CreateVC` is the reference modpack, not this addon's source.
- Do not copy or redistribute upstream mod JARs/source/assets without checking permissions.
- The bootstrap only uses NeoForge APIs. Add pinned public build dependencies when
  features need Create/Cosmonautics APIs; do not make CI depend on local Prism files.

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
