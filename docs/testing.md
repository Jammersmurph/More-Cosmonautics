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
  Verify unchanged behavior in every other dimension. No propulsion patch or config
  change is included: the reference config already disables its space penalties.

## Current verification boundary

The initial automated checks validate the math and build. Gameplay results must
be recorded separately after singleplayer testing; do not call an untested
integration verified merely because its JAR builds or the menu opens.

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

## 0.6.0: deep-space travel time compression

- Confirm `morecosmonautics-server.toml` contains `deepSpaceTravelTimescale = 20`
  (or `1` to disable) and that `/morecosmonautics status` reports the same value.
- Launch into deep space with a disposable ship and check `logs/latest.log`: there
  must be no `Could not apply deep-space travel time compression` warning.
- Time a route at `1` and at a higher value on fresh instances. The higher value must
  shorten the trip in real time while ship acceleration, top speed, planet sizes,
  apparent distances and transition altitudes stay unchanged.
- Confirm a planet still captures/crashes the ship and transitions to its surface;
  high values must not skip the transition shell at normal ship speeds.
- Use native `/rn timescale <n>` and `/rn reset`: the addon must preserve an explicit
  non-default override instead of replacing it on the next tick.
- Leave and re-enter deep space after changing the setting; the new instance should
  pick up the new value. Instances created before the change keep their timescale
  until recreated or adjusted with `/rn timescale`.
- Planet surfaces and other dimensions must keep native real-time ticking. The
  setting changes only deep-space universe time.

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
