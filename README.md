# NightStack 0.14.0

Fotografia computazionale offline per Android 10+ (min SDK 29, target SDK 36). Solo `android.hardware.Camera` (Camera1); nessuna libreria esterna di terze parti, Camera2, CameraX, AndroidX, Compose, servizi cloud o root. Java 17 per acquisizione, UI e fallback; C++17/JNI e OpenGL ES opzionali per elaborazione.

## Scatta e confronta

- **Naturale**: fusione neutra; **Notte**: fusione e recupero ombre; **HDR+**: bracketing se il driver lo supporta; **Dettaglio**: nitidezza, SR opzionale; **Anti-rumore**: fusione e filtro spaziale.
- Tocca MP per scegliere insieme sorgente e risoluzione: Foto (JPEG) oppure Rapida (NV21). Auto privilegia fino a 12 MP compatibili. Selezionare manualmente una dimensione non autorizza il ridimensionamento silenzioso.
- Scorri la riga delle modalità e scegli 4, 8 o 12 frame. Tocca la scena per la messa a fuoco, se supportata. Mantieni la scena stabile. Annulla interrompe la sessione e pulisce i temporanei.
- Ultima foto → Confronto interattivo: pinch, pan sincronizzato, doppio tocco, 100%, Adatta. Conserva originale deve essere attivo per il confronto.
- Le foto sono in `Pictures/NightStack`. I benchmark sono in `Download/NightStack`. L'originale è il JPEG di riferimento della raffica, non un confronto indipendente con l'app stock.

## Controlli Pro

La toolbar usa icone vettoriali da 24 dp con aree tattili da almeno 48 dp, modalità testuali e otturatore circolare. Apri il pannello Pro per scegliere ISO (solo se il driver dichiara i valori e una chiave corrispondente), EV, fuoco e strumenti di anteprima. Lo zoom è quello digitale dichiarato dal driver; la selezione fotocamera mostra nomi anteriori/posteriori numerati e caratteristiche effettive dopo la prima apertura riuscita di ciascun ID; non presume la lente fisica. ISO non garantisce un tempo di esposizione manuale: verifica EXIF. Istogramma, zebra e peaking sono indicazioni su una TextureView sottocampionata, aggiornate circa 3 volte/s; non sono dati RAW. Livella disponibile con sensore di gravità. La miniatura dell’ultima fotografia è caricata fuori dal thread UI. La SR è selezionabile solo in Dettaglio; il filtro spaziale solo in Notte e Anti-rumore. Le impostazioni non applicabili rimangono memorizzate per le modalità compatibili.

Il pannello Pro è un overlay inferiore scorrevole non oscurante. Fuoco e scena driver usano nomi italiani, la scelta si applica subito; modalità scena Notte del driver e modalità Notte di NightStack sono indipendenti. HDR+ ripristina la scena automatica quando dichiarata. Il benchmark registra i parametri Camera1 (rimuove le chiavi comunemente sensibili, ma non garantisce anonimizzazione dei parametri vendor).

**Rapida NV21 (sperimentale):** tocca MP, poi Rapida (NV21), e scegli una dimensione di anteprima dichiarata dal driver. Se il driver non accetta la dimensione o il formato, lo scatto resta bloccato fino alla scelta di un’opzione valida. La risoluzione mostrata è quella dell’anteprima, non quella fotografica. Non disponibile in HDR o SR. I callback Camera1 acquisiscono senza interrompere l’anteprima; la fusione legge i byte NV21, convertiti BT.601 full o limited range in RGB. La modalità automatica confronta il primo buffer con il JPEG generato dal convertitore Android; in Test è possibile forzare Full o Limited. Il confronto non prova la colorimetria fisica del sensore. I JPEG di riferimento non entrano nella fusione. I file NV21 sono letti per regioni allineate alla crominanza. I metadati ISO/tempo di esposizione non sono disponibili per i callback preview. I driver possono usare una matrice YUV differente. Torna esplicitamente a Foto JPEG per la massima risoluzione.

## Impostazioni in quattro schede

| Foto | UI | Motore | Test |
|---|---|---|---|
| Profili, nitidezza, anti-rumore, HDR, movimento, autofocus, AWB, originale, SR, raffica e HDR adattivi | Strumenti di anteprima | RAM/cache, strategia di decodifica, qualità JPEG, budget disco | GPU e multifrequenza sperimentali, conversione NV21, esportazione ZIP/PNG, analisi ultimo scatto, informazioni |

- I profili impostano gli slider; i valori possono essere cambiati manualmente. In Notte il filtro spaziale usa metà del valore anti-rumore impostato; la fusione temporale è indipendente.
- **Motore Automatico**: RAM se possibile, altrimenti cache. **Ibrido** forza cache con tessere dimensionate in base all'heap; **Disco** limita ulteriormente le tessere; **RAM** forza il percorso in memoria.
- **Decodifica automatica**: propone raster quando sono previste almeno 8 tessere; verifica lo spazio reale e il tetto di cache prima di prepararlo. `JPEG regionale` evita il raster; `Raster` lo richiede se il budget è sufficiente. I vecchi utenti con raster attivo conservano la richiesta; per la vecchia preferenza disattiva si passa ad Auto. Il raster aggiunge circa 4 byte/pixel/frame; può non essere più veloce su tutti i dispositivi. La preparazione avviene in fasce, oppure in una regione unica quando il margine di memoria lo consente. Non equivale a RAW del sensore.
- **SR**: 1,25×, 1,5×, 2× o automatica secondo supporto preliminare; fattori diversi da 2× richiedono cache. 2× equivale a quattro volte i pixel, non dettaglio garantito. Prima della ricostruzione verifica tre regioni native anche con debole diversità globale; nei casi intermedi ne controlla fino a sette, mantenendo il requisito di almeno due terzi di regioni valide. Se ammessa dimensiona le tessere secondo il budget SR (128–512 px). Se respinta mantiene il motore normale e la risoluzione sorgente; il report contiene `srReason`, `srPilotPasses`, `srPilotSamples` e `tile`. Una ricostruzione ammessa può ancora fallire nella verifica finale. SR usa budget di spazio prudenziale anche prima del test.
- **Raffica adattiva** (opt-in): 4/8/12 è il massimo; la scena dell'anteprima e la stabilità possono ridurre il numero iniziale. HDR e SR mantengono il numero scelto. Dopo almeno 6 scatti può fermarsi in luce sufficiente, con stabilità e punteggi di nitidezza coerenti. È un criterio euristico, non una misura del guadagno SNR; HDR, SR e scene buie non vengono interrotti.
- **Curva Notte adattiva (sperimentale, opt-in)**: usa ISO e tempo EXIF del riferimento, mediana e percentile 95 globale per regolare lo schiarimento con limiti conservativi; in mancanza di EXIF torna alla curva standard. Non cambia l’esposizione fisica.
- **HDR adattivo** (opt-in): sceglie compensazioni tra circa 1 e 2 EV secondo alte luci e ombre dell'anteprima, entro i limiti dichiarati dal driver. Se l'anteprima non è valida usa il piano precedente. L'anteprima non è una misura calibrata dell'esposizione.
- GPU e multifrequenza restano sperimentali e disattivate per le nuove installazioni; le preferenze esistenti sono conservate. GPU riutilizza riferimento, tabelle e accumulatori sulla stessa tessera, trasferendo solo il nuovo frame e la confidenza. Rimane un readback validato per fotogramma; non è una pipeline GPU end-to-end. Nessun aumento di velocità è garantito.

## Novità del motore 0.14

Per la fusione standard su cache, C++ calcola le coordinate dalle griglie locali e ricampiona in una sola chiamata JNI per tessera. SR mantiene il precedente percorso con coordinate Java per le osservazioni sub-pixel. Il fallback Java è sempre disponibile. La schermata di analisi mostra i tempi misurati per fase e permette di condividere lo ZIP.

## Compilazione e test

GitHub Actions `.github/workflows/build.yml` usa JDK 17, Gradle 8.13, SDK 36, NDK 28.2.13676358 e CMake 3.22.1; esegue test JVM e JNI, build APK e lint. La firma rimane configurata con `NIGHTSTACK_KEYSTORE_BASE64` e `NIGHTSTACK_KEYSTORE_PASSWORD`; il package `it.nightstack.camera` non cambia. Non caricare chiavi nel repository. `versionCode` 15.

```sh
bash tests/run.sh
NIGHTSTACK_NATIVE_TEST=1 NIGHTSTACK_LARGE_TEST=large bash tests/run.sh
NIGHTSTACK_NATIVE=1 bash tools/replay.sh benchmark.zip risultato 512
```

Windows CMD, con JDK 17 nel PATH:

```cmd
tools\replay.cmd benchmark.zip risultato 512
```

Il replay usa ImageIO standard desktop per i JPEG, lo stesso motore CPU a tessere e il nostro encoder JPEG; il decoder e l'ambiente hardware differiscono da Android. `NIGHTSTACK_NATIVE=1` su Linux compila JNI desktop, non NEON ARM. Non esegue gli shader Android. I parametri aggiuntivi sono tessera, nitidezza, rumore, qualità e facoltativamente `no-sr` oppure `5` (1,25×), `6` (1,5×), `8` (2×), `0` (auto). I benchmark NV21 contengono anche i dati di anteprima originali e sono riproducibili.

## Collaudo consigliato

1. Notte, 12 MP, 8 frame, Ibrido, cache 2 GiB, anti-rumore 60, nitidezza 50, movimento 70, GPU/SR/multifrequenza/adattamenti disattivati. Prova `JPEG regionale`, poi `Raster`, stessa scena; attiva ZIP per entrambe e mantieni lo stesso formato delle fasi.
2. Dettaglio, 12 MP, SR on, stesso budget; verifica `srReason` e tessera effettiva.
3. HDR: confronta fisso/adattivo nella stessa scena. Verifica che gli EV siano realmente distinti e che non emergano aloni.
4. Prova zoom comparatore, annullamento, rotazione e font grandi. Vedi `docs/UI_CHECKLIST.md`.

## Struttura e limitazioni

`MainActivity` coordina Camera1 e lifecycle; `CaptureSession` possiede lo stato per raffica; `CaptureSettings` centralizza preferenze; `SettingsPanel` e `CameraUi` separano le Views; `DiskFusion` registra, fonde e decide la fattibilità SR; `NativeRegistration` offre JNI con fallback; `SmartCapturePolicy` è testabile su JVM. Vedi `CHANGELOG.md`, `TEST_RESULTS.txt` per le note di rilascio e test.

L'APK e le nuove UI non sono stati collaudati sul telefono in questa sessione. L’acquisizione NV21 e l’arresto euristico sono implementati ma non verificati sul dispositivo. La pipeline GPU end-to-end, la coda fotografica concorrente e la calibrazione radiometrica HDR completa restano da sviluppare. La nuova SIMD ARM64 non è verificata su questo host. HDR+ è un nome di modalità, non Google HDR+ o Ultra HDR: l'output è JPEG SDR. Tutte le foto e i temporanei restano locali, salvo condivisione esplicita; gli ZIP possono contenere EXIF personali. Compatibilità e disponibilità dipendono da Camera1 e dal driver. Nessun claim di superiorità sulla camera stock senza benchmark separati.
