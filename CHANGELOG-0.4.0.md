# NightStack 0.4.0 — Engine 2 (anteprima sperimentale)

## Implementato
- Acquisizione esclusivamente `android.hardware.Camera`, Android 10+, nessuna dipendenza applicativa di terze parti, nessun NDK, nessuna rete. Java 17 rimane il linguaggio del motore: codice portabile su JVM, integrazione Android diretta, nessun costo di JNI o toolchain aggiuntiva.
- `NoiseMap`: stima robusta locale su celle da 32 px mediante mediana dei valori assoluti delle differenze seconde, con interpolazione bilineare. Un'approssimazione della MAD in unità JPEG, non un modello RAW calibrato.
- `LocalAlignment`: ricerca a blocchi coarse-to-fine (4/2/1/0,5 px) intorno alla trasformazione globale, griglia interpolata e confidenza basata sul miglioramento. Non è il Lucas-Kanade GPU completo di Photon. La modalità Drizzle usa ancora la trasformazione globale per coerenza della ricostruzione.
- `Fusion`: pesi temporali adattati al rumore, mantenendo le soglie di movimento esistenti; HDR conserva la fusione radiometrica e il controllo EV effettivo.
- `ExposureGuide`: guida Mertens a risoluzione ridotta, piramidi gaussiane delle preferenze contrasto/saturazione/esposizione e piramidi laplaciane della luminanza. Correzione del tono limitata a ±5 livelli JPEG; non sostituisce la fusione HDR a piena risoluzione.
- `AdaptiveDevelop`: filtro 5×5 con pesi distinti luminanza/crominanza, soglia adattiva e nitidezza gaussiana 3×3 a soglia locale. Naturale non applica nitidezza. Notte include filtro attenuato.
- `MemoryBudget`: limite conservativo per sessione basato su heap disponibile, margine di 24 MiB e stima di 32 byte/pixel (72 per SR), non una misura del picco nativo.
- `GyroTracker`: sensore nativo, indicazione di stabilità e stima di movimento durante la finestra tra richiesta di scatto e callback JPEG; non sono timestamp di esposizione, non scarta frame in base al solo giroscopio.
- `ExifMetadata`: conserva metadati selezionati del fotogramma di riferimento, imposta orientamento normalizzato e dimensioni di uscita; non trasferisce GPS o maker notes. Se fallisce, segnala l'errore e conserva il JPEG.
- Interfaccia: tap-to-focus e area di misurazione dove disponibili, confronto interattivo con cursore se si salva l'originale. Ripristino EV anche se il bracketing è stato disabilitato dopo un errore. Controlli di cancellazione nelle fasi più lunghe.
- VersionCode 5, versionName 0.4.0, workflow GitHub aggiornato; schema di firma preesistente invariato.

## Verifica effettuata
- `bash tests/run.sh`: suite originaria e nuova suite Java 17, entrambe superate.
- Eseguito anche il test opzionale con `photo_preview.jpg` dal pacchetto Photon fornito dall'utente (ridimensionato, rumore aggiunto e ricompressione JPEG). Nessun asset Photon incluso nella distribuzione.
- MSE grayscale: 81.00 -> 5.15 (precedente 5.45); modalità Anti-rumore 2.96 (precedente 2.91, lieve regressione). Rotazione 0.913 -> 0.286; RGB sintetico 32.04 -> 8.88; JPEG reale con rumore simulato 76.88 -> 45.03. Questi valori non costituiscono una prova di qualità su burst reali. Il MSE della nuova versione non è uniformemente migliore in ogni modalità.
- Nessun Android SDK/Gradle nel runtime utilizzato: APK, lint e test di integrazione su dispositivo non eseguiti. I file che importano Android non sono coperti dalla compilazione JVM.

## Ancora da sviluppare o verificare
- Backend GPU OpenGL ES e fallback, porting completo Lucas-Kanade/Sabre, accelerazione multicore, miglioramento di Drizzle ad alta risoluzione e HDR Mertens integrale a piena risoluzione: non implementati in questa anteprima. La guida HDR e la ricerca locale sono adattamenti più leggeri per JPEG e CPU.
- Test su burst reali, soggetti mobili, scene scure e custom ROM; misurazioni tempo/RAM/termiche. Nessuna promessa di velocità superiore: il nuovo filtro aggiunge lavoro CPU.
- Test Android: compilazione e lint tramite workflow, installazione con la stessa firma, permessi e lifecycle, tap-to-focus, ripristino AE/EV, EXIF e confronto, cancellazione durante acquisizione/fusione, dispositivi con e senza giroscopio e heap ridotto.

## Provenienza tecnica
I nuovi algoritmi sono implementazioni originali adattate ai JPEG, ispirate ai concetti esaminati in PhotonCamera (`GlesYuvSabreShaders.kt`, `GlesYuvAlignmentShaders.kt`, `GlesYuvLkPyramidPlan.kt`, `GlesYuvStacker.kt`, `SrgbSharpnessShader.kt`, `BurstGyroRecorder.kt`). Il sorgente Photon e i relativi shader, librerie, LUT e asset non sono copiati né inclusi. Nessuna nuova licenza attribuita unilateralmente al progetto NightStack; la scelta della licenza del repository resta al proprietario.
