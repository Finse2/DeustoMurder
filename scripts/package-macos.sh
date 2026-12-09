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
# Use the selected JDK's own plist template so jpackage retains its metadata
# and signs the app only after adding the Bluetooth privacy declaration.
RESOURCE_DIR="$PACKAGE_DIR/macos-jpackage-resources"
JMOD_FILE="$JDK_BIN/../jmods/jdk.jpackage.jmod"
[ -x "$JDK_BIN/jmod" ] && [ -f "$JMOD_FILE" ] || {
  echo 'A full JDK with jdk.jpackage.jmod is required.' >&2; exit 1;
}
mkdir -p "$RESOURCE_DIR"
"$JDK_BIN/jmod" extract --dir "$RESOURCE_DIR/jmod" "$JMOD_FILE"
PLIST_TEMPLATE=$(find "$RESOURCE_DIR/jmod" -type f -name Info-lite.plist.template -print)
[ -f "$PLIST_TEMPLATE" ] || { echo 'Cannot locate the JDK app Info.plist template.' >&2; exit 1; }
awk '
  { print }
  !added && /<dict>[[:space:]]*$/ {
    print "    <key>NSBluetoothAlwaysUsageDescription</key>"
    print "    <string>DeustoMurder uses Bluetooth to host and join nearby multiplayer games.</string>"
    added=1
  }
  END { if (!added) exit 1 }
' "$PLIST_TEMPLATE" > "$RESOURCE_DIR/Info.plist"
rm -rf "$RESOURCE_DIR/jmod"
"$JDK_BIN/jpackage" --resource-dir "$RESOURCE_DIR" --type app-image --dest "$APP_OUT" --name "$APP_NAME" --app-version "$APP_VERSION" \
  --vendor DeustoMurder --description 'Multiplayer detective game' --input "$INPUT_DIR" \
  --main-jar "$MAIN_JAR" --main-class "$MAIN_CLASS" --runtime-image "$RUNTIME_DIR" --icon "$ICON" \
  --mac-package-identifier com.deustomurder.game --java-options '-Ddeustomurder.packaged=true'
APP_PATH="$APP_OUT/$APP_NAME.app"
# Validate the actual generated app before creating distributable archives.
PLIST="$APP_PATH/Contents/Info.plist"
/usr/bin/plutil -lint "$PLIST"
/usr/libexec/PlistBuddy -c 'Print :NSBluetoothAlwaysUsageDescription' "$PLIST"
ZIP_PATH="$OUT/DeustoMurder-macOS.zip"
ditto -c -k --sequesterRsrc --keepParent "$APP_PATH" "$ZIP_PATH"
if ! "$JDK_BIN/jpackage" --type dmg --dest "$DMG_OUT" --name "$APP_NAME" --app-version "$APP_VERSION" --app-image "$APP_PATH"; then
  echo "DMG creation failed. The .app and ZIP remain available." >&2; exit 1
fi
printf '\nApp: %s\nZIP: %s\nDMG: %s\n' "$APP_PATH" "$ZIP_PATH" "$DMG_OUT"
