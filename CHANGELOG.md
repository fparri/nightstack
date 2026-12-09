# Changelog NightStack

## 1.0.0-rc12-b — Natural HDR

- VersionCode 39. Shoulder HDR globale adattiva con protezione mezzitoni; blend piramidale pesato su supporto, domanda della scena ed estremi. Bracketing manuale invariato, fallback senza bracket invariato.
- Diagnostica HDR e AE pubblica ampliata; stage 03 HDR dopo sharpening prima della piramide, nomi legacy conservati. Self-Test distingue baseline ISO/exposure fuori intervallo. Nessun bracketing AE automatico non provato.
- UI professionale: chiarita distinzione HDR adattivo/intensità; valori slider annunciabili, layout RC11.2 e preferenze conservati. Nessun nuovo controllo.
- Ricerca indipendente e replay reale, test e limiti in TEST_RESULTS.txt e docs/research/rc12-b-research.md.

## 1.0.0-rc12-a — Reliable Capture

- VersionCode 38. Finestra gyro 500 ms e nuova verifica dopo warmup; retry AF Notte a zero diottrie, sonda a esposizione dedicata e recupero driver dopo scansione inconclusiva. Gate pubblico AE condiviso e coppie Self-Test di assestamento. Diagnostica AF/AE/Edge. Nessuna modifica al motore di fusione o sviluppo.

## 1.0.0-rc11.2 — Hotfix layout

- VersionCode 37. Correzione del pannello comandi che riservava metà altezza anche senza contenuti; misurazione reale con cap scroll, mirino FIT e tre modalità principali + Altro senza scroll orizzontale. Scatto ancorato, testi scalabili, nessuna modifica al motore. Collaudo Android necessario.

## 1.0.0-rc11.1 — Hotfix build

- VersionCode 36. Gestione della CameraAccessException nei callback Extension; causa di cleanup preservata e chiusura tardiva registrata. Motore fotografico invariato. Build Android da verificare in CI.

## 1.0.0-rc11 – Adaptive Capture & Chroma

- VersionCode 35, layout adattivo con scatto fisso e Altro separato, classe 12 MP +5% e fallback Self-Test a risoluzioni inferiori, budget invariati.
- Self-Test OEM JPEG-only opt-in (standard, scene HDR, Extensions AUTOMATIC/HDR) e sonda AE manuale, report e JPEG originali, errori espliciti. Non ancora motore OEM ordinario.
- Telemetria giroscopica XYZ con copertura effettiva, rifiuto gap e integrazione scalare immutati; nessun warp inerziale automatico.
- CNR sperimentale Haar 2 livelli con quattro fasi e piramide guidata a due livelli, sostituzione del bilaterale nel solo sviluppo Notte YUV direzionale; default e storico replay invariati. Nuovi test numerici, tile, cancellazione e percorso effettivo.
- Audit Photon, fonti indipendenti, roadmap e master consolidati. Nessun nuovo Wiener temporale, predittore locale, BSS o backend GPU/coda: gate fisici aperti.

## 1.0.0-rc10 – Adaptive Camera Engine

- VersionCode 34; conservati identità, firma, default e policy AF. OIS pubblico opt-in e telemetria, inventario e diagnostica vendor estesi in sola lettura.
- Packing crominanza NV21 diretto, riuso buffer preview e riferimento YUV, snapshot AE fresco, trace Android; nuova metrica Laplaciano diagnostica.
- Laboratorio richiudibile, miniatura riferimento e terminazione Notte a gruppi opt-in; niente coda concorrente. Replay compatibile con array OIS; strumenti comparativi DEX e benchmark.
- Nessun nuovo Wiener, warp/accumulo unificato, o algoritmo HDR/Ritratto: gate evidenze aperti. Prove e limiti in TEST_RESULTS.txt e docs/research/rc10-research.md.

## 1.0.0-rc9 – Texture & Performance

- Accumulo RGB preallineato diretto, cache luma ref in accumulo/registrazione, bicubico C++ shortcut asse intero, scratch bande temporali; parità reale e sintetica. Nessun guadagno ARM dimostrato.
- Replay override bands/no-bands; prova reale vecchio input con effetto minimo/costo superiore: bande restano opt-in.
- Motion Metering sperimentale regionale e compensazione mediana, cap 60 ms; SR Automatica preflight delle tre scale sugli stessi campioni, gate finale invariato.
- Semantica titoli accessibili, label ISP chiarita, default/override e blocco AF RC8 conservati. Master prompt consolidato, UI professionale e standard aggiornati condivisi espliciti. VersionCode 33; marker Self-Test aggiunto al gate CI.
- Suite ordinaria PASS, estesa timeout, Android/HAL aperti.


## 1.0.0-rc8 – Adaptive Focus & ISP

- AF driver protetto per calibrazione non completa, stato per frame e fallback coerente, riuso/scansione manuali limitati; preferenza ON per nuove installazioni/reset.
- Edge adattiva opt-in Dettaglio senza SR su capacità MediaTek, coordinamento software condizionale; motion proxy Notte opt-in, nessuna modifica dei conteggi.
- Self-Test ripristino AF, flat residual proxy, inventario MediaTek indipendente dalla ROM.
- Ottimizzazioni esatte conversione regionale e luma riferimento, replay 12 MP identico; nessuna accelerazione ARM dichiarata. Master prompt consolidato; VersionCode 32.


## 1.0.0-rc7 – Camera Self-Test & Continuity

- Camera Self-Test opt-in: coppie JPEG/YUV stessa request e timestamp, fallback di configurazione, test ISP e confronto AF condizionale, metriche/PNG luma, ZIP locale. Nessuna scrittura vendor, default e kernel invariati.
- Master prompt versionato nella radice, controllo di coerenza in CI, fonti Android/Google Research e roadmap aggiornata. VersionCode 31.
- Replay reale RC6/RC7 byte-identico; diagnostica HAL e build Android ancora da collaudare. Consultare TEST_RESULTS.txt.

## 1.0.0-rc6 – Precision & Performance

- MediaTek: risultati in whitelist e diagnostica in sola lettura dei valori/tipi request High Quality YUV, remosaic e affini. Inventario calibrazione lente. Nessuna scrittura vendor e nessun nuovo formato non dichiarato.
- Confronti ISP MINIMAL e EDGE FAST/HIGH_QUALITY, default HQ/OFF invariato. Conservazione blocco AF AUTO sperimentale, due stati stazionari freschi, budget 600 ms, fallback RC5 e report.
- Warp C++: indici/pesi fine grid per asse precalcolati; accumulo RGB Java: cache invarianti rumore/direzione con limite heap e fallback. Replay reale 4 NV21 12 MP esatto. Accumulatore RGB C++ sperimentato e scartato.
- SR: maschera fasi e supporto pilot nel report/replay, nessun allentamento dei gate. VersionCode 30, aggiornamento nomi APK CI, identità/SDK/firma invariati.
- Android build, HAL e test qualità delle opzioni sperimentali ancora aperti. Si veda TEST_RESULTS.txt.

## 1.0.0-rc5 – Hardware & Capture Intelligence

- Inventario Camera2 in UI/benchmark; stream standard/Maximum Resolution, JPEG/RAW, Extensions, tag Samsung in sola lettura e metadati effettivi.
- Acquisizione YUV Maximum Resolution esclusiva in Dettaglio, selezione esplicita, sessione separata API 31+, cache e ritorno ad Auto al fallimento. Nessun JPEG OEM/RAW/Extensions acquisito in RC5.
- Miniature NV21 da righe, JPEG di riferimento >12 MP a bande, parità testata; range automatico FULL documentato senza calibrazione piattaforma per tali risoluzioni.
- Laboratorio: riuso AF, anti-flicker manuale, esposizione Notte sensibile ai volti, confronto denoise ISP, worker I/O separato; OFF di default. Anti-banding AE AUTO supportato richiesto; termica limita lavoro opzionale, progressi da frame reali.
- VersionCode 29, identità/firma/SDK invariati. Nessun codice proprietario; algoritmi di sviluppo fotografico e modalità originali conservati. Validazione Android/48 MP sul telefono ancora aperta.

## 1.0.0-rc4 – Reliability & Replay

- AF computazionale: budget condiviso 8,5 s per attese software, 1,5 s riservati alla conferma; polling limitato al residuo, timeout e durata nel report, ripristino trigger su esito negativo. Non limite fisico della HAL.
- Replay: rifiuto duplicati, manifest richiesto per multipart dichiarato, calibrazione legacy verificata e policy HDR da report; compatibilità legacy senza manifest.
- GitHub Actions: lint precede firma e caricamento APK. VersionCode 28; identità, firma, Camera2 esclusiva, zero-libs e algoritmi fotografici invariati.
- Test e limiti in TEST_RESULTS.txt; collaudo Android e replay reale ancora necessari.

## 1.0.0-rc3 – Performance & Refinement

- Piramide HDR: cache luminanza e indici, bande parallele per costruzione/accumulo. Stesse regole e aritmetica RC2. Kernel HDR scalare ancora sperimentale, OFF di default: non accelerato nei microbenchmark desktop.
- Filtri texture condivisi: bande su snapshot immutabile della tessera, pesi spaziali precalcolati; parità esatta.
- Registrazione nativa: interrompe soltanto candidati il cui costo non può migliorare il minimo corrente; evita centro già valutato. Riutilizza buffer warp fra i frame della stessa tessera, anche YUV. Accumulo YUV a due bande C++ con barriera tra Y e UV. Non ancora un unico kernel warp+accumulo.
- AF computazionale disponibile anche in altre modalità se stabile, con fuoco non confermato e controllo manuale supportato; Fast Auto escluso. Esposizione di prova separata da AE/bracketing definitivo.
- Ritratto: prior testa più stretto, riduzione influenza del busto sopra le spalle e fusione conservativa con maschera RC2 nella parte inferiore; maschera ancora classica. Non risolve tutti i contorni o la segmentazione semantica.
- Politica Notte: 8 frame automatici in fascia moderata con proxy SNR elevato, mantenute raffiche manuali e scene molto scure. HDR mantiene ridondanza 6/9. Auto HDR usa budget memoria HDR; diagnostica separa costo aggiunta piramide e tempo esportazione ZIP principale prima del report, tempo esportazione complessivo in riepilogo.
- VersionCode 27, applicationId e firma invariati. Camera2 esclusiva, zero libs, nessun nuovo controllo obbligatorio. Collaudo Android ancora necessario.

## 1.0.0-rc2 – Performance & Quality

- Correzione candidata anteprima frontale: stream preferenziale 4:3, fit uniforme, refresh trasformazione, crop del punto Ritratto e diagnostica view. Da verificare su entrambi gli ID anteriori.
- Fast Auto prudente (due frame, nessun denoise/sharpening spaziale con luce/segnale elevati); Auto HDR rileva alte luci localizzate. Bracket adattivo −2 EV da 5% alte luci.
- Motore Notte Automatico (YUV se coerente, altrimenti RGB), override RGB/YUV nel Laboratorio. Migrazione predefinita ad Automatico; opzione direzionale resta sperimentale.
- Accumulo HDR preallineato C++ scalare sperimentale, OFF di default su Android (microbenchmark desktop più lento di Java), parità con Java; LUT peso piramide, warp preliminare luminanza C++ e cache coordinate direzionali, fallback Java. Non ancora warp+accumulo unificati o NEON HDR integrale.
- AF multiscala con penalità rumore, finestra per nuove posizioni 8,5 s; incertezza mantenuta nel report. Ritratto testa/busto, sfondo più deciso, radius più ampio e face assist anche dopo tap compatibile; tempo dedicato. No segmentazione semantica.
- Denoise adattivo al rumore residuo nei percorsi DENOISE, recupero texture Dettaglio, fattore SR auto quando abilitato. Omissione fase 03 duplicata per denoise zero nei percorsi non-Notte.
- Test e limiti in TEST_RESULTS.txt. VersionCode 26, applicationId e firma invariati. Collo di bottiglia Android, geometria frontale, AF e qualità Ritratto da ricollaudare; RC2 non è ancora stabile.

## 1.0.0-rc1 – Unified Computational Camera

- Ritratto con matte classico guidato da contorni RGB, semi geometrici, raffinamento locale, apertura circolare normalizzata con peso di sfondo e composizione edge-aware. No profondità o modelli esterni.
- Auto HDR selettivo, raffiche automatiche ridotte in luce buona e Ritratto, stima proxy SNR sull’anteprima per i profili non manuali compatibili. Controlli manuali preservati.
- Limite Notte con movimento anche se è impostato 400 ms, verifica delle tre esposizioni HDR dopo scarti e retry AE se mancano livelli.
- Ottimizzazioni esatte TextureDevelop / NoiseMap, mantenuto accumulo C++ e warp JNI. Replay test C identico a 0.23.
- Diagnostica riducibile a Leggero in caso di budget, originale opzionale non blocca il JPEG, checksum verificati nel replay. Rimosso selettore modalità duplicato nel Laboratorio.
- VersionCode 25, Camera2 esclusiva, applicationId e firma invariati. Suite desktop JVM/JNI riuscita. APK e collaudo dispositivo mancanti: release candidate, non stabile. Restano limitati il ritratto semantico, la fusione esposizioni miste Notte e la vettorizzazione/unificazione completa dei kernel.

## 0.23.0 – Camera2 Unified / Portrait

- Acquisizione Camera2 esclusiva, inventario dinamico dei sensori YUV, anteprima persistente con ripiego su anteprima/acquisizione Camera2 separate. Rimossi bootstrap, chiamate e pannelli Camera1. Zoom/crop, EV, orientamento, AF e diagnostica Camera2. Menu driver legacy rimossi; non sostituiti tutti i controlli manuali.
- Auto, Notte, HDR e Ritratto in evidenza; Dettaglio (SR opzionale) e Anti-rumore in Altro. Risoluzione unica YUV. HDR manuale a tre esposizioni se supportato, sviluppo da esposizione automatica altrimenti; metadati verificati. Ripristino sessione e recupero raffica parziale coerente, altrimenti retry Camera2.
- Ritratto sperimentale: sfocatura graduata su maschera geometrica guidata dal rilevatore volti Android, dal tocco o dal centro. Intensità 0–100; niente modello semantico, profondità o bokeh ottico. Replay usa parametri della maschera esportati nel report.
- Accumulo YUV in C++17 con fallback Java e riuso buffer; primo uso NEON per azzeramento scratch ARM64, non kernel completamente vettorizzato. Warp ancora separato. Report prestazionali e checksum SHA-256 per i file nelle parti benchmark. Replay 8 YUV 12 MP: risultato Java/C++ identico; tempi singoli desktop 60,03/52,61 s. Test sintetici per tutte le modalità.
- VersionCode 24, applicationId e firma invariati. Zero librerie runtime esterne. APK Android non compilato in questo ambiente; migrazione Camera2, HDR, Ritratto, lifecycle e NEON da collaudare sul telefono. Nessun nuovo algoritmo semantico, fusione esposizioni miste Notte, porting filtro direzionale o unificazione warp/accumulo.

## 0.22.0 – Computational Intelligence

- Curva Notte adattiva alla neutralità cromatica, headroom RGB e mediana oltre all'esposizione; conservata compressione gamut 0.21. Denoise finale e nitidezza adattivi, zero nitidezza rispettato.
- Fallback AF computazionale con campionamento Y, confronto a parità di esposizione, verifica metadati, selezione prudente della distanza, diagnostica `focusProbes`; solo Notte stabile e controllo manuale dichiarato. Nessun cambiamento alla geometria anteprima.
- Filtro pre-tone in C++17 con NEON ARM64 nella conversione frazionaria e due bande per tessere grandi; fallback Java. Replay C 12 MP identico alla 0.21. Test sintetici scena/fuoco/parità; prova sviluppo ventilatore da PNG neutro, non raffica integrale. APK e comportamento lente sul dispositivo non collaudati. VersionCode 23.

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
