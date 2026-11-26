# NightStack

**Fotografia computazionale per Android. Più scatti, una sola fotografia.**

Versione 0.3.0 · Android 10+ · Elaborazione offline

NightStack è una fotocamera alternativa per Android, progettata per migliorare le fotografie attraverso la combinazione di più scatti della stessa scena. È particolarmente indicata per gli ambienti poco illuminati, le scene ad alto contrasto e le fotografie in cui si desiderano maggiore dettaglio o minore rumore digitale.

Non è legata a un marchio o a un modello di smartphone: può essere utilizzata su dispositivi compatibili, con sistema originale o custom ROM, anche senza supporto avanzato alle Camera2 API. Tutta l'elaborazione avviene direttamente sul dispositivo, senza connessione a Internet e senza necessità di root.

> NightStack è attualmente in versione sperimentale. La qualità delle immagini e la disponibilità di alcune funzioni dipendono dalle capacità della fotocamera del dispositivo.

## Download e installazione

**[Scarica NightStack da GitHub](https://github.com/fparri/nightstack/releases)**

Se l'APK non è ancora disponibile nella sezione Releases, è possibile scaricarlo dalla sezione [Actions](https://github.com/fparri/nightstack/actions), accedendo a GitHub e aprendo l'ultima compilazione completata con successo. Nella sezione Artifacts, selezionare l'archivio `NightStack-0.3.0-release-signed` ed estrarre il file `NightStack-0.3.0-release.apk`.

1. Scarica il file APK release firmato.
2. Aprilo sullo smartphone Android.
3. Se richiesto, autorizza l'installazione di app da questa fonte nelle impostazioni di Android.
4. Installa NightStack e concedi il permesso di utilizzare la fotocamera.

Se hai già installato una precedente versione firmata con una chiave diversa (ad esempio una versione debug), potrebbe essere necessario disinstallarla prima di procedere. Salva prima le fotografie e tieni presente che le impostazioni dell'app verranno eliminate.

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
4. Se necessario, tocca l'anteprima per mettere a fuoco al centro.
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
| Filtro anti-rumore | Riduce il rumore residuo nella modalità Anti-rumore. | 50% |
| Intensità HDR | Regola l'intensità dell'elaborazione HDR. | 65% |
| Correzione movimento | Regola quanto selettivamente vengono combinati i fotogrammi in presenza di differenze tra gli scatti. | 70% |

Sono inoltre disponibili le seguenti opzioni:

- **Mantieni autofocus durante la sequenza** – aiuta a mantenere coerente la messa a fuoco, quando supportato.
- **Blocca bilanciamento del bianco** – limita le variazioni cromatiche tra i fotogrammi, quando supportato.
- **Scegli lo scatto migliore e scarta i mossi** – privilegia i fotogrammi più nitidi.
- **Compensa piccole rotazioni** – aiuta a correggere piccoli movimenti del telefono durante l'acquisizione.
- **Conserva il JPEG originale di riferimento** – salva anche il fotogramma di riferimento prima dell'elaborazione NightStack.
- **Super-risoluzione 2× (Dettaglio, sperimentale)** – tenta di ricostruire dettagli utilizzando i piccoli spostamenti tra gli scatti.

Le prime quattro opzioni sono attive per impostazione predefinita; le ultime due sono disattivate. Premi **Salva** per applicare le modifiche. Per tornare ai valori iniziali, premi **Ripristina** e poi **Salva**.

### Super-risoluzione sperimentale

La super-risoluzione è disponibile nella modalità Dettaglio sui dispositivi con memoria sufficiente. Utilizza fotogrammi con piccoli spostamenti reciproci per tentare di ricostruire un'immagine a risoluzione superiore. Se non ci sono abbastanza informazioni, l'app torna alla fusione ordinaria.

Questa funzione lavora attualmente con immagini sorgente di circa 1 megapixel e può produrre immagini fino a circa 4 megapixel. Non garantisce risultati migliori della normale modalità Dettaglio, che può utilizzare una risoluzione più elevata. Per l'uso quotidiano è consigliabile lasciarla disattivata.

## Dove vengono salvate le fotografie?

Le immagini sono salvate in formato JPEG nella cartella:

`Pictures/NightStack`

Sono accessibili dalla galleria fotografica o dal gestore file dello smartphone. Il JPEG elaborato viene salvato con qualità 96/100.

Per confrontare il risultato con la fotografia di partenza, attiva **Conserva il JPEG originale di riferimento** prima dello scatto. NightStack salverà due immagini, quella elaborata e quella originale (riconoscibile dal nome `NightStack_ORIGINAL_...jpg`). Il pulsante **Ultima foto** permette di scegliere quale visualizzare.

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
- La risoluzione dipende dalla fotocamera e dalla memoria disponibile. L'elaborazione ordinaria arriva indicativamente fino a 6 MP, mentre Dettaglio può arrivare fino a 10 MP.
- L'HDR con esposizioni differenziate dipende dal supporto del dispositivo. Se le esposizioni non sono effettivamente distinte, il risultato può essere una fusione a esposizione singola; controlla il messaggio mostrato dopo il salvataggio.
- Non tutte le fotocamere o lenti dello smartphone sono necessariamente accessibili. La versione attuale utilizza la fotocamera posteriore.
- Le immagini sono JPEG SDR. HDR+ è il nome della modalità di NightStack, non la tecnologia proprietaria Google HDR+ né il formato Ultra HDR.

## Privacy

NightStack funziona completamente offline. Non richiede registrazione o account, non richiede il permesso di accesso a Internet e non invia fotografie a servizi esterni. Gli scatti vengono elaborati localmente e salvati sul dispositivo. Il permesso della fotocamera è necessario per acquisire le immagini.

## Assistenza e segnalazioni

In caso di problemi con la fotocamera, verifica che il permesso sia stato concesso e che altre applicazioni non la stiano utilizzando. Puoi aprire il pulsante **?** per consultare le informazioni della fotocamera e tentare di riavviarla.

Per segnalare un problema o proporre un miglioramento, visita la sezione [Issues di GitHub](https://github.com/fparri/nightstack/issues). Indica, se possibile, modello del telefono, versione Android, ROM, modalità utilizzata e numero di fotogrammi. Allega fotografie di esempio soltanto se non contengono informazioni personali che non desideri condividere.

---

**NightStack 0.3.0** · Fotografia computazionale indipendente per Android.
