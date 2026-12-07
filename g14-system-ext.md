# NightStack — Audit G14 system_ext
Data: 2026-12-07. Fonte: system_ext_a.zip fornito dall'utente, riferimento RC10 Research Edition.

## Integrità e metodo
- ZIP: un file system_ext_a.img, 479461376 byte (457,25 MiB), compresso 379558038 byte. Estrazione Python zipfile completata, controllo CRC durante lettura.
- SHA-256 immagine: 5ce0e2d17883ba4f4dbecef19e7f1e323d8dc51fa899ec9904e900c277436d0d
- EROFS magic 0xE0F5E1E2, blocchi 4096, root NID 40, meta_blkaddr 0. 647 percorsi esclusa radice, 492 file regolari.
- Lettore EROFS mirato in sola lettura (plain/inline e LZ4 compatta), 13 file selezionati estratti senza errori, di cui 8 ELF ARM64. Non equivale a fsck dell'intera immagine. ELF: readelf, strings, llvm-objdump su intervalli di simboli; non eseguiti.

## APK originale
`/app/DreamCamera2/DreamCamera2.apk`, 33016882 byte, SHA256 ebf34d15eb4d0d3eadfd62dab56a3e37afee0512a7ec3a60fabc808cb02390e6: identico per hash a Fotocamera_9.0.30.25.apk fornito prima. Non occorre ripetere l'audit DEX. Questo collega l'APK al firmware scaricato, non prova che il telefono usi esattamente questo build.
`USCPhotoEdit.apk`: 7 DEX, 2363 elementi, CRC verificato; non decompilato integralmente. JNI di ritratto e blending analizzate per simboli. `unisoc-framework.jar`: contiene classes.dex, CRC verificato, nessun approfondimento integrale.

## YNR / CNR
Due file separati: `/etc/camera/default_cnr3_param.txt` e `default_ynr_param.txt`. Entrambi contengono GAIN1..GAIN5 e 1_LAYER..5_LAYER per ogni classe. CNR include BY_PASS, YNR WHOLE. Le tuple cambiano con classe e livello. Non sono note le unità, soglie ISO, ordine fisico delle bande o significato di ogni campo, né l'attivazione effettiva di questi default. Non copiare le tabelle.
`libsprdnr.so`: esporta sprd_cnr_init/process/deinit e varianti vdsp. Il disassemblaggio di sprd_cnr_process (0x7f3c, 860 byte) e sprd_cnr_process_vdsp (0x8518, 892 byte) mostra chiamate a sottoprocedure distinte, alcune comuni; simboli interni assenti. Stringhe diagnostiche nominano YNR, CNR2, CNR3, gaussian_pyramid_decomposition/reconstruction, buffer Y/UV, bypass YNR, thread e percorsi VDSP. Coerente con precedente vendor libsprdcnr, ma non prova che l'intero algoritmo sia identico né che il file di configurazione venga usato da questa libreria.
Proposta autonoma: confronto baseline vs Haar cromatico a due livelli vs piramide gaussiana/laplaciana su U/V 4:2:0, protezione bordi guidata da Y, soglia rumore residuo, bypass sotto soglia, misure colore e tempi. Evitare denoise sovrapposti senza misure. Cinque livelli OEM non impongono cinque livelli nostri.

## SR
`libjni_sprd_srlite.so`: Java_com_android_camera_superresolution_SuperResolutionNative_process (0x10100, 692 byte), chiamata diretta a SrLiteXNNCRun (0x102dc).
`libSrLiteXNNC.so`: srlite::SrLite::SrXNNC::run (0xe8ac, 2936 byte) chiama yuv420sp2rgb (0xe994), sprd_nn_vdsp_send (0xedcc), merge (0xf08c), rgb2yuv420sp (0xf160). Esporta anche crop e merge. Evidenza di un percorso SR con conversioni, VDSP e ricomposizione; non prova il modello matematico, fattore di scala, qualità o attivazione sul G14. Non equivale alla nostra SR multi-frame subpixel. Non accedere direttamente al VDSP.
`libsprdsr.so`: sprd_sr_init/process/deinit; distinto dalla libreria SrLite. `libjni_sprd_real_bokeh.so` dipende da libsprdsr, espone bokehReFocusGen, depthRotate, distance e SrProcess. `libjni_sprd_imageblendings.so` dipende da libfbextraction e libimageblend, espone funzioni di estrazione foreground e depth scaling/rotation. Non è prova di segmentazione accessibile in Camera2 né di algoritmo ricostruito.
`libsprdjni_jpeg.so`: simboli LIBJPEGTURBO_6.2, jpeg_write_raw_data, jpeg_read_raw_data, jpeg_write_icc_profile e jpeg_crop_scanline. Spunto: misurare il costo JPEG e limitare conversioni senza introdurre dipendenze runtime.

## Camera service
`libunisoccameraservice.so` dipende da libcameraservice.so e contiene hook UnisocCamera2ClientBase / UnisocCamera3Device, con initSprdMultiCamera, isSprdMultiCamera, getMainCamIdForMultiCamId, updateTopId, getSlowMotion. Non prova whitelist per package name, RAW o disponibilità ID nascosti per app ordinaria. Usare inventario pubblico, non forzare identificativi.
Non individuato CameraExtensionsProxy.apk in system_ext; l'inventario system precedente lo colloca in /system/app. L'implementazione vendor Extensions è già stata analizzata. Non serve system_a o product_a per il primo ciclo; eventuale approfondimento mirato solo se necessario.

## Fonti pubbliche e limiti
- Burt, Adelson, The Laplacian Pyramid as a Compact Image Code (1983), https://persci.mit.edu/pub_abstracts/pyramid83_abs.html : decomposizione multiscala pubblica, non descrizione del motore OEM.
- https://developer.android.com/reference/android/hardware/camera2/CameraExtensionSession : parametri e formati dipendenti dall'estensione; verificare supporto e sessione sul G14.
Nessuna esecuzione dei binari, nessun cambiamento firmware, nessun algoritmo proprietario importato, nessun test fotografico nuovo. Resta necessario collaudare la qualità e i tempi sul dispositivo. Ricerca statica selettiva, non decompilazione completa.

## SHA-256 dei file estratti
- `/app/DreamCamera2/DreamCamera2.apk`: ebf34d15eb4d0d3eadfd62dab56a3e37afee0512a7ec3a60fabc808cb02390e6
- `/app/USCPhotoEdit/USCPhotoEdit.apk`: 906240ab2fd7660bd83ad69e364373a028a3d426ca1dc8e63ed5d41ba263dbd9
- `/etc/camera/default_cnr3_param.txt`: d415e2d7efc01da82fc81240f858a5a9523797dfa76f1e8c0cbd8abfceba9732
- `/etc/camera/default_ynr_param.txt`: e25168d915f6bb3edc3bb058b1769cc811ea8561736ccd7789f132f1d103eaca
- `/framework/unisoc-framework.jar`: dcec52ef51929c75041e7eb5434af5cd8e3730dd9490afdc5b8c1949dd737c06
- `/lib64/libunisoccameraservice.so`: 503ba3c0da975f8ab7ff7d8b76ee99e92d7271b7f6ff45ac78fc971dd3d06b67
- `/lib64/libsprdnr.so`: 023ceea3e82b737df185f0a31bc78f3ec2d5a5de40e8b225078a80b288c83c7a
- `/lib64/libsprdsr.so`: 273f21c41bc4ee23005c689c700fb2ce2d8f43ec5942b2cf0a73b04fd23f3d78
- `/lib64/libjni_sprd_srlite.so`: c95a2e7977a80cdc45ca2b35c5c68096e6ed25569715c089d228b08c9013b503
- `/lib64/libjni_sprd_real_bokeh.so`: fe7409da46d4cc2079a05c78396cc1e511e69e4be5e986d30797e60b6b9549c5
- `/lib64/libjni_sprd_imageblendings.so`: 13091b281064c8ec160e2e58f75efc7c3f7d06faada224ee2b0e2c4dbb25f424
- `/lib64/libsprdjni_jpeg.so`: abb712d2fca7eb3f93daa65e76421f5ad9774044f8a0551a578eadcfe57a77a6
- `/lib64/libSrLiteXNNC.so`: 7a328f6d43612b9bf7f1c7ad045d4e455114fde95cc1fe9d9ab6647f4d0aed6e
