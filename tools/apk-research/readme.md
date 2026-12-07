# NightStack APK Research Toolkit 0.2

Strumenti di ricerca statica, solo per sviluppo, separati dal runtime Android.
Non eseguono, modificano, firmano o ricompilano gli APK. Non includono APK, DEX,
librerie o sorgenti decompilati di terzi. Usare su file di cui si dispone legittimamente.

## Requisiti
Python 3.11+ (stdlib soltanto). Per `native`, installare gli strumenti di sviluppo
`llvm-objdump`, `readelf`, `c++filt` e renderli disponibili nel PATH (Linux/WSL).
I comandi DEX funzionano anche su Windows con Python. Graphviz è opzionale per
visualizzare i file DOT. Nessuno strumento o libreria è una dipendenza di NightStack.

## Comandi

```sh
python -m unittest -v test_dex
python apk_audit.py index Camera_14.1.00.67.apk a33.sqlite
python apk_audit.py query a33.sqlite 'captureAvailableNotification|oisHallInfo' --limit 30
python apk_audit.py query a33.sqlite 'getLaplacianBlurScoreNV21' --kind call
python apk_audit.py flow Camera_14.1.00.67.apk 'AeAfManagerImpl;->isPossibleAfStateForCapture' flow
python apk_audit.py trace a33.sqlite 'EngineBlur;->e\(' --depth 2 --limit 40
python apk_audit.py trace a33.sqlite 'getLaplacianBlurScoreNV21' --direction in --depth 2
python apk_audit.py native Camera_14.1.00.67.apk librm_rapidmoments_jni_a.so 'getBlurScore|EngineBlur_getLaplacianBlurScoreNV21' native
```

Il comando `index` richiede un nome DB nuovo per evitare sovrascritture. Controlla
header, checksum SHA-1 e Adler-32 DEX; la tabella `metadata` registra SHA-256 APK.
Il DB contiene `methods`, `refs`, `errors`, `metadata`. Indici per nome e riferimenti.
`flow` produce IR testuale e grafi DOT. Offset `code_item` in byte DEX; PC in unità
DEX da 16 bit. `native` cerca simboli ELF di funzione definiti, ne demangla i nomi e
disassembla il range del simbolo mediante LLVM. Output locale di ricerca: non
includerlo indiscriminatamente nei sorgenti distribuiti.

## Precisione e limiti
- DEX standard 035/037/038/039/040 little-endian, non CompactDex/ODEX/DEX 041.
- Registri, letterali, riferimenti, rami e switch, catch e payload; unknown opcode
  segnalato come errore. Verifiche strutturali, non verifier DEX completo.
- CFG: blocchi base e archi normali; archi di eccezione conservativi per blocchi
  protetti, non analisi precisa di quali istruzioni possono lanciare ogni eccezione.
- Il grafo `trace` è di riferimenti simbolici, non di dispatch dinamico: non risolve
  override, reflection, JNI o callsite bootstrap. Un riferimento assente non prova
  l'assenza di esecuzione. Limite di profondità e nodi; metodi senza corpo non sono
  presenti nell'indice dei metodi definiti con codice. Method handle/callsite
  riportati con indice, non risolti semanticamente.
- IR a registri, non decompilazione Java strutturata, SSA o ricostruzione delle
  variabili originali. Il disassemblaggio ELF non è un decompilatore C++ e non
  recupera il codice delle librerie assenti, funzioni prive di simboli o destinazioni
  dinamiche con certezza. Non usare dati proprietari come configurazione runtime
  senza disponibilità, tipi e semantica verificati con API pubbliche e test propri.
- Non promette sicurezza su input malformati/ostili; usare in ambiente isolato e
  con limiti di risorse. Non è stato collaudato su Windows o tutti i formati ELF.

## Riferimenti pubblici
- https://source.android.com/docs/core/runtime/dex-format
- https://source.android.com/docs/core/runtime/dalvik-bytecode
- https://source.android.com/docs/core/runtime/instruction-formats
- https://llvm.org/docs/CommandGuide/llvm-objdump.html
- https://github.com/skylot/jadx (decompilatore Java maturo, complemento futuro)

## Validazione del ciclo
Otto test unitari sintetici passati. Indicizzazione/CFG su quattro APK reali
(A33, A32, Samsung .79, G14), estrazione mirata di metodi A33, trace limitato, disassemblaggio
mirato ARM64 delle funzioni blur e SuperNight. Dettagli in `audit.md` (ciclo iniziale) e `../../docs/research/samsung-camera-13.1.01.79.md` (estensione).

## Confronto tra indici (0.2)
`python3 compare_indexes.py --help`: confronto in sola lettura dei riferimenti simbolici, filtrati per regex. Non implica uso effettivo in esecuzione o disponibilità sul dispositivo.
