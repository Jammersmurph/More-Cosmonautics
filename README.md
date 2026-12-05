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
cap, or extra propulsion drag in space. The addon now boosts ship engine impulses
**only in `rocketnautics:deep_space`**; no global Propulsion config is changed.
This is not a claim that differently sized/fueled
Cosmonautics and Propulsion engines have identical numerical thrust; ship acceleration
and orbital behavior still need an in-game comparison.

### Faster ship acceleration

Server setting in `morecosmonautics-server.toml`:

```toml
spaceShipThrustMultiplier = 1.0
```

Boosts the physical impulse of Cosmonautics ship engines/boosters and Create
Propulsion 2.0 engines **only on the server in `rocketnautics:deep_space`**.
The default `1` retains native thrust; opt in to a boost with a larger value
(the live setting accepts up to `1000`). Forward,
reverse, and vector-engine thrust receive the same factor. Off-center thrust also
produces more torque, so balanced engine placement is important. RCS (including
Propulsion's single RCS), jetpacks, leg thrusters and player movement stay native.
All other dimensions, fuel consumption, native throttle/activation, visual effects,
and engine application points remain unchanged. Native force submission and any
existing physics limits remain in charge; frozen ships do not bypass freezing.

This is more **acceleration**, not a velocity multiplier, instant speed change, or
speed cap removal. Engine readouts still show the upstream nominal rating, not the
boosted physical force. It does not promise a particular interplanetary trip time.
An ideal accelerate/brake trip's duration scales with the square root of force,
not directly with it. Gameplay tuning is still required.

**Automatic time acceleration is retired**, even if an existing config retains
`deepSpaceTravelTimescale = 20`; that legacy key is ignored. Addon-managed clocks
remain at native `1x`. Explicit native `/rn timescale` and `/rn reset` commands
are preserved; explicit non-1 clock overrides suspend distance compression.
`/morecosmonautics status` reports the actual clock/frame, configured engine factor,
and compression state.

### Experimental empty-space compression

```toml
deepSpaceDistanceCompression = 1000
```

Defaults to `1000`; set to `1` for native traversal. In empty space outside protected body regions,
each physical cruise metre traverses up to 1,000 nominal navigation metres.
The added displacement is relative to a persisted departure-planet reference:
inherited planetary orbital drift is not multiplied. Existing space instances
without a reference choose the nearest landable body once, without moving their
saved position.

Compression also respects the **ship's plotted course**:

- With no ship course, travel stays at native `1x`: **no distance compression**.
- With a course, use the **same cruise vector displayed by the red arrow** to
  grade full 3D alignment toward the live target, matching the helmet guides.
  The angled chart projection is visualization only. Moving-target
  closing speed informs ETA, not a separate boost veto. Sideways/backwards
  cruise directions stay at `1x`; pointing the ship/camera is not enough.
- Better travel alignment earns more compression, smoothly:
  `1 + (configured factor - 1) × cos(course error)^4 × course-cone weight`.
  Perfect alignment gets the full factor. The cone weight fades smoothly from
  full at **10°** to zero at **15°**, independently of whether physical braking is
  enabled. At **15° or more, travel is native 1x**—44° drift is not rewarded.
  This scales only the added cruise displacement, not thrust, physical momentum or
  steering. Protected-body clipping can reduce the active factor further.
- Added travel also fades smoothly over the final **100 km outside the target's
  protected envelope**, reaching native `1x` at the envelope. This is not a larger
  atmosphere or reentry boundary. Other intervening bodies remain swept/protected.
- **Plot course** / **Clear course** changes the course of the ship containing that
  table, using native ship userdata. Mere selection/search does not. Everyone on
  that ship shares its course; the most recent explicit action on an aboard table
  wins. Surface ships can plot before departure. Re-plot existing table courses
  once after updating to this experimental ship-owned course format.
- **Arrival completes the course automatically** at the target's existing protected
  body/reentry envelope. The ship's course and matching hologram routes clear, so
  course-based compression/braking stop and do not resume on departure. Known
  unloaded ships retain a deferred completion until their matching course can be
  cleared safely. Personal helmet targets remain available for landing/orientation.
  Arrival does not cut engines, stop physical momentum or change reentry heights.
- Different native space instances are independent. Within a *shared* instance,
  all ships must agree, including whether they are uncharted. Conflicting courses
  or unknown unloaded occupants force `1x`; one crew's target never wins implicitly.
  Known unloaded ship courses are retained in instance save metadata.
- Stationary tables still plot hologram bearings but do not assign targets to
  players or unrelated ships. Clearing a ship's course does not delete other
  tables' saved hologram bearings; the tooltip identifies the active ship course.

Planet/star sizes, nominal celestial positions, surface dimensions, native clocks,
stored physical velocities and engine forces are unchanged. Movement stays native
inside protected envelopes. Eligibility uses actual geometry, not the controlling
gravity frame: a distant gas giant's large native influence region must not disable
empty-space cruise. Every added segment is swept
against all bodies, stopping outside their native reentry shell plus the gravity
buffer; cube guards conservatively enclose rotating corners. This prevents the
**added compressed movement** from skipping bodies, not arbitrary native overspeed.
Approach and brake cautiously: this is experimental, not an autopilot.

Distance labels retain nominal navigation units. Map motion, the hologram's native
velocity arrow and navigation-speed readouts include mapped travel; F3 also shows
physical cruise speed and the active mapping factor. The departure reference is
saved with the native instance, and optional versioned position metadata is copied
to client predictions. Native packets without metadata remain uncompressed.
Reflection failures disable mapping for that position and log a native fallback.
Build/API checks are not proof of in-game approach, braking or prediction safety.

#### Steering and braking diagnostics

Turning a ship does not rotate its existing orbital velocity. Also, native
Cosmonautics separates local ship motion inside a space instance from that
instance's orbital motion: its ship-to-orbit transfer is gated by the local
space-box boundary. A lateral/reverse burn can initially change local motion
without immediately changing the orbit; compression can magnify the distance
traversed during that delay.

`/morecosmonautics status` now reports the last observed **nonzero native
ship-to-orbit velocity change**, its signed components, frame and simulation age,
plus physical cruise velocity relative to the departure reference. This is a
read-only diagnostic of the instance's net native handoff, not a thrust gauge for
one engine, and is not saved/sent to client predictions. Compare samples before
and during a reverse/sideways burn. No new transfer means this code has not
observed the burn reaching orbital motion yet; it does not prove the engine failed.
The red map arrow now shows the same departure-relative cruise vector used by the
boost, independent of map focus. Signed closing speed and ETA still track the
moving target; range can grow even while that cruise arrow points toward it.

Eligible cruise ships now hand off **accepted engine translation immediately**
through the native orbital queue, instead of waiting for the local boundary.
The same measured velocity delta is removed from local ship motion, so it cannot
be exported again at the boundary. Stored velocity is not multiplied. Off-center
engine torque, application points and native fuel/throttle/cap rules stay intact.
Propulsion's accepted queued engine contribution is separated from other queued
forces while retaining the original total torque; RCS/drag remain local/native.
Frozen/rejected forces with no measured response cannot become orbital thrust.

This handoff remains available while off-course so reverse/lateral burns can
correct the trajectory without enabling compression in the wrong direction.
It also remains available with no course, without adding compressed displacement.
It is disabled inside protected body regions, at compression factor `1`, under
non-1 native clock overrides, or when shared courses conflict/are unknown. It does
not erase old local drift, add damping/autopilot, boost RCS, or alter player motion.
Native-integration failure restores the original local delta when export fails
and disables further immediate handoffs with a logged warning. Gameplay testing
of direction changes, freeze behavior and shared instances remains required.

### Off-course ship braking assist

`offCourseShipSpeedLimit = 100.0` caps **physical departure-relative cruise speed**
to 100 m/s when its departure-relative cruise is more than 15° off its plotted target in 3D.
Compression stays at 1x in that off-course region, so a huge wrong-way drift can be
braked and redirected. Set the limit to `0` to disable this assist.
The boost fades smoothly over 10–15° before reaching
1x, rather than abruptly switching from a large factor at the cone boundary.

**No ship target = no speed limit and no compression.** This is an explicit active
braking assist, not ordinary inertia, a thrust multiplier, autopilot or steering.
It scales down the existing cruise vector without turning it, teleporting the ship,
accelerating the clock or multiplying inherited planetary orbital motion.
Clearing a course does not magically restore the velocity already removed.

The assist requires loaded ships and a non-conflicting native instance course.
It stays native near protected bodies, in surface dimensions, with unknown/shared
course conflicts, or under non-1 manual clocks. Local player equipment and RCS
controls are not capped. Separate ships sharing a native orbital instance still
share that instance's orbit; the shared-course safety rules remain in force.

### Hard orbital-height boundary

`deepSpaceShipHeightLimit = 10000000` keeps empty-space spacecraft within a
base **±10,000 km** orbital-Y band, preventing enormous vertical excursions.
This is universe-root altitude, not the Minecraft build height or chart arrival Y.
Set it to `0` to disable.

- At the boundary, outward vertical **orbital momentum stops**. Native and compressed
  travel are clipped; horizontal momentum, engine force/fuel and torque are unchanged.
- Ships already outside the band are **not teleported**: they may return inward,
  but cannot move farther outward. This does not automatically level or steer them.
- The live band automatically widens around landable planets, including inclined
  moons and out-of-plane datapack destinations, with conservative body clearance.
  Planets, gravity/reentry shells and celestial layout are unchanged.
- Near protected bodies, surface flight and explicit non-1 clocks remain native.
  The boundary requires loaded ships, but **does not require a plotted course or
  compression**. “No course = no speed cap” still applies to the separate off-course
  braking assist; this vertical boundary is an independent rule.
- Server-authoritative boundary settings also constrain client position predictions.
  Player equipment/local movement controls are not altered.

### Limited planetary gravity range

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
alignment/compression physics and planetary transition boundaries are unchanged.

The map uses Cosmonautics' existing server-synchronized universe, including
datapack worlds, rather than a fixed list or copied artwork. In deep space, a small
**red arrow** marks the native orbital position and points along the ship/instance's
**departure-relative cruise velocity used by compression**, not camera/look direction.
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
and does not predict future course or compression changes. The tooltip also shows
the active compression factor, physical cruise speed, and near-body/disabled status.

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
  veto their carrier's course or enable ship-only speed/height limits by themselves.
  Known ragdoll identity is retained while unloaded; unknown real ships still fail closed.
- The native ragdoll camera owns seated players. Our zero-G orientation yields
  immediately, including any leftover fallback roll.

Optional API failures retain native behavior and log a warning. Build/math/API
checks are not proof of in-game ragdoll recovery, ship collision or camera behavior;
the planet/ship transition matrix in `docs/testing.md` still needs gameplay testing.

### Personal helmet planet waypoint

Select a planet in the chart and press **Track HUD** at the bottom-left.
The adjacent **Clear** affects only your personal HUD target. These are separate
from **Plot course/Clear course**, which manage the ship's compression course.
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
Align CRUISE with TARGET to improve compression; facing TARGET alone is not enough.
Native camera/alignment controls remain unchanged. Without a valid personal
target the native velocity square remains, and is not a planet waypoint.
If your personal target differs from the ship's plotted course (or no ship course
is set), the trip line says **HUD ONLY**. Tracking a personal planet never changes
the ship course or silently enables its target-based boost.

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
server's height, never an editable client Y. Changes affect **newly recorded
points only**; old destinations keep their saved coordinates.

**This is not an arrival-clearance scan.** Configure an altitude above terrain
and buildings but below the planet's space-transition boundary. Other ships and
unusually tall datapack worlds may occupy the chosen point. X/Z must be within
the destination's world border. Custom non-charted warp points remain unrestricted.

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

With **Cosmonautics: Warp Drive 1.1.0**, the Warp Drive (including ComputerCraft
activation) and short-range Test Drive can only depart from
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
