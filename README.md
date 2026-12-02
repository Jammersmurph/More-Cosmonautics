# More Cosmonautics

An addon for **Create: Cosmonautics** that will change features and add content.
The initial scaffold intentionally adds no gameplay content.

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

Output: `build/libs/more-cosmonautics-0.1.0.jar`.
CI uses the same Gradle wrapper with Java 21. No local modpack is needed to build.
Direct upstream API dependencies will be added as features require them.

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

## Licensing

All rights reserved pending the project owner's choice of an open-source license.
A public repository does not itself grant redistribution rights. This project is
not an official Create or Cosmonautics release.
