# 0.8.0 — Texture Preservation & Diagnostics

- CPU: filtro multiscala con shrinkage adattivo, denoise cromatico indipendente, nitidezza a due scale e protezione delle texture.
- Fusione: tolleranza al rumore più adattiva, robustezza rispetto alla stima corrente, raffinamento locale residuo a piena risoluzione nel motore a tessere non HDR.
- Diagnostica: frame ammessi, peso medio, tempo totale e spazio temporaneo, griglia di copertura esportabile.
- Benchmark opzionale: ZIP con tutti i JPEG della raffica, riferimento, stadi intermedi, finale e JSON. Codifica in streaming; budget cache aggiuntivo e pulizia.
- Tre preset nativi nelle impostazioni; preferenze preesistenti mantenute.
- Camera1 esclusiva, zero dipendenze runtime, Android 10+, versionCode 9, stesso package e workflow firma.
- GPU sperimentale conserva il filtro precedente; in benchmark si usa CPU. HDR integrale, AWB post-scatto e SR su cache non inclusi. Necessario collaudo Android.
