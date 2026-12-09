#!/bin/sh
set -eu
PROJECT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
cd "$PROJECT_DIR"
[ "$(uname -s)" = Darwin ] || { echo 'Build macOS applications on macOS.' >&2; exit 1; }
. "$PROJECT_DIR/scripts/package-common.sh"
prepare_package_layout
OUT="$PROJECT_DIR/dist/macos"
APP_OUT="$OUT/app"
DMG_OUT="$OUT/dmg"
ICON="$PROJECT_DIR/assets/branding/DeustoMurder.icns"
rm -rf "$OUT"
mkdir -p "$APP_OUT" "$DMG_OUT"
"$JDK_BIN/jpackage" --type app-image --dest "$APP_OUT" --name "$APP_NAME" --app-version "$APP_VERSION" \
  --vendor DeustoMurder --description 'Multiplayer detective game' --input "$INPUT_DIR" \
  --main-jar "$MAIN_JAR" --main-class "$MAIN_CLASS" --runtime-image "$RUNTIME_DIR" --icon "$ICON" \
  --mac-package-identifier com.deustomurder.game --java-options '-Ddeustomurder.packaged=true'
APP_PATH="$APP_OUT/$APP_NAME.app"
ZIP_PATH="$OUT/DeustoMurder-macOS.zip"
ditto -c -k --sequesterRsrc --keepParent "$APP_PATH" "$ZIP_PATH"
if ! "$JDK_BIN/jpackage" --type dmg --dest "$DMG_OUT" --name "$APP_NAME" --app-version "$APP_VERSION" --app-image "$APP_PATH"; then
  echo "DMG creation failed. The .app and ZIP remain available." >&2; exit 1
fi
printf '\nApp: %s\nZIP: %s\nDMG: %s\n' "$APP_PATH" "$ZIP_PATH" "$DMG_OUT"
