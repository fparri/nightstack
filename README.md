# NightStack 0.3.0

Fotocamera computazionale sperimentale per Android, sviluppata per Galaxy A33 5G / Project Infinity X e dispositivi con Camera1 funzionante. Java nativo, Android 10+ (min SDK 29, target SDK 36), **nessuna libreria esterna incorporata, nessuna Camera2/CameraX, root o rete**. Gradle e AGP servono solo alla compilazione. Non è una implementazione di Google HDR+ o Samsung Camera.

## Novità rispetto a 0.2.1

- Selezione del riferimento con metrica di nitidezza su anteprima ridotta; in HDR si preferiscono i frame a EV base. I JPEG della sequenza sono temporaneamente conservati in cache privata, non tutti in RAM. Eliminazione della cache al termine, annullamento o avvio successivo.
- Esclusione euristica dei fotogrammi molto poco nitidi (in HDR confronto nello stesso gruppo EV). Il contrasto JPEG e il rumore possono falsare la metrica; non equivale a una misura ottica assoluta.
- Registrazione traslazionale a due scale seguita da raffinamento subpixel fino a incrementi di 0,25 pixel e correzione di piccole rotazioni (ricerca limitata, circa ±2°). Ricampionamento bilineare; non corregge prospettiva, parallasse o rolling shutter.
- Fusione pesata con transizioni graduali su ogni pixel in **tutte** le modalità. Niente scarti netti di blocchi. Media in luce lineare, confidenza cromatica/luminanza, maschera locale smussata.
- Autofocus singolo in modalità AUTO prima della sequenza (se supportata), tentativo di mantenere il fuoco; blocco AWB e AE (AE escluso dal bracketing HDR), riapplicazione quando il driver li azzera. Camera1 non può garantire il blocco fisico su tutti gli HAL.
- Nuovo pannello ⚙: nitidezza, filtro spaziale anti-rumore, intensità HDR, sensibilità al movimento, selezione riferimento/scarto mossi, autofocus, AWB, rotazione, JPEG originale, super-risoluzione. Preferenze persistenti, ripristino predefiniti. L'opzione di conservazione originale salva il JPEG di riferimento inalterato (anche EXIF originale); Ultima foto permette di aprire l'elaborata o l'originale.
- **Super-risoluzione 2× sperimentale** opzionale in Dettaglio: registrazione e proiezione dei campioni originali su una griglia doppia (shift-and-add), con fusione conservativa e ripiego sulla fusione ordinaria per i punti mancanti. Richiede almeno quattro frame accettati, tre fasi subpixel e almeno 55% di copertura. Se insufficiente, non produce output ingrandito. Per limitare RAM, questa opzione riduce l'input a circa 1 MP, output fino a circa 4 MP; disponibile con heap ≥192 MB. Non garantisce dettaglio maggiore della modalità Dettaglio normale, che usa fino a 10 MP, né accesso al sensore 48 MP. Lasciarla spenta nel normale utilizzo.
- Workflow release non debuggabile, firma APK con chiave dell'utente e verifica `apksigner`/`zipalign`; SHA-256 dell'APK firmato incluso nell'artifact. Nessun keystore incluso o pubblicato.

## 1. Aggiornare il repository GitHub

Conservare la 0.2.1 funzionante (per esempio un tag o una copia del repository). Estrarre lo ZIP nella copia locale del repository esistente, sovrascrivendo i file, inclusa `.github/workflows/build.yml`. La radice contiene `app/`, `.github/`, `tests/`, `tools/`, `settings.gradle`. Non caricare lo ZIP come unico file.

Si può usare GitHub Desktop o CMD nella radice del repository già clonato:

```cmd
git add .
git commit -m "NightStack 0.3.0 release"
git push
```

Se si preferisce il caricamento via browser, conservare l'albero delle cartelle e modificare esplicitamente `.github/workflows/build.yml`. Non sostituire la cartella `.git`.

## 2. Creare la chiave release UNA SOLA VOLTA (Windows)

La prima release usa una chiave nuova, diversa dalla debug. Non è necessario Android Studio; per generare il keystore basta Java JDK (17 o superiore, ad esempio Temurin) e Python 3. Il JDK deve avere `keytool` nel PATH oppure `JAVA_HOME` configurato. [Temurin JDK](https://adoptium.net/temurin/releases/).

Aprire CMD nella radice del progetto ed eseguire:

```cmd
py tools\create_release_key.py
```

Se `py` non esiste, usare `python tools\create_release_key.py`. Lo script chiede una password tramite keytool e crea fuori dal repository, nella home dell'utente (`%USERPROFILE%\NightStack-signing-private`):

- `nightstack.p12`: keystore PKCS12 privato, alias `nightstack`, RSA 3072, validità 10000 giorni.
- `NIGHTSTACK_KEYSTORE_BASE64.txt`: contenuto del keystore codificato in Base64, una sola riga. Base64 NON è cifratura; il file è sensibile quanto il keystore.

Conservare in luogo sicuro la chiave e la password (backup separato); non caricarli nel repository, non inviarli in chat e non pubblicarli. Lo script non sovrascrive una chiave esistente. Se si perde la chiave, non sarà possibile aggiornare le app già firmate con essa mantenendo la stessa installazione.

### Aggiungere i due Secrets GitHub

Nel repository, `Settings → Secrets and variables → Actions → New repository secret`:

| Name | Secret |
| --- | --- |
| `NIGHTSTACK_KEYSTORE_BASE64` | Tutto il testo del file `NIGHTSTACK_KEYSTORE_BASE64.txt` |
| `NIGHTSTACK_KEYSTORE_PASSWORD` | Password scelta durante la generazione |

È possibile aprire il Base64 con Blocco note e copiarlo per intero. Non incollarlo in `build.yml`. Dopo l'inserimento, si può eliminare il file Base64 locale se non serve; conservare il `.p12` originale. Non rigenerare la chiave per le versioni successive.

## 3. Compilare la release su GitHub

`Actions → Build NightStack Release APK → Run workflow`, scegliendo il ramo predefinito (normalmente `main`). Il push sul ramo predefinito avvia anche la build automatica. Per sicurezza la firma è limitata a quel ramo; pull request e altri rami non ricevono la chiave. In caso di repository pubblico, controllare i permessi di modifica del workflow e non eseguire codice non fidato con accesso ai secret.

Il workflow esegue test Java, `:app:assembleRelease`, allinea il file con Build Tools 35.0.0, firma tramite `apksigner` con i Secrets e verifica la firma, quindi pubblica l'artifact e avvia lint. Il file installabile è:

- Artifact **`NightStack-0.3.0-release-signed`**
- APK **`NightStack-0.3.0-release.apk`** + `SHA256SUMS.txt`

Se i Secrets mancano o si compila da un ramo non autorizzato, viene pubblicato soltanto `NightStack-0.3.0-release-UNSIGNED`: è un APK release ma **non installabile**; non è una debug. Se la firma fallisce, aprire il log di `Sign and verify release APK`. Gli APK firmati sono artifact del workflow, non release pubblicate automaticamente nella scheda Releases. È possibile allegare manualmente il file firmato a una GitHub Release.

L'app è non debuggabile (`release { debuggable false; minifyEnabled false }`). Ho lasciato R8/minificazione disabilitata per facilitare la verifica di questa versione sperimentale, senza ricorrere alla debug.

### Installazione sul telefono

L'applicationId rimane `it.nightstack.camera`; versionCode 4. La debug precedente e la release hanno normalmente firme differenti. Se Android rifiuta l'aggiornamento, fare prima una copia delle foto `Pictures/NightStack`, quindi disinstallare la 0.2.1 debug (le preferenze dell'app andranno perse) e installare la release. Non disinstallare le release future: utilizzare la stessa chiave, lo stesso applicationId e incrementare versionCode. Da ADB:

```cmd
adb install -r NightStack-0.3.0-release.apk
```

In caso di `INSTALL_FAILED_UPDATE_INCOMPATIBLE` verificare firma e versione, poi applicare la procedura di migrazione appena descritta.

## 4. Uso e impostazioni

| Modalità | Elaborazione |
| --- | --- |
| Naturale | Fusione temporale; nitidezza finale configurabile |
| Notte | Fusione temporale, curva adattiva di recupero ombre |
| HDR+ | Bracketing 0 / -1,5 / +1,5 EV, normalizzazione stimata dai JPEG, fusione pesata e tone mapping configurabile; fallback se EV non disponibili |
| Dettaglio | Risoluzione fino a 8/10 MP secondo heap/sorgente; sharpening adattivo; SR opzionale |
| Anti-rumore | Fusione + filtro spaziale preserva-bordi regolabile; nessun aumento automatico luminosità |

4, 8 o 12 frame. Consigliato inizialmente 8; 12 su soggetti fermi. Nelle altre modalità la sorgente è limitata a 6 MP (3 MP per heap ridotto). Il JPEG finale è SDR qualità 96. Il pulsante ⚙ apre le impostazioni, `?` mostra diagnostica Camera1. Mantieni il telefono fermo, soprattutto con HDR e Notte. I JPEG della raffica sono acquisiti prima della fusione, quindi la fase di elaborazione può durare più della precedente. Il limite di memoria è euristico e non esclude OOM su ROM particolari.

Predefiniti: nitidezza 35%, anti-rumore 50% (solo filtro spaziale in Anti-rumore), HDR 65%, correzione movimento 70%; migliore scatto, rotazione, autofocus e AWB attivi; originale e SR disattivati. In Dettaglio la nitidezza è più incisiva; in Anti-rumore più conservativa. Nitidezza 0 disabilita il filtro. La correzione movimento aumenta la selettività dei pesi, non è un controllo geometrico dell'allineamento.

**Primo collaudo suggerito:** HDR+ 8 frame con e senza JPEG originale su soggetto fermo; confrontare cinturino giallo, trama della custodia e riflessi. Provare nitidezza 35–45% e filtro movimento 70%. Confrontare con 0.2.1 nelle stesse condizioni. Ripetere in Notte e Dettaglio. Solo dopo provare SR (off di default) e confrontarla con Dettaglio normale.

## 5. Verifiche effettuate

`bash tests/run.sh` (Java compilato con `--release 17`), test sintetici, non fotografie reali:

- MSE fotogramma singolo → fusione neutra 8 frame: 81,00 → 5,45; in 0.2.1 era 11,11 sullo stesso test.
- MSE Anti-rumore: 5,45 → 2,91 rispetto alla fusione neutra del test.
- Piccole rotazioni e traslazioni subpixel: MSE 1,047 con sola traslazione subpixel → 0,286 con compensazione rotazione.
- Salto artificiale massimo sui confini dei vecchi blocchi: HDR 1/255, altre modalità 0/255 nella scena sintetica specifica.
- Passano selezione riferimento, esclusione frame piatto, deghosting, recupero ombre/alte luci, EV ignorata, dimensioni, nitidezza, SR con fasi differenti e fallback senza diversità.
- XML/YAML controllati; parsing sintattico sorgenti Java. Non disponibile SDK Android in questo ambiente: compilazione completa, lint Android, firma APK e collaudo su Galaxy A33 da eseguire tramite GitHub/dispositivo. La firma release non è stata materialmente eseguita qui; serve la tua chiave.

Non sono garantiti risultati equivalenti alla fotocamera Samsung, RAW, Ultra HDR, messa a fuoco bloccata su ogni HAL, tutte le lenti, o eliminazione di ogni artefatto. Non si interviene sulla ROM. Non sono presenti librerie esterne nell'app; strumenti di compilazione e firma sono esterni solo al runtime.
