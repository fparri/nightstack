#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT
javac --release 17 -d "$TMP" app/src/main/java/it/nightstack/camera/{Fusion,NoiseMap,ParallelBands,DirectionMap,LocalAlignment,AdaptiveDevelop,TextureDevelop,ExposureGuide,MemoryBudget,ResolutionPolicy,CompareGeometry,CachePolicy,BenchmarkStages,CoverageGrid,FineTileAlignment,DiskFusion,StreamingJpeg}.java tests/FusionTest.java tests/Engine2Test.java tests/Engine3Test.java tests/ResolutionCompareTest.java tests/DiskFusionTest.java tests/TextureTest.java
java -cp "$TMP" FusionTest
java -Djava.awt.headless=true -cp "$TMP" Engine2Test "$@"
ONE=$(java -XX:ActiveProcessorCount=1 -cp "$TMP" Engine3Test)
FOUR=$(java -XX:ActiveProcessorCount=4 -cp "$TMP" Engine3Test)
[[ "$ONE" == "$FOUR" ]] || { echo "Parallel mismatch: $ONE / $FOUR" >&2; exit 1; }
echo "$ONE"
echo "PASS: identical output with 1 and 4 available processors"

java -cp "$TMP" ResolutionCompareTest

java -Xmx128m -Djava.awt.headless=true -cp "$TMP" TextureTest

java -Xmx128m -Djava.awt.headless=true -cp "$TMP" DiskFusionTest ${NIGHTSTACK_LARGE_TEST:-}
