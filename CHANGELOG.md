# 0.11.0 — Streamlined Performance & Smart Capture

## Streamlining prima delle funzionalità
- Estratti `CaptureSettings`, `CaptureSession`, `SettingsPanel`, `CameraUi`. Un'unica definizione di palette/controlli e valori predefiniti; preservate chiavi delle preferenze e package.
- Una riga di modalità scorrevole, selezione fotogrammi più compatta, impostazioni divise Foto/Motore/Test con tab fissi e stato selezionato, progress bar effettiva per fusione su cache. Conservati comparatore e selettore MP. Nessun framework UI esterno.
- Evita la riapertura della fotocamera quando si salvano opzioni che non modificano la risoluzione o il budget.

## Motore
- La SR non forza più tessere da 128 prima della verifica globale delle fasi. Se le fasi superano la soglia, verifica anche 3 patch native (almeno 2 con copertura >=60%) prima di riservare il candidato; soglia finale di copertura invariata. Report con motivi, campioni e tile effettivo. Euristica prudenziale: può escludere scene con supporto in zone non campionate.
- Catmull-Rom C++ con tabella fixed-point identica a Java, una JNI per tessera (non per pixel), solo non-SR quando margine heap sufficiente; fallback Java. Coordinate e registrazione ancora Java/C++ misti. `nativeWarpTiles` distingue l'uso effettivo dal solo backend disponibile. NEON presente nel precedente smoothing, non in un nuovo kernel SIMD esplicito per il bicubico.
- Cache raster Auto/regionale/raster; migrazione vecchio booleano, bande in base a margine heap, conversioni bulk IntBuffer. Budget per tile incrementato per gli array coordinate JNI; spazio insufficiente -> JPEG regionale.
- Buffer GLES allocati per capacità e riutilizzati tramite `glBufferSubData`, location uniform memorizzate. Accumulo e sincronizzazione ancora per frame; GPU off di default per nuove installazioni.
- Pianificazione adattiva opzionale basata su anteprima RGB ridotta e giroscopio; bracketing adattivo opzionale entro gamma EV. Stati termici Android iniziale/finale e statistiche anteprima nel report. Non sono temperatura in gradi né misure fisiche del sensore.

## Non completato
NV21 burst e pipeline GPU persistente completa; arresto adattivo durante raffica; istogramma/focus peaking live; verifica visiva/accessibilità Android; build APK e test NEON/driver sullo smartphone. Queste funzioni non sono dichiarate operative. L'obiettivo 30–60 s su telefono rimane da misurare. Vedi TEST_RESULTS.txt.
