# NightStack – Changelog

## 0.13.0 – Smart Capture & Native Performance
- Pannello Pro non oscurante, controlli immediati in italiano, icone native; scena driver e diagnostica dei parametri.
- NV21 esplicito con conversione RGB diretta, cache raw e replay; copia JPEG solo per riferimento o benchmark.
- Ricampionamento JNI anche in SR, back-projection 2× in C++, fattori 1,25×/1,5×/2×/auto su cache; fallback Java e nativo.
- Arresto adattivo prudenziale, raster preferenziale, candidato MTB per HDR, protezione texture e curva Notte sperimentali.
- GPU riutilizza riferimento, tabelle e stato all'interno della tessera; resta readback per frame e fallback CPU.
- Non collaudati su Android: pannello, NV21, scene, GPU e ARM64; coda concorrente e pipeline GPU completa rimandate.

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
