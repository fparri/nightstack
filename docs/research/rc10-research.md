# RC10 — ricerca e decisioni (2026-12-07)

Fonti esterne consultate per le scelte, oltre agli audit comparativi già inclusi:

- [Android CaptureRequest](https://developer.android.com/reference/android/hardware/camera2/CaptureRequest): modalità OIS/EIS e statistiche OIS; controllare disponibilità e combinazioni, non dedurre la compensazione dal solo comando.
- [Android CaptureResult](https://developer.android.com/reference/android/hardware/camera2/CaptureResult) e [OisSample](https://developer.android.com/reference/android/hardware/camera2/params/OisSample): timestamp e spostamenti ottici, diagnostica prima di utilizzarli nel modello di movimento.
- [CameraCaptureSession](https://developer.android.com/reference/android/hardware/camera2/CameraCaptureSession): abortCaptures può scartare richieste anche in corso. Terminazione volontaria sperimentale tra gruppi completi, non abort per salvare.
- [TextureView](https://developer.android.com/reference/android/view/TextureView): getBitmap con bitmap riusato; aggiornamento texture per evitare campioni duplicati. Non certifica movimento soggetto/telefono.
- [Trace](https://developer.android.com/reference/android/os/Trace) e [Perfetto](https://perfetto.dev/docs/): strumentazione standard senza librerie runtime; misure su ARM ancora necessarie.
- [Burst photography for high dynamic range and low-light imaging on mobile cameras](https://research.google/pubs/burst-photography-for-high-dynamic-range-and-low-light-imaging-on-mobile-cameras/): fusione robusta e rumore su RAW. [HDR+ algorithm, IPOL](https://www.ipol.im/pub/art/2021/336/): analisi indipendente della fusione; non copiare implementazioni o assumere validità su YUV non lineari.
- [Handheld mobile photography in very low light](https://research.google/pubs/handheld-mobile-photography-in-very-low-light/): decisione congiunta esposizione/moto; RC10 migliora freschezza proxy ma non replica Night Sight.
- [Android accessibility](https://developer.android.com/guide/topics/ui/accessibility/apps): target touch, semantica, font, feedback; test TalkBack ancora aperti.

Decisioni: default conservativi, OIS esplicito e telemetria opt-in; whitelist vendor sola lettura; nessuna dipendenza runtime, nessun accesso privilegiato. Gli audit APK sono evidenze statiche, non prova del supporto HAL. La misura Laplaciano è soltanto diagnostica. La miniatura è un riferimento provvisorio, non la fusione; coda di nuovi scatti, Wiener, nuovi algoritmi HDR/Notte/Ritratto, unificazione warp/accumulo e compensazione OIS nel modello restano aperti. Gli strumenti comparativi confrontano report e riferimenti, non qualità dei pixel o esecuzione effettiva. Nessun APK proprietario o codice estratto distribuito.
