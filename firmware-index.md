# Ricerca firmware — consolidata RC11 (7 dicembre 2026)

Gli audit firmware sono stati consolidati in RC10 Research Complete (VersionCode 34); RC11 (35) ne integra le decisioni e aggiunge l'audit sorgente Photon. Firma e identità invariate. Gli audit sono analisi statiche selettive salvo il Self-Test G14, che è un collaudo diagnostico fisico; non attestano qualità finale, prestazioni o accessibilità OEM. I blob LineageOS non sono necessariamente identici al firmware dei telefoni. Nessun APK OEM, binario vendor, immagine firmware, benchmark personale o dump proprietario incluso.

| Documento | Evidenze / stato |
|---|---|
| [firmware-preliminary.md](firmware-preliminary.md) | Ricerca iniziale, inventari e toolkit; lo stato dei download è superato dagli audit successivi. |
| [exynos1280-swcnr.md](exynos1280-swcnr.md) | CNR wavelet Haar/Sym4, shrinkage, FP16, storico giroscopico. |
| [a33-exynos-motion-hal.md](a33-exynos-motion-hal.md) | HAL, MERTA, LME, tuning SWCNR, classificazione client; nessuna prova di sblocco RAW/48 MP. |
| [a32-mediatek-mfll-msnr.md](a32-mediatek-mfll-msnr.md) | MFLL/MFB, BSS, MSNR, warp CPU/GPU, remosaic e policy. |
| [g14-rc10-selftest.md](g14-rc10-selftest.md) | Primo Self-Test fisico: 8 coppie a 8 MP, FULL favorevole, capacità manuali dichiarate, Extensions, problemi layout e cap risoluzione. |
| [g14-firmware-batch1.md](g14-firmware-batch1.md) | Driver kernel UNISOC, 3DNR, slicing e fstab EROFS. |
| [g14-unisoc-vendor.md](g14-unisoc-vendor.md) | HAL, MFNR, CNR piramidale, HDR, VDSP, implementazione Extension HDR. |
| [g14-odm-dlkm.md](g14-odm-dlkm.md) | Grafi ThirdParty JPEG/YUV, topologie HDR/Notte, tuning ISP, driver identici al ramdisk. |
| [g14-system-ext.md](g14-system-ext.md) | APK identico, YNR/CNR multiscala, SR VDSP, hook CameraService, JNI ritratto/JPEG. |

| [photon-camera-1.29.3.md](photon-camera-1.29.3.md) | Sorgente Apache-2.0, YUV GPU, gyro XYZ, compatibilità driver e pipeline di riferimento; nessun codice importato. |

## Stato della ricerca
Primo ciclo prioritario completato su A32, A33, Exynos Common e G14 (batch1, vendor, ODM, vendor_dlkm, system_ext). Non è un audit esaustivo dei firmware. Non richiedere product_a.img e system_a.img salvo necessità concreta; CameraExtensionsProxy è elencato nell'inventario system, implementazione vendor già analizzata. Nessuna prova di RAW/remosaic aggiuntivi o accesso diretto ai motori OEM; no modifica package, firmware o driver.
## Decisioni RC11
P0: layout adattivo e cap 12 MP G14, build/lint, benchmark nuovi, inventario/Self-Test/OIS A33, AE manuale G14; confrontare JPEG standard, scene HDR, HDR Extension e HDR YUV. P1: gyro vettoriale, predizione spaziale, fusione selettiva/Wiener, valutazione riferimento/contributi locali, confronto baseline/Haar/piramide cromatica, profiling ARM e memoria. P2: FP16/GPU/coda solo con gate. Non aggiungere algoritmi non validati ai default. Tutti gli audit sono statici e selettivi salvo il Self-Test fisico.
## Strumenti
Collector firmware 0.1 e toolkit APK 0.2 inclusi; lettore EROFS ad hoc usato durante l'audit non distribuito né certificato. Nessuna libreria, immagine firmware o APK OEM inclusi. Gli audit restano documenti di ricerca; per le modifiche RC11 vedere `rc11-research.md`.
