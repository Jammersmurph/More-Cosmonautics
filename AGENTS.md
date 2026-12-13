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
- Latest ship-motion policy (0.6.2) supersedes historical travel/assist rules below:
  remove responsive engine handoff, emergency-brake command and instant-spin
  stabilizer override. Keep navigation/HUD and artificial gravity/floor anchoring.
  Only the redstone Orbital Brake block may alter ship travel. Its 0/1–14/15
  release/damp/full-stop inputs and built-in Create receiver remain FE-free.
  User explicitly authorized braking the ENTIRE shared native deep-space instance,
  including every loaded sublevel's translation, without course, clock, proximity,
  departure-reference, or exclusivity gates. Warn that other ships sharing the
  instance are stopped too. Preserve position, rotation, course and clock setting.
  A brake-specific stopped/radial orbit adapter is required because the native
  Keplerian constructor cannot encode zero angular momentum. Synchronize its held
  state to client predictions; release never restores old momentum. Ordinary
  nonradial native engine/travel propagation must remain untouched.
- Integrate the supplied CreateVC Sputnik Persistence Fix's MIT deferred-control
  restoration, with attribution. Never bundle upstream Cosmonautics/WebsNodeLib
  implementation. Preserve pending control NBT on early saves, wait for registry
  access for items, restore controls once, and yield if the standalone fix exists.
- Travel retirement supersedes the historical experimental travel rules below:
  remove distance compression, off-course braking, orbital-height limits, ship
  thrust multipliers, automatic clocks and immediate engine-to-orbit handoff.
  Native Cosmonautics owns all travel/engine physics and `/rn timescale` control.
  Retain ship courses, personal targets, holograms/chart GUI, 3D alignment, native
  clock-aware ETA and matching arrival completion as navigation-only metadata.
  Keep useful config files/options and all floor-anchoring work. Never relocate saves.
- Automatic travel time acceleration is retired. Keep addon-managed clocks at 1x;
  preserve explicit `/rn timescale` and `/rn reset` overrides. Never enlarge
  atmosphere/reentry boundaries.
- User-authorized experimental empty-space compression uses
  `deepSpaceDistanceCompression` (default 1000; 1 disables), without shrinking or
  relocating celestial bodies. Preserve physical velocity, forces and nominal
  navigation units; sweep added travel against protected body/reentry envelopes.
  Do not multiply inherited departure-planet orbital drift. Explicit non-1 native
  clock overrides suspend compression. Keep server/client travel metadata consistent.
- Cruise courses belong to ships in native Sable userdata, not players or a global
  setting. Only explicit Plot/Clear actions or target arrival completion change them. Without a course, travel
  stays at native 1x; with one, use full 3D departure-relative cruise alignment
  toward the live target, shared with the helmet guides. The red chart arrow is
  only a flattened visualization, never the control plane. Target closing speed
  informs ETA only, not a separate boost veto. Shared native instances
  with conflicting/unknown ship courses stay at 1x; never pick one crew's target.
  Scale added travel smoothly by cos(course error)^4; never steer or scale physical momentum.
  Taper added travel over the final 100 km outside the target's protected envelope,
  reaching 1x at that envelope without changing native gravity/reentry boundaries.
  On reaching that existing protected envelope, clear the arriving ship's native
  course and matching chart routes, including deferred completion for known unloaded
  ships. Never clear another target or a player's personal HUD target. Do not stop
  engines, brake physical momentum, alter clocks or resume the completed course later.
- User-authorized ship-only off-course braking assist caps physical departure-relative
  cruise at `offCourseShipSpeedLimit` (default 100 m/s; 0 disables) when 3D course
  error exceeds 15 degrees. Hold compression at 1x while off course under this rule.
  Fade boost continuously over 10–15 degrees, even when the physical braking assist
  is disabled; course error at/above 15 degrees must never earn added travel.
  No ship target means no cap AND no compression. Apply only server-side to loaded
  ship instances, outside protected body regions, with non-conflicting courses and
  native 1x clocks. Preserve inherited planetary motion, position/date, direction,
  native thrust/torque, and local player/equipment controls. Never restore old speed
  automatically when clearing a course or regaining alignment.
- User-authorized hard orbital-height boundary uses `deepSpaceShipHeightLimit`
  (default 10,000,000 metres = +/-10,000 km; 0 disables) in universe root Y, not
  local Minecraft Y. Loaded ship instances only, outside protected body regions
  and at native 1x clocks, independently of courses/compression. Stop outward
  vertical orbital momentum and clip both native and compressed travel; preserve
  root X/Z momentum, clocks, thrust/torque and local player/equipment controls.
  Existing out-of-band ships may return inward but must never snap back or move
  farther outward. Widen the live band to include landable planets and conservative
  sphere/cube protection clearances. Never relocate planets or alter reentry heights.
  Synchronize the boundary setting and constrain client position predictions too.
- User-authorized immediate engine-to-orbit handoff applies only to eligible
  deep-space cruise ships, outside protected regions and without course conflicts.
  It remains available for off-course correction. Transfer only the native physics
  engine translation actually accepted, remove that same local delta once, and
  preserve torque/application points, caps, fuel and freeze behavior. RCS, players,
  near-body flight and compression-disabled/manual-clock operation remain native.
- Landable planet/moon orbital pull is limited to 10,000 blocks/metres beyond the
  native reentry shell, using the native sphere/cube surface-distance geometry.
  Server-synchronized `limitPlanetaryGravityRange` (default true) enables this filter;
  false returns untouched native sources. Read the live setting at each selection.
  Keep navigation arrival-completion envelopes independent of this toggle.
  Preserve gravity strength within range, native transition heights and celestial layout.
- Artificial gravity is server-authoritative and synchronized in player entity data.
  `anchorPlayerToSublevelFloor` is experimental, default false and hot-toggleable via
  the server's common config or operator `/morecosmonautics flooranchor true|false`.
  It never disables the generator: active generator + false gives normal gravity;
  active generator + true anchors the player to the sublevel floor. Generator off
  means no artificial gravity or anchoring, regardless of the option.
  Consult the live server value each tick and synchronize active ownership to
  clients; false withdraws all added player gravity/tilt/collision/pose hooks and
  retains pre-experiment scalar compartment gravity. No client config authority.
  Powered deep-space player compartments synchronize their containing ship's floor
  quaternion too. Use Player Tilt's public unit-down gravity and tilt APIs for
  ship-local pull/jump/body/hitbox/camera, not extra impulses or competing camera
  rotations. Yield seats/ragdolls, magnetic boots and native movement exclusions.
  Default block landings in these compartments remove inward ship-floor-normal
  velocity, never world-Y or deck-tangent velocity; do not add standing brakes.
  User-authorized floor-only magnetic attachment reuses Player Tilt's public
  BootsSource and BootsSurfaceFilter APIs, gated by the existing flooranchor option
  and synchronized powered-compartment state/host UUID. Only local-UP block faces
  of that exact host ship may grip; never walls, ceiling undersides, terrain or
  another ship. Yield custom tilt/contact handling while native boots own the player.
  Withdraw addon boots on power/option/host loss; do not change global magnetic-boots
  config or add custom adhesion impulses, damping, position locks or oxygen.
  User confirmed floor-only attachment works but tilted ladders fail and recover
  with flooranchor false. On actual climbables, yield boots/added gravity while
  retaining the powered ship's public tilt frame for native Player Tilt/Sable
  ladder movement. No custom climb impulses, fabricated ladder support or wall grip.
  Preserve native rotated SAT contacts/depths, including walls/ceilings, instead
  of world-up straightening or hiding solids. Rotate the compact body before
  native collision-checked standing expansion; never reposition a player to fit.
  Do not impose the ship's yaw on body tilt. Earlier tests slid and clipped
  through the hull; new builds require explicit gameplay verification.
  A captured standing failure retained correct generator/body/down state but
  lost grounding and accumulated inward floor velocity. Complete only real
  current-move solver floor contacts in the synchronized floor frame: discard
  previous contacts each move, preserve tangent momentum/outward jumps, and
  never fabricate support, relocate the player or correct server player motion.
  Collision WrapOperations must use explicit late injector order (1500), not
  priority alone: a captured runtime class put Player Tilt's world-up replacement
  outside our earlier wrappers, bypassing them. Verify the transformed call chain
  when changing these hooks; do not claim jump/contact fixes from math tests alone.
  Anchored player settling uses vanilla's 0.003 per-axis deadzone in deck axes,
  not world axes: truncating only a small world-axis part of local gravity
  produces tangent creep. Preserve normal jump/walk momentum and inherited ship
  carry; do not mask creep with a standing brake, custom damping or position lock.
  Keep the existing scalar fallback when Player Tilt is absent; no client Deep Air queries.
- Optional Sable Ragdolls compatibility uses public APIs/reflection; do not bundle
  upstream code/assets or require Prism JARs in CI. Keep surface planet/moon gravity
  native to Sable/Cosmonautics. Only ragdoll bodies in `rocketnautics:deep_space`
  replace the native local anti-gravity contribution with mass/substep-correct
  compartment gravity, following the host ship's local down. Sample Deep Air only
  on the server at the physical body, not the hidden/seated player. No oxygen grant,
  duplicate gravity, added torque, damping or overrides of grabs/joints/equipment.
  Ragdoll bodies are passengers, not ship-course voters or loaded spacecraft for
  ship-only caps; retain known identity across unloading without ignoring unknown ships.
  Yield camera/pose ownership while seated in a ragdoll, including fallback roll.
- Do not query Deep Air's compartment cache from our client code.
- Gravity generators initialize Deep Seas' incremental scanner on the server with
  a lower-priority driver lease than oxygen devices. Never grant oxygen/breathability.
- Camera orientation is mouse-only (no added roll keys). Use a swimming pose and
  centered body rendering, with view-only quaternion synchronization.
- Preserve Cosmonautics' native player travel/input, jump/sneak and equipment controls.
  Do not introduce custom player acceleration, a speed cap, or camera-relative translation.
- Camera Sync and Player Tilt are compile-only public API dependencies. Do not copy
  Astronautics or Player Tilt implementations/assets or add competing camera rotations.
- Keep client-only mixins/classes off the dedicated-server loading path.
- Planetary transition seat recovery is scoped to native surface/deep-space
  handoffs. Preserve original vehicle UUID/type and exact ship ownership; never
  invent seats or collect another ship's passengers. Use bounded recovery and
  packet resync; cancel on deliberate dismount, changed vehicle/dimension, death,
  disconnect or timeout. Do not change transition heights or move world/physics
  work onto background threads. Measure loading stalls before changing reconstruction.
- Reference Create Propulsion 2.0 has pressure effects, extra drag, and speed caps
  disabled already. Do not introduce global thrust multipliers/config changes.
- `disableCosmonauticsJetpack` is an opt-in, server-synchronized restart-required
  toggle (default false). Scope exactly to `rocketnautics:jetpack`: remove production
  recipes at server start/datapack sync, hide creative/optional JEI entries, and
  disable equip/use, thrust, air and attribute bonuses. Keep existing stacks registered
  and saved; never delete fuel/inventory data. Other mods' jetpacks, leg thrusters,
  backtanks and ship engines remain native.
- User-authorized ship-only engine impulse boost is scoped to server-side
  `rocketnautics:deep_space` via `spaceShipThrustMultiplier` (default 1; opt-in boost).
  Cover Cosmonautics and Create Propulsion without double scaling. Preserve RCS,
  fuel/controls, application points, atmospheric flight and player equipment.
- CosmoWarp's only additional location rule is DEPARTURE in `rocketnautics:deep_space`.
  Destinations are unrestricted, including Earth/surface locations. Never block
  registering/copying surface points or require landing on return.
  User-authorized global arrival Y overrides both Warp Drive and Test Drive teleport
  arguments with live server `chartArrivalHeight` (default 1000), in every destination
  dimension, including existing points registered anywhere. Preserve saved point data,
  destination dimension, native X/Z and other mods' teleports. This explicit execution
  override supersedes the earlier new-points-only height behavior; do not rewrite saves.
- The hologram navigation chart reads the server's live Cosmonautics universe,
  including datapack planets with loaded linked dimensions. Players select X/Z;
  charted Y comes only from server `chartArrivalHeight` (default 1000). Never
  accept client-supplied Y or silently reposition previously recorded points.
- Personal helmet targets belong to the player, not the ship/table or another crew
  member. Accept only server-validated planet IDs via explicit Track HUD/Clear actions
  or Plot course (sets only the plotting player's personal target).
  Extend the native Cosmonautics helmet HUD under its own helmet/HUD-toggle gates;
  do not create a second telemetry panel or modify its camera/alignment controls.
  Auto-enable native tracking for a selected target and helmet in deep space unless
  explicitly disabled with the native HUD key. Persist that explicit client choice;
  native surface shutdown must not count as an explicit disable. Re-enabling clears it.
  A successful explicit Plot (including chart double-click) also clears the plotting
  player's explicit HUD disable; ordinary target/login/dimension sync must not.
  The chart uses the public native Cosmonautics hologram renderer for real body
  textures/rotation and cube/sphere shapes. Never copy upstream meshes/assets.
  Surface courses to a different planet show a local-up departure cue on the
  addon hologram pointer until deep space, then the live target bearing. This
  visual cue never changes ship courses, physical steering/alignment or boundaries.
  Keep trip data to target/distance, effective cruise speed and estimated ETA.
  Waypoints indicate live planet bearings only, never arbitrary block/landing coordinates.
  Use the rendered view/projection matrix, including native camera effects, exactly once.
  Distinguish the gold TARGET marker from the native velocity square and flag HUD-only
  targets that do not match the ship's course.
  Map hover tooltips render at the cursor; keep defaults compact and diagnostics on Shift.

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
