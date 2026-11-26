# NightStack

Fotocamera notturna sperimentale per Android, pensata per Samsung Galaxy A33 5G / Project Infinity X e altri dispositivi con accesso Camera1 funzionante. Non è un porting di Samsung Camera o GCam.

**Versione 0.2.1 · Java nativo · Android 10–16 (API min 29, target 36) · nessuna dipendenza runtime.**

## Correzione 0.2.1 — artefatti HDR a blocchi

- Eliminato lo scarto netto dei blocchi 32 × 32 nella sola modalità HDR. La fusione usa pesi graduali per saturazione, luminosità e coerenza cromatica; una piccola finestra spaziale attenua le discontinuità. Le zone con pochi campioni affidabili si fondono gradualmente con il riferimento.
- Stima EV ripetuta dopo l'allineamento; rigetto di variazioni di segno contrario a quello richiesto; viene conteggiata la variazione effettivamente stimata anche per gli scatti richiesti a EV 0.
- Test sintetico aggiuntivo: salto artificiale massimo sui confini dei blocchi da 13 a 1 livelli su 255. Non è una misura delle foto reali. Gli altri test sintetici continuano a passare.
- Workflow già corretto per sdkmanager. Nessun cambiamento alle altre quattro modalità, all'interfaccia o alle dipendenze. APK e verifica su dispositivo da eseguire.
- Aggiornamento: sostituire `Fusion.java`, `MainActivity.java`, `app/build.gradle`, `tests/FusionTest.java` e `README.md` nel repository esistente, oppure sovrascrivere l'albero con questo ZIP. Se la firma debug cambia, potrebbe essere necessario disinstallare prima la versione precedente.

## Compila l'APK con GitHub (anche da Windows)

1. Crea un repository vuoto su GitHub, per esempio `NightStack`. Non inizializzarlo con README se usi i comandi qui sotto.
2. Estrai lo ZIP. Nella radice devono esserci `settings.gradle`, `app/` e `.github/` (inclusa la cartella nascosta). Non caricare lo ZIP come unico file.
3. Dal CMD aperto nella cartella estratta (serve [Git per Windows](https://git-scm.com/download/win)) esegui, sostituendo `TUO_USERNAME`:

   ```cmd
   git init
   git add .
   git commit -m "NightStack 0.2.1"
   git branch -M main
   git remote add origin https://github.com/TUO_USERNAME/NightStack.git
   git push -u origin main
   ```

   In alternativa usa GitHub Desktop, o carica i file via web verificando che `.github/workflows/build.yml` sia presente nella radice corretta. Se Git chiede nome/email, configura i valori del tuo account. Non inserire password o token nei sorgenti.
4. Apri **Actions → Build NightStack APK**. Il push avvia il workflow; è disponibile anche **Run workflow** manuale dopo il primo commit sul ramo predefinito. Nei repository con Actions disabilitate occorre abilitarle in Settings.
5. Apri il run, espandi **Artifacts** e scarica **NightStack-debug**. Estrai `app-debug.apk` dallo ZIP dell'artifact. Il file APK è firmato con la chiave debug del runner.
6. Trasferiscilo sul telefono e installalo, oppure da CMD con ADB già configurato: `adb install -r app-debug.apk`. Autorizza solo la sorgente d'installazione che stai usando e consenti l'accesso alla fotocamera.

Il workflow esegue il test del motore, genera l'APK e poi esegue Android Lint. Il report lint è un artifact separato. Se una compilazione fallisce, apri il log della fase corrispondente. La chiave debug può cambiare tra runner: se compare `INSTALL_FAILED_UPDATE_INCOMPATIBLE`, esporta eventuali dati necessari e disinstalla la versione precedente prima di installare la nuova. Le foto pubbliche sono in Pictures/NightStack; è prudente farne una copia. Per aggiornamenti senza disinstallazione, configura una chiave di firma persistente di tua proprietà (non commetterla su GitHub).

### Android Studio / build locale

Importa la cartella radice come progetto Gradle. Usa JDK 17, Gradle 8.13, Android Gradle Plugin 8.13.2, SDK Android 36 e Build Tools 35.0.0. Non è incluso il binario Gradle Wrapper: GitHub Actions installa la versione esplicita. In locale, con Gradle e Android SDK già installati, puoi usare `gradle :app:assembleDebug` e `gradle :app:lintDebug`. Il risultato è `app/build/outputs/apk/debug/app-debug.apk`.

Gradle e AGP sono strumenti di compilazione, non librerie integrate nell'app. Non ci sono dipendenze AndroidX, Material Components, OpenCV, Kotlin, CameraX o servizi remoti. Tutto il codice fotografico usa Java e SDK Android.

## Uso sul telefono

- **Naturale**: fusione dei fotogrammi senza schiarimento aggiuntivo.
- **Notte**: fusione più recupero adattivo delle ombre, con compressione delle alte luci.
- **HDR+**: HDR multifotogramma sperimentale (non l'algoritmo Google HDR+). Richiede Camera1 con compensazione EV. Sequenza 0, −1,5, +1,5 EV rispetto al valore iniziale, ripetuta e limitata dal driver; circa 700 ms di stabilizzazione a ogni variazione. Normalizzazione dell'esposizione stimata dai mezzitoni JPEG, allineamento, fusione pesata in luce lineare, esclusione campioni saturi, compressione delle alte luci. Se la compensazione non è disponibile/accettata o non risulta una variazione attendibile, ricade sulla fusione a esposizione singola (o segnala errore se non è possibile ripristinare il driver). Il conteggio finale segnala quanti frame con variazione EV stimata sono stati utilizzati; non è una misura EXIF del tempo di esposizione.
- **Dettaglio**: fusione a risoluzione potenzialmente più alta (fino a 8 MP con heap ≥256 MB, 10 MP con heap ≥384 MB), con incremento adattivo della nitidezza sulla luminanza e limitazione degli aloni. Negozia la risoluzione sorgente quando si seleziona la modalità. Non è una super-risoluzione subpixel e non garantisce il sensore a 48 MP.
- **Anti-rumore**: fusione temporale e filtro spaziale RGB preserva-bordi, senza schiarimento automatico. Particolarmente indicata per scene con ombre, interni e superfici uniformi. Può attenuare le texture più fini.
- **4 · Rapido**: primo test, scene con più movimento.
- **8 · Equilibrato**: valore predefinito; edifici, strade, interni.
- **12 · Profondo**: soggetti statici, telefono appoggiato o treppiede.
- Tocca l'anteprima per richiedere la messa a fuoco automatica centrale, se supportata. Inquadra e premi **Scatta**; tieni fermo il telefono fino alla conferma. La sequenza può durare diversi secondi o più in base al driver e alla CPU.
- **Annulla** interrompe la sequenza e riapre la fotocamera. Se si esce dall'app durante lo scatto, la sequenza viene annullata.
- **Ultima foto** apre il JPEG nella galleria. Le foto sono salvate via MediaStore nella cartella `Pictures/NightStack`.
- Il pulsante **?** mostra la diagnostica Camera1 (risoluzioni, supporto blocchi esposizione/bilanciamento bianco, focus) e consente di riprovare l'apertura.

### Come funziona

1. `android.hardware.Camera` (Camera1), fotocamera posteriore principale esposta dalla ROM, JPEG consecutivi, preview riavviata fra gli scatti. AE/AWB lock ove supportati, flash disattivato ove consentito, orientamento del JPEG e lettura EXIF con SDK di sistema.
2. Ridimensionamento solo per contenere la memoria: massimo 6 MP di output, 3 MP su dispositivi con heap dichiarato inferiore a 192 MB; in Dettaglio fino a 8/10 MP secondo heap e sorgente. La risoluzione può essere inferiore secondo driver e decodifica.
3. Allineamento traslazionale a due scale con ricerca di offset e punteggio basato su luminanza/gradienti. Gli scatti troppo diversi vengono scartati.
4. Nelle modalità non HDR, esclusione locale di blocchi/pixel incompatibili con il primo fotogramma; in HDR, pesi continui per pixel con smussamento locale della confidenza, senza scarto di blocchi da 32 × 32; accumulo RGB lineare a 12 bit, media dei campioni accettati; elaborazione incrementale, senza memorizzare l'intera raffica.
5. Curva tonale adattiva in modalità Notte; compressione JPEG qualità 96. Nessun RAW, Camera2, modello AI, dati di posizione o rete. HDR+ usa compensazione Camera1 e JPEG con risposta radiometrica approssimata; i JPEG finali sono SDR, non Ultra HDR.

## Limiti reali (da verificare sul Galaxy A33 5G)

- Camera1 è deprecata ma presente nella piattaforma Android; la ROM deve esporre correttamente la fotocamera tramite il livello di compatibilità. L'app non può riparare un HAL/driver guasto o forzare tempi di esposizione e ISO non disponibili.
- Non è un equivalente della Night Mode Samsung: i JPEG sono già elaborati e compressi, le zone nere prive di informazione non possono essere recuperate. L'elaborazione non introduce dettagli reali assenti dalla sorgente.
- L'allineamento è traslazionale (non rotazione/prospettiva o flusso ottico) e la riduzione di ghosting è euristica. Il primo scatto resta riferimento; se è mosso, la foto può essere mossa. Scene con persone in movimento, luci intermittenti o forti spostamenti possono produrre artefatti o far scartare frame.
- HDR+ non usa RAW; la risposta tonale JPEG, la variazione AE reale e il clipping dipendono dal driver. La stima EV e il rilevamento del movimento sono euristici, specialmente in scene quasi prive di mezzitoni o fortemente dinamiche.
- La raffica è una sequenza di JPEG completi, non una raffica RAW a bassa latenza. Il tempo effettivo è dettato dalla ROM; alcuni driver non supportano il blocco AE/AWB o ripetuti `takePicture`.
- Per scelta di questa versione: solo sensore posteriore predefinito, UI in verticale, senza zoom, video, galleria interna o controllo manuale ISO/esposizione. Il JPEG usa l'orientamento richiesto al driver. Non sono previste modifiche a ROM, Magisk o root.
- Interfaccia ispirata a Material 3: tema scuro, pulsanti a pillola, feedback visivo, area di anteprima proporzionata, progressivo e gestione delle barre di sistema. Implementazione con widget Android nativi, non Material Components ufficiali.

## Verifica effettuata e test sul dispositivo

Il motore Java è stato compilato ed eseguito con `bash tests/run.sh` su JVM desktop. Il test sintetico a otto fotogrammi con rumore e traslazioni ha dato MSE 81,00 → 11,11; passano anche il recupero ombre, l'esclusione di un oggetto in movimento, il controllo delle dimensioni e la fedeltà del singolo frame. In 0.2.1 passano inoltre i test sintetici anti-rumore (MSE 11,11 → 3,87 rispetto alla fusione naturale), nitidezza adattiva, recupero di due zone sature (255/255 → 203/225) e riconoscimento di compensazione EV ignorata. Non sono test fotografici reali e non garantiscono lo stesso miglioramento sul telefono.

L'ambiente in cui è stato prodotto questo sorgente non dispone di Android SDK/Gradle: l'APK e la UI non sono stati compilati/eseguiti né verificati su A33. GitHub Actions è predisposto per effettuare la compilazione e lint, non è stato eseguito da qui.

Piano minimo di collaudo:

| Test | Risultato atteso |
|---|---|
| Avvio e permessi | Anteprima posteriore senza crash |
| 4 frame Naturale | JPEG in galleria, conteggio frame validi |
| 8 frame Notte, telefono appoggiato | Confronto con fotocamera ROM sulla stessa scena |
| 12 frame, notte | Nessun esaurimento memoria; maggiore tempo |
| HDR+ su finestra illuminata | EV variate stimate, confronto con Naturale; eventuale fallback segnalato |
| Dettaglio con testo e trama | Risoluzione negoziata e nitidezza senza aloni eccessivi |
| Anti-rumore, 8–12 frame | Confronto del rumore con Naturale senza aumento di luminosità |
| Rotazione telefono | Orientamento JPEG corretto |
| Annulla / Home / riapri | Camera rilasciata e riaperta, nessun file incompleto |
| Permesso negato | Messaggio diagnostico |

Per raccogliere informazioni via CMD:

```cmd
adb logcat -c
adb logcat -v threadtime > nightstack-log.txt
```

Riproduci il problema e premi Ctrl+C. Per filtrare crash: `adb logcat -b crash -d > nightstack-crash.txt`. Controlla i log prima di condividerli: potrebbero contenere informazioni di altre app.

## Struttura

```text
NightStack/
├── .github/workflows/build.yml
├── .gitignore
├── README.md
├── settings.gradle
├── build.gradle
├── gradle.properties
├── app/
│   ├── build.gradle
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/it/nightstack/camera/
│       │   ├── MainActivity.java
│       │   └── Fusion.java
│       └── res/
│           ├── drawable/ic_nightstack.xml
│           └── values/styles.xml
└── tests/
    ├── FusionTest.java
    └── run.sh
```

Riferimenti per le API e gli strumenti:
- https://developer.android.com/media/camera/camera-deprecated/cameradirect
- https://developer.android.com/reference/android/hardware/Camera.Parameters
- https://developer.android.com/build/releases/agp-8-13-0-release-notes
- https://github.com/gradle/actions/tree/main/setup-gradle

Nessuna licenza pubblica è stata scelta automaticamente: aggiungine una se desideri distribuire il progetto come open source con condizioni esplicite.
