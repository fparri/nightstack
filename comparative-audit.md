# NightStack — Audit comparativo e piano di validazione

Perimetro: Samsung A32 13.1.01.17, Samsung Camera 13.1.01.79, Samsung A33 14.1.00.67, Motorola G14 9.0.30.25 e Open Camera 1.57 (sorgente). Escluse versioni non pertinenti ai tre dispositivi di riferimento. Compatibilità della .79 non verificata su telefono; conservata come riferimento di ricerca, non come APK da installare.

| APK | Metodi | Istruzioni/payload | Blocchi | Riferimenti | Errori rilevati |
|---|---:|---:|---:|---:|---:|
| Samsung .17 | 113897 | 1541945 | 333563 | 814019 | 0 |
| Samsung .79 | 123247 | 1665507 | 356739 | 883134 | 0 |
| Samsung A33 | 125149 | 1702780 | 368665 | 904298 | 0 |
| Motorola G14 | 26961 | 470183 | 111257 | 239818 | 0 |
| Totale | 389254 | 5380415 | 1170224 | 2841269 | 0 |

Indice e CFG statici, non esecuzione dinamica; Open Camera separatamente analizzato dal sorgente, licenza GPLv3 o successiva. Nessun sorgente OEM o GPL copiato. Gli indici locali contengono riferimenti proprietari, non redistribuirli nel progetto.

## Sintesi delle evidenze
| Tema | Evidenza | Decisione NightStack / criterio |
|---|---|---|
| AF | A32: prove reali RC7/8 mostrano perdita di nitidezza nel passaggio AF confermato a manuale su lente non calibrata; Open Camera: incompatibilità Samsung e gestione preview. Motorola: transizione HDR/ZSL con lock differito. | Conservare protezione AF RC9; freschezza dei risultati per generazione/configurazione. Test tap, blocco e fallback su tre telefoni. |
| ISP | A32: evidenza reale HQ/FAST vs edge OFF; Open Camera conserva controlli ISP in alcuni Samsung. | Non estendere FAST a nuovi SoC senza self-test; profilo in base a capacità e risposte effettive. |
| OIS | A33: metadati OEM e passaggio dati a nodi nativi; Android offre modo e campioni standard. | Prima inventario standard, poi richiesta e risultato effettivo OIS; A/B statico e soggetto mobile, gyro e SR; nessuna lettura massiva di telemetria vendor non necessaria. |
| Qualità frame | Tre Samsung: libreria Rapid Moment identica con varianza Laplaciana confermata nativamente; RC9 ha già FocusMetric. | Ablation sul piano Y, ranking frame e velocità, sensibilità rumore/edge; non sostituire default senza prove. |
| Notte | Samsung .17/.79/A33: fusione incompleta finalizzabile, input progressivi. Open Camera: adattamento frame a luce. | Separare termina/salva da annulla; validare frame utili e limiti. Profilare lavoro progressivo. |
| HDR/texture | Samsung: refFrameIndex/regioni valide e input nativi; Open Camera: robustezza temporale e stima risposta esposizione. | Confrontare Wiener/texture e risposta YUV su benchmark completo; misurare ghosting, rumore, colore, clipping e tempi. |
| UI e code | Samsung: limite pending e percorsi miniature; Motorola: readiness callback. Open Camera: coda bounded. | Callback pubblici e buffer ricevuti, budget bytes/termica/disco; una elaborazione attiva e al massimo un job pendente sperimentale. Miniatura provvisoria per scatto; niente executor illimitato. |
| Alta risoluzione | Motorola: ID speciali 37/39 e sprdUtrlSize; Samsung A33: remosaic crop. | Solo ID e stream pubblicamente dichiarati e validati; non forzare ID/tag. Non confondere remosaic, SR e nativo. |
| Volti | Samsung local tone map riceve coordinate; non noto algoritmo. | Sviluppo autonomo con ROI facciali affidabili, test incarnati e fallback. |

## Priorità per la prossima release (proposte, non implementate)
P0: compilazione/lint/firma, benchmark completo A32 AF+FAST, inventario e self-test A33/G14, almeno una foto originale comparabile e benchmark standard per ciascuno; profilare tempi ARM e regressioni. P1: diagnostica OIS e UNISOC, transizioni asincrone e AF, efficienza warp/accumulo e buffer, esperimenti fusione selettiva e qualità; anteprima provvisoria e arresto sicuro con gate. P2: code di scatti sovrapposte, metadati vendor avanzati, alta risoluzione e tone mapping volto solo con evidenze. Questa sequenza prudente evita di cambiare numerosi percorsi contemporaneamente prima della validazione fisica.

## Protocollo multipiattaforma
Una sola app Java/C++ Camera2, nessuna dipendenza runtime. A32 = baseline e regressioni; A33 = OIS/Exynos e scalabilità; G14 = UNISOC e risorse più limitate. Rilevare capacità reali per ID e sessione, non solo modello o SoC. Stessa scena, illuminazione, esposizione, risoluzione e configurazione per A/B; tempi ripetuti; misure di dettaglio non equivalgono a MTF; confronto JPEG originale non ground truth. Non dichiarare compatibilità se non collaudata. Tutti gli audit sono statici; nessun nuovo APK NightStack o benchmark fisico prodotto da questo ciclo.

Fonti esterne: Android Camera2 CaptureResult https://developer.android.com/reference/android/hardware/camera2/CaptureResult ; ImageReader https://developer.android.com/reference/android/media/ImageReader ; ulteriori fonti nei singoli audit e master prompt. Toolkit riproducibile in `tools/apk-research/`.

## Aggiornamento RC11
Perimetro allargato alle evidenze dei firmware MediaTek/Exynos/UNISOC e al sorgente Photon Camera 1.29.3; indice completo [firmware-index.md](firmware-index.md) e [rc11-research.md](rc11-research.md). Non confondere evidenze statiche, benchmark dichiarati da terzi e misure proprie.
