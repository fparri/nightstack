# NightStack — Audit esteso con APK Research Toolkit 0.1

## Metodo e risultati misurati
Analisi statica di APK utente in sola lettura. Il nuovo parser decodifica operandi,
registri, costanti, salti, switch e tabelle di eccezioni; ricostruisce blocchi base e
indicizza riferimenti. Nessun errore strutturale rilevato nei metodi indicizzati,
non equivale a prova di correttezza semantica integrale. I conteggi comprendono
anche librerie e dipendenze presenti nei DEX.

| APK | Classi | Metodi con codice | Istruzioni/payload | Blocchi | Archi CFG | Riferimenti | Errori |
|---|---:|---:|---:|---:|---:|---:|---:|
| Camera_14.1.00.67.apk | 22014 | 125149 | 1702780 | 368665 | 353551 | 904298 | 0 |
| Camera_13.1.01.17.apk | 19776 | 113897 | 1541945 | 333563 | 319842 | 814019 | 0 |
| Fotocamera_9.0.30.25.apk | 4269 | 26961 | 470183 | 111257 | 124745 | 239818 | 0 |

## A33: nuove verifiche ARM64
`librm_rapidmoments_jni_a.so`: la funzione JNI EngineBlur_getLaplacianBlurScoreNV21
(simbolo ELF 0xee0, 892 byte) chiama getBlurScore a 0x1170. Il simbolo getBlurScore
(0xc68, 632 byte) chiama cv::Laplacian a 0xd10 e cv::meanStdDev a 0xda0; a 0xe10
carica la componente scalare del buffer di deviazione standard, a 0xe20 la eleva
al quadrato, quindi restituisce il risultato. Forte evidenza per una misura di
varianza della risposta Laplaciana, non semplice presenza di una stringa.
La JNI controlla input null/dimensioni non positive e ha percorsi di errore -1.
Il wrapper Java EngineBlur.e, classes2.dex method_id 27339 code_item 0x336ac0,
chiama la JNI a PC 0x19 con buffer byte[] e due interi; restituisce un oggetto
contenente il punteggio. Il motore è Rapid Moment; non dimostrato uso nella
selezione di riferimento SuperNight, né attivazione sul modello specifico.

Confronto sorgente NightStack RC9 aggiornato, `FocusMetric.java`: usa già una
misura multiscala sul piano Y con coerenza dei gradienti, penalità rumore e
normalizzazione per luminosità. Non sostituirla con la semplice varianza del
Laplaciano: sensibilità al rumore e allo sharpening possono alterare il ranking.
Proposta indipendente: calcolare un indicatore aggiuntivo economico su ROI
campionata, confrontarlo con focus metric esistente su coppie A/B/A, rumore,
blur sintetico e benchmark completi. Accettare solo se migliora selezione e/o
latenza, mantenendo parità dei fallback.

`libnode-jni.so`: disassemblati per range di simbolo i tre metodi nativi MPI.
- prepareCapture 0xd28b8 (992 B): call a setShotInfo a 0xd2c1c, più call indirette.
- setInputData 0xd25e4 (724 B): call a setSuperNightExtraInfo a 0xd26cc e call indirette.
- processSuperNight 0xd3044 (636 B): call a setSwIspDataInfo a 0xd30c0, getDebugInfo
  a 0xd3240 e getResultInfo a 0xd3248, oltre a chiamate indirette.
Non ricostruiti algoritmi dietro i wrapper o destinazioni indirette. La separazione
tra preparazione, dati per frame, fusione e metadati finali è concretamente
confermata. Le librerie esterne all'APK non sono state recuperate né eseguite.

## A33: CFG e controllo della cattura
- `MpiSuperNightNode.processIncompleteMerge`, classes2.dex 21568,
  code_item 0x2d05b4: un blocco; legge currentCount a PC 0x05 per logging,
  imposta mIsFirstInputFrame a true a 0x15 e richiama makeSuperNight a 0x17.
  Non impone una soglia di qualità o un minimo di frame in questo metodo.
  Proposta: pulsante Termina e salva distinto da Annulla, dopo validazione frame.
- `AeAfManagerImpl.isPossibleAfStateForCapture`, classes2.dex 34079,
  0x3b8d2c: 13 blocchi, 16 archi. Consente AF OFF; impedisce cattura quando
  tap pendente o single AF in certe condizioni; ammette stati 2/4/5/6 nel ramo
  finale. La disponibilità dello scatto NON equivale alla conferma del fuoco:
  non trattare gli stati 5/6 come conferma. Mantenere protezione RC8.
- `PictureCallbackManager.isMaxPostProcessingCountReached`, classes2.dex 35065,
  0x3cdd5c: 11 blocchi, 16 archi; percorso specifico rear/high resolution,
  detail enhancer e flag di configurazione; -1 evita il limite in quel ramo.
  Non equivale a un limite universale. Proposta autonoma: budget memoria/disco,
  temperatura, pairing completato e sessione pronta; coda limitata; backpressure.
- `WaitCaptureAvailableRequest.execute` 38599: 14 blocchi, 42 archi inclusi catch
  conservativi; utile per documentare ripristino sessione e gestione errori.

## Priorità NightStack
1. Proteggere AF e migliorare valutazione della qualità direttamente sulla luminanza.
2. Separare tempo al prossimo scatto e tempo al risultato, usando callback standard
   Camera2 e gestione ownership dei buffer; non fidarsi dei soli tag OEM.
3. OIS pubblico e diagnostica; nessuna correzione doppia di motion e nessun aumento
   arbitrario esposizione. Verificare su A33; mantenere fallback A32/G14.
4. Migliorare fusione e prestazioni con replay reali. Termina e salva con minimo di
   frame validi e gestione sicura dei buffer. Metadati strutturati solo in lettura.
5. Integrare toolkit nella documentazione/strumenti di sviluppo della futura release
   (fuori runtime), richiamo breve nel master prompt. Nomi artefatti minuscoli.

Limiti: analisi statica, non decompilazione Java/C++ completa; nessun APK o codice
proprietario copiato nel toolkit o in NightStack. Nessuna modifica RC9. Nessun test
fisico A33/G14 eseguito. I file possono contenere percorsi condivisi tra prodotti.
Le fonti AOSP/LLVM citate in readme.md definiscono il formato e gli strumenti,
non attestano il comportamento specifico Samsung/Motorola.

Estensione successiva Samsung .79: `../../docs/research/samsung-camera-13.1.01.79.md`. I conteggi sopra descrivono il ciclo iniziale.
