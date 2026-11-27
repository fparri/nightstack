# NightStack – Changelog

## 0.12.0 – Professional Camera
- Native vector icon toolbar, compact mode selector, circular shutter, Pro controls.
- Driver-declared ISO, EV, zoom, camera selection and focus; optional preview histogram, zebra, peaking, level and grid; last-photo thumbnail.
- Disable inapplicable SR and spatial denoise controls; native-resolution SR pilot even if global phase diversity is weak.
- Prefer raster cache, parallel native cubic resampling, ARM64 NEON (not yet tested on ARM) and separate alignment timing.

- Optional ISO/exposure-aware night gain; missing EXIF falls back to the standard curve.
- SR tile memory budget and detailed diagnostics.

## Earlier releases
- 0.11: modular settings/session, adaptive capture, native cubic resampling, SR early rejection.
- 0.10: JNI registration, experimental GPU accumulation, multiscale HDR and cache SR.
- 0.9: bicubic warp, confidence, replay and PNG benchmark.
- 0.8: texture development, benchmark burst export.
- 0.7: tiled cache fusion and streaming JPEG.
- 0.6: resolution selector and synchronized zoom comparison.
- 0.4–0.5: local alignment, adaptive denoise, parallel CPU and experimental GPU development.
