# NightStack — audit firmware A32 / MediaTek
Data: 7 dicembre 2026. Baseline NightStack: 1.0.0-rc10.
## Provenienza e perimetro
Archivio utente `vendor_samsung_a32x-master.zip`, 507481064 byte, 3025 elementi (2973 file), 1091004050 byte decompressi. CRC di tutti gli elementi verificato con ZipFile.testzip(): nessun errore. SHA-256 `a8260d5937d3ea4e9589057569a43bc64640976ded006f3a146faa198ab24990`. Commento ZIP: `13e4cd130e5b7939cf4e3911d2143a039aeeeea4` (indicazione di commit, non attestazione della provenienza del firmware). Repository dichiarato: https://github.com/Yenping0001/vendor_samsung_a32x . Versione effettiva del firmware sul telefono non verificata.
Selezione 46 ELF per rilevanza (44 AArch64, 2 ARM); inventario, hash e architettura per percorso in appendice. Analisi nm -D -C, readelf -d, strings -a, disassemblaggio ARM64 mirato con llvm-objdump. Due basenames provider/unihal esistono in entrambe le architetture: inventariati separatamente, non confrontati integralmente. Non eseguiti i binari, nessun accesso al telefono, nessuna modifica al codice RC10. Gli indirizzi sotto sono virtuali ELF, non offset del file. I simboli identificano funzioni, le chiamate dirette sono evidenza più forte; chiamate indirette e percorsi non esercitati restano indeterminati.

## Risultati
### 1. MFLL, MFNR e selezione del riferimento
`libmfllcore.so`: simboli definiti `MfllStrategy::queryStrategy` 0x9e03c, `MfllCore::doMotionEstimation` 0x3b79c, `doMotionCompensation` 0x3bc14, `doBlending` 0x3c0a4, `do_AllocWeighting` 0x46c30; distinti percorsi `MfllMfb::blend`, `mix`, `encodeRawToYuv` e buffer Golden/Base. Le stringhe diagnostiche distinguono conteggio di cattura e di fusione; riportano punteggi BSS per base/ref. Non è ricostruita la formula della fusione.
`lib_bsscore.so`: `BssCore::doBss` 0xd9ac invoca `doBssRestore` a 0xe0ec e `doBssExec` a 0xe114. In `doBssExec` (0x103b4): chiamate a `queryBssTuningIndex` 0x10ba4, `MTKBss::createInstance` 0x10c74, `updateAIShutterInfo` 0x11088, `appendBSSInput` 0x111a0 (firma con vettore MTKBSSFDInfo), `collectPostBSSExifData` 0x11a1c. Esistono anche `retrieveGmvInfo` e `calMotionVector`; stringa SharpScore. Evidenza di selezione strutturata con metadati, non dimostrazione di una formula specifica o del peso dei volti.
NightStack: distinguere riferimento nitido da frame accettati e contributo locale; proteggere AF RC9; valutare nitidezza per ROI e rumore, clipping, coerenza esposizione e moto. Non scartare automaticamente frame rumorosi ma utili. Benchmark con soggetti in movimento e testo fine.

### 2. MSNR e acceleratore MFB
`libmsnr.so`: `YuvMsnrCore::doMsnr` 0x26eb8 prepara vettori MSSConfig, buffer e metadati; esistono `allocateMssBuf`, `allocateMsfBuf`, `IMsnr::decideMsnrMode`. Dipendenza DT_NEEDED da `libmtkcam_mfb.so`. Stringa diagnostica: disattivazione MSNR se ISO non oltre soglia (soglia e condizioni esatte non ricostruite).
`libmtkcam_mfb.so`: `MsfDrvImp::enque` 0x1735c invoca ripetutamente `config_MSF_Buf`, poi `config_MSF_TPIPE` a 0x1aeec e `ioctl` a 0x1ce70. Presenza della stringa `/dev/camera-mfb`; simboli MSS/MSF e gestione interrupt. Forte evidenza di un percorso hardware gestito da driver, non prova del suo uso per ogni scatto Samsung né di accesso per applicazioni terze.
NightStack: non tentare accesso diretto al driver; confronto HQ/FAST/OFF attraverso Camera2 standard, in condizioni espositive equivalenti e con risultati confermati. Misurare benefici del denoise spaziale multiscala sul residuo DOPO la fusione, non applicare indistintamente più filtri. Un possibile candidato è Haar cromatico 4:2:0 (già emerso su Exynos), con gating locale e fallback. Il MSNR MediaTek non è dimostrato equivalente a wavelet o Wiener.

### 3. Giroscopio e warp
`libcamalgo.mfnr.so`: `AisGyroToMotionCore::GyroToMotionCoreMain` 0x1f2ac invoca `preprocess` 0x1f2bc, `calBaseGrid` 0x1f308/0x1f368, `ExportBMGrid` 0x1f370, `memoryShift` 0x1f40c. Simboli `grid_to_mv` 0x20cf4, `integrateAR` 0x20e90 (operazioni vettoriali FP64 osservate), `matProduct`. È un percorso geometrico di conversione gyro->griglia; non sono stati ricostruiti sistema di coordinate, unità o modello ottico.
`libcamalgo.warp.so`: `Warping` 0x9c24 usa OpenGL (glBufferData, glUniformMatrix3fv a 0x9f20); `SwWarping` 0xa2d8 invoca UtlI420toNV21 a 0xa834 e memcpy a 0xa844/0xa858. Coesistono percorsi CPU e GPU. Non ne conosciamo i tempi né la qualità relativa.
NightStack: GyroWindow.java conserva solo speeds[]; mantenere lo storico scalare e aggiungere vettore X/Y/Z sperimentale, con clock compatibile e confidenza. Usare predizione geometrica solo se confermata dalle immagini. FineTileAlignment.java usa griglia locale CELL=32 e ricerca progressiva fino a 0.25 pixel; testare candidati da celle vicine o livello più grossolano senza perdere soggetti indipendenti. Profilare costi di trasferimento GPU prima di qualsiasi modifica.

### 4. Feature policy e transizioni HAL
`libmtkcam_featurepolicy.so`: `FeatureSettingPolicy::evaluateCaptureSetting` 0x36c9c invoca `get_capture_scenario` a 0x37340; simboli separati per valutazione sessione, richiesta, reconfiguration, ZSL, dummy frames. Stringhe diagnostiche indicano dummy frame per 3A (pre/post), scelte dipendenti da flash/manual3A, e una modalità ZSL relativa a SamsungCamera. Non è provato un bypass per package name, né che tale percorso sia disponibile a NightStack. Non modificare identificativo o controlli vendor. Usare metadati freschi e verificare transizioni AF/AE/AWB; non riattivare ZSL indiscriminatamente in burst timestamp-matched.

### 5. Remosaic
`libremosaiclib.so`: `Remosaic::Run` 0x3bde0 invoca `TC_Bayer_Converter_v10pr2rv_core_opt::RunHW` in più rami; `RunHW` 0x35028 invoca `RunHAL` a 0x350d4 e un convertitore Bayer a 0x3514c in altro percorso. Simboli relativi a MIPI unpack, BPC, cross-talk, correzione PDAF, runtime Halide. Dimostra esistenza di elaborazione Bayer specializzata, non accesso ai buffer Bayer/48 MP da Camera2. Non usare dati di calibrazione proprietari né tentare scritture EEPROM. Limitarsi a stream dichiarati, pixel mode e capacità pubbliche.

## Confronto con audit Exynos precedenti
- Convergenza: strategie di selezione, moto geometrico e locale, gestione multi-frame, denoise adattivo, motori specializzati. Gli audit Exynos hanno evidenza specifica di wavelet cromatiche e ricerca ricorsiva, questo audit MediaTek NON prova gli stessi algoritmi.
- L'hardware dedicato MediaTek rende improprio confrontare direttamente i tempi di fusione OEM e CPU NightStack.
- Priorità di implementazione indipendente: (1) benchmark AF corretto e matrice ISP; (2) giroscopio vettoriale e predizione verificata; (3) qualità/confidenza regionale e predizione spaziale; (4) denoise cromatico economico con ablation; (5) profilazione copie, cache e warp. Mantenere tutti opt-in se non validati. Preservare output baseline e fallback.
- RC10 SmartCapturePolicy.java usa scene preview, SNR proxy, stabilità e modalità; aggiungere metadati reali validati, non soglie proprietarie.
- Niente nuovo runtime, niente firmware patch, niente codice proprietario copiato.

## Fonti esterne
- Android CaptureResult: https://developer.android.com/reference/android/hardware/camera2/CaptureResult (semantica NR e conferma valori).
- Android CameraMetadata: https://developer.android.com/reference/android/hardware/camera2/CameraMetadata (capacità e modalità NR/reprocessing).
- Hasinoff et al., Burst photography for high dynamic range and low-light imaging on mobile cameras (2016): https://research.google/pubs/burst-photography-for-high-dynamic-range-and-low-light-imaging-on-mobile-cameras/ (allineamento e Wiener 2D/3D su RAW; non trasferire automaticamente a YUV).
- Dataset pubblico: https://hdrplusdata.org/ (utile per ricerca, non sostituisce benchmark YUV su A32).

## Riproduzione
Estrarre in directory separate per percorso relativo (non sovrascrivere ARM32/ARM64). Non eseguire le librerie.
```
python3 -m zipfile -t vendor_samsung_a32x-master.zip
readelf -h -d -Ws lib64/libmtkcam_mfb.so
nm -D -C lib64/libmtkcam_mfb.so
llvm-objdump -d --demangle --start-address=0x1735c --stop-address=0x1cf1c lib64/libmtkcam_mfb.so
```
Per le altre funzioni usare gli indirizzi in questo audit e le dimensioni FUNC da readelf -Ws.
## Appendice: inventario selettivo (percorso, byte, SHA256, e_machine)

- `vendor_samsung_a32x-master/lib/android.hardware.camera.provider@2.4.so` | 104036 | `d30b90afddbbd511e6884da2a0615a61b3a51d818a0744c84ec681dbd9577e75` | 40
- `vendor_samsung_a32x-master/lib/hw/camera.unihal.default.so` | 2372 | `24ea9cce9b1e6ab35509ed4bea75aca0a0c923be2fb10da2bc12eb94bb30fdaa` | 40
- `vendor_samsung_a32x-master/lib64/android.hardware.camera.provider@2.4.so` | 144608 | `81edd2577d223b280a4ce113f8d7ee368724e5cb452d5f297c4fc453be463c03` | 183
- `vendor_samsung_a32x-master/lib64/android.hardware.camera.provider@2.5.so` | 89104 | `6cc25a26112f9bdc79c06263f48ab5420caf20261b96fe87ab2d09af5cfafdc0` | 183
- `vendor_samsung_a32x-master/lib64/android.hardware.camera.provider@2.6.so` | 150240 | `8c9601cd1e6e5e3141d5a6709c33233b92ba7d4f86ff1883cf678d4f4174f265` | 183
- `vendor_samsung_a32x-master/lib64/hw/camera.mt6853.so` | 147160 | `379c136e07dcea298708175babdb0b1c9347e1d4eca51de9234c99b4f6c348d0` | 183
- `vendor_samsung_a32x-master/lib64/hw/camera.unihal.default.so` | 10424 | `eececfb0ed251b20de1592369b4adc86c9358fe560aa8c6e3900de3f3840798f` | 183
- `vendor_samsung_a32x-master/lib64/libcam.hal3a.v3.dng.so` | 32376 | `914dcabb860fad06ac103520a00ee101c53289c37dce50dd4d5ea7bf1080d624` | 183
- `vendor_samsung_a32x-master/lib64/libcam.isptuning.so` | 1318104 | `f221fe11d12ea52082ec6be1064a68055a091a9a38502651fbd306742b74e2f2` | 183
- `vendor_samsung_a32x-master/lib64/libcamalgo.3dnr.so` | 64504 | `6c84f75fde4f9fb15ebaa76b30edc91027fd026003904688e5c29a244eb8598e` | 183
- `vendor_samsung_a32x-master/lib64/libcamalgo.dngop.so` | 35656 | `bf2a58b0e694b83a6e99cc7a2e0687a5c0d03279c679f97420749cab4c184b6d` | 183
- `vendor_samsung_a32x-master/lib64/libcamalgo.eis.so` | 353280 | `76dfd24bfdaff0452a050bf7b1183be6340a2c25425e3e70fc5517d3c1d4e33f` | 183
- `vendor_samsung_a32x-master/lib64/libcamalgo.fdft.so` | 10291392 | `30aebee5c2b408f62aed69307e337f0b3a0fa8b7da99e4fd25b5b67f4262604d` | 183
- `vendor_samsung_a32x-master/lib64/libcamalgo.fsc.so` | 27184 | `c5600d170a90d841f93a587e6d2d6f420e368c2e7ef42152e6f87ced5d2bc4e9` | 183
- `vendor_samsung_a32x-master/lib64/libcamalgo.gyro.so` | 105928 | `fcd8b7009c03cc724523503f6351a900cd5dd29dd20f937eb384d4e0a0da8e6f` | 183
- `vendor_samsung_a32x-master/lib64/libcamalgo.ispfeature.so` | 22872 | `8101b34c5fc8d6f0e4aa7e54a267cee48089ce18b3dce2d806cadd2a1dbed69b` | 183
- `vendor_samsung_a32x-master/lib64/libcamalgo.lmv.so` | 48656 | `0c6ac02a73a0df5214d7d2bfcc1e4cf3fd6d5d42192659253e7a9a6298798cb7` | 183
- `vendor_samsung_a32x-master/lib64/libcamalgo.lsc.so` | 328672 | `4d55fefc87e167ee3023e3fea28b473e4ed400db741b4ab735919d7284ef37a7` | 183
- `vendor_samsung_a32x-master/lib64/libcamalgo.mfnr.so` | 153144 | `abe662f86bc9851c74176b4c2b92be6f330eb7b894a51542787580dd5706295e` | 183
- `vendor_samsung_a32x-master/lib64/libcamalgo.n3d.so` | 365344 | `123e5d3505607707f41a63cb69b12ee50fabc63c8b643760d7c1733f591899cb` | 183
- `vendor_samsung_a32x-master/lib64/libcamalgo.nr.so` | 314600 | `47a8e5b8c53b243631af904466ab2cc8d31bf4ff9818cc342cc47c5d3a783ebd` | 183
- `vendor_samsung_a32x-master/lib64/libcamalgo.platform.so` | 48408 | `49270aaa671cdf1824d4786ac30a1b9531997f7c4e386c1149040c5505bea29e` | 183
- `vendor_samsung_a32x-master/lib64/libcamalgo.platform2.so` | 39520 | `75ed2e636b42dc5178e04f36bf3c2e478d0362273376cd98795fc92bc45ec665` | 183
- `vendor_samsung_a32x-master/lib64/libcamalgo.rotate.so` | 14664 | `13ca4c86fcac3d23416b31de9185f5d259e4bc8026649980c31f6a7c5723531f` | 183
- `vendor_samsung_a32x-master/lib64/libcamalgo.utility.so` | 89600 | `32638078fabedb1ea510532a466d2435628306b1eb69e5e37082b936a2ca9e56` | 183
- `vendor_samsung_a32x-master/lib64/libcamalgo.vpudsdn.so` | 27600 | `83d44957340bd0692c0fcb3c30d5ba85a44b0caba34cbac32aae50383d3b5351` | 183
- `vendor_samsung_a32x-master/lib64/libcamalgo.vsf.so` | 374168 | `9eeb637e967b130276b87b29a92fa231702f2527460557c76444a301e12b6e20` | 183
- `vendor_samsung_a32x-master/lib64/libcamalgo.warp.so` | 50416 | `a72c634fdc21c56f4e9f364d69826b3bbdbdfc2a6889760ff61f9584bf72b4e4` | 183
- `vendor_samsung_a32x-master/lib64/libcamera.custom.pd_buf_mgr.so` | 123752 | `656a2e0b5774e66079a914b31949870d388194b20c2e8e1f386fc30074209a46` | 183
- `vendor_samsung_a32x-master/lib64/libcamera.customae.so` | 19264 | `510c80eb9f6291735ef2849420fd3bae6df4d2cb944079f0a3497d017f9d7625` | 183
- `vendor_samsung_a32x-master/lib64/libcamera.customaf.so` | 11560 | `32cef8f75b76b63a31b45a0047e5de681d22878b1ed18f2418e1bace6b1db9fb` | 183
- `vendor_samsung_a32x-master/lib64/libcamera.customawb.so` | 17104 | `517b099e70cd1d84ff1c55f4b004e2986ce597f8454c269da6e8b9040d9d93aa` | 183
- `vendor_samsung_a32x-master/lib64/libcamera.customflk.so` | 10568 | `80e98a7e8fb47fbc4b746956f697383deb37a18ce985ad13bbf9e98442c89fe6` | 183
- `vendor_samsung_a32x-master/lib64/libmfllcore.so` | 688712 | `20c5b1addd4cab0f83fcdd7b62defbbddc5324b0191ca1f3fea36ac57f55f0eb` | 183
- `vendor_samsung_a32x-master/lib64/libmsnr.so` | 209104 | `8a9aa46c6b035d364c82232e3085c1ca80982b019db04a773a12803a852ffb30` | 183
- `vendor_samsung_a32x-master/lib64/libmtkcam_devicesessionpolicy.so` | 36360 | `3c015b58f69961620a33980f9513c69d79563db5263c02c8e5fe88ca3af90645` | 183
- `vendor_samsung_a32x-master/lib64/libmtkcam_featurepolicy.so` | 404064 | `6291a64a9edca509b17452ea923eb5b7d5c0fbed4065f7648ab9f14779f114ff` | 183
- `vendor_samsung_a32x-master/lib64/libmtkcam_metadata.so` | 220296 | `c481c754aeebd7055e7dfcdb7a1e2042b0d1b50a85b73945c3455346bbc06194` | 183
- `vendor_samsung_a32x-master/lib64/libmtkcam_mfb.so` | 127936 | `d29bb1bba8142f88370cb47af0356ef42634f5bdca5d8df6d6fedf3a4b51479e` | 183
- `vendor_samsung_a32x-master/lib64/libmtkcam_pipelinemodel_capture.so` | 67512 | `97828eec55786a486b047b5739b4e9e21eb1f6e2ad2df02d59791c3a0b708315` | 183
- `vendor_samsung_a32x-master/lib64/libmtkcam_pipelinemodel_isp.so` | 305288 | `d83c37aeaf163dfd351e9f8c808c3068ca88ce7fbfaf2bd6dbe950faacf2a57c` | 183
- `vendor_samsung_a32x-master/lib64/libremosaic_wrapper.so` | 60832 | `3c097efdb6a81f1f67ce543304e1e0eb905f0270797d1b7236b1f5d17586104d` | 183
- `vendor_samsung_a32x-master/lib64/libremosaiclib.so` | 635616 | `f836e8756b4c290a58de07a60f61bf858cf9314c132fed70ff3e91d6268f669a` | 183
- `vendor_samsung_a32x-master/lib64/vendor.samsung.hardware.camera.provider@4.0-legacy.so` | 231088 | `ef4ed5d916d6db73d603b7952d788c5fc64aaa60f5ba8a904ebe723ba48676b4` | 183
- `vendor_samsung_a32x-master/lib64/vendor.samsung.hardware.camera.provider@4.0.so` | 108240 | `9cba59aa5e9ad5d04664ace057651189e0b4b5817b7d946f9bb03130f20f27fd` | 183
- `vendor_samsung_a32x-master/lib64/lib_bsscore.so` | 360248 | `61827e09c7d5e6267b6f29fd0c3a0ad699c2abd1ebac6a3fb7bf9801d105ec28` | 183
