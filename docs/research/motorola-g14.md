# NightStack — Audit approfondito Motorola / UNISOC

Baseline: NightStack RC9 revisione ricerca. APK fornito `Fotocamera_9.0.30.25.apk`, SHA-256 `ebf34d15eb4d0d3eadfd62dab56a3e37afee0512a7ec3a60fabc808cb02390e6`.

## Metodo e confidenza
ZIP CRC integro. 1 DEX, 4.269 class definitions, 33.993 method IDs, 26.961 metodi con code item, 40.073 string IDs. Decodifica statica con parser Python delle tabelle DEX, larghezze istruzioni, payload e riferimenti a metodi/campi/tipi/stringhe; 470.183 record di istruzione/payload percorsi, nessun errore di decodifica rilevato. Analisi mirata del flusso di controllo e degli argomenti nei metodi indicati sotto. Non è decompilazione Java integrale né una verifica semantica di tutti i metodi. JADX/baksmali/androguard non disponibili. Nessuna esecuzione APK, nessuna verifica firma o manifest, nessun accesso al firmware/HAL nativo. Gli offset seguenti sono in unità DEX da 16 bit, relativi al code item; i method ID sono validi solo per questo DEX. Nessuna copia di codice proprietario nel progetto. Nessuna modifica RC9.

## 1. Alta risoluzione: evidenza concreta
- `com.android.ex.camera2.portability.SprdCameraCharacteristics.<clinit>` dichiara `com.addParameters.sprdUtrlSize` come int[].
- `SprdAndroidCamera2Capabilities.<init>` method ID 16385, 0x62–0x7a: legge la caratteristica; se array con almeno due elementi costruisce Size con elementi 0 e 1 e lo aggiunge a mSupportedHighResolutionPhotoSizes.
- `com.dream.camera.modules.highresolutionphoto.HighResolutionPhotoModule.requestCameraOpen` ID 19457, 0x00–0x36: dopo DreamUtil.getRightCamera sceglie 39 se non zero, altrimenti 37, e invoca CameraProvider.requestCamera con l'ID e il flag useNewApi. Non prova che tali ID siano pubblici o attivi sul G14. Non tentare ID non enumerati né aggirare restrizioni.
- `updateParametersPictureSize` ID 19459, 0x0c–0x64: prende la prima dimensione dalla lista supportata, imposta foto e thumbnail EXIF, calcola preview ottimale secondo aspect ratio. Non dedurre che la lista sia ordinata o che la dimensione sia 50 MP.
- `useNewApi` ID 19461: scelta condizionale; il modulo non dimostra l'uso universale di Camera2 su tutte le configurazioni.
- Azione: inventariare getCameraIdList, caratteristiche pubbliche di ogni ID, physical IDs/logical multi-camera, stream map standard e maximum-resolution se supportata; leggere eventuale tag sopra solo tramite chiave restituita da getKeys. Un valore vendor non autorizza una combinazione stream. Verificare output reale e dettaglio, distinguere upscale da lettura sensore.

## 2. Raffica e disponibilità del prossimo scatto
- `AndroidCamera2AgentImpl$Camera2Handler.monitorNextCaptureStates` ID 15603, 0x00–0x85: legge result `sprdNotifyNextCapture` Integer; valore 1 attiva il percorso. Con listener attivo, raffica non annullata e conteggio inferiore al massimo, accoda un job sul dispatch thread. Notifica anche onNextCaptureReady se callback presente. `PhotoModule.onNextCaptureReady` ID 25934 riabilita interazione scatto.
- `HighResolutionPhotoModule.updateNextCaptureCallback` ID 19458: registra callback solo in base a configurazione thumb e shot-to-shot front/rear; `updateParametersThumbCallBack` ID 19460 abilita thumbnail condizionatamente. Non assumere presenza sul G14.
- `SprdAndroidCamera2Settings.updateRequestBurstNumberMode` ID 16420 scrive mBurstNumber nella request `capMode` (int). Non trasferire numeri o semantica a un dispositivo diverso.
- RC9: Camera2Burst usa captureBurst, ImageReader YUV maxImages 3, associa frame a timestamp e gestisce failure/bufferLost/sequence aborted. Conservare. Proposta: misurare latenza callback, inter-frame e scrittura; fallback standard a raffiche brevi/sequenziali solo dopo evidenza di perdita/stallo, budget globale e annullamento; non aspettare indefinitamente un tag vendor. Separare acquisizione e fusione con coda limitata; miniatura provvisoria locale identificata come tale, niente doppio salvataggio definitivo.

## 3. AF, HDR, ZSL e transizioni
- `PhotoModule.onLongPress` ID 25930, 0x29–0x63: se HDR attivo lo disabilita; se isHdrZslEnable falso, registra isAELockPanding e coordinate touch e ritorna. `onPreviewStarted` ID 25936, 0x1d–0x32: esegue il lock rinviato via FocusOverlayManager.onLongPress e azzera flag. Evidenza di transizione asincrona, non obbligo universale di disattivare HDR.
- `AndroidCamera2AgentImpl$Camera2Handler$5.monitorControlStates` ID 15570, 0x9b–0xc6: legge AE_STATE e vendor `isTakePictureWithFlash` (alias CONTROL_SPRD_NEED_AF_BEFORE_CAPTURE), aggiorna flag mNeedAfBeforeCapture in funzione dei risultati. È correlato alla decisione flash/AF, non un generico punteggio nitidezza. Non introdurre logica flash nuova senza test.
- `SprdAndroidCamera2AgentImpl.monitorShowFocusRingResult` ID 16377: legge sprdAfStateEnable per callback di indicazione del fuoco. Non sostituisce CONTROL_AF_STATE.
- RC9 disabilita CONTROL_ENABLE_ZSL nel builder base (Camera2Burst.java circa riga 76) e usa TEMPLATE_STILL_CAPTURE per raffica; protegge AF non calibrato. Conservare. Proposta: dopo cambio sessione/stream/modalità, richiedere risultati freschi associati a generazione e request, con timeout; non utilizzare vecchi lock. Valutare fallback e recupero preview in test Android.

## 4. Diagnostica scena, esposizione, colori
- `SprdAndroidCamera2AgentImpl.monitorControlStatesHdrDetect` ID 16372: legge isHdrSceneForAuto Integer e inoltra valore al callback quando abilitato. Non è una misura pubblicamente documentata di gamma dinamica.
- `monitorControlStatesAuto3DnrSceneDetect` ID 16370: legge sprd3is3dnrScene Integer, inoltra booleano nonzero se detection e callback attivi. Non prova una fusione temporale HDR+ in app né il numero di frame hardware.
- `monitorHoldStableResult` ID 16374: legge sprdStabilityCurrent Integer e inoltra al callback. Nessuna soglia/scala fisica provata.
- `monitorControlStatesBlurCapture` ID 16371: legge sprd3BlurCapVersion; callback su transizione a 1. Nome/contesto ritratto, non prova un indicatore generale di mosso.
- `SprdAndroidCamera2Capabilities.buildExposureTimeList` ID 16394: combina range standard di esposizione con lista di tempi e array opzionale `sprdSendorExposureLongTime` double[]. Non dedurre unità dei vendor values senza prova.
- `SprdAndroidCamera2Settings.updateRequestManualWhiteBalance` ID 16424: scrive `sprdAwbCtValue` quando WB MANUAL. `sprdAwbCtRange` int[] dichiarato in characteristics e letto da buildAWBCtRange. Non scambiare request per result.
- `getRequestSettings` ID 16413, 0x67–0x6f: scrive `uShutterTimeNanos` long dalla variabile mShutterTimeNanos. Non è timestamp sensore verificato. Per matching mantenere SENSOR_TIMESTAMP e Image.getTimestamp.
- `updateOtherTag` ID 16417: riferimenti effettivi a HDR normale, correzione distorsione, motion check (video), fast thumb. Non dedurre algoritmi ISP o uso per fotografia Notte. `sprdEVArray` dichiarato ma nessun ulteriore riferimento diretto al campo trovato nella scansione: nessuna prova di bracket via tag.

## 5. Whitelist diagnostica candidata (sola lettura, chiavi enumerate)
Prefisso esatto comune `com.addParameters.`. Tipi ricavati dai costruttori Key nei tre <clinit>. Non costruire chiavi nascoste, non scrivere vendor tag, valori null assenti/errore esplicito, array limitati.

| Ambito | Chiavi | Tipo dichiarato |
|---|---|---|
| Characteristics | sprdUtrlSize, sprdCamFeatureList, sprdAwbCtRange, availableISO | int[] |
| Characteristics | sprdAvailableAutoHdr, sprd3availableAuto3dnr, availableSensorType | int/Integer |
| Characteristics | sprdCamIdSensorRoleType | Byte |
| Characteristics | sprdSendorExposureLongTime | double[] |
| Result | sprdNotifyNextCapture, sprdStabilityCurrent, sprdAfStateEnable, isTakePictureWithFlash, isHdrSceneForAuto, sprd3is3dnrScene, sprdAIScene, sprd3BlurCapVersion | int/Integer |
| Request default | sprdZslEnabled, sprdHdrPlusEnabled, sprdAutoHdrEnabled, capMode, sprdAppmodeId, sprdAppPictureNum, sprdfastthumb, sprdAwbCtValue, videomotioncheck | int |
| Request default | sprdEVArray | int[] (solo dichiarazione verificata) |
| Request default | uShutterTimeNanos | long |

RC9 HardwareIntelligence.java righe 47–48 enumera vendor request/result; righe 62–87 filtra valori a MTK e Samsung. Ampliare anche characteristics, mantenendo distinzione da request/result. CaptureIntelligence.edgeMode è invocato con mediaTekTags in Camera2Burst circa riga 185: non estendere automaticamente FAST a UNISOC. Aggiungere famiglia di tag e profilo per capacità/evidenza, override e fallback; Build.SOC_MANUFACTURER solo indizio (API31+). Self-Test: ISP, range, AF A/B/A su Moto G14; test a risoluzione comune; registrare ripetizioni, temperatura e comparabilità.

## 6. Ricerca esterna e controverifica
- Android Camera2 CaptureRequest: https://developer.android.com/reference/android/hardware/camera2/CaptureRequest — ZSL standard è facoltativo e può cambiare temporalità dei frame; non confondere col controllo proprietario.
- AOSP/AndroidX fix per UniSoc: https://android.googlesource.com/platform/frameworks/support/+/f524aafad79661c6a0438c3b4bdde798a3359c6d — segnala assenza di risposta HAL per TEMPLATE_VIDEO_SNAPSHOT; non riguarda direttamente il percorso fotografico NightStack che usa STILL_CAPTURE. Esempio di quirk documentato, non importare AndroidX runtime.
- AOSP CameraX Device.kt: https://android.googlesource.com/platform/frameworks/support/+/2494ba748b403d75efae084765e538f3cadb4420/camera/camera-camera2/src/main/java/androidx/camera/camera2/internal/compat/quirk/Device.kt — difficoltà di identificare in modo univoco UniSoc; rilevamento basato su più indizi. Preferire capability e test.
- Ricerca dei vendor tag non ha restituito una specifica autorevole pubblica per questo G14. Non inferire valori validi, disponibilità o privilegi.

## 7. Roadmap RC10 e gate
P0: acquisizione robusta, diagnostica characteristics/request/result UNISOC, log di latenza e perdite, preservare AF/ISP A32 validati, benchmark Completo RC9 con nuovi frame nitidi, accelerazione motore comune. P1: fallback raffica condizionale a evidenza, UI con stato acquisizione distinto da elaborazione, profilo ISP derivato da Self-Test (non promozione automatica senza verifiche), registrazione robusta e fusioni selettive su replay. P2: alta risoluzione pubblica, segnali vendor corroborati con metriche standard, WB avanzato solo se supportato. Non integrare video, beauty, filtri, watermark o binari proprietari.

Gate G14: installare RC9, inventario, Self-Test, benchmark Dettaglio Standard 4 frame e JPEG stock stessa scena; poi Completo se funziona. A33 Exynos: inventario e Self-Test indipendenti, OIS da verificare. A32 rimane baseline di regressione. Una app, Camera2 esclusiva, zero-libs, offline, KISS/Pareto, UI professionale, standard aggiornati condivisi, ricerca critica Internet e master prompt autosufficiente consolidato. Nomi sorgente/APK distribuiti minuscoli dalla prossima release.
