# NightStack

**Fotografia computazionale per Android. Più scatti, una sola fotografia.**

Versione 0.10.0 · Android 10+ · Elaborazione offline

NightStack è una fotocamera alternativa per Android, progettata per migliorare le fotografie attraverso la combinazione di più scatti della stessa scena. È particolarmente indicata per gli ambienti poco illuminati, le scene ad alto contrasto e le fotografie in cui si desiderano maggiore dettaglio o minore rumore digitale.

Non è legata a un marchio o a un modello di smartphone: può essere utilizzata su dispositivi compatibili, con sistema originale o custom ROM, anche senza supporto avanzato alle Camera2 API. Tutta l'elaborazione avviene direttamente sul dispositivo, senza connessione a Internet e senza necessità di root.

> NightStack è attualmente in versione sperimentale. La qualità delle immagini e la disponibilità di alcune funzioni dipendono dalle capacità della fotocamera del dispositivo.

## Modalità fotografiche

| Modalità | Descrizione | Quando utilizzarla |
| --- | --- | --- |
| **Naturale** | Combina più scatti mantenendo un aspetto equilibrato e fedele alla scena. | Fotografie quotidiane e scene ben illuminate. |
| **Notte** | Riduce il rumore e recupera la luminosità delle zone più scure. | Paesaggi notturni, interni bui e scene con poca luce. |
| **HDR+** | Combina esposizioni differenti, quando supportate, per migliorare l'equilibrio tra ombre e alte luci. | Controluce, tramonti e interni con finestre luminose. |
| **Dettaglio** | Privilegia la nitidezza e le texture, utilizzando una risoluzione superiore quando disponibile. | Architettura, natura, oggetti e superfici ricche di dettagli. |
| **Anti-rumore** | Riduce il rumore digitale preservando i contorni, senza schiarire automaticamente la scena. | Interni, soggetti statici e fotografie in condizioni di luce difficili. |

## Come scattare

1. Apri NightStack e inquadra il soggetto con la fotocamera posteriore.
2. Scegli la modalità fotografica.
3. Seleziona il numero di fotogrammi da acquisire.
4. Se necessario, tocca il punto desiderato nell'anteprima (se supportato dal driver).
5. Premi **Scatta** e mantieni il telefono il più fermo possibile durante l'acquisizione.
6. Attendi il messaggio **Foto salvata**. Premi **Ultima foto** per visualizzare il risultato.

Puoi interrompere una sequenza utilizzando il pulsante **Annulla**.

### Quanti fotogrammi scegliere?

| Impostazione | Fotogrammi | Utilizzo consigliato |
| --- | ---: | --- |
| **Rapido** | 4 | Scatti veloci, scene ben illuminate. |
| **Equilibrato** | 8 | Miglior compromesso iniziale tra qualità e tempi di acquisizione. |
| **Profondo** | 12 | Scene statiche, fotografia notturna e telefono appoggiato o su treppiede. |

Un numero maggiore di scatti può ridurre il rumore, ma aumenta i tempi di acquisizione ed elaborazione. Non garantisce sempre una fotografia migliore, soprattutto in presenza di movimento.

## Impostazioni avanzate

Premi l'icona dell'ingranaggio (⚙) per accedere ai controlli di elaborazione. I valori predefiniti costituiscono un buon punto di partenza.

| Impostazione | Funzione | Predefinito |
| --- | --- | ---: |
| Nitidezza | Regola la definizione dei dettagli. | 35% |
| Filtro anti-rumore | Riduce il rumore residuo nelle modalità Notte e Anti-rumore (più leggero in Notte). | 50% |
| Intensità HDR | Regola l'intensità dell'elaborazione HDR. | 65% |
| Correzione movimento | Regola quanto selettivamente vengono combinati i fotogrammi in presenza di differenze tra gli scatti. | 70% |

Sono inoltre disponibili le seguenti opzioni:

- **Mantieni autofocus durante la sequenza** – aiuta a mantenere coerente la messa a fuoco, quando supportato.
- **Blocca bilanciamento del bianco** – limita le variazioni cromatiche tra i fotogrammi, quando supportato.
- **Scegli lo scatto migliore e scarta i mossi** – privilegia i fotogrammi più nitidi.
- **Compensa piccole rotazioni** – aiuta a correggere piccoli movimenti del telefono durante l'acquisizione.
- **Conserva il JPEG originale di riferimento** – salva anche il fotogramma di riferimento prima dell'elaborazione NightStack.
- **Super-risoluzione 2× (Dettaglio, sperimentale)** – tenta di ricostruire dettagli utilizzando i piccoli spostamenti tra gli scatti.

Le opzioni di autofocus, AWB, selezione dei fotogrammi e rotazione sono attive per impostazione predefinita. Il salvataggio originale è attivo nelle nuove installazioni; SR e GPU sono disattivati. Premi **Salva** per applicare le modifiche. Per tornare ai valori iniziali, premi **Ripristina** e poi **Salva**.

### Super-risoluzione sperimentale

La super-risoluzione è disponibile nella modalità Dettaglio sui dispositivi con memoria sufficiente. Utilizza fotogrammi con piccoli spostamenti reciproci per tentare di ricostruire un'immagine a risoluzione superiore. Se non ci sono abbastanza informazioni, l'app torna alla fusione ordinaria.

Il percorso RAM usa un limite sorgente da 1 a 3 MP. Il nuovo percorso cache 0.10.0 può ricostruire 2× per lato partendo dalla risoluzione nativa, con budget dedicato e tessere da 128 px. I test integrati SR sono a risoluzione ridotta: 12→48 MP non è ancora convalidato su Android. Non garantisce risultati migliori della normale modalità Dettaglio, che può utilizzare una risoluzione più elevata. Per l'uso quotidiano è consigliabile lasciarla disattivata.

## Dove vengono salvate le fotografie?

Le immagini sono salvate in formato JPEG nella cartella:

`Pictures/NightStack`

Sono accessibili dalla galleria fotografica o dal gestore file dello smartphone. Il JPEG elaborato dal motore RAM viene salvato con qualità 96/100; il percorso cache usa un encoder JPEG baseline 4:4:4 a quantizzazione propria, ad alta qualità.

Per confrontare il risultato con la fotografia di partenza, attiva **Conserva il JPEG originale di riferimento** prima dello scatto. NightStack salverà due immagini, quella elaborata e quella originale (riconoscibile dal nome `NightStack_ORIGINAL_...jpg`). Il pulsante **Ultima foto** permette di scegliere quale visualizzare oppure usare il confronto interattivo con cursore. Dalla 0.6.0 il confronto è a schermo intero, con zoom sincronizzato delle due immagini, pinch, doppio tocco, trascinamento, pulsanti +/−, 100% (pixel della foto elaborata) e Adatta. L’anteprima usa bitmap campionate; quando si ingrandisce, le regioni visibili vengono decodificate direttamente dai JPEG salvati, alla risoluzione adeguata allo schermo e, quando possibile, nativa. Il testo indica se il dettaglio è nativo, adattato o non disponibile. Le due immagini condividono la stessa area normalizzata anche quando le risoluzioni differiscono. La conservazione dell’originale è attiva per impostazione predefinita nelle nuove installazioni; le preferenze esistenti vengono rispettate.

L'originale è il JPEG fornito dalla fotocamera del telefono, senza l'elaborazione aggiuntiva di NightStack; non è un file RAW.

## Consigli per ottenere risultati migliori

| Situazione | Modalità | Fotogrammi |
| --- | --- | ---: |
| Foto diurna | Naturale | 4–8 |
| Strada illuminata di notte | Notte | 8 |
| Paesaggio notturno con telefono stabile | Notte | 12 |
| Tramonto o controluce | HDR+ | 8 |
| Stanza con finestra luminosa | HDR+ | 8–12 |
| Paesaggi, monumenti e texture | Dettaglio | 8 |
| Interni poco illuminati | Anti-rumore | 8–12 |

Per le scene molto buie, appoggia il telefono su una superficie stabile o utilizza un treppiede. Evita soggetti in rapido movimento e non cambiare inquadratura durante la sequenza. Se il risultato appare troppo morbido o artificiale, prova a ridurre il numero di scatti o a regolare la nitidezza e l'intensità HDR.

## Compatibilità e limitazioni

- Android 10 o successivo, con fotocamera posteriore accessibile tramite Camera1.
- Compatibile potenzialmente con smartphone di diversi produttori, sia con ROM originali sia con custom ROM; non è garantito il funzionamento su ogni dispositivo.
- Non richiede root, servizi proprietari del produttore, RAW o supporto avanzato alle Camera2 API.
- La risoluzione dipende dalla fotocamera, dall’heap e dallo spazio cache. Il motore ibrido può elaborare risoluzioni native superiori al limite del motore RAM.
- L'HDR con esposizioni differenziate dipende dal supporto del dispositivo. Se le esposizioni non sono effettivamente distinte, il risultato può essere una fusione a esposizione singola; controlla il messaggio mostrato dopo il salvataggio.
- Non tutte le fotocamere o lenti dello smartphone sono necessariamente accessibili. La versione attuale utilizza la fotocamera posteriore.
- Le immagini sono JPEG SDR. HDR+ è il nome della modalità di NightStack, non la tecnologia proprietaria Google HDR+ né il formato Ultra HDR.

## Privacy

NightStack funziona completamente offline. Non richiede registrazione o account, non richiede il permesso di accesso a Internet e non invia fotografie a servizi esterni. Gli scatti vengono elaborati localmente e salvati sul dispositivo. Il permesso della fotocamera è necessario per acquisire le immagini.

## Assistenza e segnalazioni

In caso di problemi con la fotocamera, verifica che il permesso sia stato concesso e che altre applicazioni non la stiano utilizzando. Puoi aprire il pulsante **?** per consultare le informazioni della fotocamera e tentare di riavviarla.

Per segnalare un problema o proporre un miglioramento, visita la sezione [Issues di GitHub](https://github.com/fparri/nightstack/issues). Indica, se possibile, modello del telefono, versione Android, ROM, modalità utilizzata e numero di fotogrammi. Allega fotografie di esempio soltanto se non contengono informazioni personali che non desideri condividere.

---

**NightStack 0.10.0** · Fotografia computazionale indipendente per Android.

## Risoluzione e confronto (0.6.0)

- Tocca il pulsante MP nell’angolo superiore destro dell’anteprima: vengono elencate le dimensioni JPEG dichiarate da Camera1, con megapixel e larghezza × altezza.
- **Automatica** privilegia una dimensione nativa fino a 12 MP compatibile con il motore scelto (o la più piccola disponibile se non ce ne sono); SR mantiene un limite nel percorso RAM; cache può usare fino a 12 MP in automatico, secondo spazio e memoria.
- **Manuale** memorizza la dimensione scelta e verifica il budget prima dello scatto. Non riduce silenziosamente la risoluzione: se il driver non la accetta, RAM e cache non sono sufficienti o il JPEG restituito ha dimensioni diverse, informa l’utente. Con SR attiva la scelta rappresenta la risoluzione sorgente, non quella finale; il limite SR rimane applicabile.
- L’elaborazione full-resolution non è garantita su ogni dispositivo: anche la cache richiede una quantità minima di RAM e dipende dai limiti del driver.
- Confronta la stessa area al 100% e prova una scena statica in luce scarsa. Il JPEG originale è già elaborato dal driver, non è RAW; la fusione non deve necessariamente produrre una differenza visibile in luce buona.

## Motore 0.5.0

Vedi [CHANGELOG.md](CHANGELOG.md) per modifiche, limiti e piano di collaudo. Camera1 esclusiva, nessuna libreria esterna a runtime. Test JVM: `bash tests/run.sh` (Java 17). Per una prova su una propria foto JPEG: `bash tests/run.sh /percorso/foto.jpg`; viene aggiunto rumore simulato, non è un test di cattura.

### Sviluppo GPU opzionale
Nelle impostazioni avanzate, abilita Accelerazione GPU sviluppo (sperimentale). OpenGL ES 3 elabora denoise e nitidezza finale in tessere con margine; un controllo del driver e della memoria precede l'elaborazione. Se il backend segnala un errore, viene usato il filtro CPU. La fusione temporale resta CPU. GPU e CPU usano filtri simili, ma non identici; non è dimostrato che la GPU sia più veloce o qualitativamente equivalente. La modalità Naturale non applica il filtro.

### Interfaccia
Views Android native con stile ispirato a Material 3: controlli da almeno 48 dp, layout a due colonne per finestre ampie, impostazioni e pannello dei controlli scorrevoli, insets per barre di sistema, feedback aptico e indicazione visiva del fuoco. Icona adattiva con variante monocromatica. Nessuna dipendenza Material/Compose. Verificare su schermi reali, TalkBack, dimensioni carattere grandi e rotazione su tablet.

## Motore ibrido (0.7.0)

Per scattare a 12 MP: apri Impostazioni avanzate → Memoria e prestazioni, seleziona Automatico oppure Ibrido – RAM + cache, imposta il limite cache a 1 GiB (2 GiB se serve), disattiva SR, quindi seleziona la risoluzione 4000 × 3000 nel menu MP se esposta da Camera1. In Automatico il motore usa RAM quando il budget lo consente, altrimenti cache. RAM forza il percorso precedente. Ibrido forza le tessere dimensionate dinamicamente (128/256/512); Disco usa tessere da al massimo 256 px.

Il percorso cache salva i JPEG acquisiti, registra su anteprima comune, decodifica regioni native e fonde tessere con halo di 64 px. Scrive un raster ARGB temporaneo su disco, poi codifica JPEG baseline 4:4:4 a righe di 8 pixel, senza bitmap finale completa. La risoluzione non viene ridotta. La stima di spazio include margine prudenziale per JPEG e buffer; non è il consumo misurato. Il limite impostato si applica ai temporanei della sequenza e alla riserva stimata, non alla galleria finale. La cache si pulisce al termine, all'annullamento, in caso di errore e al successivo avvio del processo dopo una chiusura anomala.

Nella 0.7.0 GPU e SR erano limitate al motore RAM; dalla 0.10.0 sono disponibili anche nuovi percorsi sperimentali su cache. HDR cache 0.10.0 usa una piramide RGB a piena risoluzione per tessera se le esposizioni effettive differiscono. Il risultato non è necessariamente identico al motore RAM. Decodificatore Camera1, buffer nativi, EXIF Android e JPEG callback possono comunque richiedere RAM. Il percorso cache può essere più lento e consumare più batteria; non si promette supporto universale 24/48/108 MP.

Test opzionale: `NIGHTSTACK_LARGE_TEST=large bash tests/run.sh` verifica un burst sintetico 12 MP, 8 fotogrammi, JVM 128 MiB, inclusa generazione di un JPEG a dimensioni native. Non è un test Android.

## Texture Preservation Engine (0.8.0)

- Nuovo sviluppo CPU a tre scale (bande non decimate con filtri a raggio 1, 2 e 4), shrinkage ispirato a Wiener, protezione locale delle texture tramite varianza e contrasto, denoise cromatico separato e microcontrasto/nitidezza a due scale con limiti anti-alone. Non è una DWT ortogonale né un'implementazione completa di Sabre. Il filtro GPU sperimentale precedente rimane invariato; tenerlo spento per utilizzare il nuovo sviluppo CPU.
- Fusione robusta: tolleranza adattata al rumore JPEG e controllo degli outlier contro la stima temporale oltre al riferimento. Nel percorso cache, raffinamento subpixel residuo a piena risoluzione nelle modalità non HDR, dopo registrazione globale; griglia comune ancorata all'immagine e campionamento diretto della sorgente. I dettagli reali non possono essere recuperati se già persi nel JPEG del driver.
- Preset nelle impostazioni: Naturale/texture (rumore 35, nitidezza 65), Equilibrato (60,45), Notte estrema (90,35). I preset modificano gli slider, non cambiano la modalità di scatto. Le impostazioni preesistenti sono conservate. Come prima, in Notte l'intensità di denoise effettiva è dimezzata; in Anti-rumore è piena.
- Diagnostica: Ultima foto > Analisi scatto, oppure Impostazioni avanzate > Analisi dell'ultimo scatto. Numero di frame ammessi, peso medio normalizzato, durata acquisizione + elaborazione, spazio dei file temporanei prima della pulizia. Non sono percentuali di qualità o misure di picco RAM. Il numero ammesso su cache riguarda la registrazione globale; il peso indica il contributo effettivo medio, non il numero statistico di campioni indipendenti.

### Esportazione benchmark

Attivare **Esporta raffica e fasi di sviluppo (ZIP)** nelle impostazioni avanzate. Disattivata per impostazione predefinita. Il salvataggio può richiedere più tempo e spazio; il selettore tiene conto del budget aggiuntivo. Lo sviluppo CPU viene forzato per rendere confrontabili le fasi. Il file viene salvato in `Download/NightStack/NightStack_BENCHMARK_*.zip` e può essere condiviso dalla schermata Analisi ultimo scatto. Contiene:

- `frames/frame_XX.jpg`: JPEG originali integrali, in ordine di acquisizione, con EXIF del driver (possono includere informazioni personali).
- `reference.jpg`: riferimento originale.
- `01_fusione_neutra.jpg`: solo per Notte, prima del recupero luminosità.
- `02_prima_denoise.jpg`: dopo fusione, curva tonale ed eventuale super-risoluzione, prima dello sviluppo spaziale.
- `03_dopo_denoise.jpg`: prima della nitidezza finale.
- `04_finale.jpg`: copia esatta del JPEG finale salvato, con EXIF.
- `report.json`: parametri, ordine e selezione dei frame, punteggi nitidezza, EV richieste, dimensioni, tempi, pesi medi e griglia di copertura (celle da 128 px). Le fasi intermedie sono codificate JPEG 4:4:4 senza EXIF; per HDR su cache la correzione globale è applicata solo al finale. Non sono copie lossless degli array.

Per il primo confronto su una scena reale a 12 MP: Notte, 8 frame, Ibrido, 1 GiB (aumentare se necessario), GPU e SR disattivate, originale attivo, prima gli stessi slider 75/40/70 della 0.7.0, poi preset Equilibrato. Per il confronto controllato usare la stessa raffica esportata; due JPEG finali non permettono di separare gli effetti di fusione e sviluppo. Il nuovo algoritmo privilegia le texture e può lasciare più rumore residuo.

Non sono stati introdotti Camera2, CameraX, librerie runtime, bilanciamento del bianco automatico post-scatto (non affidabile senza riferimento neutro), né un nuovo tone mapping HDR integrale. La curva notte globale rimane quella della 0.7.0; il microcontrasto è locale. APK e UI necessitano di verifica su dispositivo Android.


## Advanced Registration & Fusion (0.9.0)

Nuova registrazione locale con luminanza preallineata in cache, griglia a precisione 0,25 px, campionamento bicubico con limite anti-overshoot, pesi di confidenza e recupero selettivo dei dettagli dal riferimento solo quando corroborati dalla fusione. Il recupero di dettaglio e il contrasto locale sono conservativi, non generativi. Vedi [CHANGELOG.md](CHANGELOG.md) e [TEST_RESULTS.txt](TEST_RESULTS.txt).

- In **Elaborazione avanzata → Memoria e prestazioni**, scegli qualità JPEG (96 predefinita) e, per prove comparate, abilita/disabilita **Cache raster decodificati (sperimentale)**. Questa opzione richiede circa 366 MiB aggiuntivi per 8 frame da 12 MP; usa il percorso regionale se il budget non basta. Non garantisce più velocità su tutti i telefoni. Usa Ibrido, 1–2 GiB di cache, 12 MP, GPU e SR disattivate per il confronto.
- Abilita **Esporta raffica e fasi di sviluppo (ZIP)** e opzionalmente **Fasi benchmark in PNG senza perdita**. Le fasi 01/02/03 saranno PNG RGB al posto dei JPEG; 04 resta JPEG. Per valutare l'uso quotidiano disattiva il benchmark.
- Il report separa i tempi e indica la qualità JPEG, il formato delle fasi, l'intensità spaziale effettiva, l'uso della cache raster e il coefficiente euristico di registrazione. Il tempo di sviluppo può includere la scrittura delle fasi; il tempo complessivo precede l'esportazione ZIP finale.

### Rielaborazione desktop (JDK 17, nessuna libreria esterna)

Su Windows, da CMD nella cartella del progetto:

```cmd
tools\replay.cmd "C:\foto\NightStack_BENCHMARK_x.zip" "C:\foto\risultato"
```

Su Linux/macOS:

```bash
bash tools/replay.sh /path/benchmark.zip /path/risultato
```

Argomenti opzionali dopo la cartella: dimensione tessera (multiplo di 128; consigliato 512), nitidezza, anti-rumore, qualità JPEG. Esempio: `tools\replay.cmd benchmark.zip risultato 512 55 40 96`. Il programma usa il riferimento e le esposizioni relative registrate nel JSON, decodifica i fotogrammi con il JDK e salva `final.jpg`, `result.txt` e `timings.txt`. È pensato per archivi NightStack autentici; non è un lettore JSON generico. Dalla 0.10.0 supporta anche SR cache, quando richiesto nel report; non implementa acquisizione Android. Può usare circa 1 GiB di heap desktop; non richiede la stessa memoria sul telefono. I risultati non sono necessariamente identici al decoder Android.

## Native & Multiscale Engine (0.10.0)

- La build Android richiede NDK 28.2.13676358 e CMake 3.22.1, installati dal workflow. Non sono dipendenze runtime esterne. Il codice C++/JNI è incluso e usa NEON per lo smoothing ARM64; Java resta il percorso di riserva. L'APK mantiene package e firma precedenti.
- GPU sperimentale: in Ibrido/Disco, modalità non HDR, prova GLES 3.1 per l'accumulo temporale; la registrazione e lo sviluppo restano CPU. Ogni dispatch legge e verifica i risultati prima di aggiornare lo stato CPU. La diagnostica indica dispatch riusciti o fallback. GPU è disattivata di default.
- Fusione multifrequenza: separa due bande di dettaglio; in Notte/Dettaglio su cache, l'opzione è disattivata di default perché le due raffiche reali non mostrano un vantaggio apprezzabile. Attivala soltanto per test A/B. I vecchi archivi senza il campo `multiBand` vengono rielaborati dal tool desktop con il nuovo percorso attivo per consentire prove; `JAVA_TOOL_OPTIONS=-Dnightstack.disableBands=true` lo disabilita. Gli archivi nuovi rispettano il campo.
- HDR cache usa una fusione RGB multiscala ispirata a Mertens su quattro livelli, combinata con la fusione radiometrica e con guardia di movimento. Se il driver non varia realmente l'EV rimane la fusione a esposizione unica.
- SR cache: seleziona Dettaglio, attiva SR, Ibrido, scegli la risoluzione sorgente nativa e almeno 8 fotogrammi. Per 12 MP usa un limite cache da 2 GiB o superiore se esporti PNG e attivi cache raster. Il budget aggiuntivo per la ricostruzione è 32 byte per pixel sorgente; output candidato 16 byte/pixel sorgente. Il sistema può salvare un JPEG da 48 MP nominali, ma solo se la diversità di fase e la copertura risultano sufficienti. Non è ancora stato convalidato a 48 MP su Android. Non usare SR per il primo test delle prestazioni.
- La diagnostica riporta la percentuale di area in tessere con copertura SR sufficiente, non un punteggio di qualità. Quando la copertura scende sotto il 70% dell'area torna alla risoluzione nativa.
- Test desktop: `NIGHTSTACK_NATIVE_TEST=1 NIGHTSTACK_LARGE_TEST=large bash tests/run.sh` (Linux, JDK 17+, g++). Per rielaborare con JNI: `NIGHTSTACK_NATIVE=1 bash tools/replay.sh benchmark.zip output`. Windows CMD continua a usare Java senza toolchain C++. `tools/verify_shader_mesa.py` è un test opzionale Linux con Python standard library e Mesa EGL installata; non è richiesto dall'app.

I nuovi percorsi sono sperimentali: non è stato compilato l'APK in questo ambiente. Per il prossimo confronto su telefono usare prima Notte, 12 MP, 8 frame, Ibrido, 2 GiB cache, GPU/SR/multifrequenza disattivate; poi ripetere la stessa scena attivando solo GPU. HDR e SR vanno provati separatamente. Non confrontare la durata con export benchmark attivo con quella di scatti senza export.
