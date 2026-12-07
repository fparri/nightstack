# NightStack — Audit Samsung Camera 14.1.00.67 (APK fornito da Galaxy A33 5G)

## Provenienza, metodo e limiti
- File: `Camera_14.1.00.67.apk`, 36.423.822 byte, SHA-256 `0c6bd357e0ace53a338708db2440ef446bc7996ade49f196f181ed455409a058`. 3.373 elementi ZIP; verifica CRC senza errori. 20 file `.so`, tutti sotto `lib/arm64-v8a/`.
- Analisi locale: parser delle tabelle DEX e decodifica delle larghezze delle istruzioni Dalvik, dei riferimenti a stringhe, campi, tipi e metodi; ricostruzione mirata dei rami rilevanti. Nessuna decompilazione Java integrale: JADX/baksmali/apktool non installati. Nessun disassemblaggio nativo completo o esecuzione su telefono. I conteggi comprendono codice delle dipendenze; le stringhe non sono deduplicate fra DEX. La scansione non ha rilevato errori di decodifica, ma non costituisce una validazione semantica completa del DEX.

| DEX | Classi definite | Metodi con code_item | Stringhe | Istruzioni/payload |
|---|---:|---:|---:|---:|
| classes.dex | 8273 | 54974 | 56325 | 723374 |
| classes2.dex | 11002 | 54167 | 70344 | 749518 |
| classes3.dex | 2739 | 16008 | 18723 | 229888 |
| Totale | 22014 | 125149 | 145392 | 1702780 |

APK fornito dall'utente come quello dell'A33; molte classi sono condivise tra modelli Samsung. La presenza di codice non implica che venga eseguito sull'A33, né che i tag siano accessibili a un'app non privilegiata. Le librerie native (fra cui `libnode-jni.so`, `libSceneDetectorJNI.so`, `libimageutils-jni.so`, `librenderscript-toolkit.so`) confermano componenti native, non la disponibilità o la qualità dei singoli algoritmi. Nessun codice, risorsa o binario proprietario è riutilizzato. RC9 non modificata.

## Evidenze con localizzatori riproducibili
Gli offset della seconda colonna sono byte offset del code_item nel DEX indicato; gli offset interni sono unità di 16 bit a partire dall'inizio delle istruzioni. Nomi abbreviati ai fini di lettura.

| Metodo | DEX / code_item | Evidenza |
|---|---|---|
| SecDualBokehNode.setOisHallInfo | 2 / 0x2ab424 | Gate minor version >=1, lettura `SemCaptureResult.w2` come long[], se non null inoltra a NATIVE_COMMAND_SET_OIS_HALL_INFO. Non prova uso OIS nel motore Night o disponibilità sul dispositivo. |
| MakerCallbackManager.sendMotionPhotoVdisInfoCallback | 2 / 0x2625dc | A 0xc5 e 0xcd legge v2 e w2 come long[]; li raccoglie nel percorso Motion Photo VDIS. Spunto per sincronizzazione, non motivo per implementare video. |
| CamDeviceMultiPicCaptureCallback.onCaptureProgressed | 2 / 0x23ed44 | A 0xda legge D, confronta Boolean.TRUE, usa sequenceId e notifica callback disponibilità. |
| CamDevicePicCaptureCallback.onCaptureProgressed | 2 / 0x23f800 | A 0xc1 legge D, controlla TRUE, usa sequenceId e notifica disponibilità. |
| PictureCallbackManager.limitNextCaptureIfNeeded | 2 / 0x3cdf9c | Conta post-processing corrente +1 e verifica limite. |
| PictureCallbackManager.isMaxPostProcessingCountReached | 2 / 0x3cdd5c | Rami condizionati da facing, alta risoluzione e detail enhancer; limiti via configurazione. Non copiare soglie. |
| MakerCallbackManager.sendStillCaptureProgressCallback | 2 / 0x263060 | Gate capacità e callback, legge o1 a 0x14, confronta valore precedente, inoltra variazioni non-null. Non dimostrata unità o scala del valore. |
| WaitCaptureAvailableRequest.execute | 2 / 0x4077b4 | Gestisce latch, eventuale stop torcia e annullamento AF al termine della cattura, condizionati allo stato. |
| AeAfManagerImpl.isPossibleAfStateForCapture | 2 / 0x3b8d2c | AF OFF ammesso; esclude tap pendente; considera single AF e stati 2/4/5/6. Stato 5/6 NON equivale a fuoco confermato. |
| AeAfManagerImpl.isAutoFocusTriggerRequired | 2 / 0x3b8ac4 | Evita trigger con AF OFF/tap pendente; valuta single AF e stati 0/1/2/6. Non sostituisce le regole più conservative RC8. |
| DynamicShotInfoCallback.updateDynamicShotInfoListForCapture | 2 / 0x3e3d7c | Ricostruisce mappa per lo scatto da informazioni associate alle camere. |
| ScalerCapability.p | 2 / 0x2263f0 | Legge SemCameraCharacteristics.e0, cast int[], fallback array vuoto, cache. |
| CamCapability.G1 | 2 / 0x2113d0 | Inoltra ScalerCapability.p. |
| CapabilityImpl.getSupportedRemosaicCropZoomLevel | 2 / 0x3f3f30 | Raggruppa array in mappa usage -> lista livelli zoom (record usage, conteggio, valori). Non è una lista diretta di dimensioni JPEG/YUV. |
| SecLocaltmNode.processPictureYuv | 2 / 0x2bb4b4 | Prepara LocaltmInitParam con gain, DRC, luminosità, EV, tipo camera, zoom, colore, volti con trasformazione delle coordinate, temperatura e scena; nativeCall a 0x355. Non noto effetto nativo sui singoli volti. |
| ArcMfHdrNodeBase.processPictureYuv | 2 / 0x2bd1bc | Prima immagine prepara motore; salva metadati frame di riferimento; inoltra buffer, stride e regione valida a 0x5c; finalizza al massimo input. |
| MpiSuperNightNode.processFirstPicture | 2 / 0x2d0f20 | Configura stato dispositivo, shooting mode, flip, active array, Bayer, overheat, client, colore e flash, poi prepareCapture. |
| MpiSuperNightNode.processIncompleteMerge | 2 / 0x2d05b4 | Registra numero frame già ricevuti, reset flag first input, invoca makeSuperNight. Evidenza di finalizzazione parziale, non soglia ottimale NightStack. |
| NightPresenter.isStopShootingAvailable | 3 / 0xa7e6c | Gate feature + acquisizione in corso + tempo trascorso stimato >=2000 ms. |
| NightPresenter.onCaptureStopButtonClick | 3 / 0xa928c | Chiama stopCapture solo se gate vero. |
| NightPresenter.getEstimatedCaptureDurationInSeconds | 3 / 0xa80e8 | Sotto 1000 ms restituisce zero, altrimenti ceil(ms/1000). |
| BufferPoolBase.b | 2 / 0x301b50 | NavigableMap.ceilingEntry, riutilizzo best-fit, rimozione dall'elenco liberi, gestione capacità e allocazioni. |

## Tag verificati nei costruttori Camera2
`SemCameraCharacteristics.<clinit>` code_item 0x2486f8; `SemCaptureResult.<clinit>` 0x2499f8. Tutti in classes2.dex. Tipo dichiarato nel costruttore, non tipo effettivamente ottenuto sull'A33.

| Chiave | Categoria | Tipo | Offset istruzione costruttore |
|---|---|---|---|
| samsung.android.scaler.availableRemosaicCropCapabilities | Characteristics | int[] | 0x20e |
| samsung.android.scaler.availablePictureStreamConfigurations | Characteristics | int[] | 0x217 |
| samsung.android.control.colorTemperatureRange | Characteristics | int[] | 0x76 |
| samsung.android.control.captureAvailableNotification | Result | Boolean | 0x117 |
| samsung.android.control.colorTemperature | Result | Integer | 0x13b |
| samsung.android.control.dynamicShotCaptureDuration | Result | Integer | 0x190 |
| samsung.android.control.faceToneWeight | Result | Integer | 0x1fc |
| samsung.android.control.refFrameIndex | Result | Integer | 0x3d4 |
| samsung.android.control.stillCaptureAnalysis | Result | Integer | 0x437 |
| samsung.android.control.stillCaptureProgress | Result | Integer | 0x440 |
| samsung.android.scaler.validImageRegion | Result | Rect | 0x5ae |
| samsung.android.statistics.gyroHistoryInfo | Result | long[] | 0x659 |
| samsung.android.statistics.oisHallInfo | Result | long[] | 0x662 |

Confronto letterale stringhe DEX con `Camera_13.1.01.17.apk`: i tag oisHallInfo, gyroHistoryInfo, availableRemosaicCropCapabilities e captureAvailableNotification non sono presenti con lo stesso nome nel pacchetto 13.1; presenti nel 14.1. processIncompleteMerge, isMaxPostProcessingCountReached, stillCaptureProgress, availablePictureStreamConfigurations, faceToneWeight, aiDenoiserDebugInfo sono presenti in entrambi. Non si può attribuire la differenza esclusivamente al SoC: cambiano anche versione app e firmware.

## Confronto con RC9 (ZIP revisione ricerca)
- `HardwareIntelligence.java` describe: inventaria stream standard/massimi, RAW, AF, ISP, calibrazione, timestamp e nomi request/result vendor, estensioni; non inventaria modalità OIS o campioni OIS. Il ramo massimo usa API >=31, capability ultra-high-resolution e chiave SENSOR_PIXEL_MODE.
- `Camera2Burst.java`: associa frame per SENSOR_TIMESTAMP, già verifica clock condiviso per giroscopio; nessuna configurazione esplicita LENS_OPTICAL_STABILIZATION_MODE / STATISTICS_OIS_DATA_MODE nei sorgenti Java/C++ esaminati. Il template può comunque attivare OIS implicitamente. La misura del moto del corpo non equivale al moto ottico residuo.
- `CaptureIntelligence.java`: protezione handoff AF per calibrazione non completa; profilo ISP adattivo ancora condizionato a tag MediaTek. Non estendere automaticamente a Exynos/UNISOC senza dati.
- `HardwareIntelligence.appendVendorValues`: whitelist Samsung/MediaTek, numeri/booleani e array fino a 32; non serializza Rect né lunghi campioni OIS. Richiede formato strutturato, limiti espliciti, indicazione truncation e unità ignote; non attivare key nascoste.
- `MainActivity.java`: stato active singolo e controlli busy, cancellazione e cleanup. La separazione acquisizione/post-processing richiede gestione ownership, budget e lifecycle; non basta riabilitare il pulsante. RC9 contiene già motore a tessere e cache; non sostituirli indiscriminatamente.

## Proposte indipendenti ordinate per beneficio/risco
1. P0: inventario OIS standard, modalità supportate/richieste/effettive, test A/B ON/OFF su A33. Richiedere dati OIS solo se API/keys/modalità supportate; verificare timestamp, crop e orientamento. OIS non ferma il soggetto. Non aumentare automaticamente esposizione e non sommare compensazione OIS a trasformazioni già incorporate nei dati. Confrontare a mano libera con coppie ripetute e stessa scena, esposizione, distanza; misurare nitidezza, scarti, ghosting e tempo. Su A32/G14 fallback senza OIS. SR: nessun toggle automatico OIS prima di misurare supporto subpixel.
2. P0: estendere Hardware Intelligence con tag Samsung/UNISOC e caratteristiche realmente enumerate; valori strutturati e bounded. OIS, gyro history, capture-ready, progress, region valid, colore/rumore; osservazione soltanto, nessuna scrittura vendor. Inventario e self-test A33/G14 prima dei profili ISP adattivi. Mantenere AF RC8.
3. P0: migliorare reattività separando tempo al prossimo scatto e tempo al risultato, usando Camera2 callbacks standard + pairing completato + sessione pronta + budget risorse. Coda iniziale al massimo un job pendente, non due elaborazioni pesanti concorrenti; fallback percorso seriale, isolamento dei file e cancellazione per job. Misurare RAM, disco, temperatura, errori e latenza di ogni fase. Tag OEM eventualmente solo telemetria/ottimizzazione verificata, mai unico requisito di sicurezza.
4. P1: comando Notte «Termina e salva» distinto da «Annulla». In una raffica interrompibile, non inviare nuovi gruppi dopo richiesta; completare pairing dei frame ricevuti, verificare minimo di frame utili e qualità, proseguire con fusione e cleanup. Non confondere abortCaptures con finalizzazione affidabile. Soglia propria, non 2 s copiata. Test annullamento, scatto incompleto, ripristino preview, conservazione del risultato e no file orfani.
5. P1: sviluppo volto-aware e ritratto: partire da ROI standard Camera2 con trasformazione active array/crop/rotazione/flip verificata, blend spaziale graduale, protezione incarnato/alte luci; confronto su scene con persone e controluce. Non dedurre funzionamento matte o profondità dal nodo Samsung. Niente modelli esterni.
6. P1: HDR/registrazione: conservare ROI valida, timestamp, stride e metadati del riferimento; eventuale refFrameIndex OEM solo informativo finché non correlato alla raffica NightStack. Analizzare risposta relativa fra esposizioni, escludere saturi/movimento. Non importare motori proprietari.
7. P2: 48 MP/remosaic, verificare stream effettivamente enumerati, massimo standard, physical/logical IDs e sessioni supportate. L'array remosaic crop riguarda livelli zoom per uso, non garantisce uscita 48 MP. Niente ID forzati, bypass di permessi, hidden API o vendor writes.
8. P0 permanente: accelerare warp/accumulo e filtro selettivo su benchmark Completo nitido RC9. Le tecniche OEM per coda e pool non dimostrano velocità del nostro kernel. Separare regressione pixel, prestazioni desktop e ARM. Conservare filosofia zero-libs, KISS, Pareto, UI professionale, standard aggiornati/condivisi, offline, ricerca Internet critica e master prompt autosufficiente; nomi artefatti distribuiti minuscoli.

## Fonti esterne consultate (API pubbliche e specifiche)
- Samsung Italia, Galaxy A33 5G, specifiche e fotocamera 48 MP OIS: https://www.samsung.com/it/smartphones/galaxy-a/galaxy-a33-5g-awesome-black-128gb-sm-a336bzkgeue/
- CameraCharacteristics: https://developer.android.com/reference/android/hardware/camera2/CameraCharacteristics — modalità disponibili OIS, dati OIS opzionali.
- CaptureRequest: https://developer.android.com/reference/android/hardware/camera2/CaptureRequest#STATISTICS_OIS_DATA_MODE — richiesta dei dati OIS da API 28; OIS/EIS non abilitarli indiscriminatamente insieme.
- CaptureResult: https://developer.android.com/reference/android/hardware/camera2/CaptureResult#STATISTICS_OIS_SAMPLES — campioni timestamp e spostamenti pixel nelle coordinate pre-correction active array; non applicare doppia compensazione con intrinsic samples.
- AOSP stream configurations: https://source.android.com/docs/core/camera/stream-config — configurazione stream e limiti.
- Camera ITS: https://source.android.com/docs/compatibility/cts/camera-its-tests — test sensor fusion, calibrazione e OIS; diagnostica NightStack ispirata, non certificazione ITS.

## Prossimo collaudo
A33: installare RC9, esportare inventario e Self-Test, benchmark Dettaglio 4 frame con HQ/Edge OFF e confronto Samsung alla stessa risoluzione; opzionalmente benchmark completo. L'OIS esplicito richiede nuova release; non è una voce già presente in RC9. G14: stesso protocollo. A32: conservare baseline e benchmark Completo richiesto. Non generalizzare il profilo MediaTek o i risultati del test A32. Nessun nuovo APK NightStack prodotto in questo ciclo.


## Integrazione — verifica ELF e limiti della decompilazione Java
Riaperto l’APK originale: SHA-256 confermato, CRC ZIP valido. JADX non installato; tentativo di accesso alla distribuzione ufficiale GitHub da shell fallito per DNS. La decodifica DEX precedente rimane valida nei limiti del parser; nessun sorgente Java completo generato. Riferimento strumento: https://github.com/skylot/jadx.

Ulteriore analisi delle 20 librerie ARM64 estratte localmente mediante `readelf -d`, `readelf -Ws`, `c++filt` e `strings` (non decompilazione ARM64 completa):
- `libnode-jni.so`: importa `dlopen` e `dlsym`; contiene simboli C++ per SuperNight (ArcSoft e MPI), MFHDR e local tone mapping. Simboli ELF: `MpiSuperNightNode::prepareCapture` 0xd28b8, `setInputData` 0xd25e4, `processSuperNight` 0xd3044; `ArcSuperNightNode::processSuperNight` 0xd0d04; `SecLocaltmNode::processLocaltm` 0xcad30. Questi sono indirizzi dei simboli ELF, non offset DEX.
- Stringhe di nomi di librerie in `libnode-jni.so`: `libsupernight_wrapper_v3.camera.samsung.so`, `libLocalTM_wrapper.camera.samsung.so`, `libMultiFrameProcessing20.camera.samsung.so`, `libsuperresolutionraw_wrapper_v2.camera.samsung.so`, `libhybridHDR_wrapper.camera.samsung.so`, `libhigh_dynamic_range.arcsoft.so`. Non risultano incluse nello ZIP APK. Nomi e import dinamici non provano che tutte siano caricate sull’A33 o disponibili ad app terze.
- `librm_rapidmoments_jni_a.so`: esporta JNI `EngineBlur_getLaplacianBlurScoreNV21`, `EngineDID_getDIDHashNV21` e `Utility_resizeGrayImageBuffer` (prefissi JNI completi: `Java_com_samsung_android_rapidmomentengine_engines_` e `Java_com_samsung_android_rapidmomentengine_utils_`). Importa `cv::Laplacian` e dipende da `libOpenCv.camera.samsung.so`, non inclusa. Evidenza di un’interfaccia per punteggio blur direttamente NV21; non prova uso nella selezione del riferimento Notte.
- `libdirectbuffer-jni.so`, `libimageutils-jni.so` e `libtype-converter.so` confermano una separazione delle utilità buffer/conversione dai nodi fotografici. Nessuna prova di zero-copy assoluto o superiorità prestazionale.

Implicazioni NightStack: valutare la nitidezza direttamente sul piano Y senza conversione RGB, verificando robustezza a rumore e sharpening; riusare i punteggi esistenti prima di aggiungerne altri. Profilare copie e ownership dei buffer, preservare la pipeline comune. I wrapper OEM confermano modularità e dipendenze esterne al pacchetto, non forniscono gli algoritmi completi. Nessun caricamento, copia o integrazione delle librerie proprietarie. Nessuna modifica RC9.
