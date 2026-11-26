# NightStack

**Fotografia computazionale per Android. Più scatti, una sola fotografia.**

Versione 0.6.0 · Android 10+ · Elaborazione offline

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

Le opzioni di autofocus, AWB, selezione dei fotogrammi e rotazione sono attive per impostazione predefinita. Il salvataggio originale, SR e GPU sono disattivati. Premi **Salva** per applicare le modifiche. Per tornare ai valori iniziali, premi **Ripristina** e poi **Salva**.

### Super-risoluzione sperimentale

La super-risoluzione è disponibile nella modalità Dettaglio sui dispositivi con memoria sufficiente. Utilizza fotogrammi con piccoli spostamenti reciproci per tentare di ricostruire un'immagine a risoluzione superiore. Se non ci sono abbastanza informazioni, l'app torna alla fusione ordinaria.

Questa funzione usa un limite sorgente da 1 a 3 megapixel in base alla classe di memoria e al budget effettivo; può produrre fino a 12 megapixel se i campioni sono sufficienti. Non garantisce risultati migliori della normale modalità Dettaglio, che può utilizzare una risoluzione più elevata. Per l'uso quotidiano è consigliabile lasciarla disattivata.

## Dove vengono salvate le fotografie?

Le immagini sono salvate in formato JPEG nella cartella:

`Pictures/NightStack`

Sono accessibili dalla galleria fotografica o dal gestore file dello smartphone. Il JPEG elaborato viene salvato con qualità 96/100.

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
- La risoluzione dipende dalla fotocamera e dalla memoria disponibile. Un budget conservativo viene ricalcolato prima di ogni sequenza. L'elaborazione ordinaria arriva indicativamente fino a 6 MP, mentre Dettaglio può arrivare fino a 10 MP.
- L'HDR con esposizioni differenziate dipende dal supporto del dispositivo. Se le esposizioni non sono effettivamente distinte, il risultato può essere una fusione a esposizione singola; controlla il messaggio mostrato dopo il salvataggio.
- Non tutte le fotocamere o lenti dello smartphone sono necessariamente accessibili. La versione attuale utilizza la fotocamera posteriore.
- Le immagini sono JPEG SDR. HDR+ è il nome della modalità di NightStack, non la tecnologia proprietaria Google HDR+ né il formato Ultra HDR.

## Privacy

NightStack funziona completamente offline. Non richiede registrazione o account, non richiede il permesso di accesso a Internet e non invia fotografie a servizi esterni. Gli scatti vengono elaborati localmente e salvati sul dispositivo. Il permesso della fotocamera è necessario per acquisire le immagini.

## Assistenza e segnalazioni

In caso di problemi con la fotocamera, verifica che il permesso sia stato concesso e che altre applicazioni non la stiano utilizzando. Puoi aprire il pulsante **?** per consultare le informazioni della fotocamera e tentare di riavviarla.

Per segnalare un problema o proporre un miglioramento, visita la sezione [Issues di GitHub](https://github.com/fparri/nightstack/issues). Indica, se possibile, modello del telefono, versione Android, ROM, modalità utilizzata e numero di fotogrammi. Allega fotografie di esempio soltanto se non contengono informazioni personali che non desideri condividere.

---

**NightStack 0.6.0** · Fotografia computazionale indipendente per Android.

## Risoluzione e confronto (0.6.0)

- Tocca il pulsante MP nell’angolo superiore destro dell’anteprima: vengono elencate le dimensioni JPEG dichiarate da Camera1, con megapixel e larghezza × altezza.
- **Automatica** privilegia una dimensione nativa compatibile con il limite della modalità e con la memoria. Può ancora ridimensionare quando necessario.
- **Manuale** memorizza la dimensione scelta e verifica il budget prima dello scatto. Non riduce silenziosamente la risoluzione: se il driver non la accetta, la RAM non è sufficiente o il JPEG restituito ha dimensioni diverse, informa l’utente. Con SR attiva la scelta rappresenta la risoluzione sorgente, non quella finale; il limite SR rimane applicabile.
- L’elaborazione full-resolution non è garantita su ogni dispositivo: il motore CPU conserva un budget prudente di memoria. Il limite può cambiare con l’heap disponibile. Nessuna modifica agli algoritmi fotografici in questa versione.
- Confronta la stessa area al 100% e prova una scena statica in luce scarsa. Il JPEG originale è già elaborato dal driver, non è RAW; la fusione non deve necessariamente produrre una differenza visibile in luce buona.

## Motore 0.5.0

Vedi [CHANGELOG.md](CHANGELOG.md) per modifiche, limiti e piano di collaudo. Camera1 esclusiva, nessuna libreria esterna a runtime. Test JVM: `bash tests/run.sh` (Java 17). Per una prova su una propria foto JPEG: `bash tests/run.sh /percorso/foto.jpg`; viene aggiunto rumore simulato, non è un test di cattura.

### Sviluppo GPU opzionale
Nelle impostazioni avanzate, abilita Accelerazione GPU sviluppo (sperimentale). OpenGL ES 3 elabora denoise e nitidezza finale in tessere con margine; un controllo del driver e della memoria precede l'elaborazione. Se il backend segnala un errore, viene usato il filtro CPU. La fusione temporale resta CPU. GPU e CPU usano filtri simili, ma non identici; non è dimostrato che la GPU sia più veloce o qualitativamente equivalente. La modalità Naturale non applica il filtro.

### Interfaccia
Views Android native con stile ispirato a Material 3: controlli da almeno 48 dp, layout a due colonne per finestre ampie, impostazioni e pannello dei controlli scorrevoli, insets per barre di sistema, feedback aptico e indicazione visiva del fuoco. Icona adattiva con variante monocromatica. Nessuna dipendenza Material/Compose. Verificare su schermi reali, TalkBack, dimensioni carattere grandi e rotazione su tablet.
