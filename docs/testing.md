# Space movement test checklist

`./gradlew build` runs unit tests for collision rebound/slide, exact dimension
scoping, vertical input precedence, mouse-only orientation, swimming-body basis
and network-frame validation. These tests do not substitute for Minecraft/Sable
integration testing.

## Preparation

1. Close Minecraft. Run `./scripts/test-local.sh`.
2. Authenticate in Prism if prompted; do not use offline mode.
3. Choose a disposable **singleplayer** test world. Do not join any server.
4. Confirm `More Cosmonautics loaded` and `Deep Air artificial-gravity bridge
   enabled` in `minecraft/logs/latest.log`. There must be no mixin errors.
5. Use `/morecosmonautics status` for server-side movement diagnostics.

## Drift and contacts

- In Cosmonautics deep space, disable creative flight or use survival with
  appropriate space protection.
- Use Cosmonautics' usual movement and equipment controls. Verify that this addon
  has not added a horizontal thrust model, global speed cap, or push-off-only movement.
- Without creative flight, hold **Space** to rise and **Shift** to descend. Horizontal
  WASD travel should remain native, and holding both vertical keys should add no
  vertical input. Release both and confirm the resulting drift is preserved.
- Enable creative flight: its native Space/Shift flight must be unchanged.
- Impact a stationary wall/floor/ceiling and a tilted ship surface: verify a gentle
  rebound, tangential sliding, no tunneling, and no repeated tiny-speed jitter.
- Test a moving/rotating Sable ship separately; a stationary-block test alone
  does not establish ship collision correctness.
- Check existing jetpack/leg-thruster impulses and controls remain native.

## Artificial gravity

- Assemble a sealed Sable ship with a Deep Air gravity generator in the same
  compartment as the player. Provide FE and redstone power.
- Allow the upstream cache about 40 ticks to refresh.
- The status command should show `Artificial gravity: true`, `Floating: false`,
  and ordinary player gravity (normally `0.08`).
- Walk, stop, jump, and land: normal friction and gravity should apply.
- Test separate compartments, redstone off, power exhaustion, a hull breach,
  generator removal, exiting/re-entering the room, and reloading the world.
- An inactive/out-of-compartment generator must not enable artificial gravity.
- Test a full disconnect/rejoin and dimension travel; stale gravity must not persist.
- If Deep Air status remains false with a valid powered compartment, capture the
  status output and log: that indicates a compartment/power issue rather than
  merely the original gravity mixin ordering conflict.

## Unchanged behavior

- Overworld, Nether, End, Moon: normal prior movement and gravity.
- Creative flight, spectator, riding, elytra, fluids and ladders in space.
- Without Deep Air installed, startup and ordinary zero-gravity drift still work.
- Propulsion engines on identical ships: compare acceleration and coasting in deep
  space against Cosmonautics engines, accounting for thrust rating, fuel, and mass.
  Verify unchanged behavior in every other dimension. No engine impulse boost or
  Propulsion config edit is applied; test optional orbital handoff separately below.

## Current verification boundary

The initial automated checks validate the math and build. Gameplay results must
be recorded separately after singleplayer testing; do not call an untested
integration verified merely because its JAR builds or the menu opens.

## Opt-in immediate magnetic stabilization

- Default server `magneticStabilizersHaltRotation=false`: verify native gradual
  damping and the native small-spin stop. An unpowered stabilizer must do nothing.
- Live-toggle true in `morecosmonautics-common.toml`, then power a stabilizer on
  a spinning ship. All three angular velocity components must stop on its physics
  update, without changing translation, orbital velocity or snapping orientation.
- Test an off-center load, multiple stabilizers, low/high spin, and surface and
  deep-space ships. Power off or toggle false: no angular lock or restoration of
  previous spin; native thrust/torque and controls remain available.
- Client config must not override the server. Build/math tests are not an in-game
  verification of the runtime hook.

## 0.3.0: gravity without oxygen

- Remove **all** oxygen diffusers/creative oxygenators from the test ship.
- With a powered gravity generator, allow incremental scanning/cache refresh.
- Run `gravitydebug`: registered level and sealed compartments should be present,
  `hasGravity` true, and `breathable` false. Use proper personal breathing gear in
  survival: artificial gravity is not life support.
- Test redstone off/on, FE exhaustion/refill, breach/repair, generator removal,
  multiple generators, disconnect/reload, and traveling out of deep space.
- Re-add an oxygen device: scanning must not fight with it or duplicate oxygen use.

## 0.3.0: free orientation and presentation

- Disable creative flight in open deep space. Look continuously past vertical:
  complete forward/backward loops must not clamp, snap, or reverse mouse control.
- Look upward and turn sideways: natural roll should emerge without using any
  new roll keys. Verify Z/C and all other bindings retain their preexisting uses.
- Check native movement/equipment controls while banked. Camera orientation must
  not supply a camera-relative translation vector or rotate idle world momentum.
- F5: the body should be prone/swimming, rotating about its center, not standing
  upright with manually animated limbs. Try slim/wide skins,
  armor, attack, bow, shield, eating and third-person front/rear views.
- Aim at a specific block, interact, and throw an item/projectile while banked.
  Crosshair, eye origin, hit and throw direction must agree.
- `/morecosmonauticsview` reports the active client camera source, suppression,
  eye offset and APT body ownership, and writes them to the log.
- Near ship walls, ceilings and corners: no camera clipping or abrupt tilt loss.
  ACS collision protection is intentionally left enabled.
- Enable gravity while tilted, exit the room, mount/dismount, toggle creative
  flight, use elytra/fluids/ladders, reconnect and change dimensions. Deck handling
  must resume, without lingering roll or stale local movement frames.
- Test ACS/APT toggles, their suppression leases, and the client free-look option.
- Test missing optional mods on a disposable copy, not by removing them from a
  running instance. APT/ACS sync for remote players still needs later multiplayer
  testing; current scope remains singleplayer.

The quaternion tests cover full pitch loops, mouse-generated roll, local-axis turns,
normalization, heading wrap, camera/aim reconstruction and the swimming body basis. They do not
prove rendered camera, hitbox or third-party network integration correctness.

## 0.4.2: reentry protection includes sublevels

- With `disableReentryDamage = true`, fly a sacrificial test ship through
  atmospheric Max-Q conditions on ascent and descent. Native random ship-block
  removal and its follow-up explosion must not occur; nearby occupants must
  not receive that Max-Q damage or reentry heat damage.
- Heat visuals, drag/deceleration and gravity must remain native.
- Toggle the setting off without restarting; repeat with a disposable ship to
  confirm native damage is restored. Back up saves before destructive testing.
- Normal collisions, fire, fall damage and unrelated explosions must still work.
- Unit tests invoke the ship-protection callback with live configuration changes;
  actual upstream injection and gameplay behavior still require in-game testing.

## 0.4.0: hologram planetary chart

- Right-click a Hologram Table on the ground and on an assembled moving ship.
  Verify the chart stays open while within reach and closes when the table is
  removed or the player moves away. Sneak/wrench use and native scroll controls
  must keep working.
- Search/select Moon, Overworld, and a datapack-added planet with a loaded linked
  dimension. Stars/decorative bodies without dimensions should not be listed.
- Enter positive and negative X/Z, record a point, and inspect it in the native
  Warp Drive UI. Its Y must equal the **server's** `chartArrivalHeight` (1000 by
  default), not any client configuration value.
- Change the server height through Create's menu while the world is running.
  Reopen the chart and record another point. Existing points must not move.
- Attempt blank/partial/overflow coordinates, out-of-border targets, recording
  without a medium, and a full memory card. These must not destroy/replace data.
- Shift-click media in/out, close the chart with an inserted medium, disconnect,
  and break the table. Verify the medium is returned without duplication/loss.
- Record the same dimension and XYZ twice; select the existing point without
  duplication. Preserve custom names, unrelated points and other item components.
- Remove a planet through `/reload` while its chart is open. Recording the stale
  entry must be rejected. Reopening must refresh the planet list.
- Chart on Earth without visiting Moon, then launch into deep space and use the
  recorded point through the native drive. Verify the cost and departure rule
  remain native/unchanged. Do not auto-open the user's saved world.
- The chart intentionally does not scan destination terrain/buildings/ships or
  enforce a different arrival Y. Check clearance and transition altitude manually.
- Unit tests cover coordinate parsing/bounds, server-height placement, deterministic
  point identity and config defaults, not actual GUI or optional-mod integration.

## Hologram destination bearing

- Open the chart: verify the 3D solar-system GUI shows the native star,
  real orbit curves, planets, and datapack worlds, with a searchable navigation
  sidebar. Inventory/media controls belong to the separate Warp points tab.
  At normal minimum GUI height, that tab must still expose all inventory slots.
- Click a destination marker; its name and cyan highlight should agree with the
  selector. Search/cycle to a moon and verify its parent system is revealed.
  Focus should inspect the selected native body; System resets the view.
  Left-drag pans; right-drag rotates the camera through the full 3D system.
  Overview includes moons/submoons, even with intervening native orbital frames.
  Focus first fits a planet's whole moon system; a second press inspects the body.
  Ship recenters on the observer. Check cube and sphere settings with native
  textures and live rotation. Loading outlines must resolve without request floods.
  Test close body focus and wide system views, resizing, and GUI scales.
  The native hologram appearance is not the full sky atmosphere renderer.
  Start a left drag on empty map space and verify panning actually moves the view.
  Continue dragging/release outside the viewport: the gesture should remain map-only
  and must not drop or quick-craft inventory items. Drags starting on inventory
  slots and carried stacks must not pan the map. Resize/reopen to check capture resets.
  Zoom only inside the map, without changing table scroll settings.
  Hover a planet/empty location off-centre and scroll both directions: the point
  under the mouse must stay anchored, including after panning and at zoom limits.
  Drag after a large cursor-centred zoom: no snap back to old pan bounds.
- Stars and decorative bodies must not become landable destinations. Verify
  selecting a marker alone does not warp, edit media, or change the physical
  hologram's course; Plot course applies it using the existing server checks.
  Double-clicking the same planet must Plot once, not focus it or warp. A drag
  ending on a body, click outside the map, different-body click, or carried stack
  must never Plot. Test cube corners and overlapping sphere silhouettes.
  The physical table hologram must remain unchanged.
  Exception: a course to another planet on a surface uses the addon upward departure
  arrow, switching to the true target bearing in deep space. Native hologram models
  remain untouched. Same-dimension targets must not get a false departure arrow.
- Empty/occupied inventory slots and the recording-medium slot must have individually
  visible borders without hover. Verify GUI scale, item rendering, hover highlights,
  normal/Shift transfers and carried-stack map protection are unchanged.
- Hover/click planets and moons: show live native radius, parent, orbital range/period,
  cube/sphere shape, transition height where available and live ship range in space.
  Single-click persists an inspector; it does not Plot. Shift reveals IDs/root XYZ.
  Inspector clicks must never click through to a planet hidden beneath it.
  No ship on a surface means no invented ship range; unknown period data stays omitted.
- Check the red deep-space position/motion arrow and dashed course preview. Orbit curves
  and markers should share the same frame/date and remain aligned as time advances.
  Surface dimensions must not show a fabricated spacecraft position.
- Turn the camera without thrust: the red arrow must not follow the view. Reverse
  cruise motion and verify its direction changes. Focus a moving planet: arrow
  direction must still use the departure-relative cruise vector, projected with
  the same map angle. Zero/unavailable projected motion gets a dot, not fake heading.
  Overlap the ship's marker with a planet and verify the red icon remains on top.
- Resize the window/change GUI scale, then repeat slot pickup/shift-click, X/Z
  input, keyboard search, Escape, record, plot and clear. Preserve selected target
  and coordinate text across resizing. No arrival-height message should reappear.
- If native universe data is missing or an API bridge fails, show an unavailable/
  waiting map rather than fake planets; the searchable server catalog remains usable.
- Select Moon, a planet, or a loaded datapack world and choose **Plot course on
  hologram** without inserting media. Close the chart: a cyan dashed line, arrow,
  destination ring and name should appear on that table.
- Select another destination and plot again; verify the old guide disappears.
  Clear the course and verify native planet/orbit/velocity rendering is unchanged.
- Zoom out/in with native scroll controls. A distant target should show a bearing
  at the edge marked `off chart; zoom out`; zooming out far enough reveals the
  actual scaled destination, never a fake/repositioned planet.
- Verify the guide follows live orbital motion and your ship's universe position.
  Test on ground and aboard a rotating/moving assembled ship; lines must stay
  aligned with the native hologram, without applying the ship rotation twice.
- Two tables may select different planets. Viewers of the same table should see
  the same selected course. Check chunk unload/reload, save/reload, and a warp or
  atmosphere transfer preserves the table's selection.
- Remove a selected planet's datapack and reload: no stale route should be drawn.
  A forged selection, stale menu ID, spectator, or player out of reach must not
  change table data; server validates destinations against the live catalog.
- Recording media still uses X/Z plus the server's arrival Y and must not consume,
  replace, or automatically enable a course. Plot/clear must not edit warp media.
- The line is a planet-center bearing, not an intercept trajectory, safe path,
  steering command, or automatic warp. No coordinates/physics are changed.
- With a course selected in deep space, verify there is no added look arrow.
  Turn the camera without applying thrust: the native magenta orbital-velocity
  vector and measured closing speed must not change merely because you looked around.
  Normally only live `Distance to target` is shown. Open F3: detailed speed, clock,
  frame and legend should appear. Shrinking range is green; growing/barely-changing
  range is amber. Close F3: all debug-only rows disappear, but distance keeps updating.
  The normal display must retain distance even if velocity integration is unavailable.
- Compare `/morecosmonautics status` with the hologram's actual time scale and frame.
  Actual clocks remain native unless explicitly changed with a native command;
  the addon must never reset an existing manual clock.
- Approach a moving planet, coast sideways, and coast away. Verify the orbital
  range and approaching/away state follow relative orbital velocity, not camera
  orientation. Ground/unsynchronized readouts must say unavailable, not zero.
- Test native `/rn timescale 0`, `1`, `20`, and a negative value on a disposable
  instance. The actual scale and simulated orbital rates must reflect that override.
  Rates assume 20 TPS, refer to the instance orbit rather than local ship speed,
  and must not be presented as a collision-safe ETA.

## Responsive engines and explicit emergency brake (experimental)

- In a disposable singleplayer world, use an isolated loaded ship in deep space,
  clear of protected bodies, with native `/rn timescale 1`. With server
  `responsiveShipEngines=true`, burn forward and then opposite using Cosmonautics
  engines and Create Propulsion separately. Record local and orbital velocity;
  CRUISE and the native magenta velocity marker should respond to accepted thrust
  without waiting for the local space-box boundary. Repeat with no plotted course.
- Compare fuel, throttle, freeze behavior, thrust caps and off-center torque with
  the option false. No multiplied impulse, duplicate translation or lost torque.
  RCS, jetpacks, leg thrusters, players and atmospheric flight remain native.
- Live-toggle the option false/true. Check native timescales 0, 20 and negative:
  assistance must yield without resetting the clock. Near-body flight must yield.
- While standing aboard or seated, run operator `/morecosmonautics brake`.
  Confirm departure-relative CRUISE and local translation stop on the next update,
  but inherited planetary motion, spin, position/date, course and clock remain.
  The brake costs no fuel and is not automatic; later thrust must work normally.
- Refuse the brake on the surface, near bodies, with a non-1 clock, off-ship,
  while spectating, or with `enableEmergencyOrbitBrake=false`. Recheck ownership
  if the player dismounts or changes ship before execution.
- Two spacecraft sharing an instance, unknown unloaded ships, and conflicting
  courses must prevent both assists. Known ragdoll bodies are not spacecraft.
- Build/unit-test success does not verify these runtime mixins or gameplay.

## Orbital Brake block

- With server `enableOrbitalBrakeRecipe=true` (default), verify normal crafting.
  Set false and restart the world/server: the recipe must be absent from crafting,
  recipe book and synced recipe viewers while the Creative entry and `/give`
  remain. Existing inventory/placed brakes must still operate.
  Run `/reload` and reconnect: recipes must stay disabled. Check an alternative
  datapack recipe producing the same item is also removed, without removing
  ingredient recipes. Set true, restart and verify crafting returns.
- Craft `RSR / SLS / RSR`: R = Cosmonautics RCS Thruster, S = Magnetic Stabilizer,
  L = Create Redstone Link. Verify one Orbital Brake, recipe book/JEI, pickaxe
  drops, inventory model and Redstone creative entry.
- On an assembled ship, compare wired levels 0, 1, 7, 14, 15. Feed each face,
  including top/bottom. Zero coasts natively; 1–14 gradually damp without reversing;
  15 immediately cancels translation, never spin. While held it keeps braking;
  release never restores old speed. No FE, fuel, permissions or course required.
- Set both top frequency slots with items. A Create Link transmitter with matching
  frequencies must control analog strength. Test mismatched frequencies, channel
  edits, transmitter removal/range loss, chunk unload/reload and save/reload.
  Wired 7 + wireless 4 gives 7; wireless 15 overrides wired 7. Removing either
  source falls back to the remaining live source. Multiple blocks do not stack.
- Test surface and deep-space travel, near-body regions and native clocks 0, 1,
  20, negative: block operation must not reset clocks, reposition ships, change
  native boundary heights, or remove inherited planetary velocity.
- Two spacecraft in one orbital instance: orbital changes must be withheld,
  but the block can brake its own local rigid body only. Check unloaded unknown
  ships, ragdoll passengers, split ships and changed hosts. Never brake another
  ship. Empty-hand right-click must expose the shared-instance limitation.
- Remove/unload/disassemble/warp the brake ship: no stale powered controller may
  keep braking a previous host. Test dedicated-server startup and top frequency
  editing/rendering separately. Automated tests do not establish these results.

## Experimental hyperspace sky (default off)

- With `experimentalHyperspaceSky = false` in `morecosmonautics-client.toml`,
  CosmoWarp's existing screen effect must be unchanged.
- Enable it, charge a drive from deep space, and look around in first/third person:
  a surrounding blue tunnel should replace the sky, with ship blocks, players,
  transparent windows, and the held item rendering normally in front.
- Look sideways/backwards: the tunnel axis must not track the camera after charge start.
- Verify the native overlay is not stacked on top. The sky must end on cancellation,
  failed warp, successful warp, disconnect, and respawn, with no stuck tint/depth state.
- Disable mid-charge: native visuals should resume. Reenable and repeat the test.
- Check ordinary planets, no-CosmoWarp startup, resource reload, window resizing,
  Fabulous graphics, and any shader packs separately.
- This effect does not create a transit dimension, postpone teleportation, change
  energy consumption, or alter the existing departure/destination rules.

## Planetary gravity range and escape regression

- Toggle server `limitPlanetaryGravityRange` true/false/true without restarting.
  False must restore native source selection; true must restore the 10,000-metre
  limit below. Verify synchronized client predictions and reconnect behavior.
  No position/velocity reset, altered reentry height or changed arrival envelope.
- Landable planet/moon pull must end at most **10,000 blocks/metres beyond the
  native reentry shell** (30,000 m above a surface with a 20,000 m transition height).
  This is not 10,000 km. Verify Vesper no longer retains its frame tens of thousands
  of kilometres out. Existing instances should naturally change frame on orbital
  initialization/propagation without teleporting players or resetting position/velocity.
- Gravity strength inside the region, atmosphere/reentry heights, radius, orbit
  spacing and local ship physics must remain native. Repeat on Moon, Overworld and
  other loaded datapack worlds, including an inbound return trip.
- Test both native sphere and cube shapes. In cube mode check rotating faces, edges
  and corners: launching at a corner must not place the ship outside gravity merely
  because a center-radius sphere was used, and entry must not skip the native shell.
- Client hologram/orbit predictions should agree with server frame changes. Check
  startup/gameplay logs for `Planetary gravity range cap unavailable`; any such
  warning means native-range fallback, not successful range-limit testing.
- With default clock settings, ascend past the *unchanged* native transfer height.
  The instance must remain at `1` in both planetary and stellar frames; verify
  the ship can continue climbing instead of immediately returning to the atmosphere.
- Repeat on the Overworld, Moon, and a datapack world; test with a real assembled
  rocket as well as an unmounted player. No boundary offset or player boost is allowed.
- Continue beyond the planet's gravitational influence into the star's frame.
  The clock must stay native; engine thrust remains unmodified.
- Approach another planet at a safe speed and brake with reverse engines; native
  reentry must still work. Ship engines remain native in every dimension.
- `/rn timescale` and `/rn reset`, including setting an already-current value,
  must preserve manual control across subsequent planetary/star frame changes.

## Native travel retirement regression

- Verify the server config retains chart arrival height and jetpack control, common
  config retains floor anchoring/reentry protection, and client config remains intact.
  Removed travel modifier options must not appear in the live config specification.
- Compare native engine acceleration, reverse/lateral burns, torque, fuel, freezing
  and engine-to-orbit transfer with upstream behavior. Plot/Clear and changing course
  alignment must never clamp speed, add displacement, impose height walls or change thrust.
- Test native clocks 0, 1, 20 and negative values through `/rn timescale`, reset,
  save/reload and frame transitions. Check speeds/ETA without automatic clock writes.
- Verify saved ships retain position and momentum, course ownership and deferred arrivals.
  Check chart GUI, holograms, helmet targets, cursor tooltips and 3D alignment guidance.
- Build/packet/math/API checks are not gameplay verification; record both separately.

<details>
<summary>Historical retired travel experiments — not applicable to current builds</summary>

The following old engine/compression checklist is retained as investigation history
only. These implementations, options and their physics-specific tests are removed.

### Retired ship-only deep-space engine boost

- Start with a disposable balanced ship, unfrozen, far from other ships. Use a low
  throttle and compare the default `spaceShipThrustMultiplier = 1` against an
  explicitly enabled boost (start low, for example `2`, before testing higher values).
  At identical mass/throttle, physical acceleration and reverse-engine braking should
  increase proportionally; there must be no instant change of existing velocity.
- Repeat with Cosmonautics rocket, creative and mount engines, its separately
  implemented booster, and Create Propulsion liquid, solid, ion, creative and
  vector engines. Verify each impulse is multiplied ONCE, not squared.
- RCS and single RCS must remain native; check steering sensitivity. Off-center
  boosted engines will legitimately produce more torque, so test symmetric layouts.
- Disable an engine: no new force may appear from the addon. Fuel use, ignition,
  throttle, nozzle position and exhaust visuals must remain native at either factor.
- Verify atmospheric/surface-dimension thrust stays native (Overworld, Moon and a
  datapack world), including on ascent before deep-space transfer and after reentry.
  Player jetpacks, leg thrusters and unmounted travel must not receive this boost.
- Set the live factor to `1`: native impulse should resume without restart.
  Freeze a ship with the creative staff: boosted engines must not bypass freezing.
- `/morecosmonautics status` must show the configured engine factor and actual
  native clock. Old `deepSpaceTravelTimescale = 20` is ignored; explicit native
  `/rn timescale` and `/rn reset` overrides still work.
- Confirm celestial radii/spacing, gravity/reentry heights, charted arrival
  coordinates and nominal distance units are unchanged. Use
  `deepSpaceDistanceCompression = 1` to isolate engine-force measurements.
- Verify startup with the optional Propulsion mod absent and on a dedicated-server
  loading path. Check game logs for mixin failures and thrust-owner lookup warnings.
- Build/unit tests do not prove these engine hooks, acceleration, braking, or high-speed
  arrival safety work in-game. Record actual measured results separately.

### Retired experimental empty-space compression

- Use a disposable ship/world and leave `spaceShipThrustMultiplier = 1`.
  Compare compression factors `1` and `1000` at identical physical cruise speed.
  Far from bodies, reference-relative navigation displacement
  should approach 1,000x while physical velocity and the clock remain unchanged.
- Repeat while the native controlling frame is a gas giant, including far beyond
  its physical radius: empty-space compression must not require a star frame.
- Ascend from Earth, the Moon and a datapack planet: near-body travel and
  native atmosphere/reentry heights must remain unchanged. Coasting with only
  inherited departure-planet drift must not produce a free 1,000x drift boost.
- Approach a body from a cube face, edge and corner; repeat with sphere geometry.
  Include a path whose unbounded compressed endpoints both lie outside the body.
  Added movement must stop outside the protected envelope, then native movement
  must take over. Test several intervening bodies: earliest contact wins.
- Brake, reverse and turn while cruising; verify no stored velocity jump at
  entry/exit. Compression does not make unsafe native velocities collision-proof.
- Steering audit: compare `/morecosmonautics status` before/during equal-duration
  forward, reverse and lateral burns, first at factor 1 then 1000. Record the last
  nonzero native ship-to-orbit delta's signed components/frame/age and the physical
  cruise vector. Native export is gated by the ship's local space-box boundary:
  verify whether the burn is still changing only local motion before blaming
  compression for a delayed orbital direction change. No global thrust change,
  artificial damping, new player motion model or autopilot is part of this test.
- With the immediate handoff enabled at factor 1000 outside protected regions,
  reverse and lateral engine burns must now reach the orbital queue during the
  native force-application step, even near the box centre. Do not wait for the
  opposite boundary. Compare physical delta-v with factor 1 native handling;
  only its time of handoff changes, not the delivered engine impulse.
- Repeat Cosmonautics engines/boosters and Propulsion engines, using multiple
  physics substeps and several engines firing together. Check an off-center engine:
  angular impulse must remain native, while its translation is transferred once.
  At a boundary, a transferred engine delta must not be exported a second time.
  Frozen ships and rejected/capped forces must not acquire new orbital thrust.
  Propulsion RCS/drag in the same native force total must not be transferred.
- Verify handoff falls back to native inside sphere/cube protected regions, at
  factor 1, under non-1 manual clocks, or for conflicting shared courses. Verify
  an off-course ship outside these regions can still brake/turn using the handoff
  while its added cruise displacement stays disabled.
- Bridge regression tests simulate delivered braking to zero, reversal and both
  lateral axes at factors 1 and 1000. Rebasing must preserve each new physical
  velocity exactly, never restore the old heading, multiply momentum, or advance
  the clock. Signed transfer diagnostics must not count the added displacement
  as another physical impulse. These fixtures are not an in-game force-transfer test.
- Save/reload in empty space: position and departure reference must persist.
  Disable compression live and verify native traversal resumes without relocation.
  `/rn timescale 0`, `20` and negative values must suspend mapping; preserve
  explicit `/rn timescale 1` and `/rn reset` ownership behavior.
- Compare the sky, map marker, native hologram velocity arrow, route distance and
  F3 navigation speed with observed displacement. The red chart arrow follows
  departure-relative cruise motion used by the boost, never camera heading. Check interpolation
  and orbit previews for jumps or discrepancies, especially near envelope crossings.
- Outside F3 retain target distance without detailed telemetry. In F3 compare
  physical cruise speed, effective cruise speed and active mapping factor.
- Hover the red map arrow/dot with F3 closed: show departure-relative cruise speed,
  selected-target centre distance, current-closing-speed ETA, active compression
  and its limiting body/status. Test no target, approaching, receding, sideways,
  paused clock and missing motion. ETA is explicitly an estimate excluding future
  braking/course/scale changes, not a guarantee. Near each body compression reads 1x;
  a swept approach can show an intermediate clipped factor before reaching 1x.
- Plot a course aboard a ship, close the chart, and test toward/sideways/away burns:
  compression must follow full 3D cruise alignment toward the live target,
  not a separate Sol-relative/target-closing veto. Turning the camera or selecting
  another planet without Plot must have no effect. Clear immediately restores
  native 1x travel; an uncharted ship must never receive compressed displacement.
- At a fixed physical cruise speed far from protected bodies, compare course errors
   of 0°, 10°, 12.5°, 15°, 30°, 44° and 90°. Added travel follows
   `(maximum - 1) * cos(error)^4 * coneWeight`, with cone weight fading from
   1 at 10° to 0 at 15°. At/above 15° it must remain exactly native 1x.
  Check both sides of the 3D course and vertical motion. Map flattening must not
  affect the limiter or boost. Readouts, map velocities,
  added server travel and client extrapolation must use the same scaled factor.
  Target closing speed must still inform ETA, but a negative closing speed must
   not veto a boost when the cruise arrow is aligned. With the optional physical
   braking cap disabled, no physical velocity, steering or engine force may change.
- At 100 km, 50 km, 10 km and zero gap outside the target's protected envelope,
  verify smoothstep approach weights of 1, 0.5, 0.028 and 0. At zero gap the
  factor must be exactly 1x. Repeat with cube faces, edges and corners. Preserve
  existing native gravity and reentry boundaries, and sweep intervening bodies.
- Have two crews plot different routes in different native instances: independent
  gates, no global/player-owned target. In one shared instance, differing targets
  (or one targeted and one uncharted ship) force 1x for the shared orbit. Matching
  courses permit the normal direction gate. Unknown unloaded occupants fail closed;
  known saved unloaded courses must continue to participate in consensus.
- Save/reload, unload/reload a ship, and transfer surface/deep-space dimensions.
  Check native ship userdata preserves its course and unrelated mod userdata.
  Ship identity, not whichever player is looking at the table, owns the course.
  Stationary tables and recording/copying warp points must not affect cruise targets.
- On upgrade, explicitly re-plot an old table route to create ship-owned metadata.
  Check optional packet version 3 course/conflict/braking-limit data is copied to predictions;
  truncated/unsupported metadata falls back rather than inferring a target.
- Unit tests cover swept geometry, reference-relative displacement, optional packet
  metadata/truncation, copying and anchor persistence. Reflection-contract checks
  cover public signatures, not mixin application or live client/server behavior.
  Record startup and gameplay results separately; inspect logs for cruise fallback
  warnings. Native/older packets with no trailer must not enable mapping.

</details>

## Generator-powered floor-only magnetic boots

- Leave Player Tilt's all-surface Magnetic Boots client option off. With a powered,
  sealed compartment and `/morecosmonautics flooranchor true`, walk/jump/stand on
  the owning ship's floor. Native boots should attach only to local-UP block faces.
- Roll and invert the ship. Its local floor remains eligible; walls, underside
  ceilings, terrain and another ship never become addon magnetic surfaces.
- Check corners, stairs, edges, crouching, normal jumps and double-jump release.
  Preserve native Player Tilt controls; no custom movement impulses/position locks.
- Climb ladders on upright, rolled and inverted ships with flooranchor on/off.
  On an actual climbable, release addon boots/gravity but retain the powered ship
  frame through Player Tilt's public tilt API for native ladder movement. Check
  climbing up/down, crouch-hold, dismounting at both ends and returning to the floor.
- Turn the generator off/on, breach/leave the compartment, switch ships, toggle
  flooranchor false/true, enter seats/ragdolls, die/reconnect and change dimensions.
  Withdraw addon boots on loss of authority, with normal gravity when the generator
  is on but floor anchoring is false, and no added gravity when the generator is off.
- Verify the old unbooted fallback does not compete with native boots body/camera/
  collision ownership. Test without Player Tilt and with manual personal boots too.
- Rules/build/API checks are not proof of attachment, idle stability, wall rejection
  or runtime collision ordering. Record actual singleplayer gameplay results.

## Global CosmoWarp arrival height

- Regression for the 0.6.1 compatibility fix: start a dedicated server and client
  with CosmoWarp 1.2.0-beta.1; verify no `WarpDriveDepartureMixin` or
  `TestDriveDepartureMixin` injection failure. Repeat with 1.1.0 and without the
  optional mod. The automated published-JAR bytecode checks are not startup tests.
- On both versions test Warp Drive GUI/ComputerCraft charging, surface rejection
  before FE consumption, and departure recheck after a charged ship changes
  dimensions. Repeat Test Drive arming/fire cancellation and a valid short jump.
- With beta.1, confirm `SafeWarp` still executes native rider recovery. Check
  seated passengers, existing crystal/card point data, destination dimension/XZ,
  costs and effect cleanup. Do not claim full warp regression coverage from the
  arrival math tests. New Hyper/Creative Drives must remain native.

- From deep space, warp to old and newly registered surface points at different Y
  values. Every actual destination uses server `chartArrivalHeight` (default 1000),
  preserving native X/Z and dimension. Repeat GUI, ComputerCraft and crystal/card use.
- Change the server setting live and warp to the same saved point: use the new Y
  without rewriting saved point coordinates. Surface registration/copying stays allowed.
- Repeat with short-range Test Drive jumps: preserve native computed X/Z, override Y.
  Other mods' teleports and native planetary transitions must not receive this rule.
- Check fuel/charge/departure gates, exact ship placement and seats in a disposable,
  user-selected world. No terrain/ship clearance scan is provided. Unit tests and
  bytecode call-site checks do not prove runtime mixin application or safe arrival.

## Native planetary transition regression

- Far-coordinate investigation: a native backend probe around X = -19.1 million
  reproduced loss of sub-block position precision. The user confirmed the reported
  small-sublevel instability disappeared at smaller coordinates. Treat that as a
  native precision limitation, not a fixed addon regression; do not relocate saves.

- Use a disposable/user-selected singleplayer world. Take off and reenter in the
  pilot seat repeatedly on Earth and Moon, then repeat with rotated ships and
  two connected ships. Repeat with each seat/controller type actually used.
- Confirm the same original vehicle UUID/type migrates with its exact host ship,
  the player remains seated after arrival, and client/server agree on passengers.
  A seat's remote plot coordinates must not exclude it from native entity transfer.
  Other ships' seats/nearby players must never be collected as substitutes.
- Repeat with a passenger riding another vehicle on the ship. Test voluntary
  dismount/crouch immediately after arrival: recovery must not force reboarding.
  Changing vehicle, dying, disconnecting, teleporting elsewhere or walking away
  must cancel pending recovery. Missing seats time out rather than being recreated.
- Watch for bounded passenger synchronization, no sustained packet spam, and no
  duplicate seats/entities/inventories. Check dedicated-server class loading
  separately; do not join the dev server for local testing.
- Measure transfer serialization/reconstruction timing warnings for different ship
  sizes. Current code preserves synchronous lighting/collision initialization;
  reduced freeze duration is NOT established by unit tests.

## Jetpack disable toggle

- Default `disableCosmonauticsJetpack = false`: native jetpack crafting, creative/JEI,
  equipping, activation, fuel, backtank air and armor attributes must remain unchanged.
- Set true in the server config and restart. Confirm the canonical crafting recipe
  and alternate datapack recipes producing `rocketnautics:jetpack` are absent both
  server-side and in recipe-book/JEI views. Repeat `/reload` and reconnect.
- Creative parent/search tabs and JEI 19 must hide every fuel/component variant.
  Test without JEI too; no optional JEI classes may load on a dedicated server.
- Keep an existing fueled/active jetpack in inventory before enabling. Its stack,
  components and fuel must survive; normal right-click/armor-slot equipping must fail.
  If already worn or forced into a slot, activation, thrust, fall-reset/jetpack speed
  limiting, backtank air and attribute bonuses must remain disabled. Show a tooltip.
- Test in Earth, Moon and deep space. Other mods' jetpacks, leg thrusters, ordinary
  Create backtanks and ship engines must retain native behavior. Restore false and
  restart; recipes/functionality and preserved stack fuel must return.
- Automated identity/config tests do not prove runtime mixins or item-browser refresh.

## Arrival course completion

- Plot a target and fly to its existing protected envelope. Verify automatic
  clearing of native ship userdata and matching hologram routes, unchanged physical
  travel on departure, and unchanged personal helmet target.
- Test native sphere faces and cube faces/edges/corners.
  Do not enlarge gravity, atmosphere or reentry shells.
- Check both before and after propagation so fast native steps cannot enter the
  arrival region and transfer to the surface without completing the course.
- Arrival must not brake physical momentum, cut thrust, change position/date, alter
  equipment controls, clear another crew's different target, or select a new course.
- Complete a known unloaded ship's course, save/reload, then load it. Clear only
  its still-matching target; an explicit replacement course must not be overwritten.
  Unknown unloaded occupants must still fail closed. Test client course metadata updates.

## Sable Ragdolls compatibility

- With Sable Ragdolls 0.8.1 installed, confirm the compatibility-enabled log message.
  Without the mod, startup, movement and server loading must remain unaffected.
  No local Prism JARs are needed for normal CI compilation/tests.
- Compare ragdoll falls on Earth, Moon and a datapack world with different gravity.
  Falls must follow native dimension/altitude gravity, not an extra universal Earth
  force. Repeat above the atmospheric gravity fade. Do not change planetary definitions.
- In empty deep space, release player, playerless/corpse and mob ragdolls: no
  added downward acceleration or damping, and native joints/grabs/motors remain usable.
- Bring ragdolls into a sealed powered Deep Air gravity compartment. Torso and
  limbs should accelerate equally despite different masses, toward the host's
  local down. Roll the host and verify the force rotates with the floor, not
  with an independently spinning limb. Test different Sable physics substep counts.
- Leave the compartment, cut power, break the seal and restore it. Gravity should
  follow authoritative compartment status (including upstream scanner/cache latency),
  not the hidden player's old position. No oxygen effect may be granted.
  Overlapping powered compartments on different hosts must not choose an arbitrary floor.
- Ragdoll aboard a ship with a plotted course: its limbs must not create a course
  conflict. Repeat unload/reload/save/reconnect; unknown real ship occupants still
  withhold shared guidance. Do not treat ordinary uncharted spacecraft as passengers.
- Enter/exit ragdoll mode while rolled in zero-G. Let the ragdoll mod own camera,
  pose, rendering and controls with no lingering addon roll. Test first/third-person
  views, recovery and respawn. Preserve native grabs, equipment, fuel and damage.
- Automated math/consensus/persistence tests and local client-forbidden API
  resolution checks do not prove runtime mixin application or this gameplay matrix.
  Only singleplayer testing is currently authorized.

## Personal helmet waypoint and cursor tooltip

- With no explicit HUD disable, select/Plot a target, enter deep space and wear the
  helmet: tracking must enable the native HUD automatically. Repeat surface return,
  reconnect and helmet removal/re-equip. No helmet/target must not invent a marker.
- Toggle the native HUD off with Y, change HUD-only targets, change dimensions and
  restart: remain disabled. Successfully Plot/double-click a course: re-enable
  tracking for the plotting player only (even for the same target).
  Rejected/invalid Plot requests must not change the HUD preference. Toggle off again
  after plotting: remain disabled until another explicit Plot or manual toggle on.
  Toggle on again: clear the saved preference and allow
  future auto-enable. An attempted toggle outside deep space must not change the preference.

- Select a catalog planet and press Track HUD. Confirm that it changes only the
  requesting player's saved personal planet, not ChartRoute table data, native
  ship userdata, cruise consensus, warp crystals/cards, or another player's target.
  Mere chart selection must not set a HUD target. Invalid/removed IDs, stale menu
  IDs, out-of-range tables and spectator requests must be rejected server-side.
- With only a native Cosmonautics helmet equipped in deep space, enable the native
  helmet HUD and close the chart. The existing ORB/ALT/SPD/ECC block must remain
  intact; three appended lines show target/name+distance, CRS, and estimated ETA.
  No new panel, oxygen/breathability effect or camera/alignment control is added.
- Plot course must also set only the plotting player's personal target after server
  validation. Clear course must leave that personal target intact. Loading an old
  save must not silently add a personal target; re-Plot or Track HUD explicitly.
- Look toward the planet: a small hollow marker should match its sky bearing.
  Turn it off-screen or behind you: the edge chevron must remain on the correct
  side, not mirror across the crosshair. Test camera yaw, pitch, roll, dynamic FOV,
  GUI scales/window resizing and at extreme astronomical distances.
- Remove the helmet, toggle the native HUD off, use F1, open a menu, or enter a
  surface dimension: additions hide. Reequip/re-enable/return: target resumes.
  Test reconnect, death/respawn and dimension changes. Logout must clear client
  state before joining a different world/server, including with the same planet ID.
- Test positive/zero/negative target closing speeds: ETA is explicitly an estimate
  or unavailable, not invented. Native SPD and effective departure-relative CRS
  may differ by reference frame and native clock. No arbitrary landing/XYZ target is sent.
- With two players tracking different planets on the same ship, verify private
  target updates and unchanged ship course. Only local singleplayer startup/
  gameplay is authorized for now; multiplayer behavior remains an unverified test.
- Hover the red chart marker near the centre, corners and bottom edge. Compact
  speed/distance/ETA text must follow the actual cursor, like an item tooltip.
  Hold Shift to reveal diagnostics. There must be no duplicate widget-top tooltip,
  no overlap with inventory hit regions, and no change to map drag/cursor zoom.
- Unit tests cover private NBT/packet ownership, optional-target round trips,
  projection/behind-camera handling, and compact tooltip contents. These do not
  prove native helmet mixin application, visibility gates or sky/HUD alignment.

<details>
<summary>Historical retired height-boundary and braking experiments</summary>

These options and behaviors no longer exist. Do not use this historical checklist
as current acceptance criteria.

### Retired hard orbital-height boundary

- In empty deep space with a loaded ship, approach root Y +/-10,000,000 metres.
  Outward orbital Y velocity must stop at the boundary and travel must not exceed it.
  Root X/Z velocity, time, fuel, torque and native thrust settings must stay unchanged.
  Repeat above/below the plane and with strong sustained thrust against each wall.
- Repeat at compression 1 and 1000, with no course and with a plotted course:
  both native and compressed travel must respect the same boundary. Clear course
  must not disable the height boundary, but must still disable off-course braking.
- For an old ship already far above/below the band, verify no snap-back on load.
  Inward flight is allowed, outward motion is stopped, and crossing through the
  opposite boundary is clipped. Nothing restores the removed Y momentum later.
- Test inclined moons/fixed high-Y custom planets: the live band must widen to
  include their centres and protection clearance. Do not move the bodies.
  Test cube and sphere geometry; near protected bodies the boundary stays inactive.
- Set `deepSpaceShipHeightLimit = 0`, use non-1 manual clocks, remove all loaded
  ships or leave deep space: boundary enforcement must be inactive. A normal
  player-only instance must never acquire the constraint.
- Client interpolation/map position predictions must not visibly cross the wall
  before the next native synchronization. Reconnect/settings changes must synchronize
  the boundary metadata even when compression is disabled.
- Automated tests cover clipping, both momentum signs, legacy outward/inward travel,
  full compressed propagation, native-only prediction, custom-body expansion and
  metadata round trips. They do not replace in-game flight and visibility checks.

### Retired off-course braking assist

- Plot a ship course and get outside protected body regions. With the default
  `offCourseShipSpeedLimit = 100`, exceed 15° of 3D course error: physical
  departure-relative cruise should be reduced to 100 m/s, with compression at 1x.
  The remaining vector must keep its direction; position, clock and inherited
  planetary orbital motion must not jump. This is deliberate braking, not drag.
- Use engine impulses to turn back within 15°: the cap releases, without restoring
  old speed. Alignment-graded compression resumes when its other conditions allow.
  Compare 14°, 15°, 16°, the reported 44° drift, sideways and reverse cases.
- With braking both enabled and disabled, compare 10°, 12.5° and 15°: added boost is additionally
  weighted by 1, 0.5 and 0, smoothly. Watch repeated crossings for a large boost
  toggle. The explicit physical 100 m/s clamp beyond 15° remains active braking.
  Reproduce the reported 15.3 km/s cruise at roughly 44°: no extra travel, preserve
  inherited planetary velocity, cap only the cruise component, then confirm normal
  corrective engine input can move CRUISE toward TARGET without increased thrust.
- Clear the ship course while off course: no further speed clamp, no compression.
  Confirm old 36 km/s drift is not resurrected. Your personal helmet target must
  neither enable this ship cap nor count as a compression course.
- Repeat with no loaded ships, conflicting/unknown shared courses, near planets,
  in surface dimensions, at limit 0 and under manual non-1 clocks: no braking.
  Client predictions may suppress compression using synchronized limit metadata,
  but must never independently modify physical velocity.
- Test local player jetpacks/RCS/equipment and native engine force/fuel/torque:
  no new per-entity/local speed cap or thrust multiplier. Only the server-owned
  native ship instance's off-course cruise vector is affected.
</details>

## Retained helmet alignment guides

- Compare the gold TARGET diamond with the cyan CRUISE cross. The native world-space
  velocity square must disappear only while replacement guides are valid, returning
  without a personal target or if live navigation data fails. Native controls remain
  untouched. Select a different personal HUD planet than the
  ship course: show HUD ONLY, with no automatic course change. Match them by
  explicit Plot course and confirm the warning clears.
- Compare waypoint bearing against native sky while rolling/riding a tilted ship,
  changing FOV and enabling native view effects. Use the actual rendered view/
  projection once; no reconstructed-camera or double-rotation projection.
- Saved-flight regression: Earth bearing `(169056441.54, -324876509.93, -463578470.90)`
  and departure-relative cruise `(7.12845, -99.63021, -4.79659)` must report about
  52.706° (not the flattened map's 132.030°). That drift still qualifies for braking.
  A true Earth-directed 500 m/s vector must remain uncapped with full boost outside
  protected regions. Automated fixtures cover both cases; live flight is still required.

## 0.5.0: expedition worlds datapack

- Confirm `build/datapacks/more-cosmonautics-expedition-worlds-1.0.0.zip` is
  installed in the test world or Moonlight's global datapack folder. Back up the
  world before adding or removing a dimension datapack.
- Create a new world or `/reload`; check the log for datapack errors. The universe
  should list Venus, Nacre, Cinder, Aster, Vesper and Ferrum.
- Visit each planet once. Confirm non-flat terrain, the intended region palette,
  native gravity/pressure, and that unbreathable worlds warn and require life
  support while Nacre and Vesper are breathable.
- Aster must generate floating islands with void between them, not a solid floor.
  Nacre must generate violet oceans with walkable islands. Cinder/Venus should show
  their magma features, and Vesper should remain dim with glowing forest patches.
- Chart each new planet through the hologram table, then warp there normally.
  Existing custom points and the planet list must survive `/reload`.
- Unit tests decode the generated files with real 1.21.1 codecs and sample terrain;
  they do not prove in-game rendering, spawn placement or modpack compatibility.

## 0.3.3: configurable reentry damage

- Confirm `config/morecosmonautics-common.toml` defaults to
  `disableReentryDamage = true`.
- With the option enabled, test ship reentry and falling reentry in survival:
  no reentry heat damage or newly applied reentry fire ticks. Native heat visuals
  and ship deceleration should remain.
- With it disabled, repeat and confirm native reentry damage/ignition returns.
- Ordinary fire/lava and landing damage must remain unchanged. As of 0.4.2, the
  same option also disables Cosmonautics' Max-Q ship/occupant damage.
- Do not change flight thresholds, thrust or global damage handlers for this option.
- The configuration unit test verifies registration/defaults only; gameplay
  verification is still required for both reentry call sites.

## 0.3.2: kinetic connections after plot relocation

- Back up the save with Minecraft fully closed before attempting crash recovery.
- Load the affected singleplayer world only with the user's permission. Check the
  log for `Recovering abandoned kinetic connections` and confirm the Stirling
  Engine, inventories, heat/fuel, fluids and configured RPM remain intact.
- Warp a powered ship from deep space to a surface destination. Check for
  `Rebuilding relocated kinetic connections`; allow at least 30 seconds after
  arrival and verify shafts, generators and stress accounting settle normally.
- Repeat a same-dimension warp and a return trip (launch back into space first).
- Save, fully exit, reload, and repeat. Exercise multiple generators and kinetic
  blocks in different chunks, including packed/lazily loaded block entities.
- Ordinary world loads and live references to other ship plots must not trigger
  abandoned-plot recovery. No Sable exception handler is disabled by this fix.
- Unit tests check that connection reset preserves all other NBT and that recovery
  requires a ship-owned block referencing missing reserved plot space. They do
  not prove the runtime mixin hooks or in-game network reconstruction work.

## 0.3.1: departure-only warp rule

- Overworld -> Overworld: blocked before FE deduction.
- Overworld -> deep space/Moon: blocked before FE deduction.
- Moon/Nether/End -> any destination: blocked until departure from deep space.
- Deep space -> Overworld surface, Moon, deep space or another valid saved dimension:
  allowed by this addon; normal upstream ship/fuel/destination requirements still apply.
- Register an Earth point, copy it with the Crystal Driver, then use it from space:
  it must remain usable. Do not delete or filter existing saved points.
- Exercise GUI and ComputerCraft activation. Both must enforce the same departure gate.
- If a charging ship changes source dimension or a pending charge is loaded outside
  space, execution must be cancelled and the charging visual cleared. Upstream
  charging already spends FE; this check does not add a refund mechanic.
- Verify Test Drive redstone jumps cannot bypass the rule outside deep space, and
  an armed Test Drive no longer throttles ordinary launch propulsion there.
- Verify ordinary Cosmonautics planetary transitions still work: we do not patch
  the shared sublevel teleporter.
- Without CosmoWarp installed, this optional integration must not prevent startup.
## Ship-local compartment gravity (experimental)

- Follow-up idle issue: clipping/jump improved after wrapper ordering, but the
  user reported continuous deck creep with no directional link to world down.
  The successful contact trace retains about 0.00136 blocks/tick of tangent
  motion. Vanilla aiStep's world-axis 0.003 cutoff discards the traced local
  gravity's small world-Y component; projecting this incomplete vector on the
  floor reproduces that creep magnitude. Revised anchoring preserves the full
  vector through world-axis rounding and applies the same cutoff in deck axes.
  This is native-sized settling, not a standing brake, speed cap or position lock.
  The disabled path remains unchanged. Verify no-input idle over 60 seconds,
  walk/release, jump, native ship carry, rotating ships and hot-disable in game.
  The new idle-creep correction is not yet gameplay-verified.
- **Successful follow-up, 2026-12-05 13:58:** after correcting wrapper order,
  the user reported the requested standing/jump retest worked. The trace now
  contains 231 solver-contact events and 18 completed grounded floor contacts,
  where the failing build logged none. This is a successful singleplayer test
  in the user's tilted ship, not exhaustive coverage of all hulls, poses,
  ship rotations or multiplayer. The hot toggle was separately user-confirmed.
  Temporary collision-class export JVM flags were removed afterward.
- Runtime class dump, 2026-12-05: the installed collision method called Player
  Tilt's world-up wrappers outside our floor wrappers. For tilted, non-booted
  players the upstream floor classifier returned world-Y directly without
  calling our wrapper; this explains the missing solver-contact trace events.
  Revised wrappers use explicit injector order 1500, after upstream order 1000.
  Verify in a fresh transformed-class dump that the actual `collide` call sites
  enter our outer wrappers. A source/annotation test alone is not that verification.
  Follow-up dump at 2026-12-05 13:53: verified all five actual collision call
  sites now enter More Cosmonautics' wrappers before Player Tilt's originals.
  This verifies runtime wiring, not successful standing/jumping gameplay.
- Captured 2026-12-05 standing failure: generator and floor mode stay active,
  supplied down agrees with body up, both relevant chunks are loaded, and the
  pose handoff has completed. While collision restricts position, grounding is
  false and inward speed builds to about 0.86 blocks/tick on a nearly sideways
  floor. This rules out generator dropout/activation as the initial cause in
  this trace; power state clears only after the player leaves the compartment.
- Revised contact completion classifies actual solver normals against the
  synchronized sublevel floor, and only for the controlled client/player with
  enabled anchoring. Each move discards previous contacts. A confirmed floor
  contact clears only inward surface-normal velocity and supplies grounding;
  no actual contact means no correction. Walls, ceilings, outward jumps,
  tangent walking momentum and the disabled path must remain unchanged.
   Broader surface/pose/ship-rotation coverage remains outstanding after the
   successful follow-up above.
- Earlier in-game failures: user reported world-down pulling/sliding with
  correct body/camera orientation, including after the default landing-normal
  change; the next test clipped out of the ship when enabling gravity. The
  pre-experiment JAR was restored. Do not claim either regression resolved from
  automated vector tests alone; the later runtime dump and user retest above
  provide the actual evidence for this ship.
- Use a disposable world copy for the next test. Keep the feature off initially:
  `anchorPlayerToSublevelFloor=false` in `config/morecosmonautics-common.toml`.
  Verify the original behavior, then save `true` while the world is running, or
  use operator `/morecosmonautics flooranchor true`; no world/game restart.
  Check both status and persisted config. Hot-disable with `false` and verify
  all experimental gravity, tilt, contact and pose ownership is withdrawn.
  Repeat on/off while powered, airborne, swimming and seated.
- The option never disables the generator: on + false gives normal gravity;
  on + true gives sublevel-floor anchoring; off gives neither artificial gravity
  nor anchoring for either option value. Check this entire matrix.
- Test activation from floating and standing in low-clearance and open rooms.
  The compact body must orient before standing expansion; failure to fit must
  retain a smaller native pose, never push/teleport through hull or ceiling.
  Pure ship yaw must not snap body orientation. Check walls/ceilings remain solid.
- `/morecosmonauticsgravitytrace` starts an explicit four-second client-only log
  of the gravity-source callback, movement, landing and drag stages. Run while
  standing in the powered tilted room with movement keys released. It does not
  change motion, inspect client Deep Air caches or run continuously by default.
- In singleplayer, choose a test world and assemble a sealed room with a powered,
  redstone-enabled Deep Air gravity generator in `rocketnautics:deep_space`.
  Do not add oxygen solely for gravity; confirm no breathability is granted.
- With Player Tilt and Camera Sync installed, test upright, 45°/90° rolled,
  pitched and inverted ships. Down must be the ship's local -Y and jump must be
  local +Y, with normal deck walking, step/sneak behavior and head clearance.
  Check `/morecosmonautics status` for synchronized ship-local down.
- Rotate the ship while standing and airborne; check body, hitbox, camera and
  interaction rays agree, with no doubled camera rotation or duplicate gravity.
- On a stationary 45° rolled deck, release movement keys and stand for at least
  30 seconds: gravity must not become world-down sliding after landing. Repeat
  at 90° and inverted; verify walking momentum and jumps are not artificially braked.
- Cut power, disable redstone, breach the compartment and leave the room.
  Allow Deep Air's cache delay; verify return to native zero-G, not stale gravity.
- Check seats, ragdoll seats, magnetic boots, creative/elytra flight, ladders and
  fluids retain native control. Do not sample Deep Air at a hidden seated player.
- Check planet/moon surfaces remain native and missing Player Tilt retains the
  existing world-down fallback. Check dedicated-server startup separately.
- Automated floor-vector tests are not proof of walking/collision gameplay.
