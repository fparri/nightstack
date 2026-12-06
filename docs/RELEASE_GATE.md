# Gate di pubblicazione 1.0.0 stabile
Stato di questa consegna: **1.0.0-rc5**. Le verifiche desktop non certificano la HAL del dispositivo.

| Gate | Criterio | Stato |
|---|---|---|
| JVM/JNI | Suite `NIGHTSTACK_NATIVE_TEST=1 NIGHTSTACK_LARGE_TEST=night-large bash tests/run.sh` senza errori | PASS desktop |
| Replay | 8 YUV reali 12 MP, confronto con JPEG RC3, heap 128 MiB | Aperto RC5: benchmark reale assente; test sintetici separati |
| Android build | assembleRelease + lintRelease + firma e zipalign verificati | Da eseguire su GitHub Actions |
| Acquisizione | Auto, Notte, HDR, Ritratto, Dettaglio, Anti-rumore: JPEG aperti in galleria e report coerenti | Da collaudare |
| Anteprima e lifecycle | Frontale/posteriore, orientamento, zoom, tap, pausa/ripresa, scatti consecutivi, annullamento | Da collaudare |
| AF | Fuoco computazionale in scena scura e HDR/altre modalità compatibili; controllo movimento | Da collaudare |
| HDR | Scena finestra, bracket misurato e fallback senza dichiarare recupero inesistente | Da collaudare |
| Ritratto | Persona singola, sfondo distante, capelli, occhiali, più soggetti; intensità 0 e 55 | Da collaudare |
| Prestazioni | Tempi sul Samsung, 8/12 frame, termica, memoria, recupero cache | Da collaudare |
| Salvataggio | Originale opzionale, ZIP standard/completo, checksum, cache scarsa, nessun file orfano | Da collaudare |

Se un gate fallisce, conservare report e correggere il difetto. Solo dopo esito positivo di tutti i gate si può pubblicare la 1.0.0 stabile con nuovo versionCode (almeno 30). Non è necessario introdurre funzioni ulteriori per il solo numero di versione.

RC1: i sei benchmark sul Samsung hanno confermato acquisizione e salvataggio; qualità Ritratto/AF, geometria frontale e tempi non erano sufficienti. RC2: sei modalità provate, Fast Auto e Auto HDR funzionanti; bokeh asimmetrico, tempi elevati e AF da migliorare. RC3: PASS storico JVM/JNI e replay reale desktop, altri gate aperti. RC4: PASS desktop e replay sintetico, Android ancora aperto. RC5: i gate Android e replay reale rimangono aperti.

Gate integrativi RC5 (non equivalgono a una certificazione del dispositivo):
- Inventario per tutti gli ID, anche anteriori 1/2 se visibili, e confronto formato/modalità; verificare che i tag siano accessibili senza privilegi.
- Se disponibile, Maximum Resolution 48 MP in Dettaglio, zoom 1×, 4 frame, SR OFF, cache sufficiente; verificare JPEG, dimensioni effettive, sensorPixelMode e rientro ad Auto se HAL rifiuta. Misurare qualità reale rispetto a 12 MP e Samsung Camera.
- Esperimenti uno alla volta: riuso AF (scena statica/variata), anti-flicker (lampade e luce naturale, EV reali), volti (persona in Notte), ISP HQ/FAST/OFF, worker I/O (scatti consecutivi, annullamento, pausa, cache scarsa).
- Verificare termica, tempi di acquisizione e pack+write senza sommarli se sovrapposti.
