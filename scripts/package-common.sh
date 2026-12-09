#!/bin/sh
set -eu
PROJECT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
cd "$PROJECT_DIR"
. "$PROJECT_DIR/scripts/jdk.sh"
APP_NAME=DeustoMurder
APP_VERSION=${APP_VERSION:-1.0.0}
MAIN_CLASS=app.Main
MAIN_JAR=DeustoMurder.jar
PACKAGE_DIR="$PROJECT_DIR/build/appbuilder/package"
INPUT_DIR="$PACKAGE_DIR/input"
RUNTIME_DIR="$PACKAGE_DIR/runtime"
MODULES='java.se,jdk.crypto.ec,jdk.unsupported,jdk.charsets,jdk.localedata'
prepare_package_layout() {
  # The shallow copy omits game assets. Fail before producing a broken package.
  for required in innerProy/ressources/DefaultProfile.jpg innerProy/ressources/CinematicMenu/MainMenuBackground.png innerProy/ressources/deustomurder_logo.png innerProy/src/game/achievements/data/AchievementsCatalog.csv; do
    [ -s "$required" ] || { echo "Missing $required. Build from the full repository, not a shallow copy." >&2; exit 1; }
  done
  [ -d innerProy/ressources/cardAspects ] && [ -d innerProy/ressources/RomsLook ] || { echo 'Missing game resource folders.' >&2; exit 1; }
  RQLITE=${RQLITED_PATH:-$(command -v rqlited || true)}
  if [ -z "$RQLITE" ]; then
    for candidate in /opt/homebrew/bin/rqlited /usr/local/bin/rqlited; do
      if [ -x "$candidate" ]; then RQLITE=$candidate; break; fi
    done
  fi
  [ -n "$RQLITE" ] && [ -f "$RQLITE" ] && [ -x "$RQLITE" ] || { echo 'Set RQLITED_PATH to the native rqlited binary or install rqlite on this build Mac (brew install rqlite).' >&2; exit 1; }
  "$RQLITE" -version
  # Check that the database executable contains the selected JDK architecture.
  ARCH=$("$JDK_BIN/java" -XshowSettings:properties -version 2>&1 | awk '/os.arch =/{print $3}')
  case "$ARCH" in aarch64|arm64) ARCH=arm64;; amd64|x86_64) ARCH=x86_64;; esac
  if ! lipo -archs "$RQLITE" | grep -qw "$ARCH"; then echo "rqlited architecture does not match JDK ($ARCH)." >&2; exit 1; fi
  sh "$PROJECT_DIR/scripts/build.sh"
  rm -rf "$PACKAGE_DIR"
  mkdir -p "$INPUT_DIR/innerProy/src/game/achievements/data" "$INPUT_DIR/native"
  # jpackage automatically adds top-level dependency jars to its classpath.
  cp lib/*.jar "$INPUT_DIR/"
  "$JDK_BIN/jar" --create --file "$INPUT_DIR/$MAIN_JAR" -C build/appbuilder/classes .
  cp -R innerProy/ressources "$INPUT_DIR/innerProy/ressources"
  cp innerProy/src/game/achievements/data/*.csv "$INPUT_DIR/innerProy/src/game/achievements/data/"
  # Bluetooth helpers must be next to the packaged main JAR (AppPaths.root()).
  mkdir -p "$INPUT_DIR/tools/bluetooth"
  for helper in ble_bridge.py check_requirements.py setup-macos.sh setup-windows.ps1 diagnose_winrt.py; do
    [ -s "tools/bluetooth/$helper" ] || { echo "Missing Bluetooth helper: $helper" >&2; exit 1; }
    cp "tools/bluetooth/$helper" "$INPUT_DIR/tools/bluetooth/$helper"
  done
  cp -L "$RQLITE" "$INPUT_DIR/native/rqlited"
  chmod +x "$INPUT_DIR/native/rqlited"
  if [ -f LICENSE ]; then cp LICENSE "$INPUT_DIR/DeustoMurder-LICENSE.txt"; fi
  if [ -n "${RQLITE_LICENSE_PATH:-}" ]; then cp "$RQLITE_LICENSE_PATH" "$INPUT_DIR/native/RQLITE-LICENSE.txt"; fi
  "$JDK_BIN/jlink" --add-modules "$MODULES" --output "$RUNTIME_DIR" --strip-debug --no-header-files --no-man-pages
}
