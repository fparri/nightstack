# NightStack 0.5.0 — Advanced Engine (sperimentale)

## Modifiche
- Camera1 esclusiva; Java 17 e GLSL ES 3.0 con sole API di piattaforma. Nessuna libreria applicativa esterna, nessun nuovo permesso, nessuna rete, nessuna dipendenza NDK. Android 10+, compile/target SDK 36, versionCode 6.
- Raffinamento Lucas–Kanade robusto e vincolato su stima locale precedente, non un porting integrale della pipeline piramidale Photon. Rifiuto delle soluzioni mal condizionate o che aumentano il residuo.
- `DirectionMap`: tensore di struttura locale e pesatura direzionale del residuo temporale (ispirazione Sabre, non algoritmo Sabre integrale).
- `ParallelBands`: accumulo temporale per bande indipendenti con halo, fino a quattro thread, unione sincrona prima del rilascio delle risorse. Ripiego seriale su piccoli input o sistemi con un solo core disponibile.
- Drizzle: splat frazionario ponderato su campioni vicini; limite sorgente massimo 3 MP, effettivo in funzione della RAM; massimo teorico 12 MP. Restano controllo di diversità delle fasi e fallback senza upscale. Non è una ricostruzione iterativa completa.
- `ExposureGuide`: guida laplaciana HDR aumentata fino a 768 px sul lato lungo e sei livelli; mantiene la fusione radiometrica a piena risoluzione. Non equivale a Mertens integrale a piena risoluzione.
- `GpuDevelop`: percorso sperimentale EGL/GLES 3.0 per denoise e nitidezza finale, in tessere con halo di 3 px, test di colore uniforme, verifica errori GL e copia transazionale. Default CPU; fallback in caso di errore gestibile o memoria insufficiente. Non è un backend GPU per registrazione/accumulo temporale; i due sviluppi non sono numericamente equivalenti. Un driver che blocca il processo o un errore nativo fatale non è recuperabile con il fallback Java.
- Budget memoria più conservativo: 36 byte/pixel standard, 96 per SR, oltre a 24 MiB di margine; è una stima, non una misura dell'heap nativo.
- UI: pulsanti nativi, hit target 48 dp, caratteri scalabili, pannello scorrevole su finestre compatte, due colonne in finestre ampie, stato selezione accessibile, contrasto, focus ring, haptic feedback, icona adattiva/monocromatica. Material 3-inspired, senza libreria Material. Mantiene preferenza portrait su telefoni, Android 16 può ignorarla su grandi schermi; in rotazione interrompe eventuali burst.
- Workflow firma e pacchetto invariati salvo numero versione.

## Test realmente eseguiti
`bash tests/run.sh /tmp/ns_photo_preview.jpg` con immagine dal repository Photon fornito, non inclusa nello ZIP. Tutte le suite JVM passate (vedi TEST_RESULTS.txt). Engine3Test confronta hash identici con JVM a 1 e 4 processori disponibili e fallback di sviluppo CPU. JPEG sintetici e rumore simulato, non acquisizione reale.

## Limiti / collaudo necessario
Non è stato compilato l'APK: Android SDK e Gradle non disponibili nel runtime. Il codice Android, gli shader su driver GLES, l'icona e i layout non sono stati verificati su emulatore o telefono. Eseguire GitHub Actions (build, firma, lint) prima di installare. Misurare latenza, RAM, temperature, resa GPU/CPU e SR su burst reali. I risultati GPU non sono stati misurati. Restano da implementare la fusione temporale interamente GPU, Sabre integrale, Mertens integrale e ricostruzione SR iterativa. Non è stata aggiunta NV21. Non sono state copiate librerie, codice o asset Photon; implementazioni originali basate sui principi studiati.

## Riferimenti UI
- https://developer.android.com/develop/ui/views/layout/edge-to-edge
- https://developer.android.com/guide/topics/ui/accessibility/views/apps-views
- https://developer.android.com/develop/adaptive-apps/guides/app-orientation-aspect-ratio-resizability

## Checklist su dispositivo
1. Build e lint in CI, installazione con stessa chiave. Verificare Android 10 e Android 15/16; telefoni e tablet, font grandi, TalkBack, navigazione gesti e tre tasti.
2. Tutte le modalità e tutte le raffiche, annullamento, rotazione, permission denied, background/rientro, EV e autofocus. Verificare EXIF e confronto originale/elaborato.
3. GPU off/on su almeno Adreno e Mali: foto uniforme, gradiente, bordo netto, colore, immagine non multipla di 384; confrontare seam, artefatti, tempo e temperatura. Testare fallback se EGL non disponibile.
4. SR 1–3 MP: treppiede e mano libera, copertura campioni, dettaglio reale vs semplice upscale, pressione RAM. Verificare modalità Dettaglio nativa come confronto.
5. HDR controluce, soggetti mobili, driver che ignorano EV; confrontare immagini con 0.4.0 e fotocamera di sistema.
