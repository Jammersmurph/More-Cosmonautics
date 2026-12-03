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
cap, or extra propulsion drag in space. No propulsion multipliers or global config
changes are applied by this addon. This is not a claim that differently sized/fueled
Cosmonautics and Propulsion engines have identical numerical thrust; ship acceleration
and orbital behavior still need an in-game comparison.

### Faster interplanetary travel

Cosmonautics advances each deep-space instance's universe clock separately. More
Cosmonautics raises that clock for **new deep-space instances** by default, so the
same route takes less *real* time without changing:

- thruster force, fuel use or ship momentum;
- planet positions, radii, orbital distances or transition heights;
- the distance and size at which celestial bodies are rendered.

This is time compression, not a speed cap or thrust multiplier. On the server it is
the same mechanism as Cosmonautics' native `/rn timescale`, which remains available;
an explicit `/rn timescale` override on an instance is never replaced. Players on a
planet surface keep normal real-time world ticking.

Server setting (`morecosmonautics-server.toml`):

```toml
deepSpaceTravelTimescale = 20
```

`1` disables the compression. Higher values shorten trips further, up to `1000`.
The diagnostic `/morecosmonautics status` reports the configured scale. Changing the
setting affects instances that are created afterwards, so leave and re-enter deep
space (or use `/rn timescale`) to apply it to an existing trip.

### Hologram planetary navigation chart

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
