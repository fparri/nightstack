# UI: checklist di collaudo 0.14.0

Ispirata ai criteri Android/Material 3, con sole Views native (nessuna libreria Material). Non costituisce certificazione di conformità.

- [ ] Telefono verticale, finestra stretta, display cutout; nessun comando sotto le barre di sistema.
- [ ] Tablet/finestre larghe: anteprima e pannello affiancati; nessuna deformazione della preview.
- [ ] Font di sistema 1.0, 1.3, 2.0: testi leggibili, possibilità di scorrere modalità/impostazioni, otturatore raggiungibile.
- [ ] Touch target dei comandi principali >=48 dp, stato selezionato evidente, feedback aptico.
- [ ] TalkBack: nomi accessibili di risoluzione, scatto, modalità, schede, contatori, avanzamento; nessuna perdita di focus.
- [ ] Foto/Motore/Test: cambiare tab non perde le modifiche, Annulla non salva, Ripristina riporta i valori di default, Salva li applica.
- [ ] Risoluzione manuale 12 MP resta invariata in foto; compare con zoom e pan sincronizzati.
- [ ] Durante scatto: avanzamento frame; durante fusione cache: percentuale 0–100; durante preparazione: stato indeterminato. Annullamento e background non lasciano file temporanei della sessione.
- [ ] Prova contrasto e navigazione D-pad/tastiera. Confronto con zoom e orientamenti EXIF.

- [ ] Pro: ISO only when advertised; inspect actual EXIF, EV and focus readback, digital zoom and camera selection.
- [ ] Grid, histogram, zebra, peaking and gravity level aligned with preview in all orientations; pause during capture.
- [ ] Confirm SR and spatial denoise controls are disabled in incompatible modes.

Riferimenti ufficiali: https://developer.android.com/design/ui/mobile/guides/layout-and-content/edge-to-edge ; https://developer.android.com/develop/adaptive-apps/quality-guidelines/adaptive-app-quality/tier-2 ; https://developer.android.com/design/ui/mobile/guides/layout-and-content/grids-and-units .

- Aprire Pro: nessun oscuramento, chiusura con icona/back/tocco esterno, scorrimento con font grandi.
- Fuoco, EV e scena: verificare applicazione immediata e rifiuto del driver; griglia/istogramma/peaking/zebra/livella visibili mentre Pro è aperto.
- Rapida NV21: verificare risoluzione dichiarata, orientamento, annullamento, ritorno JPEG; non disponibile in HDR/SR.
- Fattori SR: 1,25×, 1,5×, 2×, auto; verificare motivo fallback e dimensioni finali.

## 0.14.0
- Toccare MP e verificare Foto (JPEG) / Rapida (NV21), valori effettivi e blocco scatto se il driver rifiuta formato/dimensioni.
- Controllare ritorno alla Foto in HDR/SR; Test -> conversione NV21 Auto/Full/Limited.
- Impostazioni a schermo intero: quattro schede, Salva/Ripristina/Chiudi, font grandi e ritorno alla fotocamera.
- Analisi ultimo scatto: tempi reali e condivisione ZIP; caratteristiche fotocamera dopo apertura riuscita.
