# NightStack — Audit UNISOC Moto G14: vendor_a.img
Data: 2026-12-07. Baseline NightStack RC10 Research Edition. Analisi statica in sola lettura.
## Provenienza e integrità
- Volumi `vendor_a.zip(1).001` (524288000 byte) e `vendor_a.zip.002` (286287680 byte), concatenati nell'ordine indicato. Prima copia incompleta esclusa.
- ZIP: `vendor_a.img`, 1000386560 byte, DEFLATE 810575522 byte, CRC32 e8a1b894 verificato da zipfile durante lettura completa.
- SHA256 immagine: 9238c79f6a22141088624cb802e6d0eec9024731e8a77bf19f6c9dbb61d7028b.
- EROFS: superblock a 1024, magic 0xe0f5e1e2, blocchi 4096, root nid 47, 10261 inode dichiarati, 10260 percorsi enumerati (esclusi root e . / ..). Layout osservati: 6560 inline, 3687 compact compressed, 13 flat. Incompat flags 1. Lettore Python mirato per flat/inline e compact LZ4 con zero padding; non è un estrattore EROFS generale né una verifica indipendente bit-per-bit dei file.
- 30 ELF selezionati, 12168128 byte complessivi, readelf -Ws/-d riusciti su tutti. Analisi con strings, c++filt, llvm-objdump; nessun binario eseguito. Non è stato eseguito fsck EROFS (non installato).
- Identificazione firmware dal batch precedente: UTLBS34.102-91-1, Android 14, cancun. Non dimostrata corrispondenza esatta alla build del telefono.

## Evidenze distinte per forza
### A. Chiamate native / DEX verificate
- `libSprdMfnrAdapter.so`, `sprd_mfnr_adpt_init` 0x7520: BL a mfnr_init (0x776c), mfnr_init_4 (0x7800), mfnr_init_vdsp (0x784c). `sprd_mfnr_adpt_ctrl` 0x7b60: BL a mfnr_function_pre (0x7d08), mfnr_function_4_pre (0x7e48), mfnr_function_pre_vdsp (0x7eb0), mfnr_function_4_new (0x7f38), mfnr_function_4 (0x7f40), oltre a controlli stop e capability. Percorsi alternativi, non sequenza unica. La dipendenza ELF diretta è libmfnr4.so e libmfnr.so; la presenza di libmfnr5.so non ne dimostra l'attivazione.
- `camera.unisoc.so`: `SprdCamera3Utils::setCaptureSwMfnrState` 0xd14c0 legge SPRDDEFTag e proprietà; `setCaptureHdrState` 0xd1b60 legge CONTROLTag, SPRDDEFTag, getPsParam e converte scene mode. Evidenza di politiche distinte, non prova dei parametri attivi né della disponibilità per app terze.
- `libsprdcnr.so`: `sprd_cnr_process` 0x7ee4, BL a routine interne a 0xd484 (call 0x807c) e 0x18d94 (0x813c). Esportazioni separate init/process/deinit VDSP. Routine interne stripped: nomi matematici non ricostruiti.
- `libsprdhdr4.so`: `sprd_hdr4_merge_run` 0x2e60 e `sprd_hdr4_run` 0x3330 sono entrypoint distinti con chiamate a routine interne. `sprd_hdr4_fast_stop` 0x3be8 presente. Nessuna attribuzione certa di ogni funzione interna a un particolare algoritmo.
- `libsprd_raw_mfnr.so`: esporta choose_frame 0x76c0, align 0x7bfc, merge 0x8128, process 0x8380, get_info, fast_stop. Disassemblaggio di align mostra fasi interne cronometrate. Non dimostra RAW accessibile a Camera2.

### B. Stringhe diagnostiche e configurazioni (non formule ricostruite)
- MFNR5: riferimenti a selezione del riferimento, numero utile minimo di frame, allineamento, fusione per tile, prefiltraggio, ghost denoise, denoise multiscala, sharpening e pesi. In particolare i log distinguono fallimento allineamento/selezione e fallback. Non provato che MFNR5 sia il motore attivo sul G14.
- CNR: log gaussian_pyramid_decomposition, lowfreq_denoising, gaussian_pyramid_reconstruction, abilitazione lowpass per livello, parametri cromatici U/V e filtri Y. Evidenza lessicale di piramide gaussiana, non prova di wavelet né ordine completo delle operazioni.
- HDR4: log di stima ghost, merge multibanda, regioni volto, bypass del merge, selezione riferimento e tile. Non provata equivalenza con HDR+ di Google.
- `/etc/raw_mfnr/raw_mfnr/raw_mfnr_tuning.txt`: fattori downsample su tre livelli, finestre di ricerca, scale tile e numero di frame riferimento. `/etc/sprd_hdr_tuning.param`: tabella in funzione delle condizioni scure/chiare con EV, pesi Y/UV, saturazione e movimento. Semantica/unità da convalidare; non copiare tuning proprietario.
- 32 directory di configurazioni sensori con riferimenti MFNR/CNR3, incluse varianti esplicitamente Cancun: `s5kjns_1st_Qtech_Cancun`, `s5kjns_1st_Qtech_india_Cancun`, `sc202acs_macro_Cancun`, `sc202acs_macro_india_Cancun`. File presenti non identificano il sensore realmente montato. Sono presenti anche profili per preview di app social; non dimostrano una whitelist che sblocchi RAW o 50 MP.
- Ulteriori percorsi individuati ma non ancora analizzati: libsprd_mfsr.so, libsprdmfsradapter.so, libsprdorb.so, libsprdfdr.so, libsprddre.so, libsprd_portrait_seg.so, libsprd_portrait_cap.so, libcamoem.so. 

## Camera2 Extensions — evidenza diretta
`/etc/permissions/unisoc.camerax.extensions.xml` dichiara il JAR `/vendor/framework/androidx.camera.extensions.impl.jar` come libreria di sistema. JAR 13727 byte, SHA256 e681718605783058bc2a313e4ba32db084b65324f727a6a9b0fd93fc548020b2, ZIP CRC verificato. Toolkit NightStack 0.2: 31 classi, 164 metodi con codice, 1360 istruzioni, 250 blocchi, 102 archi, 0 errori di decodifica rilevati.
- HdrImageCaptureExtenderImpl.getCaptureStages (id 158, code_item 0x3280): crea stage 102, imposta CaptureRequest.CONTROL_SCENE_MODE a 18, restituisce lista con un elemento.
- getMaxCaptureStage (159, 0x325c) restituisce 1; getCaptureProcessor (157, 0x3154) restituisce null.
- getSupportedResolutions (160, 0x32c8) interroga formato 34, costruisce lista ma restituisce null. Non dedurre disponibilità YUV/JPEG da quella lista; il Self-Test fisico è fonte migliore.
- isExtensionAvailable (HDR id162, Auto id61) legge ro.camerax.extensions.enabled. Non modificare la proprietà. Non assumere che il valore sia uguale su ogni ROM.
- Un solo stage visibile all'app non esclude catture interne multiple da parte della HAL. Non dimostrato quale motore HDR nativo sia selezionato. Nessuna necessità di aggiungere CameraX a NightStack: usare CameraExtensionSession pubblica se supportata; rispettare session lifecycle e controlli disponibili.
- Proporre prova A/B/C su stessa scena, HDR NightStack YUV vs HDR OEM extension JPEG vs scene mode HDR pubblico (se dichiarato, condizioni Camera2 rispettate). Confrontare clipping, rumore, ghosting, tempi, dettagli, resa cromatica e metadati. Non combinare ciecamente due fusioni HDR. AF/AE manuali possono essere ignorati in scene mode; fallback a percorso NightStack ordinario.

## Applicazione a NightStack
- RC10 `HardwareIntelligence.java` (riga 51) inventaria extensions ma non implementa acquisizione OEM. `Camera2Burst.java` mantiene percorso normale. Proporre ramo OEM separato, inizialmente opt-in, JPEG originale, API 31+, verifiche capacità e fallback.
- Priorità 1: fix UI G14 e 12,53 MP già documentati; test manuale esposizione e AF; HDR OEM e baseline JPEG vs YUV.
- Priorità 2: predizione spaziale e gyro vettoriale, confidence locale, reference selection e fusione selettiva; esperimenti riproducibili, non importare formule/tuning proprietari.
- Priorità 3: confronto denoise cromatico Haar a due livelli (ispirazione Exynos) vs piramide gaussiana semplice (ispirazione UNISOC) e baseline NightStack, a pari tempo/qualità, misurare edge chroma e rumore.
- Priorità 4: stima scena HDR e bracketing adattivo, protezione dei volti e ghosting. Nessuna scrittura vendor tag né accesso diretto VDSP/driver, nessuna modifica package name.
- Camera2 HDR scene mode: https://developer.android.com/reference/android/hardware/camera2/CameraMetadata#CONTROL_SCENE_MODE_HDR
- AOSP Camera Extensions: https://source.android.com/docs/core/camera/camerax-vendor-extensions
- Riferimento scientifico indipendente: Hasinoff et al., SIGGRAPH Asia 2016, https://research.google/pubs/burst-photography-for-high-dynamic-range-and-low-light-imaging-on-mobile-cameras/ . Studio RAW, non assumere equivalenza con YUV.
- Specifica/implementazione pubblica EROFS compact indexes consultata: https://github.com/erofs/erofs-utils/blob/master/lib/zmap.c . Per replica con strumenti standard: fsck.erofs --extract=directory vendor_a.img (verificare opzioni della versione); readelf -Ws/-d; llvm-objdump -d --start-address=... --stop-address=...; apk_audit.py index/flow per il JAR.

## Materiale ancora utile
odm_a.img e system_ext_a.img per configurazioni OEM e componenti aggiuntivi, vendor_dlkm_a.img per confronto driver. Non serve reinviare vendor_a. Product/system solo se emergono lacune specifiche. Nessuna modifica RC10. Analisi statica mirata, non integrale; non sono stati effettuati test sul telefono, prove di qualità o benchmark prestazionali.
## Inventario ELF selezionati (percorso, dimensione, SHA256)

- `/lib64/hw/camera.unisoc.so` — 1650912 byte — `c4ff164d52685c6348d65973bfab77865316a591d90c18fc3b790964d7b6540d`
- `/lib64/libSprdMfnrAdapter.so` — 133144 byte — `b97d8efb7afae91e8b715c7d3efb777e671e38a7d82146b72773f761ca3871f4`
- `/lib64/libSprdVideoHDR.so` — 258256 byte — `3472935955d32777450235d24d90e5af5314a4345ac19da6f2a341069a872cb0`
- `/lib64/libcambr_isp2.7.so` — 15064 byte — `1d7b9969aa36bcd8a5d36111d9333b8a149981ebfb0c4cde0cd1de59e44f0d35`
- `/lib64/libcampm_isp2.7.so` — 476360 byte — `b4165fcbe614d27cdd4c2ab0f0f29f3561fccffd1c5bca85be2ada75527b4563`
- `/lib64/libhdr.so` — 28592 byte — `cdc3d9d5cce07192765c6f6fefffe8e335362e584ef4f4ab0a55d59bdb1d3a36`
- `/lib64/libispalg.so` — 817720 byte — `aa80b72eb09177496a23938b9510fc7a6cb6e423abaad06c244e3a01f0a00ac6`
- `/lib64/libmfnr.so` — 411208 byte — `057a6c81fefffcf895629a26d8b4acd65c9d44d10afd969767e600cd508c8af6`
- `/lib64/libmfnr4.so` — 510760 byte — `49afa6219064364ec71a6d94a97d16919d193d4194ba446f5555a9a3577bdde6`
- `/lib64/libmfnr5.so` — 1550600 byte — `fd8fc4cf7cb0df27520d0739944cc08b42e52711124ec155f91e8244b580273b`
- `/lib64/libmfnr_SD.so` — 1120488 byte — `051e1b48d5f491beeac92a3eab1d0230c674a71479ae75e45a0047b185ae851b`
- `/lib64/libpss_isp2.7.so` — 446192 byte — `7e929c2fc39bb707b51354079e124d89ed6a1b655f0ea73e6da82ea20c3934c5`
- `/lib64/libsprd_aidepth_bokeh.so` — 331496 byte — `dcf61358dedf4ff2868422005b6691461e0c1022a4804757ac1ad5bc1ed09b33`
- `/lib64/libsprd_raw_ai_mfnr.so` — 104184 byte — `6e48abbbe1575b99451e3f620c0372f6eef705fedf774ba351397552d70a3989`
- `/lib64/libsprd_raw_mfnr.so` — 92040 byte — `4a25064a6a8f7cc2cfc6f6c7ce37892e067b0d62dfeda8f893109c07dc4022fe`
- `/lib64/libsprd_raw_mfnr_adapter.so` — 10920 byte — `e05b9476f7544969a3e889e18fea41c42b62e8babf5384221c8f6974d0450dfe`
- `/lib64/libsprdaisfnr.so` — 1169632 byte — `67a62a7b7ceeb7b32eb25284859378d30db192a06e5684d83b5fb27a46f61f7c`
- `/lib64/libsprdaisfnradapter.so` — 10512 byte — `a73d0ab27cfa36a4ca1d3cefab1c6bf9df4a38542dfa392357450eeeb20e6952`
- `/lib64/libsprdbokeh.so` — 478016 byte — `8f35602e65335a876046adf5df1fd7303a9bcb2caf61684809bccc1c55a60642`
- `/lib64/libsprdbokeh_adapter.so` — 10632 byte — `88a39106a450c505c738224ae6e809acb9a00ad85b4cee368f762e011ec092dd`
- `/lib64/libsprdcnr.so` — 358376 byte — `6922ba053f75a836a01a8b62c55950f4b5f88bd3b5399faf8be5684762480ebd`
- `/lib64/libsprdcnradapter.so` — 10728 byte — `4d64a8d8c72d604faa23969ed896121bda0a4fc3c1a9fa4574e1ac1e5f54d3f8`
- `/lib64/libsprdhdr.so` — 98152 byte — `dcb7804d6804abb645897d4117bb28e890085a2efcbfda01e1ca75a6b3bed0d8`
- `/lib64/libsprdhdr3.so` — 218904 byte — `5b6feef20e7b708e84418ba0566b8d0bb1e33f4e12b16d46c5163147bcacc04e`
- `/lib64/libsprdhdr4.so` — 407544 byte — `b1b6324ca115a1aea04018e030e9149774dc7d2d28ec0015e4bfb6a2049789fe`
- `/lib64/libsprdhdradapter.so` — 19304 byte — `17b356e35d89c0c1b6007b31b4b7e5dee66346e72692eade34c034a013d85754`
- `/lib64/libsprdvideohdradapter.so` — 10584 byte — `4774d8daf2aac04bcce7c71900748fcf323e8318b2d51189e70db6e557cbea6f`
- `/lib64/libsprdwarp.so` — 293640 byte — `073c89f09cd98ce587ef1314a3b2c04e2f15699fb6d080807706e31164c317ec`
- `/lib64/libsprdwarpadapter.so` — 19288 byte — `efb6a3054eafa97e42fe5bb6e755b81091dad0df4cb7f8990d5231ac5a5536fe`
- `/lib64/libsprdwarppro.so` — 1104880 byte — `3347b446fd6ef142f9b3bd8fc925d3f3629bb309b2c3687895ec030863c13c68`