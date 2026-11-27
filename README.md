# NightStack 0.12.0

Fotografia computazionale offline per Android 10+ (min SDK 29, target SDK 36). Solo `android.hardware.Camera` (Camera1); nessuna libreria esterna di terze parti, Camera2, CameraX, AndroidX, Compose, servizi cloud o root. Java 17 per acquisizione, UI e fallback; C++17/JNI e OpenGL ES opzionali per elaborazione.

## Scatta e confronta

- **Naturale**: fusione neutra; **Notte**: fusione e recupero ombre; **HDR+**: bracketing se il driver lo supporta; **Dettaglio**: nitidezza, SR opzionale; **Anti-rumore**: fusione e filtro spaziale.
- Tocca MP per la risoluzione JPEG sorgente. Auto privilegia fino a 12 MP compatibili. Selezionare manualmente una dimensione non autorizza il ridimensionamento silenzioso.
- Scorri la riga delle modalità e scegli 4, 8 o 12 frame. Tocca la scena per la messa a fuoco, se supportata. Mantieni la scena stabile. Annulla interrompe la sessione e pulisce i temporanei.
- Ultima foto → Confronto interattivo: pinch, pan sincronizzato, doppio tocco, 100%, Adatta. Conserva originale deve essere attivo per il confronto.
- Le foto sono in `Pictures/NightStack`. I benchmark sono in `Download/NightStack`. L'originale è il JPEG di riferimento della raffica, non un confronto indipendente con l'app stock.

## Controlli Pro

La toolbar usa icone vettoriali da 24 dp con aree tattili da almeno 48 dp, modalità testuali e otturatore circolare. Apri il pannello Pro per scegliere ISO (solo se il driver dichiara i valori e una chiave corrispondente), EV, fuoco e strumenti di anteprima. Lo zoom è quello digitale dichiarato dal driver; la selezione fotocamera mostra soltanto gli ID Camera1. ISO non garantisce un tempo di esposizione manuale: verifica EXIF. Istogramma, zebra e peaking sono indicazioni su una TextureView sottocampionata, aggiornate circa 3 volte/s; non sono dati RAW. Livella disponibile con sensore di gravità. La miniatura dell’ultima fotografia è caricata fuori dal thread UI. La SR è selezionabile solo in Dettaglio; il filtro spaziale solo in Notte e Anti-rumore. Le impostazioni non applicabili rimangono memorizzate per le modalità compatibili.

## Impostazioni in tre schede

| Foto | Motore | Test |
|---|---|---|
| Profili, nitidezza, anti-rumore, HDR, movimento, autofocus, AWB, originale, SR, raffica e HDR adattivi | RAM/cache, strategia di decodifica, qualità JPEG, budget disco, GPU e multifrequenza sperimentali | Esportazione ZIP/PNG, analisi ultimo scatto |

- I profili impostano gli slider; i valori possono essere cambiati manualmente. In Notte il filtro spaziale usa metà del valore anti-rumore impostato; la fusione temporale è indipendente.
- **Motore Automatico**: RAM se possibile, altrimenti cache. **Ibrido** forza cache con tessere dimensionate in base all'heap; **Disco** limita ulteriormente le tessere; **RAM** forza il percorso in memoria.
- **Decodifica automatica**: propone raster quando sono previste almeno 12 tessere; verifica lo spazio reale e il tetto di cache prima di prepararlo. `JPEG regionale` evita il raster; `Raster` lo richiede se il budget è sufficiente. I vecchi utenti con raster attivo conservano la richiesta; per la vecchia preferenza disattiva si passa ad Auto. Il raster aggiunge circa 4 byte/pixel/frame; può non essere più veloce su tutti i dispositivi. La preparazione avviene in fasce, oppure in una regione unica quando il margine di memoria lo consente. Non equivale a RAW del sensore.
- **SR 2×**: risoluzione teorica quattro volte maggiore in pixel, non dettaglio garantito. Prima della ricostruzione verifica tre regioni native anche con debole diversità globale. Se ammessa dimensiona le tessere secondo il budget SR (128–512 px). Se respinta mantiene il motore normale e la risoluzione sorgente; il report contiene `srReason`, `srPilotPasses`, `srPilotSamples` e `tile`. Una ricostruzione ammessa può ancora fallire nella verifica finale. SR usa budget di spazio prudenziale anche prima del test.
- **Raffica adattiva** (opt-in): 4/8/12 è il massimo; la scena dell'anteprima e la stabilità possono ridurre il numero iniziale. HDR e SR mantengono il numero scelto. Non è un algoritmo di arresto dinamico durante l'acquisizione.
- **Curva Notte adattiva (sperimentale, opt-in)**: usa ISO e tempo EXIF del riferimento, mediana e percentile 95 globale per regolare lo schiarimento con limiti conservativi; in mancanza di EXIF torna alla curva standard. Non cambia l’esposizione fisica.
- **HDR adattivo** (opt-in): sceglie compensazioni tra circa 1 e 2 EV secondo alte luci e ombre dell'anteprima, entro i limiti dichiarati dal driver. Se l'anteprima non è valida usa il piano precedente. L'anteprima non è una misura calibrata dell'esposizione.
- GPU e multifrequenza restano sperimentali e disattivate per le nuove installazioni; le preferenze esistenti sono conservate. GPU riutilizza le allocazioni dei buffer SSBO ma non mantiene ancora tutto l'accumulo sulla GPU. Rimane un readback per fotogramma. Nessun aumento di velocità è garantito.

## Compilazione e test

GitHub Actions `.github/workflows/build.yml` usa JDK 17, Gradle 8.13, SDK 36, NDK 28.2.13676358 e CMake 3.22.1; esegue test JVM e JNI, build APK e lint. La firma rimane configurata con `NIGHTSTACK_KEYSTORE_BASE64` e `NIGHTSTACK_KEYSTORE_PASSWORD`; il package `it.nightstack.camera` non cambia. Non caricare chiavi nel repository. `versionCode` 13.

```sh
bash tests/run.sh
NIGHTSTACK_NATIVE_TEST=1 NIGHTSTACK_LARGE_TEST=large bash tests/run.sh
NIGHTSTACK_NATIVE=1 bash tools/replay.sh benchmark.zip risultato 512
```

Windows CMD, con JDK 17 nel PATH:

```cmd
tools\replay.cmd benchmark.zip risultato 512
```

Il replay usa ImageIO standard desktop per i JPEG, lo stesso motore CPU a tessere e il nostro encoder JPEG; il decoder e l'ambiente hardware differiscono da Android. `NIGHTSTACK_NATIVE=1` su Linux compila JNI desktop, non NEON ARM. Non esegue gli shader Android. I parametri aggiuntivi sono tessera, nitidezza, rumore, qualità.

## Collaudo consigliato

1. Notte, 12 MP, 8 frame, Ibrido, cache 2 GiB, anti-rumore 60, nitidezza 50, movimento 70, GPU/SR/multifrequenza/adattamenti disattivati. Prova `JPEG regionale`, poi `Raster`, stessa scena; attiva ZIP per entrambe e mantieni lo stesso formato delle fasi.
2. Dettaglio, 12 MP, SR on, stesso budget; verifica `srReason` e tessera effettiva.
3. HDR: confronta fisso/adattivo nella stessa scena. Verifica che gli EV siano realmente distinti e che non emergano aloni.
4. Prova zoom comparatore, annullamento, rotazione e font grandi. Vedi `docs/UI_CHECKLIST.md`.

## Struttura e limitazioni

`MainActivity` coordina Camera1 e lifecycle; `CaptureSession` possiede lo stato per raffica; `CaptureSettings` centralizza preferenze; `SettingsPanel` e `CameraUi` separano le Views; `DiskFusion` registra, fonde e decide la fattibilità SR; `NativeRegistration` offre JNI con fallback; `SmartCapturePolicy` è testabile su JVM. Vedi `CHANGELOG.md`, `TEST_RESULTS.txt` per le note di rilascio e test.

L'APK e le nuove UI non sono stati collaudati sul telefono in questa sessione. NV21 burst, arresto adattivo durante raffica, GPU end-to-end persistente, protezione avanzata texture restano sviluppi successivi. La nuova SIMD ARM64 non è verificata su questo host. HDR+ è un nome di modalità, non Google HDR+ o Ultra HDR: l'output è JPEG SDR. Tutte le foto e i temporanei restano locali, salvo condivisione esplicita; gli ZIP possono contenere EXIF personali. Compatibilità e disponibilità dipendono da Camera1 e dal driver. Nessun claim di superiorità sulla camera stock senza benchmark separati.
