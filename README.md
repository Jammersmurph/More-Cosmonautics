# More Cosmonautics

An addon for **Create: Cosmonautics** that changes features and adds content.

## Space movement

In `rocketnautics:deep_space`, Cosmonautics' native travel, pressure-based drag,
movement bindings and equipment controls remain in charge. **Space applies an
upward nudge and Shift applies a downward nudge**; holding both, or neither, adds
no vertical input. The nudge only changes vertical velocity, never horizontal
travel, and does not introduce a global speed cap or camera-relative translation.
Collisions rebound gently and retain most sliding motion.

Creative flight, spectators, vehicles, sleeping, elytra, fluids, ladders, and
levitation retain their usual movement. Other dimensions are not changed.
This is an independent implementation, not copied Astronautics code or assets.

### Free camera, body and animations

With **Aeronautics Camera Sync 1.4.0** and **Aeronautics Player Tilt 0.3.2**
(already in the reference pack):

- Mouse input turns in the local viewing frame, including past vertical/upside down.
  Roll emerges naturally from mouse turns. **There are no added roll keys.**
- A swimming pose provides the swim-like body animation and compact collision box.
  The horizontal body rotates about its center instead of tumbling around the feet.
- Vanilla yaw/pitch still track the actual gaze, preserving native movement and
  equipment controls. Camera orientation never supplies a new movement vector.
- Player Tilt's deck rotation stands down while floating, so it does not tilt the
  manually oriented swimming body again. Normal deck handling resumes with gravity.
- Camera Sync owns the view tilt and aiming corrections through its public API.
  Without it, a native camera-roll event supplies the visual roll.
- A validated view-only payload synchronizes remote body orientation, not movement,
  gravity, oxygen, or hitboxes. Remote-player verification remains future work.

`morecosmonautics-client.toml` controls unlocked free look. The implementation is
based on a direct review of Astronautics' camera/pose approach; see
[the source investigation](docs/astronautics-camera.md). It is independently
implemented, not copied licensed source/assets or a frame-perfect animation claim.

### Deep Air gravity

With **Cosmonautics Deep Air 1.0.2** installed, an active gravity generator in the
player's compartment restores normal gravity and walking friction instead of
drift. The server queries Deep Air's public compartment status and synchronizes
the result to clients. Deep Air remains optional.

**Player floor anchoring is experimental and OFF by default.** The gravity generator
works regardless of this option. On the server,
`config/morecosmonautics-common.toml` contains:

```toml
anchorPlayerToSublevelFloor = false
```

This is **hot-toggleable**: saving the config applies it on subsequent player
ticks without restarting Minecraft or reloading the world. Operators can also use
`/morecosmonautics flooranchor true` or `false` to change and save the same option
live; omit the value to inspect it. Only the server's value controls clients.
Turning it off withdraws the added gravity/tilt/collision/pose hooks, retaining
the pre-experiment world-down compartment behavior. It does not relocate players,
reset their momentum or change generators, ragdoll gravity or oxygen.

- **Generator on + option true:** anchor the player to the sublevel floor, with
  matching gravity, orientation and supporting pose/collision handling.
- **Generator on + option false:** normal world-down compartment gravity, without
  the addon's floor anchoring.
- **Generator off:** no artificial gravity or floor anchoring, regardless of the option.

When enabled with **Player Tilt** installed, powered deep-space compartments
synchronize the containing ship's floor orientation too. Its public gravity API
supplies ship-local down and redirects jumps away from that floor.
The latest experimental integration also supplies Player Tilt's own **Magnetic
Boots**, filtered to **local-UP block faces on the exact generator-owning ship**.
It does not make walls, ceiling undersides, terrain or another ship magnetic.
This is ship-local UP even when the ship is rolled or inverted. No all-surface
Magnetic Boots config is enabled or changed. Generator power/compartment loss or
turning `flooranchor` off withdraws the addon attachment. Native Player Tilt handles
grip, movement, jumping, hitbox and camera while attached; the addon does not add
another standing brake or position lock. Personal boots remain native outside this
powered floor-anchor mode. This new integration still needs gameplay verification.
The user confirmed the floor-only attachment works, but reported tilted-ship
ladders failing (upright ladders work, and disabling floor anchoring restores climbing).
The latest ladder handoff retains the ship-relative public tilt while releasing
boots and addon gravity on actual climbables, so native Player Tilt/Sable ladder
movement can own climbing. This ladder correction still needs gameplay verification.

The existing unbooted/fallback path remains:
Player Tilt owns the rotated body/hitbox and camera through its Camera Sync
integration; the addon adds no second camera rotation or movement controller.
The revised collision integration keeps Sable's actual floor/wall/ceiling contact
normals and separation depths rather than Player Tilt's world-up straightening
and ceiling hiding. Activation first orients the compact floating body; standing
expansion is left to the existing collision-checked pose logic. Ship heading yaw
is not imposed on the body. No player coordinate correction or standing brake is added.
For actual floor contacts in the current move, the revised path also completes
grounding and removes only velocity into that surface. It never keeps an old
contact alive in the air or cancels an outward jump.
For default block landings in those compartments, resolve contact against the
ship floor normal instead of clearing world-Y speed, which would turn gravity
into sideways sliding. Preserve deck-tangent walking momentum and outward jumps.
Seats/ragdolls, magnetic boots, flight, fluids and ladders retain native ownership.
Without Player Tilt, the existing scalar/world-down gravity fallback remains.
Earlier experimental builds still slid and a later test clipped out of the ship.
After correcting the runtime wrapper order, the user reported the standing/jump
retest worked; the trace confirmed actual solver contacts and grounding.
The live toggle was also user-confirmed. This remains experimental, with broader
activation, sideways/inverted deck, clearance and multiplayer checks outstanding.
The user subsequently reported idle deck creep. The revised native-sized movement
deadzone operates in deck axes so it cannot truncate a small world-axis component
of gravity into tangent motion; this latest correction still needs gameplay testing.
Use a disposable world copy for further tests.

The generator now starts Deep Seas' incremental compartment scanner itself when
powered; an oxygenator/diffuser is **not required for gravity**. Existing oxygen
devices retain scanner priority. Scanning does not supply oxygen or make a vacuum
breathable: life support and gravity are separate. The scanner is supported against
Deep Seas 3.4.8 / Deep Air 1.0.2 and logs integration errors if their APIs change.

The generator still needs **FE, a redstone signal, an assembled Sable ship, and
a sealed/unbreached compartment**. This addon does not provide free power or
bypass those requirements. Deep Air's compartment cache may take about two
seconds to reflect changes. We bypass its gravity-return ordering conflict with
Cosmonautics for deep-space players, using normal gravity in powered compartments
and zero gravity outside them.

Use `/morecosmonautics status` to see the server's dimension, integration state,
artificial-gravity flag, floating state and effective gravity.
If a powered generator is not detected, `/morecosmonautics gravitydebug` reports
the containing ship, Deep Seas registration, compartment state, and tracked
generators' energy/redstone status. The diagnostic is read-only.

### Create Propulsion

The reference instance uses Create Propulsion 2.0 with
`useAtmosphericPressure=false`, `maxPropulsionSpeed=0.0`, and `propulsionDrag=0.0`.
Its thrusters already have no atmospheric penalty, configured propulsion speed
cap, or extra propulsion drag in space. Engine impulse strength remains native;
the optional responsive-engine handoff below changes when accepted translation
reaches orbit. No global Propulsion config is changed.
This is not a claim that differently sized/fueled
Cosmonautics and Propulsion engines have identical numerical thrust; ship acceleration
and orbital behavior still need an in-game comparison.

### Immediate magnetic stabilization (opt in)

In the server's `config/morecosmonautics-common.toml`:

```toml
magneticStabilizersHaltRotation = false
```

Set this to `true` to make **powered Cosmonautics magnetic stabilizers cancel
ship rotation immediately** on their physics update instead of capped damping.
It is live-toggleable and applies in every dimension. The default `false` keeps
native behavior. Unpowered stabilizers remain inactive. This stops spin only:
linear velocity, orbital drift and orientation are not changed or locked.
Other engines/controls remain native; later torque can rotate the ship again
when stabilization is off. Gameplay verification is still pending.

### Native travel and retained navigation

Cosmonautics owns orbital motion, ship engine impulses, predictions and clocks.
Distance compression, off-course braking, orbital-height caps, thrust boosts and
their configuration options have been removed. Existing ships are not relocated,
and old option values no longer affect travel.

Use native `/rn timescale <integer>` or `/rn timescale reset` to control the
current shared instance's orbital clock. The addon never sets that clock.
`/morecosmonautics status` reports the native clock/frame and navigation identity.

- **Plot course / Clear course** still manage ship-owned native userdata.
  Selecting a chart body alone does not change a course.
- Courses, saved routes, holograms, chart GUI, personal helmet targets and full
  3D departure-relative alignment guidance remain. None steer or brake a ship.
- Shared-instance conflicts withhold shared course guidance rather than choosing
  one crew's target. Known unloaded ship courses retain their identity.
- Arrival clears only the arriving ship's matching course/routes at the existing
  protected body envelope, including deferred completion for known unloaded ships.
  Personal helmet targets, physical momentum, engines and reentry heights remain.
- Readouts use native positions and velocities. Speed and current-closing-rate ETA
  account for the native clock, including pause/reverse, without altering predictions.

Useful config files remain: floor anchoring, chart arrival height, optional jetpack
restriction, reentry protection and client settings are not removed.

### Responsive engines and emergency brake (experimental)

Native Cosmonautics can leave orbital velocity unchanged while a ship is in the
central region of its deep-space sublevel. `responsiveShipEngines` (default `true`,
server config) transfers the **accepted** translation from ship-engine impulses to
Cosmonautics' native orbital queue immediately for the eligible loaded spacecraft.
It applies only in `rocketnautics:deep_space`, at native 1x clock, outside
protected body regions, and when the loaded instance has one known spacecraft and
no course/ship ownership conflict. It never scales thrust, fuel, torque, RCS or
player equipment, and it does not add compression or automatic steering.

`enableEmergencyOrbitBrake` (default `true`, server config) enables the operator
command `/morecosmonautics brake`. The command is explicit assistance, not normal
physics: it queues a server-side cancellation of departure-relative orbital drift
and local ship translation for the ship you are aboard, preserving inherited
planetary motion, position/date, spin, clocks and course. It refuses when the same
safety conditions are not met (shared/unloaded/near-body ship, non-1x clock, not
aboard, or missing snapshot). Engines can accelerate again after braking.

### Orbital Brake block

`morecosmonautics:orbital_brake` is a ship-mounted, **FE-free analog brake**.
Craft one with four RCS Thrusters in the corners, four Magnetic Stabilizers on
the edges, and one Create Redstone Link in the center:

```text
R S R
S L S
R S R
```

The recipe is optional. In the world's `serverconfig/morecosmonautics-server.toml`:

```toml
enableOrbitalBrakeRecipe = true
```

Set `false` for **Creative/commands-only** access: recipes producing the brake
are removed, including datapack-added alternatives. Its Creative entry and
existing items/placed brakes still work. The default `true` keeps the recipe
above. Restart the world/server after changing; datapack reloads preserve the
disabled recipe policy.

It accepts redstone from all six neighbors and has a built-in **Create Redstone
Link receiver**. Set the two frequency slots on its top with matching items,
as with a normal Create link. Wired and wireless inputs combine using the
strongest signal, not a sum:

- **0:** released, no added braking.
- **1–14:** gradual damping, stronger with increasing signal.
- **15:** immediate cancellation of travel on the next server update.

While powered it continues braking; releasing it never restores previous speed.
Multiple brake blocks on one ship use the strongest input rather than stacking.
Right-click empty-handed for input/status. It is in the Redstone creative tab.
On surfaces it brakes only its host ship's local translation. In deep space it
also brakes departure-relative orbital drift, preserving inherited planetary
motion, position/date, rotation, course and clock. Unlike the operator command,
the block does not require a course, native 1x clock, body clearance, or FE.
**Shared/unknown spacecraft in the same native orbit prevent orbital braking**;
only the host's local translation is then braked, with that limitation shown
in its status. No other ship's motion is changed.

This is explicit nonphysical assistance, not an autopilot or an orientation lock.
Gravity and engine torque remain native. Runtime wireless reception, ship
braking, transitions and dedicated-server startup still need gameplay testing.

### Limited planetary gravity range

Toggle `limitPlanetaryGravityRange` in `morecosmonautics-server.toml` (default `true`).
Set it to `false` to restore native Cosmonautics orbital gravity range. The server
setting also controls client predictions and is read on each gravity-source selection;
no restart is required. Existing orbits respond through native gravity selection,
without teleporting ships. Navigation arrival completion keeps its existing envelope.

Landable planets and moons retain their **native gravitational strength**, but
their deep-space pull is restricted to at most **10,000 blocks/metres beyond their
existing atmosphere/reentry shell**. This is **not 10,000 km**. For a native 20,000 m
transition height, the outer limit is 30,000 m above the surface, not tens of
millions of metres. A smaller native influence region is never enlarged.

The cap applies to linked bodies permitting native dimension entry, including
datapack worlds. Stars and non-landable bodies are unchanged. It uses native
sphere/cube surface-distance geometry (including rotating cube faces, edges and
corners), not an incorrectly small center-radius sphere. Nothing changes planet
radii, orbit spacing, surface gravity, reentry heights, thruster force, or saved
destination coordinates. Outside the capped region, native source selection can
switch to the parent star without a huge planetary escape leg. Native
server orbital propagation and client prediction use the same range filter.

### Experimental hyperspace sky

In `morecosmonautics-client.toml`, opt in with:

```toml
experimentalHyperspaceSky = true
```

Replaces CosmoWarp 1.1.0's screen overlay with an independently authored, animated
blue tunnel drawn as a surrounding **world sky** during native warp charging.
Ship geometry, players, and blocks render in front rather than being painted over.
The tunnel direction stays fixed from charge start, so looking around reveals its
walls. This is a viewer-centered skybox, not a physical bubble or a transit dimension.

Default **off**. Disabling it restores CosmoWarp's native effect. Rendering/API
failures disable the replacement for the session and fall back to native visuals;
a two-minute safety timeout also restores the native effect if charging never stops.
Warp energy, timing, physics, destinations, and the deep-space-only departure rule
are unchanged. No shaders or textures are copied from other mods. In-game rendering
compatibility (including shader packs/Fabulous graphics) still needs testing.

### Planetary transition seat recovery (local experimental)

Surface/deep-space transfers capture existing riding relationships before native
dismount/teleport. Vehicles stored in a ship's remote plot are included only when
their host matches the exact transferring ship. Destination recovery checks the
original entity UUID/type, restores existing riding chains, and retries for at most
100 ticks. A short, finite passenger-packet resync covers entity-spawn ordering.
Intentional dismount, crouch, disconnect/death, another teleport/vehicle, timeout,
or moving away cancels recovery. No new seats or saved coordinates are fabricated.
This does not alter transition heights, planet layout, ship physics or thrust.

Native save/reconstruction phases exceeding 100 ms are logged separately.
The current patch **does not claim to eliminate the loading freeze**: lighting and
per-block collision reconstruction remain server-thread work pending measurements.
Actual seating and latency behavior still require repeated singleplayer flight tests.

**Far-coordinate physics limitation:** in local testing around Earth X = -19.1
million, the native Rapier backend rounded distinct sub-block positions to the
same coordinate, alongside small-body spin/terrain clipping. Moving to smaller
coordinates resolved the reported instability in the user's test. This release
does not add floating-origin/high-precision physics or relocate ships/worlds.

### Hologram planetary navigation chart

The chart opens a large **3D solar-system map** with a searchable destination
sidebar and live native orbital curves. Left-drag pans, right-drag rotates the
orbit camera, and scrolling zooms around the cursor. **Focus** fits the selected
planet and its moons; press it again for a close body view. System overviews include
moons and nested moons too. **Ship** recenters on your spacecraft, and **System** restores
the overview. Selection alone never changes navigation. **Double-click a landable
planet to plot the ship's course**, select your personal helmet target, and
re-enable native helmet tracking. The ordinary Plot/Clear buttons remain available.

Bodies use Cosmonautics' **public native hologram renderer**: its own textures,
rotation, and synchronized cube/sphere setting, not generic globes or copied
Astronautics assets. This uses the native hologram appearance, not every sky-only
atmospheric/post-processing effect. Pending/unavailable native textures show an
outline/loading marker rather than an invented surface. Minimum marker sizes keep
distant planets pickable; display sizing never changes actual celestial geometry.
Picking and orbits use the same full 3D camera, including vertical separation.
Stars/decorative bodies are not selectable course/warp destinations.

The **Navigate** tab keeps course actions and trip information prominent.
The separate **Warp points** tab retains coordinate recording and inventory slots,
without accepting client Y or altering previously recorded coordinates.
Inventory and recording-media slots have visible recessed frames even when empty.

Hover a body for live native radius, parent, orbital distance/period, cube/sphere
shape, ship range (when available), and server-validated transition height.
Single-click keeps its information in a compact chart inspector without plotting.
Shift adds technical dimension IDs and root coordinates. Unknown/non-periodic data
is omitted rather than guessed; no atmosphere/breathability or gravity is inferred.

On a planetary surface, a plotted course to another planet gives an **upward
departure arrow** on the physical hologram, labeled “Ascend to deep space”.
After entering deep space it uses the actual target bearing again. This is only
the addon pointer: native hologram bodies, saved ship courses, distance telemetry,
native travel physics and planetary transition boundaries are unchanged.

The map uses Cosmonautics' existing server-synchronized universe, including
datapack worlds, rather than a fixed list or copied artwork. In deep space, a small
**red arrow** marks the native orbital position and points along the ship/instance's
**departure-relative cruise velocity**, not camera/look direction.
A red dot is used when projected motion is zero/unavailable. The marker is drawn
above planets so it stays visible when they overlap. A dashed gold line shows the
actual ship course; a muted cyan line distinguishes a different personal HUD target.
Browsing destinations does not move either line. These are bearings, not intercept solutions.
Map drag/release gestures are captured separately from inventory slot dragging.
Map marker tooltips follow the cursor using normal inventory-style positioning.
Default trip readouts are compact; hold **Shift** for frame/closing-speed diagnostics.
Hover the red arrow/dot for live departure-relative cruise speed, selected-target
centre distance, and an **estimated ETA at the current closing speed**. Receding or
stationary motion shows no arrival estimate. This is not an intercept/braking plan
and does not predict future course or clock changes. Shift reveals physical cruise
speed, course information and the native orbital clock.

Select a planet and choose **Plot course** to add a live cyan bearing
line and destination marker to that table's existing 3D display. **Clear course**
removes it. No crystal or memory card is required to plot a course. The server
validates the selection against its live planet catalog; the selected dimension
is saved on the table and synchronized to viewers, including after ship transfers.
The full system map stays in the menu; the physical table keeps the simpler
native hologram plus its selected destination guide.

The guide follows the planet's current position and the hologram's native zoom.
Out-of-range destinations get an edge arrow labeled **off chart; zoom out**, not a
fake in-range planet. Native orbit/velocity predictions remain visible. This is a
straight bearing to the **planet center**, not a collision-free route, orbital
intercept calculation, autopilot, or warp activation. X/Z and server-selected Y
still apply only to **Record destination**, separately from this planet bearing.

The native **magenta orbital-velocity vector** includes mapped motion; no extra look
arrow is added. Normally, the readout shows only live **Distance to target**
(measured to the selected planet's center). ETA is confined to the explicit
map-marker hover estimate, not the physical hologram.

With the standard **F3 debug screen open**, extra telemetry highlights **range
shrinking** in green and **range growing/barely changing** in amber. These are
progress indicators, not a guarantee of an intercept or advice to burn directly
toward the planet. The debug readout shows orbital distance, approaching/away
closing speed, orbital speed, the actual synchronized time scale, and gravity frame.
Closing speed subtracts the destination's orbital velocity rather than assuming
that facing the planet means moving toward it. Speeds include the actual time
scale and assume 20 server TPS; they are not a measured wall-clock speed or ETA.
These describe the **deep-space instance's orbit**, not local movement inside the
instance. Missing orbital data is labeled unavailable, never invented as zero.

### Disable the Cosmonautics jetpack

In `config/morecosmonautics-server.toml`, set:

```toml
disableCosmonauticsJetpack = true
```

Default is `false` (native behavior). **Restart Minecraft/server after changing.**
The server setting is synchronized to clients and applies in every dimension.

When enabled, recipes producing `rocketnautics:jetpack` are removed before recipe
synchronization, including after `/reload`. The item is hidden from creative tabs,
creative search and supported JEI 19 ingredient lists. Existing stacks are retained
for save safety, but cannot equip normally, thrust, supply backtank air or grant
attribute bonuses; they show a disabled tooltip. No saved stacks/fuel are deleted.
Restoring `false` and restarting restores ordinary recipes and operation.
Other mods' jetpacks, Cosmonautics leg thrusters, backtanks and ship engines are unchanged.
This is safe feature disablement, not unregistering an item that old worlds still reference.

### Sable Ragdolls compatibility

Optional integration targets **Sable Ragdolls 0.8.1**, including player, mob and
detached-limb ragdoll bodies. It does not bundle the mod or change its triggers, joints, grabs,
equipment, collision handling, recovery or damage settings.

- **Planets/moons:** natural gravity remains the native Sable/Cosmonautics dimension
  gravity and altitude behavior, including datapack-defined worlds. No second
  Earth-strength force is added on the Moon.
- **Deep space:** bodies remain weightless outside powered gravity compartments.
  Inside a valid Deep Air gravity compartment, each physical body receives
  mass-correct gravity toward the host ship's local floor (11 m/s² artificial gravity).
  The correction replaces Cosmonautics' local anti-gravity contribution rather
  than stacking with it. Planetary/orbital motion remains native.
- Compartment status is sampled server-side at the ragdoll body, not at its hidden
  player. Power/compartment changes are sampled each game tick; physics impulses
  scale with Sable's substep duration. Overlapping powered hosts do not select an
  arbitrary gravity direction. No oxygen/breathability is granted.
- Limbs/corpses are passengers, not independent uncharted spacecraft: they do not
  veto their carrier's course.
  Known ragdoll identity is retained while unloaded; unknown real ships still fail closed.
- The native ragdoll camera owns seated players. Our zero-G orientation yields
  immediately, including any leftover fallback roll.

Optional API failures retain native behavior and log a warning. Build/math/API
checks are not proof of in-game ragdoll recovery, ship collision or camera behavior;
the planet/ship transition matrix in `docs/testing.md` still needs gameplay testing.

### Personal helmet planet waypoint

Select a planet in the chart and press **Track HUD** at the bottom-left.
The adjacent **Clear** affects only your personal HUD target. These are separate
from **Plot course/Clear course**, which manage the ship's navigation course.
An explicit **Plot course** also sets the plotting player's personal target;
clearing the ship course leaves personal targets intact. Other crew targets never change.
Two players aboard the same ship may track different planets without changing
each other's target or the shared ship's flight.

While wearing a **Cosmonautics space helmet** in deep space, with its native helmet
HUD enabled, the existing cyan ORB/ALT/SPD/ECC panel gains just three short
lines: **target/name and centre distance**, **effective cruise speed (CRS) and 3D error**, and
**estimated ETA at the current closing rate**. Native SPD remains the upstream
physical orbital-speed readout. There is no second telemetry panel. ETA is not an
intercept/braking plan and is unavailable when range is not decreasing.

Tracking automatically enables that native HUD when a target and helmet are present
in deep space, including after leaving a surface dimension. An explicit native HUD
toggle off (default **Y**) is remembered across worlds/restarts as
`helmetHudExplicitlyDisabled` in the client config. Ordinary tracking, login, and
dimension synchronization respect it. A **successful explicit Plot** (including a
chart double-click) clears that preference for the plotting player only; the next
native helmet tick enables the HUD in deep space. You may toggle off again afterward.
Automatic surface shutdown is not a user disable.

A gold hollow diamond labeled **TARGET** marks the selected planet's live bearing; an edge chevron
points toward it when off-screen or behind the camera. This is a **planet bearing
only**, not a ground coordinate, landing point or autopilot. It uses the rendered
view/projection matrix, including native camera integration, without adding camera
rotations. Missing live universe data produces no fabricated marker.
While these guides are available, a cyan cross labeled **CRUISE** replaces the
native world-space orbital-velocity square and shows departure-relative travel.
Align CRUISE with TARGET to travel toward it; facing TARGET alone does not turn momentum.
Native camera/alignment controls remain unchanged. Without a valid personal
target the native velocity square remains, and is not a planet waypoint.
If your personal target differs from the ship's plotted course (or no ship course
is set), the trip line says **HUD ONLY**. Tracking a personal planet never changes
the ship course or changes physical travel.

Targets are validated and saved per player, synchronized only to that player,
retained through reconnect/respawn/dimension changes, and cleared from client state
on logout. A full spacesuit and Xaero are not required. Removing the helmet,
disabling the native HUD, hiding the GUI, or leaving deep space hides the additions
without deleting the personal target.

Right-click Cosmonautics' **Hologram Table** to open a planetary chart. Sneak-use
and Create wrench interactions are left alone; native hologram scrolling is unchanged.

1. Select/search for a planet. The list comes from the server's loaded Cosmonautics
   universe, including datapack planets with an existing linked dimension.
2. Choose **X and Z**, defaulting to zero. **Y comes only from the server config**.
3. Insert a **CosmoWarp warp crystal or memory card** and click **Record destination**.
4. Take the item out (closing the screen also returns it), put it in your Warp
   Drive, and depart from deep space normally. Normal energy costs still apply.

No visit is required to chart a planet. The chart is available on Earth too; it
records destinations but does not teleport anything. Existing points and other
item components are preserved. Recording the same location selects the existing
point instead of duplicating it. Native memory-card capacity is respected.

The list is read again when writing a destination, so removed datapack planets
cannot be selected using stale client data. Reopen the chart after `/reload` to
refresh its displayed list. Bodies without a loaded linked dimension are omitted.

Server setting (`morecosmonautics-server.toml`, normally in the world's
`serverconfig/` directory):

```toml
chartArrivalHeight = 1000
```

Use **Create config → Other Mods → More Cosmonautics → Server** in a loaded
singleplayer world to change it without restarting. The open chart displays the
server's height, never an editable client Y. This is now the **global CosmoWarp
arrival height**, not just a chart-recording default. Every Warp Drive teleport
(GUI or ComputerCraft) and short-range Test Drive jump uses this live Y, including
old crystals/cards and points registered directly on a planet. X/Z and destination
dimension stay native. Saved point data is not rewritten; its Y is overridden only
when teleporting. The teleport target uses exactly the configured Y (default 1000).

**This is not an arrival-clearance scan.** Configure an altitude above terrain
and buildings but below the planet's space-transition boundary. Other ships and
unusually tall datapack worlds may occupy the chosen point. X/Z must be within
the destination's world border. Non-charted warp points use the same global Y.

### Reentry damage

`config/morecosmonautics-common.toml` is generated on first launch:

```toml
disableReentryDamage = true
```

Enabled by default. Prevents Cosmonautics' ship-reentry and falling-reentry heat
damage and reentry ignition for living entities. Also protects **ship/sublevel
blocks** from atmospheric Max-Q block removal/explosions and nearby living entities
from Max-Q damage. Because Max-Q occurs in both directions, this protects ships
during ascent as well as descent. Set to `false` to restore native
damage. In Create's config menu, open **Other Mods → More Cosmonautics → Common**,
toggle **Disable Reentry Damage**, and save. This value is read on each damage
attempt, so changing it in singleplayer does not require restarting the game or
reloading the world. Installing the new addon version still requires a restart.
The server's setting controls gameplay in multiplayer. Heat visuals and
atmospheric drag remain; ordinary fire, landing/fall damage, collisions and unrelated
explosions are not disabled.

### Warp-drive departure rule

Ship transfers also discard Create's derived kinetic connections at the new plot,
allowing native generators and shafts to rebuild their networks. This covers
immediately loaded and packed block entities, without clearing inventories,
fluids, energy or machine settings. On existing saves, ship kinetics referencing
an unallocated Sable plot are reset before joining that abandoned network.
Back up affected saves before testing recovery; gameplay verification is pending.

With **Cosmonautics: Warp Drive 1.1.0 or 1.2.0-beta.1**, the Warp Drive
(including ComputerCraft activation) and short-range Test Drive can only depart from
`rocketnautics:deep_space`.

**Destinations are unrestricted**, including Earth's surface, other planets, and
previously saved locations. You can still register/copy points on Earth; launch
into space before activating the drive. This prevents using it as a ground-to-ground
waystone network without prohibiting a space-to-surface return.

The rule is checked server-side before charging and again before teleportation.
Rejected out-of-space activation does not consume FE. Existing charge costs,
valid-destination and ship requirements remain the upstream mod's responsibility.
The addon does not globally intercept teleportation or block normal planetary
transitions. The UI includes a departure-only tooltip and a message on rejection.

Version **0.6.1** fixes startup with CosmoWarp **1.2.0-beta.1**: its Warp/Test
Drives now call `SafeWarp.warp` instead of Sable directly. Both call layouts
retain the global `chartArrivalHeight` override; the new native wrapper and its
rider recovery are not bypassed. Exactly one arrival hook must match each drive.
Published 1.1.0 and 1.2.0-beta.1 bytecode is checked during tests without loading
or bundling those mods. Later CosmoWarp versions are deliberately outside the
declared supported range until checked.

In **1.2.0-beta.1**, the **Hyper Drive** can enter hyperspace only from deep
space. Ships already in hyperspace can still use the native exit, with its
normal safe-orbit and terrain-clearance logic. The **Creative Drive** remains
creative-only and follows the direct-warp rules: depart from deep space and use
the configured arrival height without changing saved points. Recipes, energy
costs, and hyperspace coordinates are unchanged.
Full client/server startup and warp gameplay with the patched build still need
runtime verification.

## Expedition worlds datapack

`build/datapacks/more-cosmonautics-expedition-worlds-1.0.0.zip` adds six
independently authored planets using vanilla blocks, features and datapack
registries:

- **Venus** — volcanic lowlands, sulfur highlands and magma fields under a dense
  yellow atmosphere.
- **Nacre** — violet oceans, pearl shoals and ivory islands.
- **Cinder** — dark ash wastes, glowing fissures and obsidian ridges.
- **Aster** — low-gravity floating crags, moss archipelagos and crystal shelves.
- **Vesper** — a dim, fixed-twilight world of lantern forests, groves and marsh.
- **Ferrum** — rust dunes, iron mountains and copper badlands.

Venus, Cinder, Aster and Ferrum are unbreathable and need life support; Nacre and
Vesper are breathable. Their atmospheres, gravity, pressure and planet entries are
ordinary Cosmonautics datapack data, so native atmosphere warnings and travel
apply. The datapack does not copy upstream files. Install the ZIP in a world's
`datapacks/` folder, or place it in Moonlight's global datapack folder when that
library is installed. `./scripts/test-local.sh` installs it there automatically
for the local test instance, and every CI release attaches the same ZIP as an
artifact.

## Requirements

- Minecraft **1.21.1**
- NeoForge **21.1.265** (target; 21.1 series)
- Create: Cosmonautics **26.08.307+**, with all its required dependencies
- Java **21**

Cosmonautics is required at runtime under its internal ID `rocketnautics`.
Upstream mods are not bundled. Compatibility beyond the reference pack is not yet tested.

## Builds and downloads

Use the [latest release](https://github.com/Jammersmurph/More-Cosmonautics/releases/latest)
for `main` builds. Pushes to `dev` publish separate development prereleases on the
[releases page](https://github.com/Jammersmurph/More-Cosmonautics/releases).
Every push to either branch builds a uniquely versioned release with the mod JAR,
source JAR, and SHA-256 checksums. Dev prereleases do not replace Latest.
Install only the JAR **without** `-sources` in the filename.

```bash
# With JAVA_HOME pointing at Java 21:
./gradlew build
```

Output: `build/libs/more-cosmonautics-0.6.0.jar`.
CI uses the same Gradle wrapper with Java 21. No local modpack is needed to build.
Every release also attaches the standalone expedition-worlds datapack ZIP and a
combined `SHA256SUMS`. The optional Deep Air bridge resolves its public API once at
startup without bundling upstream mods. Integration errors are logged, not silently ignored.

## Local singleplayer testing

The reference pack is `/home/jameson/Repos/CreateVC`.
The dedicated Prism instance is `CreateVC-dev-cosmo`, with game files at:

```text
/home/jameson/.local/share/PrismLauncher/instances/CreateVC-dev-cosmo/minecraft/
```

Close the game, select a signed-in Microsoft account in Prism, then run:

```bash
./scripts/test-local.sh
```

This builds the addon, backs up previous addon JARs outside `mods/`, installs the
new JAR, and launches that instance using normal online authentication. It does
not use offline mode or join a server/world automatically. Choose a singleplayer
test world from the menu; back up valuable worlds before testing.

See [the test checklist](docs/testing.md) for feature verification.

## Licensing

All rights reserved pending the project owner's choice of an open-source license.
A public repository does not itself grant redistribution rights. This project is
not an official Create or Cosmonautics release.
