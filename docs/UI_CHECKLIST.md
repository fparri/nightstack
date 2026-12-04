# Collaudo UI / Camera2 — 1.0.0-rc3

- Prima apertura con permessi, anteprima orientata correttamente, rotazione, sospensione e ritorno, scatti consecutivi, annullamento.
- Auto / Notte / HDR / Ritratto dalla barra; Altro → Dettaglio / Anti-rumore. Apertura impostazioni e salvataggio preferenze. Icone, aree touch, lettura stato e progressi.
- Sensore posteriore ed entrambi gli ID frontali (1, 2 sul Samsung), selezione risoluzioni YUV, zoom e EV, tap-to-focus. Controllare corrispondenza crop/anteprima/finale. In caso di sessione incompatibile provare percorso Camera2 separato. Nessuna Camera1.
- Notte: 8 frame, Equilibrata, YUV 12 MP; confrontare Motore Notte Automatico / RGB alta precisione. Controllare AF e dati gyro.
- HDR: scena con finestra e ombre, metadati relativi EV, report del bracketing oppure fallback automatico.
- Ritratto: soggetto singolo, prima tap-to-focus, poi automatico; intensità 55 e 0. Controllare capelli, contorni, altri soggetti, artefatti. Non è segmentazione semantica.
- Dettaglio e Anti-rumore: stessa scena con trame fini, prima SR OFF poi ON se sufficiente cache.
- Benchmark Standard; Completo per replay (tutte le parti con SHA256SUMS). Controllare galleria e confronto, spazio e pulizia dopo annullamento.

Checklist da eseguire sul dispositivo; nessuna casella dichiarata collaudata su Android.

- Auto: luce uniforme senza clipping per Fast Auto; scena con sole localizzato per Auto HDR. Confrontare tempi con benchmark Leggero e Standard, senza cambiare scena/risoluzione.
