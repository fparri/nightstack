# NightStack — Audit Samsung Camera 13.1.01.79

## Provenienza e metodo
File: `com.sec.android.app.camera_13.1.01.79-1310179060_minAPI33(arm64-v8a)(nodpi)_apkmirror.com.apk` (nome fornito, non attestazione del produttore o compatibilità). SHA-256 `62c2a83035e3f4c0e107ad7e0855c9c1c3bd00469a11bc88230f7ff4733ceb09`; ZIP CRC PASS. Toolkit 0.1: indice SQLite, operandi DEX, CFG, riferimenti, ELF e LLVM ARM64 mirati. Nessuna installazione/esecuzione APK, nessuna ricostruzione Java integrale. I conteggi comprendono codice di terzi e dipendenze.

| DEX | Classi | Metodi | Istruzioni/payload | Blocchi | Archi | Errori |
|---|---:|---:|---:|---:|---:|---:|---:|
| classes.dex | 8139 | 53867 | 708115 | 178072 | 180319 | 0 |
| classes2.dex | 10621 | 54560 | 753740 | 136631 | 119839 | 0 |
| classes3.dex | 2952 | 14820 | 203652 | 42036 | 38761 | 0 |
| Totale | 21712 | 123247 | 1665507 | 356739 | 338919 | 0 |

883134 riferimenti; 21 librerie ARM64. Rispetto alla .17: +9350 metodi con codice, non una misura del miglioramento qualitativo. Otto test sintetici toolkit passati. Zero errori rilevati non equivale a verifica semantica completa.

## Tracce riproducibili
Tutti i localizzatori seguenti sono `classes2.dex`, offset `code_item` in byte, PC in unità di 16 bit. Le sintesi non sono sorgenti ricostruiti.

| Classe / metodo | Offset | Evidenza e limite |
|---|---:|---|
| PictureCallbackManager.isMaxPostProcessingCountReached | 0x34f334 | Ramo camera posteriore alta risoluzione, soglie distinte secondo Detail Enhancer; -1 disabilita il limite specifico. PC 0x32–0x57. Valori delle soglie non risolti. |
| PictureCallbackManager.limitNextCaptureIfNeeded | 0x34f454 | PC 0x2 aggiunge una unità al conteggio pendente prima della verifica: ammissione preventiva. |
| MpiSuperNightNode.processIncompleteMerge | 0x2a1c4c | PC 0x5 legge numero frame, 0x15 ripristina indicatore primo input, 0x17 chiama makeSuperNight. Non prova qualità finale né numero minimo. |
| NightPresenter.isStopShootingAvailable | 0x4edcd4 | Feature gate, timer non attivo, cattura attiva, differenza durata stimata/residua >=2000ms. Non adottare la soglia senza test. |
| NightPresenter.isNightCaptureInProgress | 0x4edc98 | Nuovo simbolo rispetto alla .17; condizione combina isCapturing e durata stimata. Non assumere semantica dalla sola denominazione. |
| MakerSettingApplier.applySettings(Key,Object) | 0x34c724 | PC 0x6–0xd accoda APPLY_SETTINGS. Firma esatta non trovata nell'indice .17; non prova che .17 non avesse una coda equivalente. |
| ThumbnailProcessor.initialize | 0x35e378 | ThreadPoolExecutor core1/max2, keepalive30s, LinkedBlockingQueue senza capacità esplicita. Con coda non limitata, max2 non implica due worker effettivi. |
| ThumbnailProcessor.process(ByteBuffer,DataInfo) | 0x35e580 | Seleziona formato 35 YUV, 42 RGBA, 256 JPEG, altrimenti log. |
| ThumbnailProcessor.lambda$processFlexRgbaThumbnail$1 | 0x35e3e4 | Crea bitmap, copia pixel dal buffer, memorizza miniatura e invia evento. |
| ThumbnailProcessor.lambda$processJpegThumbnail$2 | 0x35e44c | Decodifica JPEG, aggiorna miniatura e invia evento. |
| ThumbnailProcessor.lambda$processYuvThumbnail$3 | 0x35e4a8 | Conversione YUV/RGB, color space condizionale, miniatura ed evento. |
| ExternalJpegNode.getValidImageRegionBuffer | 0x28a5fc | Rect da metadato; fallback stride/slice originale se nullo/invalido; dimensioni e copia buffer nel ramo alternativo. Non dimostrato crop geometrico generico: non replicare la copia lineare. |
| EngineBlur.e | 0x2f02a4 | PC 0x19 chiama getLaplacianBlurScoreNV21(byte[],int,int). Motore Rapid Moment, non provata selezione riferimento Notte. |

I percorsi ThumbnailProcessor erano già presenti nella .17 (nomi indicizzati); nuovo approfondimento, non nuova funzione esclusiva .79. `refFrameIndex` dichiarato e usato nei nodi HDR, ad es. ArcAebHdrNodeBase.processPictureYuv 0x2719e8, PC 0x29–0x37. `validImageRegion` dichiarato in SemCaptureResult.<clinit> 0x21daf4 PC 0x55b. Nessun riferimento esatto indicizzato a `captureAvailableNotification`, `oisHallInfo`, `gyroHistoryInfo`, `availableRemosaicCropCapabilities` nella .17/.79; non dimostra assenza nella HAL.

## ARM64: verifica indipendente
`librm_rapidmoments_jni_a.so` SHA-256 `397d4f3371ad4badf952059a3955664f95f419dc50b1bb69e0dc67c4009d1679` identico in .17/.79/A33 14.1.00.67. Nella .79 disassemblati `getBlurScore` (0xc68,632 byte) e JNI `EngineBlur_getLaplacianBlurScoreNV21` (0xee0,892 byte). Chiamate a cv::Laplacian 0xd10, cv::meanStdDev 0xda0; quadrato della deviazione a 0xe20. Valutazione della nitidezza come varianza Laplaciana. Il modulo `libnode-jni.so` invece differisce fra i tre APK: non inferire uguale implementazione dagli stessi nomi. Nessun codice OpenCV/proprietario importato.

## Implicazioni per RC9 / RC10
- `MainActivity.refreshControls`: blocca il pulsante durante l'intera sessione attiva; `previewTick` campiona bitmap su thread UI. Separare stati acquisizione/elaborazione/salvataggio; prima miniatura provvisoria esplicitamente marcata e identificata per scatto. Una elaborazione pesante, al massimo uno scatto pendente e solo entro budget memoria/disco/termica; annullamento e cleanup indipendenti. Non copiare coda illimitata OEM.
- `Camera2Burst` già usa acquireNextImage, try-with-resources, associazione timestamp, generation e callback di sequenza. Non riaprire lo scatto solo su callback completato: attendere buffer validi, corrispondenza metadati e capacità di coda. Verificare assenza di stalli e frame persi. Non adottare acquireLatestImage per burst.
- `FocusMetric` ha misura multiscala, coerenza e penalità rumore; confronto Laplaciano campionato come ablation, controllando rumore, blur, esposizione, AF/ISP. Non sostituire senza beneficio misurato.
- Terminazione anticipata: distinguere termina/salva da annulla; soglia basata su frame utili e stabilità, non durata copiata. Testare arresto, HDR incompleto, lifecycle e salvataggio atomico.
- Regioni valide: propagare coverage geometrica e stride veri, test bordi, crop non centrato, rotazione, zoom e crominanza 4:2:0; evitare ridimensionamento ingannevole.
- Metadati OIS standard prioritari su A33; coordinate pre-correzione, timestamp, modo effettivo, nessuna assunzione che la presenza del tag abiliti esposizioni più lunghe. Vendor solo diagnostica controllata, non scrittura.

## Riferimenti esterni verificati
- Android ImageReader: https://developer.android.com/reference/android/media/ImageReader — chiudere ogni Image, maxImages limita i buffer acquisiti; acquireNextImage per elaborazione in batch, acquireLatestImage scarta frame.
- Android CaptureResult: https://developer.android.com/reference/android/hardware/camera2/CaptureResult — campioni OIS opzionali, timestamp e spostamenti in coordinate pre-correction active array.
- Specifiche DEX: https://source.android.com/docs/core/runtime/dex-format ; https://source.android.com/docs/core/runtime/dalvik-bytecode.

Riproduzione (da directory toolkit): `python apk_audit.py index <apk> samsung79.sqlite`; `python apk_audit.py flow <apk> 'ThumbnailProcessor;->|MpiSuperNightNode;->processIncompleteMerge' flow --limit 50`; `python apk_audit.py native <apk> librm_rapidmoments_jni_a.so 'getBlurScore|EngineBlur_getLaplacianBlurScoreNV21' native`. Percorsi tra parentesi angolari da sostituire. `python -m unittest -v test_dex`.

## Limiti
Analisi statica di percorsi potenzialmente condivisi fra modelli. Nessun test di installabilità della .79, nessuna misura prestazionale su telefono, nessun accesso alle HAL o alle librerie esterne. Non redistribuire APK o sorgenti proprietari; reimplementazione indipendente mediante API pubbliche e test propri. Le opportunità non sono ancora implementate nella RC9.
