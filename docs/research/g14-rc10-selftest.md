# NightStack RC10 — Moto G14: primo collaudo fisico
Data: 2026-12-07. Fonte: `NightStack_SELFTEST_20261207_203158_267.zip` (CRC OK; SHA-256 `d73fdb8ec263456169ccb4e0fc9b316875a31956baffb23faab4e3dc901e97c8`), screenshot `image(4).png`, sorgente `nightstack-1.0.0-rc10-source.zip`.

## Evidenze
- Android 14/API34, camera posteriore ID 0, LIMITED, capabilities [0,6,9,1,5]: BACKWARD_COMPATIBLE, BURST_CAPTURE, CONSTRAINED_HIGH_SPEED_VIDEO, MANUAL_SENSOR, READ_SENSOR_SETTINGS. RAW non esposto; max-resolution map vuota; OIS solo OFF; timestamp REALTIME; focus calibration CALIBRATED (dichiarata). Range ISO 50–10000, 0,1 ms–32 s: dichiarazioni, non verifica del controllo manuale AE.
- YUV massimo standard 4080×3072 (12.533.760 px, min frame duration 50 ms), JPEG stesso massimo (33 ms, stall 33,33 ms). Self-test effettivo 3264×2448 (7.990.272 px), 8 coppie complete, ROI centrale 512², ISO 1585 e 30 ms costanti, AE/AWB lock, crop pieno, tutte le modalità NR/EDGE richieste corrispondono ai metadati restituiti. Non è un test di raffica completa né una certificazione CTS.
- `MainActivity.java:204` e `CameraSelfTest.java:78` applicano entrambi un tetto 12.000.000 px: escludono il massimo standard G14, senza che sia stato tentato. Valutare tetto nominale con tolleranza (es. 12,6 MP) e budget, preferenza 4:3, test espliciti 12,0/12,53 MP e fallback; non aumentare indiscriminatamente il budget.
- Screenshot: anteprima centrata con bande laterali, molto spazio sotto i controlli, Altro troncato. `MainActivity.java:137–169,199` contiene layout pesati, ScrollView e fitPreview; indagare misure runtime, fontScale, insets e layout. Non dimostrata la causa esatta del difetto visivo. Obiettivo: preview proporzionata senza deformazione, controlli ancorati al fondo, modalità accessibili.
- Extensions dichiarate AUTOMATIC, FACE_RETOUCH, HDR, solo JPEG fino a 4080×3072; NIGHT/BOKEH non dichiarate. Da verificare apertura sessione e cattura; non confondere HDR OEM con fusione YUV NightStack.
- Vendor: sprdAvailableAutoHdr=[1], sprd3availableAuto3dnr=[0]; sprdZslEnabled default byte[] [0]; risultano leggibili isHdrSceneForAuto, sprdAIScene, sprdNotifyNextCapture, sprdStabilityCurrent, sprdAfStateEnable (tutti [0] nelle prove). Non inferire semantica o scrivere tag. Nessuna evidenza accesso 50 MP o ID 37/39.

## Misure
| Prova | ms coppia | gradiente Y | focus proxy | residuo Y | MAE full | MAE limited |
|---|---:|---:|---:|---:|---:|---:|
| 01_nr2_edge0 | 546 | 6.421 | 0.05298 | 2.738 | 7.528 | 12.149 |
| 02_nr0_edge0 | 157 | 6.521 | 0.05654 | 2.761 | 6.489 | 11.026 |
| 03_nr1_edge0 | 194 | 6.394 | 0.06395 | 2.776 | 6.582 | 11.189 |
| 04_nr2_edge1 | 183 | 6.554 | 0.07022 | 2.744 | 6.401 | 10.962 |
| 05_nr2_edge2 | 179 | 6.483 | 0.06509 | 2.722 | 6.533 | 11.193 |
| 06_nr2_edge0 | 186 | 6.391 | 0.05522 | 2.711 | 6.317 | 10.978 |
| af_manual_same_distance | 266 | 6.444 | 0.04703 | 2.679 | 4.353 | 9.452 |
| af_auto_recovered | 321 | 6.435 | 0.07066 | 2.717 | 4.352 | 9.550 |

- FULL è più vicino al JPEG in 8/8 coppie (MAE medio 6,069 vs 10,812); espansione limited produce clipping 13,85–16,15%. Evidenza locale favorevole a FULL, non misura colorimetrica completa.
- Gradiente YUV delle prime sei prove 6,391–6,554, residuo circa 2,7; JPEG residuo medio relativo 0,5835 (circa −42%). Differente trattamento JPEG/YUV; proxy sensibile a struttura e rumore. Nessun vantaggio robusto HQ/FAST/OFF o EDGE dimostrato.
- AF: FOCUSED_LOCKED, lens distance 0 in tutti i test; manuale AF OFF a 0 e recupero metadata relocked. Focus proxy ultimo baseline 0,05522, manuale 0,04703 (−14,8%), recupero 0,07066 (+28,0% rispetto a baseline); gradienti quasi invariati, scena poco discriminante e piccole variazioni geometriche nelle ROI. Non dimostrato stesso difetto A32, né affidabilità fuoco manuale a distanze finite. Preferire AF driver per ora.
- Tempi coppie 157–546 ms; non equivalgono a tempi di raffica o fusione.

## Prossimi test
1. Risoluzione manuale 4080×3072, Dettaglio, 4 frame, HQ NR, EDGE OFF, SR OFF, multibanda OFF, AF driver ON, benchmark completo (tutte le parti), JPEG stock stessa scena 12,5 MP se possibile.
2. Scena con scritte fini e superfici uniformi, luce stabile; se 12,53 MP non funziona ripetere a 8 MP e annotare errore.
3. Notte/HDR in test separato, verificare requested/effective ISO e tempi, prima di adottare esposizione manuale.
4. Per futura RC11: supporto OEM Extensions JPEG sperimentale, diagnostica UNISOC, correzione risoluzione e layout; nessun controllo proprietario scritto.

Fonti API: https://developer.android.com/reference/android/hardware/camera2/CameraMetadata ; https://developer.android.com/reference/android/hardware/camera2/CameraCharacteristics ; https://developer.android.com/reference/android/hardware/camera2/CameraExtensionCharacteristics .
Nessuna modifica alla RC10 o prova fisica aggiuntiva eseguita durante questo audit.
