# NightStack 0.6.0 — Resolution & Comparison

- Selettore risoluzione JPEG Camera1, automatica o manuale, con dimensioni reali e stima memoria; scelta persistente. Nessun downsampling nascosto in modalità manuale; controllo del JPEG effettivo e della dimensione negoziata dal driver.
- Comparazione a schermo intero, pinch, pan sincronizzato, doppio tocco, +/−, 100% e Adatta; slider originale/elaborata indipendente dallo zoom.
- Decodifica asincrona delle regioni JPEG visibili, con anteprima leggera e orientamento EXIF 1–8; fallback all’anteprima dichiarato in caso di errore. Limite di 2 MP per regione decodificata e per foto, con sottocampionamento adattivo.
- Conservazione JPEG originale predefinita per nuove installazioni, senza sovrascrivere preferenze salvate.
- Test JVM aggiunti per politica risoluzione, orientamento, pan e zoom. Gli algoritmi fotografici 0.5.0 non sono stati modificati.
- Camera1 esclusiva, zero librerie esterne. Compilazione APK, driver e UI Android da verificare su dispositivo.

Per le modifiche precedenti: CHANGELOG-0.5.0.md.
