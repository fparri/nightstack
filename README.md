# NightStack 0.17.0 — Camera2 Computational Engine

Fotografia computazionale offline per Android 10+ (min SDK 29, target SDK 36). Camera1 per anteprima e compatibilità; Camera2 nativa per le raffiche YUV compatibili. Nessuna libreria esterna di terze parti, CameraX, AndroidX, Compose, servizi cloud o root. Java 17 per acquisizione, UI e fallback; C++17/JNI e OpenGL ES opzionali per elaborazione.

## Novità 0.17.0 — percorso Camera2

- In Laboratorio: Camera2 YUV preferenziale (attivo di default) e limite di esposizione Notte (Automatico, 60, 100, 200, 400 ms). Il limite non è un comando per forzare il tempo: la strategia usa AE e luce; il limite automatico è 100 ms a mano libera e fino a 400 ms con indicazione di stabilità del giroscopio. Il giroscopio non rileva il movimento del soggetto. Per il test su supporto scegliere 400 ms.
- Prima integrazione conservativa: anteprima Camera1; durante lo scatto rilascia Camera1, apre ID Camera2 0 solo se principale posteriore con focale compatibile e risoluzione YUV dichiarata; acquisisce mediante ImageReader + captureBurst; chiude Camera2 e ripristina l'anteprima. Non è ancora un'anteprima Camera2 continua. Compatibilità effettiva da verificare sul telefono.
- Camera2 si applica in Qualità (YUV/JPEG), Auto/Notte/Anti-rumore, scena driver Auto, zoom 1×, motore cache; HDR, Dettaglio/SR, Rapida e override RAM rimangono Camera1. Se apertura, sessione, metadati manuali o raffica falliscono, scarta la sequenza e tenta una volta Camera1; nessuna fusione mista. Controlli Pro legati a Camera1 non sono trasferiti integralmente alla sessione Camera2.
- Lettura YUV_420_888 con stride/crop e packing NV21 senza JPEG nella fusione; confronto Full/Limited su piccole regioni del JPEG Android; override disponibile. Report: parametri richiesti, timestamp, ISO/tempo effettivi, AF/AWB, modalità ISP, frame esclusi per incoerenza del piano di fuoco e fallback. I JPEG servono a confronto, EXIF, export.
- AF preliminare e tentativo di mantenere distanza di fuoco o AF AUTO bloccato; richiesta AWB lock, filtro di coerenza sulle distanze riportate. Denoise ISP HIGH_QUALITY ed EDGE OFF quando dichiarati. Nessuna garanzia di blocco effettivo: consultare i metadati.
- Notte Camera2: somme pesate lineari 16 bit in int32, pre-tone luma/chroma in virgola mobile e interpolazione curva prima del ritorno RGB8. Registrazione e fusione robusta esistenti, post-tone multiscala/contrasto/nitidezza esistenti. Accumulatore pesi byte invariato (4/8/12 frame), GPU e multifrequenza disattivati in questo percorso. Non equivale a RAW e non implementa ancora una griglia bilaterale globale o un nuovo motore neurale.
- Test consigliato: Notte, Qualità 4000×3000, 8 frame fissi, Equilibrata, Camera2 attivo, limite 400 ms su supporto, scena Auto, 1×, EV 0, cache Auto/Ibrido, benchmark ZIP, almeno 1–2 GiB liberi. Report deve indicare `captureSource: Camera2_YUV_direct`; controllare `camera2Frames`, `camera2AllFrames`, `highPrecisionNight`, `camera2FallbackReason`.

## Scatta e confronta

- **Auto**: sceglie lo sviluppo in base all’anteprima (Notte nelle scene scure, Anti-rumore adattivo nelle altre; neutro se l’anteprima non è valida). **Notte**: recupero ombre; **HDR**: bracketing se supportato. Dettaglio e Anti-rumore restano selezionabili in Impostazioni → Laboratorio → Modalità fotografica → Salva. Quando selezionate, appaiono anche nella riga delle modalità.
- Tocca MP per scegliere insieme sorgente e risoluzione: Qualità (YUV/JPEG) oppure Rapida (NV21). Auto privilegia fino a 12 MP compatibili. Selezionare manualmente una dimensione non autorizza il ridimensionamento silenzioso.
- Tocca il numero di frame: Auto (massimo 12) oppure 4, 8 o 12 fissi. Tocca la scena per la messa a fuoco, se supportata. Mantieni la scena stabile. Annulla interrompe la sessione e pulisce i temporanei.
- Ultima foto → Confronto interattivo: pinch, pan sincronizzato, doppio tocco, 100%, Adatta. Conserva originale deve essere attivo per il confronto.
- Le foto sono in `Pictures/NightStack`. I benchmark sono in `Download/NightStack`. L'originale è il JPEG di riferimento della raffica, non un confronto indipendente con l'app stock.

## Controlli Pro

La toolbar usa icone vettoriali da 24 dp con aree tattili da almeno 48 dp, modalità testuali e otturatore circolare. Apri il pannello Pro per scegliere ISO (solo se il driver dichiara i valori e una chiave corrispondente), EV, fuoco e strumenti di anteprima. Lo zoom è quello digitale dichiarato dal driver; la selezione fotocamera mostra nomi anteriori/posteriori numerati e caratteristiche effettive dopo la prima apertura riuscita di ciascun ID; non presume la lente fisica. ISO non garantisce un tempo di esposizione manuale: verifica EXIF. Istogramma, zebra e peaking sono indicazioni su una TextureView sottocampionata, aggiornate circa 3 volte/s; non sono dati RAW. Livella disponibile con sensore di gravità. La miniatura dell’ultima fotografia è caricata fuori dal thread UI. La SR è selezionabile solo in Dettaglio; il filtro spaziale solo in Notte e Anti-rumore. Le impostazioni non applicabili rimangono memorizzate per le modalità compatibili.

Il pannello Pro è un overlay inferiore scorrevole non oscurante. Fuoco e scena driver usano nomi italiani, la scelta si applica subito; modalità scena Notte del driver e modalità Notte di NightStack sono indipendenti. HDR+ ripristina la scena automatica quando dichiarata. Il benchmark registra i parametri Camera1 (rimuove le chiavi comunemente sensibili, ma non garantisce anonimizzazione dei parametri vendor).

**Rapida NV21 (sperimentale):** tocca MP, poi Rapida (NV21), e scegli una dimensione di anteprima dichiarata dal driver. Se il driver non accetta la dimensione o il formato, lo scatto resta bloccato fino alla scelta di un’opzione valida. La risoluzione mostrata è quella dell’anteprima, non quella fotografica. Non disponibile in HDR o SR. I callback Camera1 acquisiscono senza interrompere l’anteprima; la fusione legge i byte NV21, convertiti BT.601 full o limited range in RGB. La modalità automatica confronta il primo buffer con il JPEG generato dal convertitore Android; in Laboratorio è possibile forzare Full o Limited. Il confronto non prova la colorimetria fisica del sensore. I JPEG di riferimento non entrano nella fusione. I file NV21 sono letti per regioni allineate alla crominanza. I metadati ISO/tempo di esposizione non sono disponibili per i callback preview. I driver possono usare una matrice YUV differente. Torna esplicitamente a Foto JPEG per la massima risoluzione.

## Impostazioni a categorie

| Fotografia | Interfaccia | Prestazioni | Laboratorio |
|---|---|---|---|
| Resa e conservazione originale | Strumenti di anteprima | Qualità JPEG e budget disco | Modalità avanzate, SR, slider manuali, override RAM/cache, GPU, multifrequenza, NV21, HDR adattivo, ZIP/PNG e analisi |

- Resa Naturale, Equilibrata o Pulita: parametri per sessione, senza sovrascrivere i valori manuali. In Auto il denoise spaziale si attenua in luce sufficiente; la modalità Notte usa il valore anti-rumore come intensità complessiva del nuovo sviluppo, suddivisa automaticamente fra i passaggi. Per riprodurre le impostazioni esatte dei benchmark seleziona Manuale. Dettaglio e Anti-rumore espliciti usano sempre gli slider del Laboratorio. Il report conserva modalità richiesta, modalità effettiva e parametri utilizzati.
- **Motore Automatico**: RAM se possibile, altrimenti cache. **Ibrido** forza cache con tessere dimensionate in base all'heap; **Disco** limita ulteriormente le tessere; **RAM** forza il percorso in memoria.
- **Decodifica automatica**: propone raster quando sono previste almeno 8 tessere; verifica lo spazio reale e il tetto di cache prima di prepararlo. `JPEG regionale` evita il raster; `Raster` lo richiede se il budget è sufficiente. I vecchi utenti con raster attivo conservano la richiesta; per la vecchia preferenza disattiva si passa ad Auto. Il raster aggiunge circa 4 byte/pixel/frame; può non essere più veloce su tutti i dispositivi. La preparazione avviene in fasce, oppure in una regione unica quando il margine di memoria lo consente. Non equivale a RAW del sensore.
- **SR**: 1,25×, 1,5×, 2× o automatica secondo supporto preliminare; fattori diversi da 2× richiedono cache. 2× equivale a quattro volte i pixel, non dettaglio garantito. Prima della ricostruzione verifica tre regioni native anche con debole diversità globale; nei casi intermedi ne controlla fino a sette, mantenendo il requisito di almeno due terzi di regioni valide. Se ammessa dimensiona le tessere secondo il budget SR (128–512 px). Se respinta mantiene il motore normale e la risoluzione sorgente; il report contiene `srReason`, `srPilotPasses`, `srPilotSamples` e `tile`. Una ricostruzione ammessa può ancora fallire nella verifica finale. SR usa budget di spazio prudenziale anche prima del test.
- **Raffica adattiva** (Auto nel selettore fotogrammi, predefinita per nuove installazioni): 12 è il massimo; la scena dell'anteprima e la stabilità possono ridurre il numero iniziale. HDR e SR mantengono il numero scelto. Dopo almeno 6 scatti può fermarsi in luce sufficiente, con stabilità e punteggi di nitidezza coerenti. È un criterio euristico, non una misura del guadagno SNR; HDR, SR e scene buie non vengono interrotti.
- **Schiarimento Notte extra (sperimentale, opt-in)**: consente un piccolo incremento della curva standard in base a ISO e tempo EXIF del riferimento; senza metadati mantiene il comportamento base. Non cambia l’esposizione fisica.
- **HDR adattivo** (predefinito per nuove installazioni, override nel Laboratorio): sceglie compensazioni tra circa 1 e 2 EV secondo alte luci e ombre dell'anteprima, entro i limiti dichiarati dal driver. Se l'anteprima non è valida usa il piano precedente. L'anteprima non è una misura calibrata dell'esposizione.
- GPU e multifrequenza restano sperimentali e disattivate per le nuove installazioni; le preferenze esistenti sono conservate. GPU riutilizza riferimento, tabelle e accumulatori sulla stessa tessera, trasferendo solo il nuovo frame e la confidenza. Rimane un readback validato per fotogramma; non è una pipeline GPU end-to-end. Nessun aumento di velocità è garantito.

## Motore condiviso e priorità Pareto

Per la fusione standard su cache, C++ calcola le coordinate dalle griglie locali e ricampiona in una sola chiamata JNI per tessera. SR mantiene il precedente percorso con coordinate Java per le osservazioni sub-pixel. Il fallback Java è sempre disponibile. La schermata di analisi mostra i tempi misurati per fase e permette di condividere lo ZIP.

## Compilazione e test

GitHub Actions `.github/workflows/build.yml` usa JDK 17, Gradle 8.13, SDK 36, NDK 28.2.13676358 e CMake 3.22.1; esegue test JVM e JNI, build APK e lint. La firma rimane configurata con `NIGHTSTACK_KEYSTORE_BASE64` e `NIGHTSTACK_KEYSTORE_PASSWORD`; il package `it.nightstack.camera` non cambia. Non caricare chiavi nel repository. `versionCode` 17.

```sh
bash tests/run.sh
NIGHTSTACK_NATIVE_TEST=1 NIGHTSTACK_LARGE_TEST=night-large bash tests/run.sh
NIGHTSTACK_NATIVE=1 bash tools/replay.sh benchmark.zip risultato 512
```

Windows CMD, con JDK 17 nel PATH:

```cmd
tools\replay.cmd benchmark.zip risultato 512
```

Il replay usa ImageIO standard desktop per i JPEG, lo stesso motore CPU a tessere e il nostro encoder JPEG; il decoder e l'ambiente hardware differiscono da Android. `NIGHTSTACK_NATIVE=1` su Linux compila JNI desktop, non NEON ARM. Non esegue gli shader Android. I parametri aggiuntivi sono tessera, nitidezza, rumore, qualità e facoltativamente `no-sr` oppure `5` (1,25×), `6` (1,5×), `8` (2×), `0` (auto). I benchmark NV21 contengono anche i dati di anteprima originali e sono riproducibili.

## Night Engine Pro 0.16.0

- In Notte e in Auto quando sceglie Notte, il nuovo sviluppo CPU è attivo di default sia su RAM sia su cache. Una curva monotona di scena (mediana e P95) solleva i mezzitoni con toe e shoulder; i neri profondi non vengono semplicemente portati al grigio. Stessa curva e correzione tint globale per tutte le tessere.
- Prima della curva: denoise luma/chroma con supporto locale, stima empirica dei residui temporali per le tessere preallineate, cleanup cromatico a raggio 8 pixel. Il modello `variance = a*I+b` è un proxy JPEG, non una calibrazione RAW; nel percorso RAM la stima spaziale resta il riferimento. Il peso cumulativo è solo un proxy per la riduzione del rumore.
- Dopo la curva: denoise multiscala e shrinkage locale luma 11×11 nelle scene più buie, contrasto limitato e nitidezza attenuata quando la mediana è bassa. Correzione prudente verde/magenta su campioni quasi neutri; non è un bilanciamento del bianco completo e il driver mantiene il controllo caldo/freddo. La pipeline usa RGB 8 bit dopo la fusione lineare esistente, non RAW.
- AE/AWB in Notte: sblocco iniziale, attesa limitata con campioni della luminosità media dell'anteprima, blocco prima del primo scatto se supportato. Non è una misura diretta della convergenza del sensore. L'EV scelto dall'utente viene rispettato; nessun tentativo di scrivere parametri vendor non dichiarati. `nightAeWaitSeconds` e `nightAeReason` nel report; ISO e tempo di esposizione dal riferimento JPEG anche senza opt-in extra.
- Il backend CPU esegue lo sviluppo Notte per assicurare coerenza; l'eventuale fusione GPU su cache rimane sperimentale. Gli algoritmi di registrazione e fusione temporale, HDR e SR preesistenti non sono stati riscritti. Non sono stati importati codice, modelli o librerie GCam Go. `nightEngine` identifica il nuovo percorso. Le fasi benchmark Notte conservano la fusione neutra, una preview tonale prima del denoise e l'immagine dopo il denoise e la curva; il finale aggiunge contrasto e sharpening.
- Replay desktop: per confronto con la curva precedente, avvia con `JAVA_TOOL_OPTIONS=-Dnightstack.legacyNight=true` (opzione JVM di ricerca, non impostazione Android). La decodifica desktop differisce dal telefono; il replay non verifica la nuova acquisizione. I file fotografici di test non sono inclusi nel repository.

## Collaudo consigliato

1. Notte, Qualità JPEG 12 MP, 8 frame fissi, Resa Equilibrata, scena driver Auto, EV 0, motore Auto/Ibrido, GPU e multifrequenza disattivate, Schiarimento extra disattivato. Attiva ZIP e conserva la scena, la focale e la posizione. Confronta EXIF, tempi, grana e dettagli con la 0.15.0 e GCam Go.
2. Se la scena è sufficientemente illuminata, prova Auto per verificare che non schiarisca indebitamente. Esegui anche uno scatto normale senza benchmark per valutare i tempi reali.
3. Prova zoom comparatore, annullamento e rotazione; vedi `docs/UI_CHECKLIST.md`.

## Struttura e limitazioni

`MainActivity` coordina Camera1, il passaggio esclusivo a Camera2 e lifecycle; `CaptureSession` possiede lo stato per raffica; `CaptureSettings` centralizza preferenze; `SettingsPanel` e `CameraUi` separano le Views; `DiskFusion` registra, fonde e decide la fattibilità SR; `NativeRegistration` offre JNI con fallback; `SmartCapturePolicy` è testabile su JVM. Vedi `CHANGELOG.md`, `TEST_RESULTS.txt` per le note di rilascio e test.

L'APK e le nuove UI non sono stati collaudati sul telefono in questa sessione. L’acquisizione NV21 e l’arresto euristico sono implementati ma non verificati sul dispositivo. La pipeline GPU end-to-end, la coda fotografica concorrente e la calibrazione radiometrica HDR completa restano da sviluppare. La nuova SIMD ARM64 non è verificata su questo host. HDR+ è un nome di modalità, non Google HDR+ o Ultra HDR: l'output è JPEG SDR. Tutte le foto e i temporanei restano locali, salvo condivisione esplicita; gli ZIP possono contenere EXIF personali. Compatibilità e disponibilità dipendono dalle API Camera1/Camera2 e dal driver. Nessun claim di superiorità sulla camera stock senza benchmark separati.

## Pareto Edition: ambito e migrazione

`ParetoPolicy` centralizza scelta dello sviluppo, profilo e pianificazione della raffica. I valori manuali esistenti rimangono conservati; chi aveva impostato sharp/noise passa a Manuale in assenza di una scelta di resa. Le preferenze esplicite per raffica adattiva, HDR adattivo, benchmark, GPU e motore restano invariate. L'ordine dell'enum Fusion.Mode e il formato di replay sono mantenuti; NATURAL richiesto è ora presentato come Auto, mentre il report registra la modalità effettiva. L'Auto non attiva implicitamente il bracketing HDR. NV21 legge direttamente le proprie regioni senza creare raster RGB aggiuntivi su disco.

La 0.15.0 ha consolidato prodotto e UI; la 0.16.0 modifica lo sviluppo Notte e la preparazione AE/AWB, ma non riscrive il core C++ o GPU, né sposta in massa i package Java. Gli obiettivi di 30 secondi a 12 MP e superiorità sulla fotocamera stock restano da dimostrare. Il benchmark deve essere disattivato per misurare l'esperienza quotidiana. Per i test controllati mantenere frame fissi, resa Manuale, motore e qualità JPEG costanti.
