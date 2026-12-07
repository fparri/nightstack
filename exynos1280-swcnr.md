# NightStack — Audit Exynos 1280: CNR, wavelet e giroscopio

## Provenienza e perimetro
Archivio utente `proprietary_vendor_samsung_s5e8825-common-lineage-23.0.zip` (38.870.342 byte, 91.192.918 byte non compressi; 135 file, 18 directory, 85 file con magic ELF). CRC ZIP di tutti i file: OK. SHA-256 archivio `9b2d88ebefe11efe1666160972994b3e65c3a2083018b43078b4433080124a3f`. È un insieme di blob comuni per LineageOS, non un dump completo del firmware A33; il branch non prova versione Android di origine né corrispondenza con il telefono. Analisi statica con readelf, strings, llvm-objdump -d --demangle, c++filt; non eseguito alcun binario. Indirizzi seguenti virtuali ELF, non offset del file.

## Componenti effettivamente presenti
| File (proprietary/vendor/lib64/) | Byte | SHA-256 |
|---|---:|---|
| libswcnr.so | 205648 | f345819b768cf0e36b7e8a20d3ff7f4a8f092c3f1367e540b56ffe9077dd5cde |
| libexynoscamera_cnr_plugin.so | 23800 | 4355f03bd9e5b0d03ff42f7933a1b2bb9319cdb70107ebd4998a2a2b4ba514b7 |
| libexynoscamera_plugin.so | 15304 | 1b60a7439666b9a50ba154bf9dd98aa7a9c114264247c9fc4b9214c7d4d30b7a |
| libsensorlistener.so | 72385 | 9b7d3a0e445fc9563b0b4da57a2d6850b67fc6b900897b8e28b4b75fb36b4f93 |
| libuniplugin.so | 16888 | 5ce092ec1a00a92bed2fc9676c55629c3dc33940b90a4f012c6d6fffc3a4dbd4 |
| libuniapi.so | 15056 | 206b2e1c0a6006e3de90967e6edd1c2413a15ff15433dff855981c6d0263189d |

Il nome libSamsungPostProcessConvertor.so è un falso positivo per la fotografia: importa SoundAliveResampler (audio). I due file OD_*.nnc non sono classificati come motori fotografici senza ulteriori evidenze.

## Evidenze CNR verificabili
libexynoscamera_cnr_plugin.so dipende da libswcnr.so e libexynoscamera_plugin.so, oltre a libexynosutils.so (non presente nello ZIP). SWCNR::init (0x3628), execute (0x35c8), deinit (0x3c88) chiamano rispettivamente sw_cnr_init, sw_cnr_run, sw_cnr_deinit. Il motore è dunque presente, non solo il wrapper. libswcnr.so esporta 249 voci simboliche FUNC definite (non necessariamente 249 funzioni uniche). Dipende da librerie C/C++/Android di base. Non si dimostra utilizzabilità da app terze.

| Indirizzo in libswcnr.so | Evidenza da istruzioni ARM64 e chiamate |
|---|---|
| 0xeff0 sw_cnr_run | update_tuning_parameter, pthread_create/join; stringa diagnostica di skip per noiseIndex sotto enableNoiseIndex. |
| 0xee20 sw_cnr_run_thread | ramo MFD_UV; altro percorso deinterleave, box_filter, sw_cnr_yuv, interleave; non assumere tutti eseguiti insieme. |
| 0xe038 sw_cnr_yuv | bilateral_filter, upsample_y, upsample_uv420/422, ThreadPool::addWork/wait. |
| 0xe810 sw_cnr_interleave | restore_interleave_yuv420/422 e thread pool. |
| 0x1c548 MFD_UV | ChromaPostProcess::setup, chromaPostProcess, deallocate. Non confondere MFD_UV con prova di fusione multi-frame. |
| 0x1f6b0 chromaPostProcess | Sym4Transform::setup, Denoise::setup, thread pool, BorderHandler::runPad, Denoise::applySaturation. |
| 0x1f140 denoiseSpatial | Sym4Transform::forwardWtRun, Denoise::denoiseChroma1And2HaarRun, Sym4Transform::inverseWtDifferentSband0Run. |
| 0x203d0 haarL2Denoise | forwardUnHaarRun, sette chiamate statiche shrinkage1, inverseUnHaarRunAllSubbands, alloc/free. |
| 0x1fd70 shrinkage1 | aritmetica FP16 scalare e SIMD a 8 lane, fmul/fdiv/fadd/fmin. Non ricostruita la formula completa. |
| 0xfaf8 get_tuning_parameter | GetCurrentSensorInfo, LoadJson, getTuningVersions, decodeJson, ReleaseJson. |
| 0x10258 update_tuning_parameter | get_indices. |

Stringhe: `/vendor/firmware`, `%s/swcnr_%s.json`, `noiseIndex_values`, `enableNoiseIndex`, `denoiseThrChroma0Table` ... `denoiseThrChroma4Table`, `radialModeTable`, `CSatParam1Table`, `CSatParam2Table`, `CSatThr1Table`, `CSatThr2Table`. Non sono presenti file swcnr_*.json nello ZIP. Il significato numerico di noiseIndex e i parametri reali di tuning non sono ricostruiti; non equipararlo a ISO.

## Giroscopio
libsensorlistener.so: setGyroHistoryData (0x6410), setGyroHistoryDataHighFreq (0x6498), getGyroHistoryData (0x6520), getGyroHistoryDataHighFreq (0x65d8). I setter conservano tre float e timestamp, protezione mutex e contatore circolare a 20 posizioni separato per ciascun percorso. Non dedurre frequenza in Hz. Getter ordinario converte il timestamp con moltiplicazione e shift (unità da verificare), quello high freq è un percorso distinto. Le API private non vanno chiamate da NightStack. RC10 GyroWindow conserva già 8192 campioni di modulo velocità angolare con timestamp e verifica di copertura; Camera2Burst condiziona l'uso alla base temporale REALTIME. Un futuro storico vettoriale 3 assi può aiutare diagnostica e stima di rotazione, ma richiede calibrazione assi, orientamento, rolling shutter e OIS; non sostituire arbitrariamente l'attuale metrica.

## Loader proprietario
libuniplugin.so get_plugin_handle (0x2188) chiama dlopen/dlsym/dlclose; __uni_plugin_link (0x28e8) chiama get_plugin_handle. Stringhe di interfaccia: lib_supernight_interface.so, libmfhdr_interface.so, libllhdr_interface.so, libai_denoiser_interface.so, libdeblur_interface.so, liblivefocus_capture_interface.so, libfocuspeaking_interface.so, libjpegQtable_interface.so. Tutte assenti in questo archivio. I nomi non dimostrano che siano presenti o utilizzati sul singolo A33. Non è stato trovato un provider/Camera HAL completa né evidenza di sblocco RAW/48 MP o allowlist applicativa.

## Confronto RC10 e proposta autonoma
Verificati AdaptiveYuvDevelop.java, NightDevelop.java, FrequencyDevelop.java, NoiseMap.java, GyroWindow.java, Camera2Burst.java nello ZIP RC10. AdaptiveYuvDevelop filtra la luma su due scale e le crominanze 4:2:0 con filtro bilaterale con guida congiunta Y/U/V e sigma locale; NightDevelop ha pulizia cromatica edge-aware; NoiseMap usa MAD direzionale. Il contributo nuovo da studiare è la pulizia spaziale del rumore cromatico a più bande, non aggiungere un duplicato del denoise esistente. Prototipo indipendente Haar 2 livelli solo U/V, confronto con baseline e bilateral; estendere a Sym4 solo con vantaggi misurati. Stimare il residuo cromatico per banda dai dati effettivi, non copiare tuning proprietario. Proteggere contorni isoluminanti e colori saturi; nessun filtro luma aggiuntivo per questo esperimento. Buffer/tiling limitati, FP32 iniziale; FP16 opzionale solo con capacità CPU e parità numerica verificate, fallback generico. Conservare default attuali sino a collaudo.

Test proposti: piatti neutri, gradiente, bordo solo cromatico a luma costante, texture colorate sottili, scene notturne reali, incarnati; metriche sigma U/V e rumore a bassa frequenza, errore cromatico su riferimento noto, perdita di contrasto cromatico, PSNR sintetico, tempi, memoria e stabilità sui tre telefoni. Replay con raffiche AF corretto e ISP verificato. Nessun beneficio misurato in questo audit.

## Fonti pubbliche di confronto (indipendenti dal binario)
- Sendur, Selesnick, Bivariate shrinkage functions for wavelet-based denoising exploiting interscale dependency (2002), https://doi.org/10.1109/TSP.2002.804091 : motivazione scientifica per stimatori che considerano scale correlate, non identificazione della formula Samsung.
- Arm ACLE https://arm-software.github.io/acle/main/acle.html : feature macro FP16 vector arithmetic; il supporto di compilazione non basta a garantire supporto runtime.
- Android CameraMetadata https://developer.android.com/reference/android/hardware/camera2/CameraMetadata : timestamp REALTIME/UNKNOWN e comparabilità con altri sensori.

## Materiale successivo
Repository specifico proprietary_vendor_samsung_a33x, repository A32 vendor_samsung_a32x, firmware Moto G14 cancun. Se serve un firmware A33 completo, preferire versione/modello effettivi e cercare vendor/odm e system/product/system_ext per swcnr_*.json, HAL e motori mancanti. Non richiedere estrazione ADB selettiva (utente non può farla). Nessuna modifica al sorgente RC10, nessun codice proprietario incluso nel progetto. Questo audit è separato e pronto per integrazione futura in docs/research.
