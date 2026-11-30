# Changelog NightStack

## 0.21.0 – Night Color Engine

- Tone mapping Notte adattato alla lunga esposizione, compressione cromatica progressiva e griglia bilaterale globale; ICC sRGB nel JPEG streaming e EXIF ColorSpace normalizzato.
- Metadati effettivi Camera2 nel motore; eliminata la compensazione doppia della rotazione sensore, risoluzione anteprima Camera2, tap/crop e retry AF.
- Benchmark Leggero, Standard e Completo; parti raffica indipendenti da meno di 100 MB con condivisione multipla e replay da parti.
- Ottimizzazioni conservative warp JNI e cache soglie rumore YUV. Replay A/C 12 MP e test JVM/JNI superati. APK Android, bug orientamento effettivo e prestazioni ARM da collaudare. Nessun nuovo kernel NEON esteso né AWB completo. VersionCode 22.

## 0.20.0 – Camera2 Native Capture

- Anteprima Camera2 persistente sperimentale con sessione SurfaceTexture + ImageReader; bootstrap Camera1, fallback e ritorno al percorso precedente se non compatibile. Metadati AF/AE freschi e regioni di misura conservate.
- Raffica automatica Notte YUV fino a 24 fotogrammi, vincolata da stabilità, luce, temperatura, coerenza e cache; registrazione per gruppi sullo stesso riferimento. Test regionale 24/24 accettati e peso 24.
- Due ancore brevi opzionali in benchmark, con richieste/risultati; non fuse, per futura calibrazione fotometrica. Nuova diagnostica anteprima/ancore. Nessun nuovo algoritmo Lucas-Kanade.
- Replay reale 12 MP di cinque frame identico byte per byte alla 0.19; suite JVM/JNI superata. VersionCode 21, API e firma invariate, zero dipendenze esterne. APK Android e collaudo telefono non eseguiti.

## 0.19.0 – Adaptive Spatial Fusion

- Sviluppo YUV frazionario direzionale sperimentale, due scale luma, stima locale del numero efficace di campioni e filtro congiunto Y/UV sul reticolo cromatico nativo. Accumulo e registrazione precedenti invariati.
- Nuovo interruttore nel Laboratorio, disattivato di default; ripristino impostazioni corretto per i due interruttori YUV. Report e replay compatibili con le versioni precedenti; fusione neutra preservata nelle fasi benchmark.
- Test sintetici per rumore, texture, contorni isoluminanti, valori costanti, cancellazione e percorso regionale; replay reale 12 MP a 128 MiB. Beneficio reale non netto: percorso opzionale.
- VersionCode 20, zero dipendenze esterne, Camera2/Camera1 invariati. APK Android e collaudo telefono non eseguiti.

## 0.18.0 – Native YUV Fusion Lab

- Percorso Notte Camera2 YUV diretto sperimentale, attivabile nel Laboratorio; percorso 0.17 predefinito. Registrazione su Y e warp JNI esistente, somme float separate Y e UV 4:2:0, MAD locale, gate direzionale di residui e confidenza, sviluppo frazionario condiviso.
- Giroscopio sincronizzato sulle finestre d'esposizione quando la timebase coincide; misura copertura e peso per frame; integrazione limitata ai campioni disponibili, nessun rigetto esclusivamente gyro.
- Replay NV21 su disco e ripristino pesi per frame; test stride, rotazione, rifiuto locale, 32-frame accumulatori e gyro. UI invariata salvo interruttore sperimentale nel Laboratorio; massimo 12 frame invariato.
- VersionCode 19; firma, applicationId e zero dipendenze esterne invariati. Nuova acquisizione, kernel anisotropi completi, esposizioni miste, anteprima Camera2 nativa e accelerazione NEON nuova rimandati. Compilazione Android e collaudo sul dispositivo non eseguiti.

## 0.17.0 – Camera2 Computational Engine

- Camera2 YUV preferenziale per la fotocamera principale, handoff esclusivo con anteprima Camera1, fallback singolo e diagnostica.
- Esposizione manuale adattiva Notte entro gli intervalli dichiarati, controllo metadati, AF/AWB preliminari e filtro distanza di fuoco, ISP HIGH_QUALITY / EDGE OFF se dichiarati.
- Precisione Notte Camera2: somme pesate int32 con campioni lineari 16 bit, denoise pre-tone e curva interpolata a virgola mobile; nessuna libreria nuova.
- Export NV21 diretto, metadati individuali e replay Camera2; nuovi test della policy, stride e precisione.
- VersionCode 18; applicationId e firma invariati. Limiti: nessuna anteprima Camera2 continua, HDR/SR Camera1, massimo 12 frame, niente nuova accelerazione NEON. Android build e test telefono ancora necessari.

## 0.16.0 – Night Engine Pro

- Nuovo sviluppo Notte condiviso RAM/cache: curva globale P50/P95, correzione tint limitata, denoise prima e dopo tone mapping, filtro cromatico a raggio 8, shrinkage luma locale, contrasto e sharpening adattivi.
- Stima empirica della varianza dei residui nelle tessere allineate; non è un modello RAW calibrato.
- Sblocco iniziale AE/AWB e stabilizzazione euristica dell’anteprima con timeout; rispetto dell’EV manuale, diagnostica AE ed EXIF.
- Test sintetici mirati alla curva, colore, geometria e regressione; replay delle due raffiche reali.
- UI Pareto invariata, nessuna nuova libreria, nessuna Camera2. VersionCode 17, firma e applicationId invariati.
- Rimangono da verificare esposizione su dispositivo, equivalenza qualitativa con GCam Go, prestazioni Android, fusione temporale ulteriormente adattiva e nuova accelerazione nativa.

## 0.15.0 – Pareto Edition

- Auto, Notte e HDR in primo piano; Dettaglio e Anti-rumore nel Laboratorio.
- Auto sceglie lo sviluppo e il profilo per sessione; frame Auto oppure 4/8/12 fissi.
- Resa Naturale, Equilibrata, Pulita e Manuale nel pannello Pro; preferenze manuali preservate.
- Impostazioni a categorie, controlli tecnici e benchmark nel Laboratorio; selettore frame coerente con le altre schermate.
- NV21 su cache legge i file direttamente, evitando raster RGB aggiuntivi.
- Report con modalità richiesta/effettiva e profilo. Test planner JVM; nessun cambiamento al kernel fotografico, nessun nuovo runtime.
- VersionCode 16; firma e applicationId invariati.

## 0.14.0 – Unified Camera Experience

- NV21: full/limited range con scelta automatica confrontata con JPEG Android, override manuale, range registrato nel report e nel replay; letture regionali dei file grezzi.
- Selettore unificato Foto/Rapida e risoluzione; verifica delle dimensioni realmente applicate. Nessun fallback silenzioso.
- Superfici secondarie a schermo intero con palette coerente: risoluzione, impostazioni (Foto/UI/Motore/Test), fotocamere, ultimo scatto, diagnostica e informazioni. Caratteristiche delle fotocamere memorizzate dopo apertura riuscita; nessuna classificazione ottica inventata.
- JNI v4: generazione coordinate + bicubica in un unico passaggio per la fusione standard; percorso SR precedente mantenuto. Test di parità integrato.
- SR: fino a sette regioni preliminari nei casi incerti, mantenendo la soglia di supporto e la verifica finale.
- GPU completamente persistente, coda fotografica, ulteriore protezione texture e SR nativa end-to-end non completate.
- VersionCode 15; package e firma invariati, Camera1 e zero dipendenze runtime esterne.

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
