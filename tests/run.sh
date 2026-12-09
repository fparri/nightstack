#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT
javac --release 17 -d "$TMP" app/src/main/java/it/nightstack/camera/{StabilizationPolicy,SelfTestMetrics,CaptureIntelligence,PortraitDevelop,FocusMetric,BenchmarkParts,PreviewGeometry,GyroWindow,Camera2Policy,YuvPacking,ParetoPolicy,SmartCapturePolicy,Fusion,NightDevelop,NoiseMap,ParallelBands,DirectionMap,LocalAlignment,AdaptiveDevelop,TextureDevelop,TemporalBands,FrequencyDevelop,ExposureGuide,MultiscaleExposure,MemoryBudget,ResolutionPolicy,CompareGeometry,CachePolicy,BenchmarkStages,CoverageGrid,FineTileAlignment,NativeRegistration,CubicSample,DecodedRasterSource,DiskSuperResolution,Nv21Source,YuvFusion,AdaptiveYuvDevelop,DiskFusion,StreamingJpeg,StreamingPng}.java tests/FusionTest.java tests/Engine2Test.java tests/Engine3Test.java tests/ResolutionCompareTest.java tests/DiskFusionTest.java tests/TextureTest.java tests/RegistrationTest.java tests/AdvancedEngineTest.java tests/NativeParityTest.java tests/SmartCaptureTest.java tests/WarpParityTest.java tests/ParetoPolicyTest.java tests/NightDevelopTest.java tests/Camera2PolicyTest.java tests/YuvPackingTest.java tests/YuvFusionTest.java tests/AdaptiveYuvDevelopTest.java tests/NightColorTest.java tests/ComputationalTest.java tests/Release23Test.java tests/Release100Test.java tests/ReleaseRC2Test.java tests/ReleaseRC3Test.java tests/HdrSpeedTest.java tools/ReplayBenchmark.java tests/ReplayIntegrityTest.java tests/ReleaseRC4Test.java tests/ReleaseRC5Test.java tests/HighResolutionTest.java tests/ReleaseRC6Test.java tests/ReleaseRC7Test.java tests/ReleaseRC8Test.java tests/ReleaseRC9Test.java tests/ReleaseRC10Test.java tests/ReleaseRC11Test.java tests/ReleaseRC112Test.java tests/ReleaseRC12ATest.java tests/ReleaseRC12BTest.java
java -cp "$TMP" FusionTest
java -Djava.awt.headless=true -cp "$TMP" Engine2Test "$@"
ONE=$(java -XX:ActiveProcessorCount=1 -cp "$TMP" Engine3Test)
FOUR=$(java -XX:ActiveProcessorCount=4 -cp "$TMP" Engine3Test)
[[ "$ONE" == "$FOUR" ]] || { echo "Parallel mismatch: $ONE / $FOUR" >&2; exit 1; }
echo "$ONE"
echo "PASS: identical output with 1 and 4 available processors"

java -cp "$TMP" ResolutionCompareTest
java -cp "$TMP" SmartCaptureTest
java -cp "$TMP" ParetoPolicyTest
java -cp "$TMP" Camera2PolicyTest
java -cp "$TMP" it.nightstack.camera.YuvPackingTest
java -Xmx128m -cp "$TMP" it.nightstack.camera.YuvFusionTest
java -Xmx128m -cp "$TMP" it.nightstack.camera.AdaptiveYuvDevelopTest
java -Xmx128m -cp "$TMP" NightDevelopTest
java -Xmx128m -cp "$TMP" it.nightstack.camera.NightColorTest
java -Xmx128m -cp "$TMP" it.nightstack.camera.ComputationalTest
java -Xmx128m -cp "$TMP" it.nightstack.camera.Release23Test
java -Xmx128m -cp "$TMP" it.nightstack.camera.Release100Test
java -Xmx128m -cp "$TMP" it.nightstack.camera.ReleaseRC2Test
java -Xmx128m -XX:ActiveProcessorCount=4 -cp "$TMP" it.nightstack.camera.ReleaseRC3Test
java -Xmx128m -XX:ActiveProcessorCount=1 -cp "$TMP" it.nightstack.camera.ReleaseRC3Test
java -Xmx128m -cp "$TMP" ReplayIntegrityTest
java -Xmx128m -cp "$TMP" it.nightstack.camera.ReleaseRC4Test
java -Xmx128m -cp "$TMP" it.nightstack.camera.ReleaseRC5Test
java -Xmx128m -XX:ActiveProcessorCount=4 -cp "$TMP" it.nightstack.camera.ReleaseRC6Test
java -Xmx128m -XX:ActiveProcessorCount=1 -cp "$TMP" it.nightstack.camera.ReleaseRC6Test
java -Xmx128m -cp "$TMP" it.nightstack.camera.ReleaseRC7Test
java -Xmx128m -cp "$TMP" it.nightstack.camera.ReleaseRC8Test
java -Xmx128m -cp "$TMP" it.nightstack.camera.ReleaseRC9Test
java -Xmx128m -cp "$TMP" it.nightstack.camera.ReleaseRC10Test
java -Xmx128m -cp "$TMP" it.nightstack.camera.ReleaseRC11Test
java -cp "$TMP" it.nightstack.camera.ReleaseRC112Test
java -cp "$TMP" it.nightstack.camera.ReleaseRC12ATest
java -cp "$TMP" it.nightstack.camera.ReleaseRC12BTest
java -Xmx48m -Djava.awt.headless=true -cp "$TMP" it.nightstack.camera.HighResolutionTest ${NIGHTSTACK_LARGE_TEST:-}

java -Xmx128m -Djava.awt.headless=true -cp "$TMP" TextureTest

java -Xmx128m -Djava.awt.headless=true -cp "$TMP" DiskFusionTest ${NIGHTSTACK_LARGE_TEST:-}

java -Xmx128m -Djava.awt.headless=true -cp "$TMP" RegistrationTest

java -Xmx128m -cp "$TMP" AdvancedEngineTest
if [[ "${NIGHTSTACK_NATIVE_TEST:-0}" == 1 ]]; then
  JHOME=$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")
  g++ -O3 -ffp-contract=off -std=c++17 -shared -fPIC -I"$JHOME/include" -I"$JHOME/include/linux" app/src/main/cpp/registration.cpp -o "$TMP/libnightstack_native.so"
  JAVA=$(java -Dnightstack.javaOnly=true -cp "$TMP" NativeParityTest)
  CPP=$(java -Djava.library.path="$TMP" -cp "$TMP" NativeParityTest native)
  [[ "$JAVA" == "$CPP" ]] || { echo "Native parity mismatch: $JAVA / $CPP" >&2; exit 1; }
  echo "PASS: native C++ registration parity ($CPP)"
  WJAVA=$(java -Xmx128m -Dnightstack.javaOnly=true -cp "$TMP" WarpParityTest)
  WCPP=$(java -Xmx128m -Djava.library.path="$TMP" -cp "$TMP" WarpParityTest native)
  [[ "$WJAVA" == "$WCPP" ]] || { echo "Native warp parity mismatch: $WJAVA / $WCPP" >&2; exit 1; }
  echo "PASS: complete native warp parity ($WCPP)"
  CJ=$(java -Dnightstack.javaOnly=true -cp "$TMP" it.nightstack.camera.ComputationalTest)
  CC=$(java -Djava.library.path="$TMP" -cp "$TMP" it.nightstack.camera.ComputationalTest)
  [[ "$CJ" == "$CC" ]] || { echo "Native night parity mismatch: $CJ / $CC"; exit 1; }
  echo "$CC (Java/C++ identical)"
  YJ=$(java -Dnightstack.javaOnly=true -cp "$TMP" it.nightstack.camera.Release23Test)
  YC=$(java -Djava.library.path="$TMP" -cp "$TMP" it.nightstack.camera.Release23Test)
  [[ "$YJ" == "$YC" ]] || { echo "Native YUV mismatch: $YJ / $YC" >&2; exit 1; }
  echo "$YC (Java/C++ identical)"
  HJ=$(java -Dnightstack.javaOnly=true -cp "$TMP" it.nightstack.camera.ReleaseRC2Test)
  HC=$(java -Djava.library.path="$TMP" -cp "$TMP" it.nightstack.camera.ReleaseRC2Test)
  [[ "$HJ" == "$HC" ]] || { echo "Native HDR mismatch: $HJ / $HC" >&2; exit 1; }
  echo "$HC (Java/C++ identical)"
  java -Xmx128m -Djava.library.path="$TMP" -cp "$TMP" it.nightstack.camera.HdrSpeedTest
fi
