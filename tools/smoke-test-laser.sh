#!/usr/bin/env sh
set -eu
cd "$(dirname "$0")/.."
OUTPUT=$(mktemp -d)
trap 'rm -rf "$OUTPUT"' EXIT
kotlinc tools/smoke/*.kt app/src/main/java/com/laserfachadas/vision/LaserDetector.kt \
    -include-runtime -d "$OUTPUT/laser-tests.jar"
java -jar "$OUTPUT/laser-tests.jar"
