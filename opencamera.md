# NightStack — Audit Open Camera 1.57

Baseline NightStack RC9 (VersionCode 33). Fonte: archivio utente `opencamera-code-9f586f341547e26444860fbbc3bd223ffd9b4796.zip`, manifest 1.57 / 97; identificativo nell'archivio, non verificato su repository remoto. Audit statico mirato; nessun codice importato, nessuna build o misura Open Camera. Percorsi Java relativi a `app/src/main/java/net/sourceforge/opencamera/`.

## Evidenze e decisioni

| Priorità | Fonte Open Camera | Evidenza | Azione NightStack proposta |
|---|---|---|---|
| P0 | `cameracontroller/CameraController2.java:7071–7090` | In NR, disattivazione ISP evitata sui Samsung, commento su S24+ | Conservare HQ e FAST adattivo RC8/9; non universalizzare né basarsi solo sul brand. A32: evidenza autonoma dai Self-Test. |
| P1 | `CameraController2.java:6262–6303`, `7058–7062` | Allinea esposizione preview a still manuale su Samsung; template MANUAL per workaround Pixel | Diagnostica requested/result già presente. Test mirato di AE OFF, template MANUAL e priming preview se metadati non rispettati, entro budget; non forzare su A32 se controlli non supportati. |
| P1 | `CameraController2.java:7123–7159`, `CameraController.java:46–47`, `HDRProcessor.java:846–871` | NR automatico 3/4/8/15 frame secondo luce, ISO/esposizione; preserva AE su moderni dispositivi; downsample 2 in scarsa luce | Integrare ISO/esposizione reali con scena/gyro/movimento nella policy automatica esistente; non copiare soglie, non ridurre risoluzione senza consenso; manuale rispettato. |
| P1 | `HDRProcessor.java:1054–1129`, `1144–1197`; `JavaImageFunctionsHDR.java:760–960` | Allineamento ridotto, ricerca più ampia al buio; fusione incrementale con residuo di vicinato, Wiener e rifiuto outlier; taper temporale | Confrontare robustezza su nuovi NV21 RC9; implementazione autonoma, sfruttare YuvFusion/Fusion/NoiseMap/TemporalBands già esistenti. Non equiparare a HDR+ frequenziale. |
| P1 | `HDRProcessor.java:347–450`, `493–510` | Stima risposta relativa tra esposizioni da campioni di immagini allineate | Studiare stima robusta della risposta YUV per HDR, escludendo saturi/moto; mantenere fallback metadati. |
| P1 | `JavaImageProcessing.java:26–76`, `106–253` | Cache strisce bitmap, worker per bande | NightStack ha già tessere/cache/ParallelBands; profilare fusioni di passaggi, scratch e copie, non importare nuova infrastruttura. |
| P1 | `ImageSaver.java:62–78`, `314–404` | Coda con costo per tipo di output, include lavoro in corso | Eventuale anteprima e acquisizione successiva asincrona con budget byte/heap/disco, non semplice aumento coda. |
| P1 | `preview/Preview.java:9090–9126`, `ui/DrawPreview.java` | Istogramma ~200 ms, zebra/peaking ~83 ms, background | RC9 MainActivity.previewTick 350 ms sul main; separare calcolo da disegno, campionare a frequenza adattiva, una richiesta in corso; preservare lifecycle/termica, test jank e accessibilità. |
| P0 | `app/src/androidTest/.../InstrumentedTest.java` | Test AF, scatto con AF, rilascio durante AF, HDR lento, bracketing cancel, NR, lifecycle | Aggiungere collaudi Android strumentali senza dipendenze runtime, test su hardware vero; non confondere con JVM/JNI. |

## Vincoli
Open Camera dichiara GPL v3 o successiva (`_docs/index.html:205`, `_docs/gpl-3.0.txt`); AndroidX ha licenze separate. Studiare i principi, implementare autonomamente; nessun trapianto di codice, risorse o test GPL senza valutazione esplicita di licenza. Non importare Camera1, AndroidX, Kotlin, video, RAW non supportato o panoramica solo perché presenti. Nessuna evidenza che l'app sia più veloce sul nostro A32: la pipeline è differente. Non attribuire al sorgente Open Camera la correzione AF RC8, verificata nei test NightStack.

## Integrazione futura nel master prompt
Aggiungere un breve riferimento a questo audit (non duplicarne il contenuto). Priorità immediata immutata: benchmark Completo RC9 nitido, build/lint e misure ARM. Poi test robustezza registrazione/fusione, manual AE e latenza UI. Le proposte non sono implementate nella RC9.
