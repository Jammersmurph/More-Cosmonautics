#!/usr/bin/env bash
# Build, install only this addon, and launch Prism with online authentication.
set -euo pipefail

root="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)"
instance="${HOME}/.local/share/PrismLauncher/instances/CreateVC-dev-cosmo"
minecraft="${instance}/minecraft"

if [[ ! -d "$minecraft/mods" ]]; then
    echo "Missing test instance mods directory: $minecraft/mods" >&2
    exit 1
fi

# Refuse to replace a JAR while the test instance is running.
if pgrep -af '[j]ava' | grep -F -- "$instance" >/dev/null; then
    echo "Close the running CreateVC-dev-cosmo game before installing an update." >&2
    exit 1
fi

if [[ -z "${JAVA_HOME:-}" ]]; then
    export JAVA_HOME="${HOME}/.local/share/PrismLauncher/java/java-runtime-delta"
fi
if [[ ! -x "$JAVA_HOME/bin/java" ]]; then
    echo "Set JAVA_HOME to a Java 21 installation." >&2
    exit 1
fi

cd "$root"
./gradlew --no-daemon clean build
version="$(sed -n 's/^mod_version=//p' gradle.properties)"
jar="build/libs/more-cosmonautics-${version}.jar"
[[ -f "$jar" ]]

# Preserve other mods. Keep previous addon builds outside the scanned mods folder.
backup="${instance}/more-cosmonautics-backups/$(date +%Y%m%d-%H%M%S)"
shopt -s nullglob
old=("$minecraft"/mods/more-cosmonautics-*.jar)
if ((${#old[@]})); then
    mkdir -p "$backup"
    mv -- "${old[@]}" "$backup/"
fi
install -m 644 "$jar" "$minecraft/mods/"

# No --offline, --server, or --world: use the selected signed-in account
# and stop at the menu so the user can choose a singleplayer world.
exec prismlauncher --launch CreateVC-dev-cosmo
