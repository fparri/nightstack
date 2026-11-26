# 0.10.0 – Native & Multiscale Engine (sperimentale)

- Camera1, Java 17 e Android Views restano; nessuna dipendenza runtime di terze parti. Il progetto aggiunge C++17/JNI con toolchain NDK/CMake e GLSL ES 3.1; la libreria nativa è scritta nel progetto, non una libreria di terze parti.
- Registrazione locale C++ opzionale, smoothing NEON su ARM64, fallback Java. Parità verificata su x86-64 desktop; NEON non eseguito nell'ambiente di test.
- GPU cache: compute shader per i pesi robusti e l'accumulo temporale non-HDR, readback transazionale, self-test con CPU e fallback per sessione. Registrazione, bande e sviluppo restano CPU. Non è un motore interamente GPU; disattivato di default.
- TemporalBands: due bande di frequenza e correzione selettiva con coerenza direzionale, rumore e confidenza. Sperimentale, disattivato di default in app: nessun miglioramento apprezzabile sulle due raffiche reali. Non implementa SABRE integralmente.
- HDR cache: piramide gaussiana/laplaciana RGB a quattro livelli (Mertens-style), pesi di contrasto/saturazione/esposizione e guardia di movimento; combinata con la fusione radiometrica. Non equivale a un HDR RAW o al Mertens integrale a piramide dell'intera immagine. RAM mantiene il percorso precedente.
- Super-risoluzione 2× cache: campioni originali proiettati su reticolo, due iterazioni di back-projection della luminanza, crominanza dalla fusione nativa. Copertura minima e verifica di fasi diverse; scrive candidato su disco e mantiene dimensioni native se insufficiente. La modalità non inventa dettagli generativi. 12→48 MP nominali non ancora testati su dispositivo.
- Diagnostica: backend disponibile, numero di dispatch GPU riusciti, stato di fallback, copertura tessere SR, opzione multifrequenza. Fasi benchmark cache rimangono a risoluzione nativa, anche quando l'output SR è 2×.
- Aggiornati budget cache, UI, replay, workflow SDK/NDK e firma, versionCode 11.

I test JVM e il kernel JNI desktop sono stati eseguiti. Lo shader è stato compilato e dispatchato su Mesa llvmpipe. Non sono stati eseguiti build APK/NDK Android né prove su dispositivo ARM o GPU smartphone. La 0.10.0 non dimostra ancora un miglioramento ottico sulle raffiche reali.
