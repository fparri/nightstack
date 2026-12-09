# Collaudo UI / Camera2 — 1.0.0-rc12-b

RC12-B: HDR finestra e scena uniforme, 12 MP, 6 frame, valori default/manuali distinti, HDR 0/65/100. Controllare no clipping non giustificato, dettagli finestra, ombre, aloni, ghosting e saturazione. A33: fallback esplicito, inventario AE/FPS, prova EV manuale via controllo esistente (nessuna promessa di bracket). Controllare label HDR, TalkBack sui valori slider, font grande e layout RC11.2; nessuna schermata nuova.

- Prima apertura con permessi, anteprima orientata correttamente, rotazione, sospensione e ritorno, scatti consecutivi, annullamento.
- Auto / Notte / HDR dalla barra; Altro → Dettaglio / Anti-rumore / Ritratto. Nessuna etichetta parziale; Altro evidenziato nelle tre modalità secondarie. Apertura impostazioni e salvataggio preferenze. Icone, aree touch, lettura stato e progressi.
- Sensore posteriore ed entrambi gli ID frontali (1, 2 sul Samsung), selezione risoluzioni YUV, zoom e EV, tap-to-focus. Controllare corrispondenza crop/anteprima/finale. In caso di sessione incompatibile provare percorso Camera2 separato. Nessuna Camera1.
- Notte: 8 frame, Equilibrata, YUV 12 MP; confrontare Motore Notte Automatico / RGB alta precisione. Controllare AF e dati gyro.
- HDR: scena con finestra e ombre, metadati relativi EV, report del bracketing oppure fallback automatico.
- Ritratto: soggetto singolo, prima tap-to-focus, poi automatico; intensità 55 e 0. Controllare capelli, contorni, altri soggetti, artefatti. Non è segmentazione semantica.
- Dettaglio e Anti-rumore: stessa scena con trame fini, prima SR OFF poi ON se sufficiente cache.
- Benchmark Standard; Completo per replay (tutte le parti con SHA256SUMS). Controllare galleria e confronto, spazio e pulizia dopo annullamento.

RC11.2: G14 verticale, font predefinito e ingrandito, verificare mirino a tutta larghezza se l’altezza lo consente, assenza del pannello vuoto a metà schermo, modalità interamente visibili, shutter ancorato, tap-to-focus allineato al mirino; provare anche rotazione, stato occupato, scroll verticale e Termina e salva.

Checklist da eseguire sul dispositivo; nessuna casella dichiarata collaudata su Android.

- Auto: luce uniforme senza clipping per Fast Auto; scena con sole localizzato per Auto HDR. Confrontare tempi con benchmark Leggero e Standard, senza cambiare scena/risoluzione.

- RC4: verificare `focusProbes` (durata, timeout, posizioni, selezione/conferma) in luce scarsa, stabile e a mano libera. Confrontare con RC3 stessa scena: scan 7 s + riserva 1,5 s, solo attese software; osservare durata complessiva, eventuale perdita di candidati e nitidezza.
- Replay RC4: mantenere i nomi delle parti originali; verificare checksum, rifiuto di parti duplicate e policy HDR Java/nativa; non cancellare originali.

## RC5 — hardware e laboratorio
- Informazioni fotocamera: Rileva e copia inventario; verificare tutti gli ID, presenza/assenza Extensions e Maximum Resolution, ritorno alla schermata normale.
- In Dettaglio, selezionare una risoluzione Maximum Resolution solo se visibile; impostare 1×, 4 frame e cache sufficiente; se driver rifiuta, messaggio e ritorno ad Auto per il prossimo scatto. Nessun cambio automatico di risoluzione mentre si fotografa.
- Verificare progressione da frame associati e successiva progressione fusione; annullamento durante acquisizione e salvataggio.
- Confrontare ciascun esperimento con tutti gli altri disattivati; Ripristina riporta al default (lista max visibile, altri OFF, ISP HQ). Salvare benchmark Standard/Completo e JPG reali.

## RC6 — prove di precisione

- Impostazioni → Laboratorio: reset mantiene HQ, nitidezza ISP OFF, conserva blocco AF del driver OFF, riuso AF continuo OFF. Preferenze RC5 restano compatibili.
- Prova A baseline: Altro → Dettaglio, 12 MP, 4 frame, 1×, SR OFF, HQ, nitidezza ISP OFF, benchmark Standard. Prova B identica ma conserva blocco AF del driver ON. Attendere assestamento senza cambiare distanza; verificare report e qualità, anche quando si ritorna alla procedura precedente.
- Prova C: conserva blocco AF OFF, MINIMAL, edge OFF. Prova D: HQ, edge FAST. Isolare i controlli; usare stessa scena e illuminazione. Provare anche scatti consecutivi/annullamento.
- Inviare report con `vendorRequestDefaults` (High Quality YUV/remosaic) e valori `vendor.com.mediatek.*`, anche se null o assenti. Non tentare valori vendor non documentati.

## RC7 — Camera Self-Test
- Prima inquadrare una scritta al centro e appoggiare il telefono; Impostazioni → Informazioni fotocamera → Camera Self-Test → Avvia e salva ZIP.
- Verificare progressione, numero di coppie, risoluzione (o fallback), report e ritagli PNG, condivisione volontaria. Comparare baseline iniziale/finale, modo ISP effettivo, esposizione e fuoco; non interpretare proxy come dettaglio ottico assoluto.
- Provare Chiudi / annulla durante acquisizione, pausa/ripresa, sensore frontale fixed-focus, rifiuto sessione; verificare ripristino preview, nessun file pending/orfano, preferenze immutate.

## RC8 — AF, ISP, movimento
- Dettaglio 12 MP, 4 frame, SR OFF, blocca fuoco ON, preferisci driver ON, riuso continuo OFF. HQ edge OFF, poi Adattiva (unica variazione). Ripetere vicino/lontano e luce stabile; benchmark Standard, Completo per replay.
- Self-Test: controllare `af_auto_recovered` dopo manuale, `focusRecovery`, comparabilità e ripristino preview.
- Notte: opzione mosso OFF/ON, scena statica/movimento, cap e frame manuali. Verificare preferenze salvate, reset, frontali, lifecycle e termica.

## RC9 — UI professionale, texture, SR, motion
- Titoli accessibili TalkBack, etichette delle opzioni, testo ingrandito, contrasto, touch target almeno 48dp ove applicabile, nessun clipping con inset e orientamento. Verificare su dispositivo, non dichiarare conformità dal sorgente.
- Dettaglio 4 frame HQ/Adattiva SR OFF, benchmark Completo per replay; banda multifrequenza OFF inizialmente. Test separato bande ON, non modificare altre impostazioni.
- SR Automatica 8 frame luce buona, diagnostica `srPilotSupport15`, `srPilotSupport125`, `srPilotSelectedQuarter`, JPEG/fallback.
- Notte motion opt-in: soggetto piccolo in movimento, scena statica e salto luminosità; `previewMotionFraction`, `previewMotionLocalFraction`, `motionCeilingMs`, metadati reali. Conteggi manuali invariati.

## RC10
- Laboratorio: espansione sezioni, ripristino esperimenti, preferenze precedenti conservate, font grandi/TalkBack.
- OIS A33: driver/ON/OFF, telemetria separata; verificare richiesto/reale, assenza tag e fallback.
- Miniatura provvisoria: ON/OFF, rotazione, annullamento, pausa, risultato finale e assenza salvataggio provvisorio.
- Notte 8/12 frame: Termina e salva dopo gruppo valido, richiesta troppo precoce, annullamento distinto, nessuna perdita cache, fallback; confrontare raffica normale.
- Tutto da verificare fisicamente sui tre telefoni.

## Gate RC11
- G14: Auto e Self-Test devono proporre 4080×3072 quando dichiarato e entro budget; fallback Self-Test 8,4/2,1 MP documentato. Provare dimensione manuale, cache 512 MiB/1 GiB e risoluzioni piccole. Non forzare 50 MP.
- G14/A32/A33: verificare screenshot schermo intero, scatto fisso, Altro sempre raggiungibile orizzontalmente, scroll verticale in finestre compatte, preview non deformata, tap-to-focus allineato, font 100/130/200%, TalkBack, inset e cambio camera.
- Self-Test OEM opzionale: appoggiare telefono, scena statica, luce stabile; verificare ZIP originale, dimensione JPEG, standard/scene HDR, AUTOMATIC/HDR Extension dove dichiarati, errori e ritorno all'anteprima anche su rifiuto/annullamento. Nessuna promessa di AE/AF stabili nelle sessioni senza preview; confronto qualità separato.
- Manual AE: leggere richiesta/risultato/aeMode e manualExposureMatches; controllare luminosità e ripetere su G14. Sonda ≤100 ms, non dimostra l'intero intervallo esposizione dichiarato.
- Notte YUV coerente: 8 frame, stesso input Completo, spatial OFF, spatial ON/Bilaterale, Haar e Piramide a parità di rumore e sharp. Confrontare colore, macchie, dettagli, transizioni tile, texture cromatiche deboli, clipping, tempi e memoria. `chromaMethod=0/1/2`, richiesto diverso da effettivo nel fallback. In intensità rumore 0 bypass; in RGB non applicato. Rilevare gyroVectorCoverage e integrale in assi dispositivo senza usarlo per warp.

RC12-A: ripetere Notte G14/A32/A33, stessa scena e app stock; registrare manualRequestGate, edgeRequestGate, stableAtCapture, focusProbes, AF state e diottrie; verificare anche una scena lontana e uno scatto a mano libera. Self-Test con opzione OEM/AE: confrontare manualAeSettling e manualAeProbe.
