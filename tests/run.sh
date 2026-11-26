#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT
javac --release 17 -d "$TMP" app/src/main/java/it/nightstack/camera/Fusion.java tests/FusionTest.java
java -cp "$TMP" FusionTest
