#!/usr/bin/env bash
# Build a self-contained Intel macOS (x86_64) .app and .dmg for GCViewer.
# Requires an x86_64 JDK 25 with jlink/jpackage (set JAVA_HOME or edit below).
set -euo pipefail

PROJECT_DIR="$(cd "$(dirname "$0")/../.." && pwd)"
cd "$PROJECT_DIR"

JAVA_HOME="${GCVIEWER_JDK25:-/Users/saber-opensource/Library/Java/JavaVirtualMachines/graalvm-jdk-25.0.1+8.1/Contents/Home}"
export JAVA_HOME
export PATH="$JAVA_HOME/bin:$PATH"
JLINK="$JAVA_HOME/bin/jlink"
JPACKAGE="$JAVA_HOME/bin/jpackage"
APP_VERSION="1.37.0"
APP_NAME="GCViewer"
DIST_DIR="$PROJECT_DIR/dist"
BUILD_DIR="$PROJECT_DIR/target/macos-package"

if [ "$(uname -m)" != "x86_64" ]; then
    echo "ERROR: this script must run on an Intel (x86_64) Mac to produce an Intel runtime." >&2
    exit 1
fi
if ! file -b "$JAVA_HOME/bin/java" | grep -q x86_64; then
    echo "ERROR: JAVA_HOME JDK is not x86_64." >&2
    exit 1
fi

echo "==> Packaging jar (skipping tests; run 'mvn clean verify' first)"
mvn -q -o package -DskipTests

echo "==> Creating trimmed JDK 25 runtime"
rm -rf "$BUILD_DIR"
mkdir -p "$BUILD_DIR/input" "$BUILD_DIR/icons/$APP_NAME.iconset"
cp target/gcviewer-1.37-SNAPSHOT.jar "$BUILD_DIR/input/"
"$JLINK" \
    --add-modules java.base,java.desktop,java.logging,java.xml \
    --output "$BUILD_DIR/runtime" \
    --strip-debug --compress zip-6 --no-header-files --no-man-pages

echo "==> Creating application icon"
ICON_GIF="src/main/resources/images/gcviewericon.gif"
ICONSET="$BUILD_DIR/icons/$APP_NAME.iconset"
ICON_PNG="$BUILD_DIR/icons/icon-base.png"
sips -s format png "$ICON_GIF" --out "$ICON_PNG" >/dev/null
for size in 16 32 128 256 512; do
    sips -z "$size" "$size" "$ICON_PNG" --out "$ICONSET/icon_${size}x${size}.png" >/dev/null
    double=$((size * 2))
    sips -z "$double" "$double" "$ICON_PNG" --out "$ICONSET/icon_${size}x${size}@2x.png" >/dev/null
done
iconutil -c icns "$ICONSET" -o "$BUILD_DIR/icons/$APP_NAME.icns"

echo "==> Building $APP_NAME.app"
rm -rf "$DIST_DIR"
mkdir -p "$DIST_DIR"
"$JPACKAGE" --type app-image \
    --name "$APP_NAME" \
    --app-version "$APP_VERSION" \
    --input "$BUILD_DIR/input" \
    --main-jar gcviewer-1.37-SNAPSHOT.jar \
    --main-class com.tagtraum.perf.gcviewer.GCViewer \
    --runtime-image "$BUILD_DIR/runtime" \
    --dest "$DIST_DIR" \
    --icon "$BUILD_DIR/icons/$APP_NAME.icns" \
    --mac-package-name "$APP_NAME" \
    --mac-package-identifier com.tagtraum.perf.gcviewer \
    --java-options "-Dapple.laf.useScreenMenuBar=true"

echo "==> Ad-hoc signing"
codesign --force --deep --sign - "$DIST_DIR/$APP_NAME.app"

echo "==> Creating DMG"
hdiutil create -volname "$APP_NAME" -srcfolder "$DIST_DIR/$APP_NAME.app" \
    -ov -format UDZO "$DIST_DIR/$APP_NAME-$APP_VERSION-intel.dmg"

echo "==> Done"
ls -lh "$DIST_DIR"
