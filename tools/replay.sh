#!/usr/bin/env bash
set -euo pipefail
ROOT=$(cd "$(dirname "$0")/.." && pwd)
TMP=$(mktemp -d); trap 'rm -rf "$TMP"' EXIT
javac --release 17 -d "$TMP" "$ROOT"/app/src/main/java/it/nightstack/camera/{Fusion,NightDevelop,NoiseMap,ParallelBands,DirectionMap,LocalAlignment,AdaptiveDevelop,TextureDevelop,TemporalBands,FrequencyDevelop,ExposureGuide,MultiscaleExposure,CompareGeometry,BenchmarkStages,CoverageGrid,FineTileAlignment,NativeRegistration,CubicSample,DiskSuperResolution,Nv21Source,YuvFusion,AdaptiveYuvDevelop,DiskFusion,StreamingJpeg,StreamingPng,PortraitDevelop}.java "$ROOT/tools/ReplayBenchmark.java"
if [[ "${NIGHTSTACK_NATIVE:-0}" == 1 ]]; then
  JHOME=$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")
  g++ -O3 -ffp-contract=off -std=c++17 -shared -fPIC -I"$JHOME/include" -I"$JHOME/include/linux" "$ROOT/app/src/main/cpp/registration.cpp" -o "$TMP/libnightstack_native.so"
fi
java -Djava.library.path="$TMP" -Xmx${NIGHTSTACK_REPLAY_HEAP:-1024m} -Djava.awt.headless=true -cp "$TMP" ReplayBenchmark "$@"
