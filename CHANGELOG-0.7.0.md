# NightStack 0.7.0 — Hybrid Out-of-Core Fusion

- Camera1 esclusiva; Java 17 e API native Android, zero nuove dipendenze runtime.
- Nuovo percorso CPU su cache privata, con JPEG regionali, registrazione globale e locale comune, fusione a tessere con halo 64 px, raster ARGB temporaneo e codifica JPEG baseline 4:4:4 a 8 righe.
- Motori Automatico (RAM se possibile, altrimenti cache), RAM, Ibrido e Disco (tessere più piccole). Budget cache 512 MiB–8 GiB; diagnostica di heap, spazio e motore. Selezione manuale a risoluzione nativa, senza riduzione silenziosa. Auto privilegia fino a 12 MP.
- Correzione HDR su guida globale; filtri spaziali applicati con margini sovrapposti. GPU e SR rimangono nel percorso RAM. Il percorso cache non è pixel-identico al motore RAM.
- Pulizia temporanei a fine operazione, annullamento, errore e al primo avvio del processo dopo una chiusura anomala.
- Confronto zoom sincronizzato 0.6 mantenuto. Workflow e EXIF aggiornati; versionCode 8.
- Test JVM, incluso burst procedurale di 8 immagini 4000×3000 con heap massimo di 128 MiB, superati. Android SDK e telefono non disponibili: APK e decoder regionali, EXIF, UI, prestazioni reali e compatibilità driver non verificati.

## Limiti noti
Il budget è prudenziale e non misura le allocazioni native del driver. L'encoder proprietario 4:4:4 è sperimentale e non usa la scala qualità Android 96. La cache può rallentare significativamente la fusione, in particolare ad alta risoluzione o con molti fotogrammi. Il supporto 24/48 MP e oltre non è collaudato. La modalità Disco richiede comunque RAM per singole regioni, JPEG di acquisizione e decodifica. Non è una memoria virtuale senza limiti.

Versioni precedenti: [0.6.0](CHANGELOG-0.6.0.md), [0.5.0](CHANGELOG-0.5.0.md), [0.4.0](CHANGELOG-0.4.0.md).
