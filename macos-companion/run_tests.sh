#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
MAC_DIR="$ROOT_DIR/macos-companion"
SDK="/Library/Developer/CommandLineTools/SDKs/MacOSX26.5.sdk"
if [ ! -d "$SDK" ]; then
  SDK="$(xcrun --sdk macosx --show-sdk-path)"
fi

mkdir -p "$MAC_DIR/.build/modules" "$MAC_DIR/.build/bin"

swiftc -sdk "$SDK" -target arm64-apple-macosx14.0 -O \
  -emit-module -emit-library \
  -Xlinker -install_name -Xlinker "@rpath/libNexoraCore.dylib" \
  -module-name NexoraCore \
  -emit-module-path "$MAC_DIR/.build/modules/NexoraCore.swiftmodule" \
  -o "$MAC_DIR/.build/bin/libNexoraCore.dylib" \
  "$MAC_DIR"/Sources/NexoraCore/*.swift

swiftc -sdk "$SDK" -target arm64-apple-macosx14.0 -O \
  -parse-as-library \
  -I "$MAC_DIR/.build/modules" \
  -L "$MAC_DIR/.build/bin" -lNexoraCore \
  -Xlinker -rpath -Xlinker "$MAC_DIR/.build/bin" \
  -o "$MAC_DIR/.build/bin/NexoraMacTestRunner" \
  "$MAC_DIR/Tests/RunTestsMain.swift"

"$MAC_DIR/.build/bin/NexoraMacTestRunner"
