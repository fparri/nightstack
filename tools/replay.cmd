@echo off
setlocal
if "%~2"=="" (
 echo Uso: replay.cmd "benchmark.zip" "cartella-risultato" [tile] [nitidezza] [rumore] [qualita] [no-sr^|5^|6^|8^|0] [FULL^|LIMITED] [bands^|no-bands]
 exit /b 2
)
set "SRC=%~dp0..\app\src\main\java\it\nightstack\camera"
set "TMPDIR=%TEMP%\NightStackReplay-%RANDOM%-%RANDOM%"
mkdir "%TMPDIR%" || exit /b 1
javac --release 17 -d "%TMPDIR%" "%SRC%\Fusion.java" "%SRC%\NightDevelop.java" "%SRC%\NoiseMap.java" "%SRC%\ParallelBands.java" "%SRC%\DirectionMap.java" "%SRC%\LocalAlignment.java" "%SRC%\AdaptiveDevelop.java" "%SRC%\TextureDevelop.java" "%SRC%\TemporalBands.java" "%SRC%\FrequencyDevelop.java" "%SRC%\ExposureGuide.java" "%SRC%\MultiscaleExposure.java" "%SRC%\CompareGeometry.java" "%SRC%\BenchmarkStages.java" "%SRC%\CoverageGrid.java" "%SRC%\FineTileAlignment.java" "%SRC%\NativeRegistration.java" "%SRC%\CubicSample.java" "%SRC%\DiskSuperResolution.java" "%SRC%\Nv21Source.java" "%SRC%\YuvFusion.java" "%SRC%\AdaptiveYuvDevelop.java" "%SRC%\DiskFusion.java" "%SRC%\StreamingJpeg.java" "%SRC%\StreamingPng.java" "%SRC%\PortraitDevelop.java" "%~dp0ReplayBenchmark.java"
if errorlevel 1 (rmdir /s /q "%TMPDIR%" & exit /b 1)
if not defined NIGHTSTACK_REPLAY_HEAP set "NIGHTSTACK_REPLAY_HEAP=1024m"
java -Xmx%NIGHTSTACK_REPLAY_HEAP% -Djava.awt.headless=true -cp "%TMPDIR%" ReplayBenchmark %*
set "RC=%ERRORLEVEL%"
rmdir /s /q "%TMPDIR%"
exit /b %RC%
