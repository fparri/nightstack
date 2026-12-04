# NightStack 1.0.0-rc3 — Performance & Refinement

Fotografia computazionale Android offline, Camera2 esclusiva, nessuna libreria runtime esterna. Java 17 / C++17 / JNI, API 29+; compile/target 36. Candidata alla 1.0, non release stabile certificata. Mantiene applicationId e firma delle versioni precedenti.

## Uso

- Auto: scelta adattiva fra sviluppo neutro, HDR, Notte e Anti-rumore. In luce buona, con segnale elevato e senza clipping significativo, Fast Auto può acquisire due fotogrammi e omettere il denoise e lo sharpening spaziali; le raffiche fisse rimangono invariate.
- Notte: esposizione manuale adattiva se rispettata dal driver; sviluppo 0.22, YUV diretto preferenziale se esposizioni coerenti, RGB ad alta precisione come alternativa. AF computazionale conservato.
- HDR: acquisizione a tre livelli di esposizione manuale quando disponibili. Se il driver non permette il bracketing si sviluppa una raffica automatica, senza promettere recupero di alte luci già sature.
- Ritratto: fusione anti-rumore, matte geometrico raffinato mediante distanze geodetiche RGB e sfocatura circolare dello sfondo normalizzata sulla copertura. Toccare il soggetto prima dello scatto oppure lasciare al rilevatore volti Android la scelta della zona. In assenza di volto usa il centro. Impostazioni → Fotografia → Sfocatura Ritratto (0–100, default 55). È un effetto guidato da geometria e contorni, non segmentazione semantica o stima della profondità. Capelli, profili e più persone possono risultare sfocati erroneamente. Zero disattiva l'effetto. Originale opzionale = fotogramma di riferimento, non la fusione priva di bokeh.
- Altro → Dettaglio (super-risoluzione opzionale) / Anti-rumore. Le modalità precedenti sono conservate, ora tutte su Camera2.

Selezione fotocamera e risoluzione tra gli ID e le dimensioni YUV dichiarati; modalità automatica sceglie in base a risoluzione e cache. La vecchia modalità di acquisizione Rapida è sostituita da risoluzioni YUV inferiori. Controlli fotografici: EV; zoom digitale e tap-to-focus. I menu scena/ISO/AF proprietari legacy non sono stati trasferiti integralmente. Le guide di anteprima sono nelle impostazioni. Camera2 persistente è il percorso ordinario; se la sessione non è compatibile, anteprima e acquisizione Camera2 separate. Non esiste fallback Camera1. È necessario un driver Camera2 con uscita YUV utilizzabile.

## Motore, diagnostica e limiti

Cache regionale automatica; accumulatori YUV C++ con fallback Java, due bande native e scratch warp riutilizzato. La vettorizzazione NEON dell’accumulatore rimane limitata. Non ancora unificazione warp/accumulo, né piena vettorizzazione. Laboratorio → Motore Notte: Automatico (predefinito anche negli aggiornamenti), RGB alta precisione, YUV diretto (sempre subordinato alla verifica di coerenza). L’opzione direzionale rimane sperimentale. Raffiche parziali riutilizzate solo se sufficienti e coerenti. Report registra perdita buffer, AF, esposizioni e retry. Leggero/Standard/Completo come 0.21; Completo esporta parti con SHA256SUMS.txt per i file della parte. Il replay ricompone le parti, verifica i checksum presenti e rielabora anche il bokeh con la geometria salvata (i ritratti vecchi vengono sviluppati con il motore corrente, non bit-identici alla 0.23). Ancore brevi Notte ancora solo diagnostiche. Nessun modello o codice Photon proprietario importato.

I test JVM/JNI x86_64 e il replay a 12 MP sono descritti in TEST_RESULTS.txt. APK e comportamento Camera2 non verificati su Android in questo ambiente. Prima della distribuzione verificare ogni modalità, rotazione, tap-to-focus, cambio sensore, lifecycle e ripristino sessione sul dispositivo. Bokeh da collaudare su persone reali. Non considerare i tempi desktop una previsione ARM.

## Compilazione e test

GitHub Actions `.github/workflows/build.yml` usa JDK 17, Gradle 8.13, SDK 36, NDK 28.2.13676358 e CMake 3.22.1; esegue test JVM e JNI, build APK e lint. La firma rimane configurata con `NIGHTSTACK_KEYSTORE_BASE64` e `NIGHTSTACK_KEYSTORE_PASSWORD`; il package `it.nightstack.camera` non cambia. Non caricare chiavi nel repository. `versionCode` 27.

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
