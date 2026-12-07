# Audit mirato Samsung Camera 13.1.01.17 / NightStack RC4

## Provenienza e metodo
APK: Camera_13.1.01.17.apk. SHA-256: 50307f59ceafab64a4cba5d4765c25d2363dbcc30e9ba0e99e4e5d225ed41d60. ZIP CRC verificati (testzip: nessun errore). Tre DEX: 8.116 / 10.542 / 1.118 classi definite, 113.897 metodi con code_item complessivi. Analisi mirata tramite parser delle tabelle DEX e disassemblatore Dalvik locale; non decompilazione Java integrale. JADX e Apktool assenti, download non disponibile per errore DNS. Nessuna esecuzione su telefono. Gli offset seguenti sono offset esadecimali dei code_item in classes2.dex, non indirizzi nativi.

## Tracce riproducibili
| Classe / metodo | Offset DEX | Evidenza osservata |
|---|---:|---|
| AeAfManagerImpl.isPossibleAeStateForCapture | 0x32ea44 | Accetta stati numerici 2, 3, 4. |
| AeAfManagerImpl.isPossibleAfStateForCapture | 0x32ea74 | AF OFF ammesso; tap pendente escluso; stati passivi trattati in base a feature, facing, zoom; stati locked ammessi anche se non confermati. |
| AeAfManagerImpl.isAutoFocusTriggerRequired | 0x32e80c | Trigger condizionato allo stato e al tipo di richiesta. |
| AeAfManagerImpl.updateFocusPriorityPolicy | 0x331ab8 | Distingue FOCUS_PRIORITY da SHUTTER_RELEASE_PRIORITY; fallback focus se informazione assente o feature non supportata. |
| NightPresenter.isStopShootingAvailable | 0x49f0e0 | Feature gate, timer non attivo, acquisizione attiva, durata stimata meno tempo residuo almeno 2000 ms. |
| NightPresenter.onCaptureStopButtonClick | 0x4a0414 | Chiama stopCapture solo se il gate precedente passa. |
| NightPresenter.getEstimatedCaptureDurationInSeconds | 0x49f354 | Zero sotto 1000 ms, arrotondamento per eccesso altrimenti. |
| NightPresenter.onEstimatedCaptureDurationChanged | 0x4a04ac | Memorizza durata e aggiorna view. |
| SecLocaltmNode.processPictureYuv | 0x281508 | Costruisce LocaltmInitParam con gain, DRC, luminosità, condizioni luce, EV, temperatura colore, zoom, volti trasformati geometricamente, condizioni termiche; algoritmi nativi non ricostruiti. |
| ArcMfHdrNode (v2).nativeCallSpecificCommand | 0x284030 | Legge refFrameIndex al primo frame; invia compensazione AE convertita in EV con step del dispositivo. |
| ArcMfHdrNodeBase.processPictureYuv | 0x283328 | Conserva CaptureResult del frame di riferimento e invia buffer, stride e regione valida al motore. |
| MpiSuperNightNode.processPictureInternal | 0x296180 | Primo frame prepara il motore; metadati facciali e input inoltrati durante acquisizione. |
| BufferPoolBase.b | 0x2bf724 | Riutilizzo best-fit tramite NavigableMap.ceilingEntry; limite al numero di buffer; controllo memoria; sostituzione buffer libero troppo piccolo. |
| SuperNightPhotoMaker.T0 | 0x24f810 | Parametri DynamicShotInfo trasferiti alle opzioni di richiesta in rami condizionati dalle capacità. |
| DynamicShotInfo.toString | 0x1f7e38 | Identifica processingMode, dsCondition, dsMode, dsExtraInfo, dsDeviceInfo. |

## Opportunità indipendenti per NightStack
1. AF/AE: valutare risultati di anteprima freschi e stabili prima di rilanciare AF; distinguere fuoco confermato da scansione terminata. Misurare latenza e nitidezza su scene statiche, movimento e tap; mantenere fallback RC4. AE_LOCKED può essere uno stato valido se coerente con la richiesta; FLASH_REQUIRED non equivale a esposizione sufficiente.
2. Diagnostica: leggere solo chiavi realmente enumerate tramite API pubbliche, distinguendo supporto dichiarato e valore effettivo. In particolare refFrameIndex, validImageRegion, captureTotalGain, captureEv, drcRatio, brightnessValue, lightCondition. Nessuna scrittura vendor o dipendenza Samsung.
3. I/O: RC4 usa lo stesso Handler per callback Camera2 e listener ImageReader che esegue packing e scrittura NV21 sincroni. Misurare queue delay, packing, I/O e callback separatamente prima di decidere se adottare un worker con coda strettamente limitata. Un frame 4000x3000 NV21 occupa 18.000.000 byte; 8 frame 144 MB, 24 frame 432 MB. Mantenere cache su disco e limiti di memoria, associazione timestamp, annullamento e cleanup.
4. Local tone mapping: non riscrivere il Night Color Engine. Testare protezione prudente delle ROI facciali se coordinate affidabili; valutare incarnato, alte luci, crominanza e naturalezza su più scene. Il motore Samsung riceve volti, non è dimostrato come li utilizzi internamente.
5. HDR: RC4 già seleziona un riferimento per nitidezza e compatibilità EV e usa metadati per EXIF. Registrare eventuale suggerimento OEM senza seguirlo automaticamente; distinguere compensazione utente da EV relativo di bracket; verificare che lo sviluppo rispetti l'intenzione espositiva.
6. UX Notte: separare terminazione con raffica valida da annullamento; gate basato su frame utili e coerenza, non copia della soglia Samsung. Stima durata da misure vere, senza promessa di termine preciso.

## Limiti
Le classi e i rami descritti sono presenti nel pacchetto, non necessariamente attivi sul Galaxy A32 5G. Nessun algoritmo nativo proprietario completo ricostruito, nessuna libreria riutilizzata, nessuna modifica RC4, nessun benchmark Android eseguito. Le raccomandazioni sono ipotesi tecniche e non benefici misurati. Il documento contiene sintesi indipendenti e localizzatori, non sorgenti Samsung redistribuiti.
