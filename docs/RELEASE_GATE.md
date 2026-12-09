# Gate di pubblicazione 1.0.0 stabile
Stato di questa consegna: **1.0.0-rc12-b**. Le verifiche desktop non certificano la HAL del dispositivo.

| Gate | Criterio | Stato |
|---|---|---|
| JVM/JNI | Suite `NIGHTSTACK_NATIVE_TEST=1 NIGHTSTACK_LARGE_TEST=night-large bash tests/run.sh` senza errori | RC12-B: PASS suite estesa JNI e finale ordinaria; estesa prima delle ultime modifiche di sola telemetria. |
| Replay | 8 YUV reali 12 MP, confronto con JPEG Android di riferimento, heap 128 MiB | PASS RC12-A: replay Notte A32 8/8; RC12-B: HDR A32 6/6 stesso peso, confronto reale, baseline pixel identica; Notte A33 RC12-A 12/12 pixel identici, heap128. Vecchio A33 RC11.2 part01 manca |
| Android build | assembleRelease + lintRelease + firma e zipalign verificati | Da eseguire su GitHub Actions |
| UI professionale | Layout completo, contrasto, testo scalabile, TalkBack, slider annunciati, touch target 48dp, inset, lifecycle | Verifica fisica RC12-B aperta |
| Acquisizione | Auto, Notte, HDR, Ritratto, Dettaglio, Anti-rumore: JPEG aperti in galleria e report coerenti | Da collaudare |
| Anteprima e lifecycle | Frontale/posteriore, orientamento, zoom, tap, pausa/ripresa, scatti consecutivi, annullamento | Da collaudare |
| AF | Fuoco computazionale in scena scura e HDR/altre modalità compatibili; controllo movimento | Da collaudare |
| HDR | Scena finestra, bracket misurato e fallback senza dichiarare recupero inesistente | Replay reale PASS, prove fisiche RC12-B e scene multiple aperte |
| Ritratto | Persona singola, sfondo distante, capelli, occhiali, più soggetti; intensità 0 e 55 | Da collaudare |
| Prestazioni | Tempi sul Samsung, 8/12 frame, termica, memoria, recupero cache | Da collaudare |
| Salvataggio | Originale opzionale, ZIP standard/completo, checksum, cache scarsa, nessun file orfano | Da collaudare |

Se un gate fallisce, conservare report e correggere il difetto. Solo dopo esito positivo di tutti i gate si può pubblicare la 1.0.0 stabile con nuovo versionCode (almeno 40). Non è necessario introdurre funzioni ulteriori per il solo numero di versione.

RC1: i sei benchmark sul Samsung hanno confermato acquisizione e salvataggio; qualità Ritratto/AF, geometria frontale e tempi non erano sufficienti. RC2: sei modalità provate, Fast Auto e Auto HDR funzionanti; bokeh asimmetrico, tempi elevati e AF da migliorare. RC3: PASS storico JVM/JNI e replay reale desktop, altri gate aperti. RC4: PASS desktop e replay sintetico, Android ancora aperto. RC5: benchmark Dettaglio 4 NV21 reale fornito dopo la consegna; non tutti i gate Android completati. RC6: suite desktop e replay Dettaglio reale PASS, restano aperti gli altri gate.

Gate integrativi RC5 (non equivalgono a una certificazione del dispositivo):
- Inventario per tutti gli ID, anche anteriori 1/2 se visibili, e confronto formato/modalità; verificare che i tag siano accessibili senza privilegi.
- Se disponibile, Maximum Resolution 48 MP in Dettaglio, zoom 1×, 4 frame, SR OFF, cache sufficiente; verificare JPEG, dimensioni effettive, sensorPixelMode e rientro ad Auto se HAL rifiuta. Misurare qualità reale rispetto a 12 MP e Samsung Camera.
- Esperimenti uno alla volta: riuso AF (scena statica/variata), anti-flicker (lampade e luce naturale, EV reali), volti (persona in Notte), ISP HQ/FAST/OFF, worker I/O (scatti consecutivi, annullamento, pausa, cache scarsa).
- Verificare termica, tempi di acquisizione e pack+write senza sommarli se sovrapposti.

Gate integrativi RC6:
- Dettaglio 12 MP, 4 frame, HQ/OFF edge, SR OFF: confronto baseline RC5 con RC6, benchmark Standard per tempi e Completo per replay. Misurare almeno tre ripetizioni alternate con termica normale; nessuna estrapolazione dei tempi desktop.
- Attivare Conserva blocco AF del driver, lasciando OFF riuso AF continuo. Verificare fuoco vicino/lontano, tap, `focusSettleNote`, `focusSettleMs`, `afState`, `afMode`, `lensState`, nitidezza per frame e diottrie; riportare mancata conferma, evitare loop.
- Separatamente confrontare MINIMAL e Nitidezza ISP FAST/HIGH_QUALITY. Verificare `ispNoiseRequested`, `ispEdgeRequested`, `noiseMode`, `edgeMode`.
- Esaminare `vendorRequestDefaults` e `vendor.com.mediatek.*` nel benchmark; assenza o valore sconosciuto non autorizza scritture vendor. 48 MP solo se stream dichiarato.
- SR in Dettaglio, Automatica o 2×, controllare `srActualScale`, `srReason`, `diskTiming.srPhaseMask`, `diskTiming.srPilotSupport`, `srTileCoverage` e risoluzione JPEG. Non abbassare i gate senza prova fotografica.

## Gate integrativi RC7
- Self-Test su ID 0 e frontali compatibili; risoluzione e timestamp coincidenti per ciascuna coppia; se configurazione rifiutata, fallback esplicito o errore controllato.
- Verificare modalità ISP richieste/effettive, baseline ripetuta, comparabilità ISO/tempo, fuoco e stabilità; confronto AF manuale solo condizionale. Nessuna certificazione ITS.
- Annullamento, pausa/ripresa, temperatura severa, sessione rifiutata, ZIP parziale/errore, pulizia, preferenze immutate, ripristino anteprima; nessuna foto di test in galleria.
- `python3 tools/check_release.py` PASS prima della distribuzione.

## Gate integrativi RC8
- Su ROM stock e GSI: AF AUTO/IDLE, focusSettleNote e conteggi AF; vicino/lontano/tap, raffiche e fallback. Self-Test riacquisizione `af_auto_recovered`, AE comparabile e ritagli.
- Dettaglio HQ edge OFF vs Adattiva, SR OFF 4 frame; verificare edgeRequested/edgeMode, softwareSharpBeforeIsp/sharp, aloni, rumore, tempi ARM. Modalità manuale non attenuata.
- Motion proxy Notte OFF/ON: statico, soggetto mobile, cambio luminosità; verificare previewMotionFraction e motionCeilingMs, esposizione effettiva, conteggi invariati.
- RC7 Self-Test su entrambe ROM riuscito; RC8 stock AF e adattiva riusciti nelle due raffiche, Self-Test recupero riuscito; altre prove fisiche aperte.

## Gate integrativi RC9
- Suite estesa night-large finale, Android build/lint/firma e Android UI accessibilità (font scalabile, 48dp, TalkBack, inset, contrasto, stati/fallback).
- Dettaglio Adattiva con benchmark Completo 4 frame e tutte parti, confronto bande OFF/ON a replay su nuovi NV21; ripetizioni tempi Standard ARM.
- SR Automatica, 8 frame, luce buona, supporti per scala e output/fallback, nessun upscale senza supporto; Notte motion localizzato e illuminazione variabile, cap e conteggi.

Gate RC10 aggiuntivi: A33 e G14 inventario/Self-Test e sei modalità; OIS driver/ON/OFF con metadati reali, nessuna estensione esposizione automatica; opzioni miniatura/termina Notte ON/OFF e annullamento, gruppi incompleti e fallback, memoria, lifecycle, TalkBack. Tutti aperti su Android.

Gate RC11 aggiuntivi: layout/font/inset G14 e 12.53 MP automatici; Self-Test fallback, sonda manual AE, JPEG-only standard/HDR/Extensions opt-in con originali e errori, annullamento/ripresa/risorse. CNR A/B/C su input Notte reale completo, confrontare bilaterale/Haar/piramide con stessi frame, zero strength e fallback; verificare temperatura, texture, colori, tile. Gyro XYZ solo diagnostico, non warp. Tutti aperti su Android. Non promuovere a stabile sulla sola base dei test JVM/JNI.
