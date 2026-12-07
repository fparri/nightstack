# NightStack — Audit A33 Exynos: HAL, motion estimation e tuning CNR

## Provenienza e limiti
Archivio `proprietary_vendor_samsung_a33x-lineage-23.0.zip`, SHA-256 `20566cad5f8f4d717e9239fb15329abefd894f0ecc101c7298b3d5ee1b4a4309`. CRC di tutte le voci OK (`ZipFile.testzip()`). 328 voci, 291 file, 632949529 byte non compressi. Branch LineageOS 23.0 non identifica la versione del firmware stock di origine; è un insieme selezionato di blob, non un dump completo. Esclusi TEE, modem, dati non fotografici. Analisi statica con `nm -D -C --defined-only`, `readelf -d`, `strings`, `llvm-objdump -d --demangle --no-show-raw-insn`. Indirizzi virtuali ELF, non offset del file. Nessun binario eseguito. Nessuna modifica RC10.

## Componenti e hash
Percorsi sotto `proprietary/vendor/lib64/`.
| File | Byte | SHA-256 |
|---|---:|---|
| hw/camera.s5e8825.so | 46472 | 09e1d9e8bef9187f02967948d0e46827338ac8fa4c868a765a1dfc8075fdb7d0 |
| libexynoscamera3.so | 3964321 | 688d07c23f092fe02c9b6b4f3f64ff1e22227712c5fdd24cd1409ea31030609a |
| libMERTA.so | 159784 | f0da7bf2d3da39b74dd0681368a312686860539120fa4544cdb3ae070254de71 |
| liblmecpu.so | 102624 | e243261998676609e7127c5ebf3a12ddad4d08414939ec76b837e720b0c58d91 |
| libswlme.so | 23472 | 98cd5ea1dc3c128eb62268948401633d0d587e811cab699dcfb4c38355c9a310 |

DT_NEEDED: camera.s5e8825 -> libexynoscamera3; libexynoscamera_merta_plugin -> libMERTA; libexynoscamera_swlme_plugin -> libswlme. libexynoscamera3 dipende anche da libuniplugin, libsensorlistener, libuniapi e libexynoscamera_plugin (presenti nel precedente common), libshim_camera (indicazione di adattamento ROM), altri componenti. Non tutti i motori OEM sono presenti. Presenti anche libsec2lsi_conversion e plugin VPL; non ricostruita la loro funzione interna.

## LME: evidenze da chiamate native
- `LMECPUCore::run` 0x8560: prepara buffer (0x85d0), seleziona tuning (0x85dc), inizializza RecursiveSearch (0x8948), medianFiltering (0x895c), RunRecursiveSearchForward (0x8964), projection (0x896c), medianFiltering (0x8974), RunRecursiveSearchBackward (0x897c), getFeatureStrength (0x8990). `run3DRS` 0x8b28 conferma la stessa sequenza essenziale. Non interpretare forward/backward come prova di confronto ottico bidirezionale fra due frame: sono direzioni di scansione della ricerca.
- `RecursiveSearch::getBestMVForward` 0xcd78 chiama IPSForward e ZLSForward. Simboli definiti `getSAD8x4_Middle`, `getSAD8x4_Boundary`, `getSAD_Middle`, `getSAD_Boundary`, `WaveFrontScanningForward`. Questi indicano costi di matching e gestione dei margini; non ricostruite formule complete o dimensione di tutta la griglia. Nessuna accelerazione misurata.
- Sette configurazioni `lmecpu_*.json` (GC02M1B, GC5035, IMX258, IMX355, IMX582, S5K3L6, S5K4HA) identiche byte per byte, SHA256 prefisso ed10e2d4a6bd6a53. Tabelle su dieci noiseIndex; valori effettivi dei parametri costanti lungo tutti i livelli. Non prova tuning specifico per ogni sensore, né associazione certa sensore/ID.

## MERTA: evidenze da chiamate native
- `HomographyEstimatorUsingImu::EstimateHomography` 0x21fd0 chiama `GetRotationAngleFromGyroTrapezoidal` a 0x220b8, sincos tre volte (0x220cc/0x220e0/0x220fc), inversione matrice (0x221a8). È un percorso di stima orientamento da IMU; convenzioni assi e calibrazione non ricostruite.
- `MeRtaCore::EstimateFinalHomographyFromInitialHomography` 0x17058 chiama EstimateInitialHomography, CollectInitialInliersNonUniform_subregion, ripetutamente CollectInliersUsingReprojectionError e EstimateFinalHomography, con ramo EstimateHomographyTranslation a 0x17494. Evidenza di affinamento e selezione inlier tramite errore di riproiezione, non prova dell'uso di RANSAC.
- `MeRtaCore::EstimateFinalMotionField` 0x13328 chiama `LocalSegmentation::GenerateLocalMotionMap` a 0x13a7c. Quest'ultima (0x23fe0) chiama Labeling (0x241bc). Evidenza di mappa locale con labeling. Non identificata con certezza la formula di segmentazione, né la modalità foto che la usa.
- Simboli ulteriori: `CalcMeConfidenceUsingDrcYAndGyro` 0x18908, `ProcessSpatioTemporalLmvPrediction` 0x18848, `UpdateFaceRegionLme` 0x17df8. Sono piste per analisi successive, non prova di comportamento completo.

## CNR: il file mancante è presente
`proprietary/vendor/firmware/swcnr_IMX582.json`, SHA256 de4feeb88aa6c1eef3a30f6ec58bb7be151d91a3a38d7ca5fd1fc71dfb4fd806. Data interna 2021/10/20. `enable=1`, `enableNoiseIndex=2560`; 12 nodi della tabella. Le cinque tabelle denoiseThrChroma hanno zero nei primi sei nodi, valore 1 a 2560, crescono successivamente e si stabilizzano a valori distinti. La tabella radialMode è tutta zero. Il file conferma quanto osservato nel precedente audit SWCNR: gating e trattamento distinto per bande. Non equiparare noiseIndex a ISO; non copiare soglie, coefficienti o tabelle proprietarie. Il nome IMX582 è un indizio di supporto del sensore, non prova che sia montato nel telefono specifico.

## HAL e package name / remosaic
`ExynosCameraConfigurations::checkClientPackageName` 0x283fb0 legge un parametro (CameraParameters::get, 0x283fdc), esegue molte strcmp e aggiorna campi di configurazione; a 0x284224 log diagnostico e a 0x284234 legge un altro intero. È una prova statica di classificazione del client per nome in questo binario, non prova che un determinato identificativo conferisca privilegi o apra stream Camera2. Non modificare applicationId né imitare app OEM. Simboli `isSupportRemosaicCapture` 0x28b748, `isSupportMFRemosaicCapture` 0x293238, `m_checkRemosaicCapture` 0x24e178, `handleRemosaicCaptureFrame` 0x23b1a8 e factory dedicate; log su transizione sensore, buffer e dimensioni non supportate. Presenza del percorso non equivale a disponibilità RAW/48 MP pubblica. Presente anche checkSuperNightCaptureMode e checkDynamicCaptureMode: condizioni non ancora ricostruite. File `setfile_imx582.bin`, altri setfile, `is_lib.bin`, `is_rta.bin`, `is_fw_mcu.bin` inventariati, non decompilati: non attribuire algoritmo o architettura senza prova.

## Confronto RC10 e lavoro proposto
- `GyroTracker.java` e `GyroWindow.java`: integrazione trapezoidale del modulo angolare, ring buffer 8192, copertura e controllo clock; non è una stima vettoriale 3 assi. Aggiungere storia vettoriale opzionale e diagnostica; stimare orientamento da calibrazione e dati con timestamp affidabili, gestire OIS, rolling shutter e fallback. Usare predizione solo come inizializzazione, verificata da corrispondenze immagine.
- `FineTileAlignment.java`: griglia CELL=32, campioni locali a costo troncato, ricerca scalare da 4 a .25 px, confidenza, fallback nativo/Java. Valutare candidati da vicini e ricerca a passaggi opposti, senza rimpiazzare a priori il robust matching attuale. Preservare bordi di moto e evitare smoothing che cancella oggetti piccoli. Confrontare costo e accuratezza su traslazione, rotazione, parallax, soggetti mobili e frame rumorosi. Testare separatamente un filtro di coerenza dei vettori, non confonderlo con filtraggio dell'immagine.
- Mappa di movimento da residui allineati e confidenza: separare moto camera da moto locale per ridurre ghosting. Non scambiare la stima con segmentazione semantica. Prototipo su anteprima/griglia, default OFF; confrontare baseline per nitidezza, dettaglio, ghosting e tempi.
- CNR wavelet cromatico 4:2:0: continuare il progetto autonomo Haar 2 livelli dal precedente audit, gating basato su stima del rumore effettivo. Test colori saturi, bordi isoluminanti e macchie a bassa frequenza. No import OEM, no tuning proprietario.
- Prima di nuovi default: inventario A33, Self-Test, OIS driver/on/off, nuovi benchmark completi AF corretto, scene statiche e movimento. Build/lint/ARM ancora da collaudare. Nessun miglioramento fotografico o prestazionale dimostrato da questo audit.

## Fonti pubbliche indipendenti
- de Haan et al., True-Motion estimation with 3-D recursive search block matching (1993), https://research.tue.nl/en/publications/true-motion-estimation-with-3-d-recursive-search-block-matching/ ; riferimento per ricerca ricorsiva, non prova che Samsung usi esattamente quell'implementazione.
- Karpenko et al., Digital Video Stabilization and Rolling Shutter Correction using Gyroscopes (2011), https://graphics.stanford.edu/papers/stabilization/ ; riferimento per calibrazione e omografia da rotazione. Applicazione burst da validare autonomamente.
- Android CameraMetadata, https://developer.android.com/reference/android/hardware/camera2/CameraMetadata : timestamp REALTIME/UNKNOWN, non combinare clock non comparabili senza calibrazione.
- Android CaptureResult, https://developer.android.com/reference/android/hardware/camera2/CaptureResult : telemetria OIS pubblica e timestamp.

## Stato materiale
Common Exynos e A33 specifico analizzati. A32 vendor e G14 ancora da ricevere. I due archivi Exynos sono sufficienti per avviare prototipi indipendenti; non richiedere ora firmware A33 completo. Integrare questo audit e precedente SWCNR in docs/research della prossima release; nessun blob, tuning proprietario, disassemblato o file personale da distribuire.
