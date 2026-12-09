# NightStack 1.0.0-rc12-b — Natural HDR

Fotografia computazionale Android offline, Camera2 esclusiva, nessuna libreria runtime esterna. Java 17 / C++17 / JNI, API 29+; compile/target 36. Candidata alla 1.0, non release stabile certificata. Mantiene applicationId e firma delle versioni precedenti.


RC12-B (VersionCode 39): sviluppo HDR naturale con curva adattiva, protezione dei mezzitoni e contributo piramidale selettivo. Usa gli stessi controlli: Intensità HDR regola la resa; HDR adattivo modifica le esposizioni. Diagnostica pubblica AE/FPS, stage HDR e motivo AE Self-Test. UI nativa e accessibile, nessuna nuova dipendenza. Android da compilare e collaudare.

RC12-A (VersionCode 38): revisione mirata di AF, stabilità giroscopica e diagnostica AE/Edge. Motore fotografico invariato; build e collaudo Android necessari.

Hotfix RC11.2: pannello comandi misurato sul contenuto effettivo, nessuna metà-schermo riservata; Auto/Notte/HDR/Altro senza scroll orizzontale, mirino FIT e scatto fisso. Conserva la correzione callback Camera2 Extensions RC11.1. Build Android da confermare in CI.

## RC11: Adaptive Capture & Chroma

- RC11.2 VersionCode 37; classe automatica 12 MP con limite 12.600.000 px (4080×3072 ammesso se cache e capacità lo consentono). Self-Test: tentativi distinti classe 12,6/8,4/2,1 MP e report; risoluzioni esplicite immutate.
- UI: area utile dopo inset/top bar; pannello wrap_content con limite di scroll misurato e scatto fisso. Auto/Notte/HDR/Altro; Dettaglio, Anti-rumore e Ritratto dal menu. Anteprima FIT con proporzioni preservate. Collaudo fisico G14 e accessibilità necessario.
- Informazioni fotocamera → Camera Self-Test → casella «JPEG OEM / HDR / Extensions + AE manuale (prova)»: salva JPEG originali in `oem/` nel ZIP, risultati e rifiuti in `oemJpeg`; sessioni JPEG-only senza preview/warmup, API31+ per Extensions; nessun passaggio automatico alla modalità OEM durante gli scatti ordinari. AE manuale a ISO baseline e tempo baseline/mezzo (≤100 ms), chiavi pubbliche e AE OFF dichiarati (RC12-A: MANUAL_SENSOR non obbligatoria), `manualExposureMatches` confronta metadati con tolleranza preesistente. Test non equivale a qualità controllata o certificazione OEM.
- Giroscopio XYZ integrato trapezoidalmente su intervalli coperti (radianti, assi dispositivo), `gyroVectorCoverage` e `gyroIntegratedRadDevice` nel benchmark; peso scalare preesistente immutato. Nessuna predizione geometrica/rotazione SO(3) o OIS compensata.
- Laboratorio → Notte → Sviluppo YUV direzionale (opt-in) → Denoise cromatico: Bilaterale (default storico), Haar 2 livelli (quattro fasi), Piramide 2 livelli (due bande guidate). I candidati sostituiscono il filtro cromatico interno, non si sommano ad esso. Le componenti di sviluppo successive sono immutate; CNR sulla griglia 4:2:0, guardia contorni Y/UV, bypass a intensità zero. Le nuove opzioni valgono esclusivamente per Notte YUV coerente; in RGB o con spatial OFF il metodo effettivo è 0. `chromaMethodRequested` / `chromaMethod` nel report; replay riproduce il metodo quando spatial è effettivo, argomento 10 (0/1/2) opzionale dopo bands/no-bands.
- Fonte comparativa Photon 1.29.3 e audit firmware consolidati; nessun codice esterno, modelli o blob importati. Verifiche e limiti in TEST_RESULTS.txt, `docs/research/rc11-research.md` e master prompt. Nessuna promessa di qualità/velocità ARM o APK compilato in questa consegna.

## RC10: Adaptive Camera Engine

- VersionCode 34. OIS sperimentale Driver (default)/ON/OFF e telemetria nei benchmark, diagnostica UNISOC/Samsung in sola lettura, AF RC9 protetto.
- Packing NV21 diretto, riuso buffer preview e luma di riferimento, snapshot AE fresco, trace acquisizione/elaborazione. Nessuna accelerazione ARM dimostrata.
- Laboratorio raggruppato; miniatura provvisoria del riferimento e «Termina e salva» Notte opt-in, gruppi validati, nessuna elaborazione simultanea. Verificare su telefono.
- Toolkit 0.2 con confronto degli indici; confronto report benchmark con `python3 tools/compare_benchmarks.py --help`. Ricerca, prove e limiti in `docs/research/rc10-research.md`, `TEST_RESULTS.txt` e master prompt. Build/lint/firma e collaudo Android ancora aperti.

## RC9: Texture & Performance (storico)

- Principi permanenti: zero-libs, KISS, Pareto, UI professionale/accessibile, standard aggiornati, condivisi e consolidati quando compatibili. Semantica heading per le schermate native e impostazioni; verificare TalkBack, font, contrasto e touch 48dp su dispositivo. Nessun redesign o nuova dipendenza.
- Dettaglio: l'opzione Nitidezza ISP → Adattiva · Dettaglio (compatibile) mantiene la policy RC8 e i default/override. RC8 stock conferma 8/8 AF bloccato/lente stabile, recupero AF A/B/A, vantaggio locale FAST; default universale non modificato. 
- Ottimizzazioni esatte: righe preallineate lette in-place, luma ref riusata in registrazione e accumulo, bicubico JNI asse intero, scratch luma bande temporali. Replay reale 12 MP identico; tempi desktop variabili, no guadagno ARM dichiarato. Fusione multifrequenza ancora OFF default: beneficio minimo sul vecchio replay, maggiore costo. Per confronto desktop aggiungere `bands` o `no-bands` dopo `FULL|LIMITED` al comando replay.
- Notte · limita mosso da anteprima (prova): proxy mediano e griglia 4×3, rileva moto apparente localizzato, cap 60 ms come prima, nessun cambio dei conteggi. OFF default.
- SR Automatica valuta le tre griglie sui medesimi campioni pilota; può ammettere 1,25×/1,5× quando 2× non sostenuto, sempre con gate fasi/copertura finale e fallback nativo. Fattori espliciti invariati. Diagnostica `srPilotSupport15`, `srPilotSupport125`, `srPilotSelectedQuarter`.
- Suite JVM/JNI ordinaria PASS, replay NV21 reale identico RC8, suite estesa timeout (JPEG sintetico 48 MP completato). Nessun APK firmato o build/lint Android in questo ambiente. Master prompt corrente autosufficiente, storico nei documenti dedicati. VersionCode 33.

## RC8: Adaptive Focus & ISP (storico)

- Blocco AF driver preferito: sui dispositivi non completamente calibrati è protetto anche con preferenza OFF, nessun handoff automatico a distanza manuale, né scansione/riuso manuale. Verifica metadati prima e durante raffica; scarto contraddittori solo se sufficienti confermati e non HDR, altrimenti nota di compatibilità. Default preferenza ON per nuove installazioni/reset; valori salvati preservati.
- Laboratorio → Nitidezza ISP → Adattiva · prova Dettaglio (opt-in): FAST se Dettaglio senza SR, vendor MediaTek dichiarati, calibrazione non completa e modalità supportata; altrimenti OFF se disponibile. Riduce sharpening software del 30% solo con FAST confermato su tutti i frame e profilo non Manuale. HQ denoise e edge OFF rimangono default, gli override precedenti invariati. Validato in due raffiche RC8 stock, non universalmente.
- Laboratorio → Notte · limita mosso da anteprima (prova), OFF. Due preview a breve distanza, proxy differenza luma compensata, cap 60 ms in Notte manuale se movimento apparente elevato. Non separa moto soggetto/telefono/luce, non modifica numero frame.
- Self-Test: verifica AF dopo ripristino automatico, indicatore residuo locale, capability hint MediaTek indipendente da Build.MODEL. Nessuna scrittura vendor; nessun remosaic attivo.
- Ottimizzazioni esatte NV21 regionale e riuso luma riferimento nello sviluppo in frequenza; nessun nuovo algoritmo di fusione o SR. Replay reale 4 NV21 12 MP identico RC7. Prestazioni ARM e qualità nuova acquisizione da misurare.
- Master prompt consolidato e autosufficiente, non append-only. VersionCode 32.

## RC7: Camera Self-Test & Continuity (storico)

- Nuova diagnostica volontaria: Impostazioni → Informazioni fotocamera → Camera Self-Test · ISP e YUV/JPEG. Inquadrare scritte e texture al centro prima di aprirla, appoggiare il telefono e mantenere luce/distanza. Avvia e salva ZIP: sessione isolata con anteprima sospesa, coppie YUV/JPEG associate per timestamp, risoluzione comune fino a 12 MP; fallback di configurazione fino a 2,1 MP. Test NR ed EDGE dichiarati, baseline ripetuta, AE/AWB lock se disponibili, metadati e ritagli luma fino a 512². Confronto condizionale AF bloccato vs AF OFF stessa distanza dopo verifica dei metadati. ZIP in Download/NightStack con report e PNG dei ritagli, non benchmark Completo o JPEG integrali. Condivisione volontaria. Chiudi / annulla, pausa e temperatura severa interrompono il test. Nessuna preferenza modificata.
- Ispirazione Camera ITS e documentazione stream Camera2: non certificazione ITS, non MTF, non misure di colore, nessun allineamento automatico dei ritagli. La combinazione YUV/JPEG può modificare il percorso ISP; non garantita a 12 MP su LIMITED. Report distingue requested/effective, FULL/LIMITED, confronto espositivo e assestamento; i risultati richiedono scena statica. Nessuna scrittura vendor o attivazione 48 MP.
- `MASTER_PROMPT.md` è ora parte del sorgente e viene aggiornato ad ogni release. `tools/check_release.py` controlla la coerenza delle versioni in CI. I riferimenti scientifici e le priorità sono nel master; non duplicare lo storico.
- Motori e default fotografici RC6 invariati. Nessun nuovo algoritmo motion metering, fusione in frequenza, matte o SR; il collaudo Self-Test serve a isolare i problemi prima di cambiare algoritmo. VersionCode 31; Android/HAL non verificati in questa consegna.

## RC6: precisione e prestazioni (baseline storica)

Sviluppata a partire dalla RC5 e dal benchmark reale Completo `NightStack_BENCHMARK_20261206_220905_245.zip` + `_part01.zip` (Samsung SM-A326B, Dettaglio, quattro NV21 4000×3000, ISO 750, 40 ms, zoom 1×, HQ, SR OFF). Tutti gli otto file della parte sono verificati via SHA-256. Samsung Camera 12 MP mostra scritte più nitide a esposizione simile, anche rispetto al riferimento NightStack; non è provato se la causa sia fuoco fisico, ISP o entrambe.

- **Prestazioni:** precomputo delle coordinate della griglia fine nel warp C++ (aritmetica invariata); cache regionale opzionale automatica dei valori di rumore e direzione invarianti fra frame (Java, limite 600.000 pixel, due float/pixel, verifica heap con 32 MiB residui, fallback senza cache). Nessuna nuova libreria, nessun porting RGB forzato. Il tentativo di accumulatore RGB C++ è stato scartato: più lento nell'esecuzione di prova e differenze numeriche, codice escluso. Il replay reale RC5/RC6 è byte-identico, anche rispetto ai pixel decodificati del JPEG Android; singole prove desktop 8,42 / 7,75 s, non stima ARM. `diskTiming.accumulatorCacheTiles` registra l'effettivo uso. I kernel di sviluppo, le soglie di movimento, Night Color Engine e Ritratto non cambiano.
- **Autofocus:** Laboratorio → Conserva blocco AF del driver · prova (OFF di default). Se AF AUTO già FOCUSED_LOCKED, due risultati freschi e stazionari entro un budget software di 600 ms, conserva AF AUTO/IDLE invece del passaggio a manuale AF OFF. In mancanza di conferma resta il percorso RC5; se la HAL non mantiene lo stato durante la raffica, il report lo esplicita, mantenendo la selezione per coerenza. Non è conferma ottica del fuoco. Provarlo separatamente dal riuso AF continuo, con blocca fuoco ON. `preserveAfRequested`, `focusSettleNote`, `focusSettleMs` e stati AF/lente per frame documentano il percorso. `focusCalibration` aggiunto all'inventario.
- **ISP:** Laboratorio → Denoise ISP aggiunge MINIMAL dopo le tre scelte precedenti, indici preferenze 0/1/2 preservati. Nuova Nitidezza ISP OFF (baseline) / FAST / HIGH_QUALITY. Le richieste sono subordinate a modalità e chiavi dichiarate; i valori effettivi nei frame possono differire. Nessuna modifica al default. Confronti A/B su stessa scena, una sola variabile alla volta; non duplicare lo sharpening inutilmente.
- **MediaTek:** whitelist dei risultati numerici/piccole serie (guadagni, luminosità, movimento, WB, HDR, MFNR, ZSL, single YUV NR e altri); Samsung mantenuto. `vendorRequestDefaults` nei benchmark registra tipo runtime e valore scalare della richiesta still effettivamente costruita, prima della raffica, per High Quality YUV, remosaic e pochi tag affini dichiarati o presenti; assenza/null/errore espliciti. Nessuna scrittura vendor, reflection, firma di sistema o libreria OEM. I nomi delle chiavi non dimostrano semantica, valori legali o accesso a nuovi stream. Sullo SM-A326B, inventario disponibile: massimo Camera2 YUV/JPEG 4000×3000 per ID 0, nessun RAW o Maximum Resolution/Extensions dichiarato. I 48 MP Samsung non sono ancora accessibili in NightStack. I nuovi metadati non influenzano gli algoritmi.
- **SR:** report/replay espongono maschera delle fasi globali (bit per quadrante di fase frazionaria) e supporto dei singoli pilot. Soglie invariate; scelta Automatica già disponibile, nessuna forzatura 2×, nessun upscale spacciato per risoluzione nativa. Il precedente test 8 frame ha respinto SR (3/7 pilot validi). Per il confronto usare Dettaglio, SR realmente applicata, luce sufficiente e cache.

Le prove complete su HAL e sul dispositivo, High Quality YUV/remosaic attivi, confronto diretto JPEG/YUV del driver, nuova ricostruzione delle texture, ulteriore fusione nativa/NEON, miglioramenti della SR, Ritratto e tutte le altre idee della roadmap restano aperte. Non sono state introdotte modifiche rischiose in assenza di misure. VersionCode 30; identità, firma, target/min SDK e configurazione CI preservati.

## RC5: hardware e acquisizione (baseline storica)

La RC5 mantiene Camera2 pubblica e il motore fotografico indipendente, con priorità alla portabilità (Android 10/API 29+, dispositivo con Camera2 YUV utilizzabile). Il riconoscimento del Galaxy A32 5G (famiglia SM-A326) è informativo: non concede privilegi né forza parametri. Tutte le decisioni si basano sulle capacità effettivamente dichiarate dal driver.

- Impostazioni → Informazioni fotocamera → Rileva e copia inventario: JSON di tutti gli ID pubblici, ID fisici dichiarati, modalità AF/ISP/antibanding/volti, range esposizione/ISO, stream YUV/JPEG/RAW standard e Maximum Resolution, tempi minimi/stall, estensioni OEM (API 31+) e nomi dei vendor tag accessibili. Il benchmark include l'inventario della fotocamera attiva e i valori numerici di una whitelist di tag Samsung restituiti dal driver, in sola lettura. Non contiene nuovi permessi Internet o accessi a servizi remoti. Rivedere i dati prima di condividerli.
- Risoluzione: le dimensioni YUV Maximum Resolution esclusive sono visibili se capability ULTRA_HIGH_RESOLUTION_SENSOR, chiave SENSOR_PIXEL_MODE e mappa max sono esposte. Si selezionano manualmente, solo in Dettaglio a zoom 1×; sessione separata e SENSOR_PIXEL_MODE_MAXIMUM_RESOLUTION, controllo dimensioni e metadati restituiti, cache obbligatoria. Se rifiutate, scatto fallito esplicito e selezione Auto per il successivo, non JPEG a risoluzione inferiore spacciato per 48 MP. Nessuna garanzia che SM-A326 esponga i 48 MP o che un buffer di grandi dimensioni contenga dettaglio nativo. JPEG/RAW e Camera2 Extensions sono inventariati, non usati come backend.
- Le miniature NV21 file-backed usano due righe, con parità esatta dei campioni rispetto al vecchio buffer intero. Sopra 12 MP il JPEG di riferimento viene codificato a bande, non passando un NV21 intero al convertitore Android. Per questi frame il range automatico usa FULL con nota esplicita, senza la vecchia calibrazione da JPEG Android; l'override FULL/LIMITED rimane disponibile. Il JPEG di confronto può differire dalla vecchia conversione Android; i kernel di fusione non cambiano. SR non si somma alla modalità massima esclusiva.
- Laboratorio: riuso AF continuo confermato (due risultati freschi, lente stazionaria e distanza coerente; escluso Fast Auto); anti-sfarfallio manuale 50/60 Hz se il sensore lo dichiara, con limite tempo e ISO e conservazione EV; esposizione Notte limitata a 80 ms in presenza di volti hardware, se controllabile; confronto denoise ISP HQ/FAST/OFF; worker YUV separato (coda ImageReader già limitata, associazione per timestamp e barriera). Tutti questi esperimenti sono OFF di default. La lista delle risoluzioni massime è ON per default ma non cambia automaticamente il formato di cattura. L'anti-banding AE AUTO viene richiesto se dichiarato; non equivale a deflicker dopo la fusione.
- Protezione termica: a stato SEVERE o superiore non avvia GPU opzionale/ancore diagnostiche; a CRITICAL blocca nuovi scatti. Nessuna riduzione della qualità JPEG o delle raffiche manuali. Progresso acquisizione basato sui frame associati a metadati, non su ETA inventate. Report: warmupSeconds, yuvPackWriteSeconds (somma packing+scrittura, può sovrapporsi al burst), yuvWrites, separateIoUsed, frequenza rilevata, policy e modalità ISP effettiva per frame.

Non sono introdotti nuovi kernel Samsung o ArcSoft. Tone mapping sensibile ai volti, nuovo matte, fusione progressiva, JPEG/RAW/Extensions OEM, anti-flicker post-fusione, terminazione volontaria della raffica, risoluzione automatica >12 MP e anteprima provvisoria rimangono da validare/progettare dopo i report reali. Non tutti i filoni dello studio Samsung sono implementati; nessun vantaggio fotografico sul telefono è per ora dimostrato.

## Uso

- Auto: scelta adattiva fra sviluppo neutro, HDR, Notte e Anti-rumore. In luce buona, con segnale elevato e senza clipping significativo, Fast Auto può acquisire due fotogrammi e omettere il denoise e lo sharpening spaziali; le raffiche fisse rimangono invariate.
- Notte: esposizione manuale adattiva se rispettata dal driver; sviluppo 0.22, YUV diretto preferenziale se esposizioni coerenti, RGB ad alta precisione come alternativa. AF computazionale conservato.
- HDR: acquisizione a tre livelli di esposizione manuale quando disponibili. Se il driver non permette il bracketing si sviluppa una raffica automatica, senza promettere recupero di alte luci già sature.
- Ritratto: fusione anti-rumore, matte geometrico raffinato mediante distanze geodetiche RGB e sfocatura circolare dello sfondo normalizzata sulla copertura. Toccare il soggetto prima dello scatto oppure lasciare al rilevatore volti Android la scelta della zona. In assenza di volto usa il centro. Impostazioni → Fotografia → Sfocatura Ritratto (0–100, default 55). È un effetto guidato da geometria e contorni, non segmentazione semantica o stima della profondità. Capelli, profili e più persone possono risultare sfocati erroneamente. Zero disattiva l'effetto. Originale opzionale = fotogramma di riferimento, non la fusione priva di bokeh.
- Altro → Dettaglio (super-risoluzione opzionale) / Anti-rumore. Le modalità precedenti sono conservate, ora tutte su Camera2.

Selezione fotocamera e risoluzione tra gli ID e le dimensioni YUV dichiarati; modalità automatica sceglie in base a risoluzione e cache. La vecchia modalità di acquisizione Rapida è sostituita da risoluzioni YUV inferiori. Controlli fotografici: EV; zoom digitale e tap-to-focus. I menu scena/ISO/AF proprietari legacy non sono stati trasferiti integralmente. Le guide di anteprima sono nelle impostazioni. Camera2 persistente è il percorso ordinario; se la sessione non è compatibile, anteprima e acquisizione Camera2 separate. Non esiste fallback Camera1. È necessario un driver Camera2 con uscita YUV utilizzabile.

## Motore, diagnostica e limiti

Cache regionale automatica; accumulatori YUV C++ con fallback Java, due bande native e scratch warp riutilizzato. La vettorizzazione NEON dell’accumulatore rimane limitata. Non ancora unificazione warp/accumulo, né piena vettorizzazione. Laboratorio → Motore Notte: Automatico (predefinito anche negli aggiornamenti), RGB alta precisione, YUV diretto (sempre subordinato alla verifica di coerenza). L’opzione direzionale rimane sperimentale. Raffiche parziali riutilizzate solo se sufficienti e coerenti. Report registra perdita buffer, AF, esposizioni e retry. Leggero/Standard/Completo come 0.21; Completo esporta parti con SHA256SUMS.txt per i file della parte. Il replay ricompone le parti, verifica i checksum presenti e li richiede per i frame di benchmark con prefisso multipart dichiarato e rielabora anche il bokeh con la geometria salvata (i ritratti vecchi vengono sviluppati con il motore corrente, non bit-identici alla 0.23). Ancore brevi Notte ancora solo diagnostiche. Nessun modello o codice Photon proprietario importato.

I test JVM/JNI x86_64, il test sintetico 12 MP e i replay (storico RC3 e sintetico RC4) sono distinti in TEST_RESULTS.txt. APK e comportamento Camera2 non verificati su Android in questo ambiente. Prima della distribuzione verificare ogni modalità, rotazione, tap-to-focus, cambio sensore, lifecycle e ripristino sessione sul dispositivo. Bokeh da collaudare su persone reali. Non considerare i tempi desktop una previsione ARM.

## Compilazione e test

GitHub Actions `.github/workflows/build.yml` usa JDK 17, Gradle 8.13, SDK 36, NDK 28.2.13676358 e CMake 3.22.1; esegue test JVM e JNI, build APK e lint. La firma rimane configurata con `NIGHTSTACK_KEYSTORE_BASE64` e `NIGHTSTACK_KEYSTORE_PASSWORD`; il package `it.nightstack.camera` non cambia. Non caricare chiavi nel repository. `versionCode` 32 (release corrente).

```sh
bash tests/run.sh
NIGHTSTACK_NATIVE_TEST=1 NIGHTSTACK_LARGE_TEST=night-large bash tests/run.sh
NIGHTSTACK_NATIVE=1 bash tools/replay.sh benchmark.zip risultato 512
```

Windows CMD, con JDK 17 nel PATH:

```cmd
tools\replay.cmd benchmark.zip risultato 512
```

Il replay usa ImageIO standard desktop per i JPEG, lo stesso motore CPU a tessere e il nostro encoder JPEG; il decoder e l'ambiente hardware differiscono da Android. `NIGHTSTACK_NATIVE=1` su Linux compila JNI desktop, non NEON ARM. Non esegue gli shader Android. I parametri aggiuntivi sono tessera, nitidezza, rumore, qualità e facoltativamente `no-sr` oppure `5` (1,25×), `6` (1,5×), `8` (2×), `0` (auto). I benchmark NV21 contengono anche i dati di anteprima originali e sono riproducibili.


## Replay e collaudo

Windows CMD: `tools\replay.cmd "benchmark.zip" "risultati"`. Linux: `NIGHTSTACK_NATIVE=1 bash tools/replay.sh benchmark.zip risultati`. Tenere le parti nella stessa cartella. Per test JVM/JNI: `NIGHTSTACK_NATIVE_TEST=1 bash tests/run.sh`. `docs/UI_CHECKLIST.md` contiene il collaudo dispositivo. Vedere CHANGELOG.md per lo storico.

## Candidata 1.0: consolidamento

- Auto HDR selettivo anche su alte luci localizzate senza molte ombre; numero di campioni automatico per Auto/Ritratto/HDR. Indicatore di SNR approssimato da MAD spaziale sull'anteprima, non misura fisica del sensore. Profili non manuali adattati; Dettaglio e Anti-rumore rispettano le regolazioni esistenti. Sviluppo Notte 0.22 preservato.
- Notte: limite manuale di esposizione non può superare 100 ms senza stabilità rilevata. Limite 400 ms ammesso solo da stabile. HDR: verifica della presenza di tutti e tre i livelli EV dopo la selezione dei fotogrammi; ripiego AE se il bracketing è incompleto.
- Ritratto: matte a bassa risoluzione con semi certi, propagazione RGB e rifinitura edge-aware, sfocatura circolare normalizzata con somme prefisse per righe e composizione guidata dal colore alla risoluzione originale. Conservativo nella zona centrale. Non include modelli semantici, vera profondità, segmentazione dei capelli o PSF fisicamente calibrata.
- Prestazioni: cache delle luminanze nelle nove righe di TextureDevelop e delle coordinate per interpolare NoiseMap. Accumulatore C++ e warp JNI ereditati. Il replay di otto YUV reali a 12 MP è identico alla RC1. Il kernel warp/accumulo unificato, il porting completo NEON e il nuovo Lucas-Kanade non sono implementati.
- Robustezza: se la diagnostica supera il budget, passa al livello Leggero quando possibile. Un errore nel salvataggio dell'originale opzionale non invalida il JPEG finale. Verifica SHA-256 dei frame estratti da ZIP con manifest.
- UI: rimosso duplicato selezione modalità nel Laboratorio; tutte le sei modalità restano accessibili dalla schermata principale e da Altro. Nessun nuovo controllo obbligatorio.
- Ancore brevi Notte rimangono diagnostiche, non fuse con la raffica lunga. Nessun RAW o dipendenza esterna aggiunti. Ispirazione dai concetti di Photon, nessun codice/modello importato.

Vedere `docs/RELEASE_GATE.md` per i criteri da verificare prima di pubblicare 1.0.0 stabile. Non cambiare semplicemente il nome della versione prima del collaudo.

## RC2 — interventi post-collaudo Samsung

- Geometria: preferenza stream 4:3 sul frontale; fit uniforme con dimensioni reali, riallineamento al cambio layout, mappatura crop anteprima/foto per il ritratto, diagnostica view e buffer. Verificare ID 1 e 2: una distorsione del driver non è riprodotta dal test desktop.
- Fast Auto: solo conteggio automatico e profili Naturale/Equilibrata, segnale elevato (proxy SNR ≥45), media ≥125, ombre <8%, alte luci <2,5%, motore Anti-rumore. Due frame al massimo, sviluppo spaziale omesso; nessuna modifica alle raffiche fisse. Auto HDR riconosce clipping localizzato; bracketing −2 EV da 5% alte luci se adattivo.
- Motore HDR: accumulo radiometrico preallineato C++ scalare opzionale (Laboratorio, OFF di default: microbenchmark desktop più lento di Java), fallback Java; stesso calcolo di confidenza, peso e somma. LUT separabile di ben-esposizione nella piramide, ancora in Java. Allineamento: warp preliminare della luminanza in JNI, con fallback; griglia direzionale cache. Non ancora unificazione completa warp/accumulo né NEON HDR integrale.
- AF: metrica a gradienti coerenti su due scale con penalità rumore; deadline di avvio nuove posizioni ridotta a 8,5 s (una richiesta già avviata può oltrepassarla). Nessuna garanzia di movimento fisico della lente; nessun forced focus se risultato inconclusivo.
- Ritratto: testa e busto distinti se face-assisted, semi di sfondo più vicini, composizione normalizzata più decisa, intensità determina principalmente il raggio. Rilevamento volto anche con tap se vicino al volto, mantenuto tap generico altrimenti. Test sull’intermedio 9,49 MP, non replay integrale. Capelli/soggetti multipli restano limitati.
- Dettaglio: maggiore recupero corroborato dal riferimento; SR resta opt-in, fattore automatico predefinito per nuove impostazioni e gate/pilot esistenti. Anti-rumore/Ritratto/Auto: filtro spaziale adattato alla stima di rumore residuo e texture del fuso; profilo Notte conservato.
- Diagnostica: fase 03 non esportata per sviluppo non-Notte se il denoise è zero; report Fast Auto, nuova metrica AF, durata Ritratto, scelta motore e dimensioni view. Benchmark con fase 03 assente in quel caso è normale.
- I sei test RC1 su Samsung documentano acquisizione riuscita; RC2 deve essere ricompilata e ricollaudata. I target di tempo Android sono obiettivi, non prestazioni garantite.

## RC3 — consolidamento post-collaudo

- HDR: piramide multiscala parallela, LUT e indici riutilizzati, nuovo campo `hdrPyramidAddSeconds` (solo aggiunta frame, incluso in accumulationSeconds). Kernel HDR C++ opzionale, non più veloce sul desktop.
- Sviluppo: texture/denoise in bande su snapshot della tessera, parità con RC2. Registrazione con limite matematico di costo; scratch warp riutilizzato; accumulo YUV C++ parallelo a due bande. Non è ancora un kernel unico warp+accumulo.
- AF computazionale esteso alle modalità compatibili quando stabile, escluso Fast Auto, usando esposizione di prova separata quando necessario. Il driver può non muovere la lente.
- Ritratto: prior testa/busto più selettivo sopra le spalle; maschera inferiore RC2 preservata; sfondo ancora non uniforme in tutte le scene; maschera classica, non segmentazione semantica.
- Notte: limita automaticamente a 8 frame nella fascia media 45–55 con ombre <50%, alte luci <2% e proxy SNR ≥18 se stabile; manuale e scene estreme intatti.
- Diagnostica: `captureAndProcessingSeconds` non include esportazione ZIP successiva; `benchmarkMainExportBeforeReportSeconds` misura la porzione principale prima della scrittura del report, non le parti complete. Riepilogo app mostra anche tempo di esportazione complessiva.
- RC2: tutti i sei modi acquisiti sul Samsung, ma non collaudati tutti i gate di qualità/prestazioni. RC3 non ancora verificata sul dispositivo.


## RC4 — affidabilità e riproducibilità

- Scansione AF: budget monotono di 8,5 s per attese software, con 7 s per le posizioni e almeno 1,5 s riservati alla conferma. Nessuna nuova richiesta se la relativa deadline è scaduta; attesa dei risultati e immagini limitata al residuo. `focusProbes` contiene timeout e `scanElapsedMs`, `scanBudgetMs`, `candidateBudgetMs`. Non è un timeout fisico della HAL, non include i tentativi AF ordinari, non garantisce il completamento di tutte le posizioni. Le richieste già inviate possono proseguire nel driver. La scelta prudente e il ripristino in caso di esito inconclusivo restano; da collaudare sul Samsung, anche per possibili scansioni troncate su HAL lenta.
- Replay: rifiuta ambiguità dei frame richiesti nello stesso ZIP o fra riepilogo e parti, e checksum duplicati/mancanti/errati. I benchmark che dichiarano `framePartsPrefix` non vuoto richiedono manifest per ogni frame estratto; quelli storici senza indicazione mantengono compatibilità con manifest assente. Tenere i nomi originali delle parti; il riepilogo può essere rinominato se dichiara il prefisso. Il manifest verifica l'integrità dei frame letti, non l'autenticità del report o di tutti gli allegati non utilizzati. Anche la calibrazione NV21 legacy passa per l'estrazione verificata. `nativeHdrRequested` ripristina la policy Java/nativa se presente; JNI desktop non garantisce identico backend effettivo Android (GPU e fallback possono differire). In assenza del campo, conserva il comportamento storico del replay.
- CI: lint prima della firma e degli artefatti APK; il report lint viene raccolto anche in caso di fallimento. Firma e allineamento già configurati, non verificati in questa consegna.
- Nessuna modifica ai kernel fotografici, alla curva Notte, al Ritratto, al layout, alle preferenze o alla configurazione runtime. VersionCode 28. Ancora release candidate; vedere i gate.
