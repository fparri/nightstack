# NightStack — Moto G14 firmware, primo batch
Data: 2026-12-07. Baseline: RC10. Analisi statica, non esecuzione dei binari.
## Provenienza e integrità
Archivio `moto g14 primo batch.zip`: 46,786,331 byte, 7 file, CRC tutti validi.
`build.prop`: motorola/cancun_g/cancun:14/UTLBS34.102-91-1/84e405a8:user/release-keys; SDK34; security patch 2025-10-05; build 2025-09-23. ABI arm64 e 32 bit. Non verificata corrispondenza con telefono fisico.
| File | SHA-256 |
|---|---|
| `boot.img` | `9e705c5622cffc87ecebc042519f232efca7d35dd3f851b6c31c6fd37f78e22c` |
| `build.prop` | `720065de70db106547521c6d50b0a0fea46402df5da8fa8d6a527dff7a2dfcc9` |
| `cancun.xml` | `2615715e497945897fbc6962f1cf8505ef1301b4a0f32e186567ef9e4e61603c` |
| `dtbo.img` | `0e1f96e114c7c62bff2d79ca96b4b35ed957d28030a81620edbb21c241874a07` |
| `installed-files.txt` | `917dba94e1e4f129f8129b494c116e6456d2702bcf375b6425269f4990b89c97` |
| `partition.xml` | `e9a2ca8742502f5c4b27455d6e409aeaa4ce2dbde9f7c54d4c7456372a923948` |
| `vendor_boot.img` | `770b3dcdf3a308165b7ff0d4206375f5c00d23dea23c497ddbfb1c3bd779287c` |
## Inventario system
3124 righe con percorso, tutte `/system`. Non è un inventario vendor. Presenti `lib64/libcameraservice.so`, `lib64/libcamera_client.so`, `lib64/libcamera2ndk.so`, `framework/unisoc-services.jar`, `app/CameraExtensionsProxy/CameraExtensionsProxy.apk` e `etc/public.libraries-sprd.txt`. Questi file sono soltanto elencati, non forniti. Proxy non prova disponibilità di estensioni specifiche; il precedente inventario del telefono ha indicato AUTOMATIC, HDR e FACE_RETOUCH.
## Boot e ramdisk
`boot.img`: magic ANDROID!, header v4, kernel 47442432 byte, ramdisk 0.
`vendor_boot.img`: magic VNDRBOOT, v4, page 4096, header 2128, ramdisk 29882547 byte, DT table 135113 byte, 1 fragment type 1, bootconfig `androidboot.hardware=cancun`. LZ4 legacy magic 0x184c2102, 9 blocchi decodificati con liblz4, cpio newc 73441792 byte, 797 entry prima di TRAILER!!!, 533 file regolari.
`first_stage_ramdisk/fstab.cancun`: vendor, odm, product, system_ext, vendor_dlkm e system_dlkm montati EROFS ro, logical, slotselect; system ha due alternative EROFS ed EXT4. XML: super size="5600", vendor_boot_a/b size="100", voci vbmeta separate. Non è ancora noto il layout effettivo degli extents in super.img.
## Driver kernel estratti
| File | Byte | SHA-256 |
|---|---:|---|
| `sprd_camera.ko` | 3630520 | `42dbb67530e2d6693b303be80196ca5475aa878f63f25e14449136468cc85ff5` |
| `sprd_sensor.ko` | 174336 | `99702bbd8d84322f1a2194493250fe42c0e8280725f9201272a895acf8496f34` |
| `sprd_camsys_pw_domain.ko` | 120760 | `37ca7705ec6e7a8920d1ea9178f64de2571875b16ab088df062aa3ec5c951097` |
Tutti ELF AArch64 relocatable. `.modinfo` dichiara GPL/GPL v2; vermagic 5.15.178-android13-8-g4ef12f7f260c-ab84e405a8 SMP preempt mod_unload modversions aarch64. Android 14 user space può usare un kernel GKI con stringa android13; non è una contraddizione. `sprd_camera.ko`: 14498 righe di simboli definiti nm, non numero di funzioni. Dipende da trusty-ipc, sprd_camsys_pw_domain, unisoc-iommu. Non eseguito né caricato.
## Evidenze disassemblaggio selettivo (llvm-objdump -dr --disassemble-symbols=...)
Relocazioni AArch64 CALL26 risolte incrociando nm:
- `isp3dnr_pipe_proc` (0x6c070): chiamata a `isp3dnr_conversion_mv` (0x6c2d4), relocation 0x6c0fc.
- `isp3dnr_config_gen` (0x6c3ec): chiamate a `isp3dnr_memctrl_config_gen` (0x6c570), `isp3dnr_store_config_gen` (0x6c79c), `isp3dnr_fbc_store_config_gen` (0x6c8d0), `isp3dnr_fbd_fetch_config_gen` (0x6cab4). Evidenza di organizzazione buffer e percorso 3DNR, non formula fusione.
- `dcam_k_3dnr_me` (0xa0a80): chiamata `dcam_k_3dnr_set_roi` (0xa0904), relocation 0xa0bc4. Evidenza di ROI nel percorso motion estimation; non prova uso in ogni scatto.
- `alg_slice_calc_dec_offline_overlap` (0xd1f0c): chiamate ripetute a `isp_drv_regions_fetch` (0xd2c90) e memset; supporto a calcolo delle regioni/sovrapposizioni nel percorso slice. Non interpretare automaticamente i parametri come halo software utilizzabile.
- Altri simboli: `isp_3dnr_config_blend`, `dcam_k_cfg_pdaf`, `isp_hwctx_gtm_hist_result_get`, `dcam_hwctx_pyr_dec_cfg`, `core_drv_ltmsta_init_block`, `camcore_capture_3dnr_set`. Presenza non dimostra esecuzione né accesso app.
## Device tree
`dtbo.img`: DT table magic d7b7ab1e, 10 overlay FDT decodificati (diverse board UMS9230, nodi sensor-main, sensor-sub, sensor-main2). Vendor boot contiene una DT table con 1 FDT: compatibili `sprd,isp`, `sprd,qogirl6-cam`, `sprd,hwdvfs-isp`, `sprd,hwdvfs-dcam-if`, `sprd,hwdvfs-dcam-axi`, `sprd,qogirl6-sensorhub`. Non identificano in modo certo i sensori commerciali montati.
## Implicazioni RC11
1. Preferire Camera2 Extensions standard (sessioni OEM separate, JPEG) dopo collaudo; non assumere accesso al driver.
2. Misurare qualità YUV/JPEG, manuale AE, 12.53 MP; correggere limite rigido 12 MP e layout evidenziati nel precedente audit G14.
3. Denoise temporale guidato da moto e confidenza, buffer di riferimento e calcolo a regioni con halo: implementazione autonoma, verificare velocità e artefatti. NightStack già possiede fusione locale, evitare duplicazioni.
4. Metadati UNISOC in sola lettura, nessuna scrittura vendor o bypass. RC10 HardwareIntelligence.java inventaria getSupportedExtensions e i due tag sprd; Camera2Burst.java contiene CONTROL_ENABLE_ZSL ma non CameraExtensionSession.
## Blocco e prossimo batch
Manca super.img. Priorità vendor e odm, poi product e system_ext per APK/implementazione OEM Extensions; system solo file mirati (proxy, servizi, public libraries) se necessari. Il vendor_boot non sostituisce vendor. Non occorre estrarre altri file di avvio, né flashare.
## Fonti esterne
- AOSP vendor boot: https://source.android.com/docs/core/architecture/partitions/vendor-boot-partitions
- AOSP dynamic partitions: https://source.android.com/docs/core/ota/dynamic_partitions/implement
- AOSP lpunpack: https://android.googlesource.com/platform/system/extras/+/refs/heads/main/partition_tools/lpunpack.cc
- EROFS: https://android.googlesource.com/platform/external/erofs-utils/+/refs/heads/android13-qpr3-s6-release/man/fsck.erofs.1
- Motorola kernel SPRD: https://github.com/MotorolaMobilityLLC/kernel-sprd
- Motorola Cancun build instructions (older release TLB33): https://github.com/MotorolaMobilityLLC/readme/blob/master/MMI-TLB33.78-61-2.txt
Nessun sorgente esatto della build 91-1 scaricato/verificato. Analisi locale eseguita tramite zipfile, struct, liblz4, readelf, nm, llvm-objdump e parser FDT/CPIO. Nessun firmware eseguito, nessuna modifica RC10.
