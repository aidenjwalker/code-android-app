#!/bin/bash
# Regenerates ui/theme's commonTest BleedFixtures.kt from the iOS Bleed engine, so the Kotlin port is
# held to what iOS returns for the same pixels. Needs Xcode (for swiftc) and a code-ios-app checkout.
#
#   ui/theme/scripts/bleed-fixtures/generate.sh [path to code-ios-app] [git ref]
#
# Defaults: ~/Developer/code-ios-app at handoff/12-light-mode, the first ref with the light page.
set -euo pipefail

IOS_REPO="${1:-$HOME/Developer/code-ios-app}"
IOS_REF="${2:-handoff/12-light-mode}"
HERE="$(cd "$(dirname "$0")" && pwd)"
OUT="$HERE/../../src/commonTest/kotlin/com/getcode/theme/bleed/BleedFixtures.kt"
WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT

ENGINE=FlipcashUI/Sources/FlipcashUI/Theme/Bleed
for file in OKLab BleedRGB BleedSettings BleedPalette BleedTextStyle BleedColorExtractor EasedStops; do
    git -C "$IOS_REPO" show "$IOS_REF:$ENGINE/$file.swift" > "$WORK/$file.swift"
done

# The extractor's UIImage entry point is iOS-only; the fixtures call extract(from: CGImage).
python3 -I - "$WORK/BleedColorExtractor.swift" <<'PY'
import sys
path = sys.argv[1]
source = open(path).read()
start = source.index("    /// The bleed color of `image`, extracted off the main actor.")
end = source.index("    /// The bleed color of the bottom strip of `image`.")
open(path, "w").write(source[:start].replace("import UIKit\n", "") + source[end:])
PY

cp "$HERE/main.swift" "$HERE/Shims.swift" "$WORK/"
DEVELOPER_DIR="${DEVELOPER_DIR:-/Applications/Xcode.app}" xcrun swiftc -O -swift-version 6 -o "$WORK/generate" "$WORK"/*.swift
"$WORK/generate" > "$OUT"
echo "Wrote $OUT"
