# Gate di pubblicazione 1.0.0 stabile
Stato di questa consegna: **1.0.0-rc2**. Le verifiche desktop non certificano la HAL del dispositivo.

| Gate | Criterio | Stato |
|---|---|---|
| JVM/JNI | Suite `NIGHTSTACK_NATIVE_TEST=1 bash tests/run.sh` senza errori | PASS desktop |
| Replay | 8 YUV 12 MP, stessa immagine della RC1, heap 128 MiB | PASS desktop |
| Android build | assembleRelease + lintRelease + firma e zipalign verificati | Da eseguire su GitHub Actions |
| Acquisizione | Auto, Notte, HDR, Ritratto, Dettaglio, Anti-rumore: JPEG aperti in galleria e report coerenti | Da collaudare |
| Anteprima e lifecycle | Frontale/posteriore, orientamento, zoom, tap, pausa/ripresa, scatti consecutivi, annullamento | Da collaudare |
| AF | Fuoco computazionale Notte in scena scura e controllo movimento | Da collaudare |
| HDR | Scena finestra, bracket misurato e fallback senza dichiarare recupero inesistente | Da collaudare |
| Ritratto | Persona singola, sfondo distante, capelli, occhiali, più soggetti; intensità 0 e 55 | Da collaudare |
| Prestazioni | Tempi sul Samsung, 8/12 frame, termica, memoria, recupero cache | Da collaudare |
| Salvataggio | Originale opzionale, ZIP standard/completo, checksum, cache scarsa, nessun file orfano | Da collaudare |

Se un gate fallisce, conservare report e correggere il difetto. Solo dopo esito positivo di tutti i gate si può pubblicare la 1.0.0 stabile con nuovo versionCode (almeno 27). Non è necessario introdurre funzioni ulteriori per il solo numero di versione.

RC1: i sei benchmark sul Samsung hanno confermato acquisizione e salvataggio; qualità Ritratto/AF, geometria frontale e tempi non erano sufficienti. Ripetere i test mirati sulla RC2, non considerare il risultato RC1 un pass della RC2.
