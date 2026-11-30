#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
MAC_DIR="$ROOT_DIR/macos-companion"
SDK="/Library/Developer/CommandLineTools/SDKs/MacOSX26.5.sdk"
if [ ! -d "$SDK" ]; then
  SDK="$(xcrun --sdk macosx --show-sdk-path)"
fi

APP_NAME="NEXORA Companion.app"
OUT_APP="$ROOT_DIR/dist/$APP_NAME"
BUILD_DIR="$MAC_DIR/.build"

mkdir -p "$BUILD_DIR/modules" "$BUILD_DIR/bin" "$ROOT_DIR/dist"
rm -rf "$OUT_APP"

mkdir -p \
  "$OUT_APP/Contents/MacOS" \
  "$OUT_APP/Contents/Frameworks" \
  "$OUT_APP/Contents/Resources/xinput-bridge"

echo "[1/4] Compiling NexoraCore..."
swiftc -sdk "$SDK" -target arm64-apple-macosx14.0 -O \
  -emit-module -emit-library \
  -Xlinker -install_name -Xlinker "@rpath/libNexoraCore.dylib" \
  -module-name NexoraCore \
  -emit-module-path "$BUILD_DIR/modules/NexoraCore.swiftmodule" \
  -o "$OUT_APP/Contents/Frameworks/libNexoraCore.dylib" \
  "$MAC_DIR"/Sources/NexoraCore/*.swift

echo "[2/4] Compiling NEXORA Companion SwiftUI executable..."
swiftc -sdk "$SDK" -target arm64-apple-macosx14.0 -O \
  -parse-as-library \
  -I "$BUILD_DIR/modules" \
  -L "$OUT_APP/Contents/Frameworks" -lNexoraCore \
  -Xlinker -rpath -Xlinker "@executable_path/../Frameworks" \
  -o "$OUT_APP/Contents/MacOS/NexoraCompanionApp" \
  "$MAC_DIR"/Sources/NexoraCompanionApp/*.swift

echo "[3/4] Bundling 64-bit CrossOver XInput Bridge DLLs & Info.plist..."
cp "$ROOT_DIR"/crossover-xinput-bridge/out/*.dll "$OUT_APP/Contents/Resources/xinput-bridge/"

cat > "$OUT_APP/Contents/Info.plist" << 'PLIST'
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0">
<dict>
    <key>CFBundleDevelopmentRegion</key>
    <string>en</string>
    <key>CFBundleDisplayName</key>
    <string>NEXORA Companion</string>
    <key>CFBundleExecutable</key>
    <string>NexoraCompanionApp</string>
    <key>CFBundleIdentifier</key>
    <string>com.nexora.companion.mac</string>
    <key>CFBundleInfoDictionaryVersion</key>
    <string>6.0</string>
    <key>CFBundleName</key>
    <string>NEXORA Companion</string>
    <key>CFBundlePackageType</key>
    <string>APPL</string>
    <key>CFBundleShortVersionString</key>
    <string>1.0.0</string>
    <key>CFBundleVersion</key>
    <string>1</string>
    <key>LSMinimumSystemVersion</key>
    <string>14.0</string>
    <key>NSHighResolutionCapable</key>
    <true/>
    <key>NSLocalNetworkUsageDescription</key>
    <string>NEXORA Companion listens on your local Wi-Fi network so your NEXORA Android controller can pair and send low-latency gamepad inputs.</string>
    <key>NSBonjourServices</key>
    <array>
        <string>_nexora._udp</string>
    </array>
</dict>
</plist>
PLIST

echo "[4/4] Ad-hoc signing NEXORA Companion.app..."
codesign --force --deep --sign - "$OUT_APP"
echo "Packaged: $OUT_APP"
