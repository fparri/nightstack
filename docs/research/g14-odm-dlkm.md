# NightStack — Audit G14 ODM e vendor_dlkm
Data: 2026-12-07. Fonte: `odm_a e vendor_dlkm_a.zip` fornito dall'utente, CRC ZIP verificato (testzip=None). Studio statico, non esecuzione. Riferimento: RC10 Research Edition.

## Integrità e metodo
- ODM: 107851776 byte, 418 percorsi esclusa radice, 375 file regolari.
- vendor_dlkm: 10330112 byte, 142 percorsi esclusa radice, 139 file regolari.
- Entrambe EROFS, magic 0xE0F5E1E2, blocchi 4096 byte, meta_blkaddr=0.
- Lettore EROFS in sola lettura già impiegato per vendor: directory, file plain/inline e compressione LZ4 compatta selezionata. Non certifica l'intero filesystem. 76 JSON di /etc/lwp/Topology decodificati e interpretati senza errori: 46 pipeline, 26 session, 4 configurazioni di supporto.
- SHA256 immagini:
  - `odm_a.img`: `9ec401a6a31b8c4725726bd5051e1c5a8a2b45306a6185ec7859bd26f29eb587`
  - `vendor_dlkm_a.img`: `9852a75945804f1276828f04ce2bb540886b4318b4b4e87c36cdaa5164557933`

## Evidenza primaria: topologie OEM
`/etc/lwp/Topology/session/Session_ThirdParty.json` elenca anteprima NV12 1440x1080, JPEG 3264x2448, NV12 320x240, più sei pipeline. Il percorso `/etc/lwp/Topology/pipeline/Pipeline_ThirdParty_Auto_Capture.json` contiene MultiFrameRouterNode con rami MFNR_4Node, HDR4Node, single e flash. Questi convergono su output_router, che nel ramo default passa a YNRCNRNode, FaceBeautyNode e JpegNode. Rami di test e altri client esistono ma non si propone di impersonare alcun client.
`Pipeline_App_Yuv_Capture.json` contiene quattro nodi sorgente, FaceDetectSDKNode e sink; nessun nodo MFNR/HDR/YNRCNR esplicito in questo grafo. Questo riguarda il grafo software, non esclude elaborazioni ISP precedenti. `Pipeline_ThirdParty_Auto_Callback.json` contiene solo sorgenti e sink.
Conclusione: plausibile spiegazione indipendente del residuo locale JPEG inferiore allo YUV nel Self-Test RC10 G14. Non dimostra quale grafo venga selezionato sul telefono né che JPEG sia sempre migliore. La ricerca di nomi letterali di queste sessioni in camera.unisoc.so non ha prodotto riscontri; manca il collegamento dinamico.

## Sessioni e risoluzioni interne dichiarate
| JSON (prefisso Session_) | JPEG max | RAW max |
|---|---|---|
| ThirdParty | 3264x2448 | non elencato |
| Rear_AutoDC | 3264x2448 | non elencato |
| Rear_HighResolution | 8000x6000 | non elencato |
| Rear_NightPro | 4000x3000 | non elencato |
| Rear_Professional | 4000x3000 | non elencato |
| Rear_RawMFNR | 4000x3000 | 8000x6000 |

I dati sono template di configurazione, non capacità Camera2 garantite. G14 RC10 ha dichiarato YUV 4080x3072, non RAW; il template ThirdParty non costituisce un limite effettivo verificato. `common_board.json` riporta anche flag generici non necessariamente corrispondenti al G14, ulteriore cautela.
`Pipeline_Rear_HighRes_Capture.json`: BrightRouter distingue low_bright (router MFNR5/single/flash, YNRCNR) e high_bright (FaceDetect); convergono attraverso FaceBeauty e upScaleNode prima di watermark e JPEG. Non prova che ogni foto da 50 MP sia interpolata: input e comportamento del nodo da verificare.
`Pipeline_Rear_NightPro_Capture.json`: ArcSNNode oppure MFNR_4Node, poi HDRRouter, HDR4 opzionale, YNRCNR e JPEG.
`Pipeline_Rear_NightPro_Raw_Capture.json`: XDRNode tra sorgente e sink. Il percorso frontale omonimo contiene RawMFNRNode. `Pipeline_Rear_NightPro_Raw_Yuv_Capture.json`: HDRRouter, HDR4 opzionale, YNRCNR e JPEG.
`LwpPlugin.json`: configurazioni FastThumb_Plugin nei percorsi MF router, BrightRouter e Professional. Evidenza indipendente di separazione miniatura/cattura; non misurata.

## ISP
`/etc/isppipeline/Pipeline_Linkage.json`: 33 blocchi dichiarati, catena principale con BLC, RGB_GAIN, ALSC, AWB, PPE, BPC, BNR, IMBALANCE, GTM_MAPPING, CFA, CMC, RGB_LTM, RGB_GAMC, XTM, HSV, CCE, UVDIV, 3DNR, YUV_PRECDN, YNR, EE, Y_GAMMC, UV_CDN, UV_POSTCDN, IIRCNR_IIR, BCHS, MFNR, YNRS, CNR. Sono definizioni e legami, non prova dell'attivazione simultanea. HDR, Mfsr e altri nodi sono dichiarati ma non nella catena principale. Non riprodurre le proprietà vendor né alterare la configurazione.

## ELF
Sei librerie ODM estratte, lette con readelf; simboli esportati verificati:
- libBSTHDRDETECT.so: bstHdrDetectInit, bstHdrDetect, bstHdrDetectGetParams, bstHdrDetectSetParams, bstHdrDetectUninit.
- libBSTMultiExpoGainHDR.so: bstHdrInit, bstHdrAddFrame, bstHdrRender, bstHdrGetParams, bstHdrSetParams, bstHdrUninit; simboli tflite e funzioni thread presenti. Non dimostra l'uso del motore o di una rete neurale durante ogni scatto.
- libarcsoft_hdr_detection.so: ARC_HDRD_Init, ARC_HDRD_Process, ARC_HDRD_SetThreshold, ARC_HDRD_UnInit.
- libarcsoft_singlecam_bokeh.so: ARC_SCBHI_Init/Process/Uninit e ARC_SCBHV_Init/Process/Uninit.
- libcamsensor.so: simboli di informazioni statiche sensore, calibrazione, PDAF, shutter, EXIF.
- libsensorlistcfg.so: estratta e hash; nessuna conclusione algoritmica.
Sono presenti librerie per sensori S5KJNS, HI1634B e altri: non identificano univocamente il sensore fisico del dispositivo.

## Driver
sprd_camera.ko, sprd_sensor.ko, sprd_camsys_pw_domain.ko: SHA256 identici ai tre moduli già estratti da vendor_boot nel primo batch. Non ripetere l'analisi precedente. sprd_cpp.ko: simboli cppdrv_scale_start, cppdrv_scale_slice_param_set, cppdrv_scale_capability_get; indicano interfaccia di scaling e lavoro per slice. Nessun accesso diretto al driver proposto.

### SHA256 file estratti
- `libBSTHDRDETECT.so` — 448656 byte — `475c3407368c2abbd3f8a40593076218466d211fd676c64d24de7270fdf84858`
- `libBSTMultiExpoGainHDR.so` — 24718296 byte — `4a56c5dab172f1f678a34044720667018cf0f5fbad68ecfc935a14e70718a188`
- `libarcsoft_hdr_detection.so` — 15227416 byte — `affcb5064fdfb1ec78f62eb138aa4877f2ba676599280cd2b6c3ccb2a5bab40e`
- `libarcsoft_singlecam_bokeh.so` — 16186608 byte — `bfaf714984382b2f6c574e7483a1345cebc467bc3b2eb69d2c2e9a472bb8e55f`
- `libcamsensor.so` — 274408 byte — `ffeea90716a60678772b54b1e266ef480f99d51cb71dde9fad13e0ec06329688`
- `libsensorlistcfg.so` — 22808 byte — `af399302802f967c2f8d5fc7c9d0d4c7a2b01a75f87efd225c6cca8df0f11ef6`
- `sprd_camera.ko` — 3630520 byte — `42dbb67530e2d6693b303be80196ca5475aa878f63f25e14449136468cc85ff5`
- `sprd_sensor.ko` — 174336 byte — `99702bbd8d84322f1a2194493250fe42c0e8280725f9201272a895acf8496f34`
- `sprd_camsys_pw_domain.ko` — 120760 byte — `37ca7705ec6e7a8920d1ea9178f64de2571875b16ab088df062aa3ec5c951097`
- `sprd_cpp.ko` — 227808 byte — `48bff845da81f96c3673191c78d1fad39f693b347e44d0d4525d5601c9a4cf63`

## Piano di validazione RC11
1. Correzione selezione 12,53 MP e layout G14. Verifica sessione e foto reali; nessun hardcode dei limiti dei template.
2. Esperimento JPEG Camera2 normale, JPEG con scene HDR se dichiarata, JPEG Camera2 Extensions HDR e fusione NightStack YUV. A pari scena e risoluzione, ripetizioni, metadati, tempi e foto originale; disattivare abbellimenti quando possibile. Usare JPEG OEM senza ricompressione per confronto.
3. Per fusione YUV: non presumere che l'ISP sia privo di elaborazione; misurare effetto NR/edge e rumore correlato. Evitare doppio denoise/sharpen.
4. HDR adattivo e ritratto: studiare criteri pubblici e sviluppare autonomamente. Nessun codice, tuning o modello proprietario nell'app.
5. Alta risoluzione: distinguere dimensioni output, risoluzione sensore, dettaglio effettivo e interpolazione; verificare capacità esposte standard. Non tentare ID nascosti o modifiche firmware.
6. Restante materiale: system_ext_a.img. Non chiedere di nuovo ODM, vendor_dlkm o vendor. system/product solo se necessari.

## Fonti esterne consultate
- https://developer.android.com/reference/android/hardware/camera2/params/StreamConfigurationMap.html
- https://developer.android.com/reference/android/hardware/camera2/CameraDevice
- https://source.android.com/docs/core/camera/camerax-vendor-extensions
Le API pubbliche e le combinazioni effettive di stream sono il criterio per la compatibilità, non le topologie interne.

## Limiti
Analisi statica di configurazioni, simboli e file selezionati, non decompilazione integrale dei motori BST/ArcSoft, né verifica di quale percorso sia attivo sul G14. Nessuna modifica RC10, nessun benchmark fisico.
