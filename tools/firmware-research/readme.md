# NightStack Firmware Research — collector 0.1

Strumento di ricerca separato da NightStack. Python 3.9+ (solo standard library). Su Windows usare `py -3`, su Linux `python3`.

## Prima scelta: A32 pubblico, senza telefono

Dalla cartella estratta:

```
py -3 collect.py a32-public samsung-a32-public.zip
```

Su Linux:

```
python3 collect.py a32-public samsung-a32-public.zip
```

Tenta il download di 24 file selezionati dall'inventario pubblico A32. Il manifest indica errori, byte e SHA-256; nessun file non ELF viene accettato come libreria. La disponibilità degli URL dei singoli binari non è stata verificata. Se tutti falliscono, passare ad ADB. Il repository è https://github.com/Yenping0001/vendor_samsung_a32x (master; non corrispondenza garantita al firmware installato).

## Seconda scelta: componenti effettivamente installati

Installare Android Platform Tools da https://developer.android.com/tools/releases/platform-tools, aggiungere adb al PATH, abilitare Debug USB, collegare un solo dispositivo e autorizzare il proprio computer. Verificare `adb devices`. Eseguire, per ciascun telefono, un comando con nome diverso:

```
py -3 collect.py adb samsung-a32-camera.zip
py -3 collect.py adb samsung-a33-camera.zip
py -3 collect.py adb motorola-g14-camera.zip
```

Su Linux sostituire `py -3` con `python3`. Il collector usa soltanto getprop (quattro proprietà di modello/build), find nelle directory di sistema selezionate e pull. Non esegue root, flash, installazione, modifica impostazioni o firmware. Non raccoglie /data, /sdcard, persist, logcat, dumpsys o seriali. I file possono comunque contenere configurazioni OEM e identificativi: rivedere il manifest e il contenuto prima di condividere. Il filtro è euristico, non garantisce di trovare tutte le dipendenze; file non leggibili vengono segnalati. Su A32 preferire ROM stock. Spegnere Debug USB al termine, se non più necessario.

Non serve inviare gli APK già consegnati, né firmware interi. Per A33 e G14 preferire ADB. Se fallisce, conservare il pacchetto ufficiale della build installata sul proprio PC e ricavare le partizioni vendor/odm/system/system_ext/product offline, senza flash. Il collector 0.1 non estrae immagini sparse/super.

## Test e limiti

`python3 -m unittest -v` verifica filtro dei percorsi e nomi dei file selezionati. Nessuna prova fisica ADB o download riuscito in questo ambiente; non considerare il collector validato su dispositivo. Non esegue i binari raccolti e non li incorpora nell'APK NightStack.
