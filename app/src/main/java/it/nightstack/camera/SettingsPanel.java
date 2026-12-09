package it.nightstack.camera;

import android.app.Activity;
import android.content.SharedPreferences;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import static it.nightstack.camera.CameraUi.*;

/** Progressive disclosure: photographic preferences first, technical overrides in Laboratory. */
final class SettingsPanel {
    private final CameraUi ui;
    private final Activity activity;
    private final SharedPreferences prefs;
    private final CaptureSettings config;
    private final boolean superAllowed;
    private final String budget;
    private final Runnable onSaved, diagnostics, info;

    SettingsPanel(Activity activity,boolean superAllowed,String budget,Runnable onSaved,Runnable diagnostics,Runnable info){
        this.activity=activity;this.ui=new CameraUi(activity);this.prefs=activity.getPreferences(0);
        this.config=CaptureSettings.read(prefs,superAllowed);this.superAllowed=superAllowed;this.budget=budget;
        this.onSaved=onSaved;this.diagnostics=diagnostics;this.info=info;
    }
    private int dp(float v){return ui.dp(v);}
    private LinearLayout panel(){LinearLayout group=new LinearLayout(activity);group.setOrientation(LinearLayout.VERTICAL);group.setPadding(0,dp(12),0,dp(8));return group;}
    private void label(LinearLayout root,String value,boolean heading){TextView t=ui.text(value,heading?16:13,heading?INK:MUTED,heading);t.setGravity(Gravity.START);t.setAccessibilityHeading(heading);t.setPadding(dp(4),dp(8),dp(4),dp(6));root.addView(t);}
    private LinearLayout section(LinearLayout parent,String name){
        LinearLayout group=panel();group.setVisibility(View.GONE);
        TextView header=ui.button(name+"  +",()->{});
        header.setAccessibilityHeading(true);header.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        header.setOnClickListener(v->{boolean show=group.getVisibility()!=View.VISIBLE;group.setVisibility(show?View.VISIBLE:View.GONE);header.setText(name+(show?"  −":"  +"));header.setContentDescription(name+(show?", espanso":", compresso"));});
        header.setContentDescription(name+", compresso");parent.addView(header);parent.addView(group);return group;
    }
    private TextView button(String name,Runnable action){return ui.button(name,action);}
    private Switch toggle(LinearLayout root,String name,boolean checked){Switch s=new Switch(activity);s.setText(name);s.setTextColor(INK);s.setTextSize(14);s.setPadding(dp(4),dp(8),dp(4),dp(8));s.setMinHeight(dp(48));s.setChecked(checked);root.addView(s,new LinearLayout.LayoutParams(-1,-2));return s;}
    private Spinner choice(LinearLayout root,String name,String[] values,int selected){label(root,name,true);Spinner s=new Spinner(activity);s.setAdapter(new ArrayAdapter<>(activity,android.R.layout.simple_spinner_dropdown_item,values));s.setSelection(Math.max(0,Math.min(values.length-1,selected)));s.setMinimumHeight(dp(48));s.setContentDescription(name);root.addView(s,new LinearLayout.LayoutParams(-1,-2));return s;}
    private SeekBar slider(LinearLayout root,String name,int value){TextView t=ui.text(name+" · "+value+"%",14,INK,true);t.setGravity(Gravity.START);root.addView(t);SeekBar b=new SeekBar(activity);b.setMax(100);b.setProgress(value);b.setContentDescription(name+" · "+value+"%");root.addView(b,new LinearLayout.LayoutParams(-1,dp(48)));b.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar x,int v,boolean user){t.setText(name+" · "+v+"%");x.setContentDescription(name+" · "+v+"%");}public void onStartTrackingTouch(SeekBar x){}public void onStopTrackingTouch(SeekBar x){}});return b;}
    private static int index(int[] values,int value,int fallback){for(int i=0;i<values.length;i++)if(values[i]==value)return i;return fallback;}
    void show(){
        CameraScreen screen=new CameraScreen(activity,"Impostazioni");
        LinearLayout navigation=new LinearLayout(activity);navigation.setOrientation(LinearLayout.VERTICAL);screen.body.addView(navigation);
        LinearLayout photo=panel(),interfaccia=panel(),performance=panel(),lab=panel();
        LinearLayout[] panels={photo,interfaccia,performance,lab};
        String[] names={"Fotografia","Interfaccia","Prestazioni","Laboratorio"};
        String[] descriptions={"Resa e originali","Strumenti di anteprima","Qualità file e spazio temporaneo","Controlli manuali, modalità avanzate e test"};
        int[] icons={R.drawable.ic_pro_focus,R.drawable.ic_pro_grid,R.drawable.ic_pro_rapid,R.drawable.ic_pro_pro};
        LinearLayout content=panel();screen.body.addView(content);
        TextView back=button("‹  Tutte le impostazioni",()->{content.setVisibility(View.GONE);navigation.setVisibility(View.VISIBLE);});content.addView(back);content.setVisibility(View.GONE);
        for(int i=0;i<panels.length;i++){final int k=i;TextView item=screen.option(navigation,names[i],descriptions[i],false,()->{navigation.setVisibility(View.GONE);content.setVisibility(View.VISIBLE);for(int j=0;j<panels.length;j++)panels[j].setVisibility(j==k?View.VISIBLE:View.GONE);});item.setCompoundDrawablesWithIntrinsicBounds(icons[i],0,0,0);item.setCompoundDrawablePadding(dp(12));content.addView(panels[i]);panels[i].setVisibility(View.GONE);}
        navigation.addView(button("Informazioni fotocamera",info));
        Fusion.Options o=config.options;
        Spinner look=choice(photo,"Resa fotografica",CaptureSettings.LOOK_NAMES,config.lookProfile);
        label(photo,"I profili adattano nitidezza e rumore in Auto, Notte, HDR e Ritratto. Manuale, Dettaglio e Anti-rumore conservano i valori del Laboratorio.",false);
        SeekBar portrait=slider(photo,"Sfocatura Ritratto",prefs.getInt("portraitStrength",55));
        label(photo,"Ritratto: sfocatura circolare con maschera guidata dai contorni, dal volto o dal tocco. Non è una mappa di profondità.",false);
        Switch provisional=toggle(photo,"Miniatura provvisoria · prova",prefs.getBoolean("provisionalPreview",false));
        Switch original=toggle(photo,"Conserva originale per il confronto",config.keepOriginal);
        Switch grid=toggle(interfaccia,"Griglia",prefs.getBoolean("grid",false)),hist=toggle(interfaccia,"Istogramma",prefs.getBoolean("histogram",false)),zebra=toggle(interfaccia,"Zebra",prefs.getBoolean("zebra",false)),peaking=toggle(interfaccia,"Focus peaking",prefs.getBoolean("peaking",false)),level=toggle(interfaccia,"Livella elettronica",prefs.getBoolean("level",false));
        int[] qualities={90,94,96,98,99};Spinner quality=choice(performance,"Qualità JPEG",new String[]{"90 · compatta","94 · alta","96 · consigliata","98 · molto alta","99 · massima"},index(qualities,config.jpegQuality,2));
        int[] limits={512,1024,2048,4096,8192};Spinner cap=choice(performance,"Limite spazio temporaneo",new String[]{"512 MiB","1 GiB","2 GiB","4 GiB","8 GiB"},index(limits,config.cacheMiB,1));
        label(performance,"Il motore usa tessere su cache e adatta la dimensione alla memoria. I file temporanei vengono eliminati a fine sessione.",false);
        label(lab,"Camera2 YUV · unica API di acquisizione",true);
        LinearLayout night=section(lab,"Notte e super-risoluzione"),render=section(lab,"Sviluppo e fusione"),acq=section(lab,"AF, ISP e acquisizione"),diag=section(lab,"Benchmark e diagnostica");
        
        Switch early=toggle(night,"Notte · termina e salva (prova)",prefs.getBoolean("earlyStopExperimental",false));
        label(night,"Acquisizione per gruppi: almeno 4 fotogrammi coerenti e AF confermato. Può rallentare la raffica. Ancore diagnostiche incompatibili.",false);
        Switch mixedAnchors=toggle(night,"Ancore brevi Notte · benchmark Completo",prefs.getBoolean("camera2MixedAnchors",false));
        int[] frameCaps={12,16,24};Spinner frameCap=choice(night,"Massimo automatico Notte YUV",new String[]{"12 fotogrammi","16 fotogrammi","24 fotogrammi"},index(frameCaps,prefs.getInt("camera2MaxFrames",12),0));
        Spinner nativeYuv=choice(night,"Motore Notte",new String[]{"Automatico · YUV se coerente","RGB alta precisione","YUV diretto"},Math.max(0,Math.min(2,prefs.getInt("nightFusionPolicy",0))));
        Switch spatial=toggle(night,"Sviluppo YUV direzionale · sperimentale",prefs.getBoolean("adaptiveSpatialFusion",false));Spinner chroma=choice(night,"Denoise cromatico · solo YUV direzionale",new String[]{"Bilaterale · baseline","Haar 2 livelli · prova","Piramide 2 livelli · prova"},prefs.getInt("chromaMethod",0));spatial.setEnabled(nativeYuv.getSelectedItemPosition()!=1);chroma.setEnabled(spatial.isEnabled()&&spatial.isChecked());spatial.setOnCheckedChangeListener((v,on)->chroma.setEnabled(on&&spatial.isEnabled()));nativeYuv.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onItemSelected(android.widget.AdapterView<?> a,android.view.View v,int pos,long id){spatial.setEnabled(pos!=1);chroma.setEnabled(pos!=1&&spatial.isChecked());}public void onNothingSelected(android.widget.AdapterView<?> a){}});
        int[] ceilings={0,60,100,200,400};Spinner ceiling=choice(night,"Limite esposizione Camera2 Notte",new String[]{"Automatico · stabilità","60 ms","100 ms","200 ms","400 ms · solo supporto stabile"},index(ceilings,prefs.getInt("camera2CeilingMs",0),0));
        label(night,"Anteprima persistente quando compatibile, sessione separata altrimenti. Ancore brevi solo diagnostiche. Il limite automatico scende a 100 ms quando il telefono non è stabile.",false);
        Switch sr=toggle(night,"Super-risoluzione · solo Dettaglio",prefs.getBoolean("super",false));sr.setEnabled(superAllowed);
        int[] scales={8,6,5,0};Spinner scale=choice(night,"Fattore SR",new String[]{"2×","1,5×","1,25×","Automatica"},index(scales,o.srScaleQuarter,0));scale.setEnabled(superAllowed&&sr.isChecked());sr.setOnCheckedChangeListener((v,on)->scale.setEnabled(superAllowed&&on));
        label(render,"Impostazioni manuali · Auto, Notte e HDR usano la resa scelta; per i valori esatti seleziona Manuale. Il filtro Notte usa il valore scelto come intensità complessiva; Dettaglio e HDR non lo applicano.",false);
        SeekBar sharp=slider(render,"Nitidezza",o.sharp),noise=slider(render,"Anti-rumore",o.noise),hdr=slider(render,"Intensità HDR",o.hdr),ghost=slider(render,"Correzione movimento",o.ghost);
        Switch af=toggle(render,"Blocca fuoco durante la raffica",config.lockFocus),awb=toggle(render,"Blocca bilanciamento del bianco",config.lockWhite),best=toggle(render,"Seleziona riferimento e scarta mossi",o.best),rotation=toggle(render,"Compensa rotazioni",o.rotation);
        Switch nativeHdr=toggle(render,"Accumulo HDR C++ · sperimentale",prefs.getBoolean("nativeHdrExperimental",false));
        Switch hdrAdaptive=toggle(render,"HDR adattivo · esposizioni",config.adaptiveHdr);label(render,"L’intensità HDR regola la compressione delle alte luci e la fusione; la resa tonale si adatta alla scena. HDR adattivo modifica la scelta delle esposizioni.",false);Switch nightAdaptive=toggle(render,"Schiarimento Notte extra · sperimentale",o.adaptiveNight);
        label(performance,"Motore regionale su cache · automatico",false);
        Switch gpu=toggle(render,"GPU sperimentale",config.gpuEnabled),bands=toggle(render,"Fusione multifrequenza sperimentale",o.multiBand);
        Spinner nvRange=choice(render,"Conversione NV21",new String[]{"Automatica","Full range 0–255","Limited range 16–235"},prefs.getInt("nvRangeMode",0));
        label(acq,"Acquisizione · confronti hardware",true);
        label(acq,"Risoluzioni massime visibili solo se supportate; selezione manuale. Gli altri esperimenti sono disattivati inizialmente: provali uno alla volta. AF non calibrato: blocco driver protetto anche se il selettore è spento. Il riuso manuale richiede calibrazione completa e preferenza AF disattivata. Nitidezza adattiva: prova Dettaglio su HAL con tag MediaTek, senza SR; conserva le scelte manuali.",false);
        Switch maxRes=toggle(acq,"Risoluzioni massime del sensore (API 31+)",prefs.getBoolean("maximumResolutionExperimental",true));maxRes.setEnabled(android.os.Build.VERSION.SDK_INT>=31);
        Switch reuseAf=toggle(acq,"Riusa fuoco continuo confermato",prefs.getBoolean("adaptiveFocusExperimental",false));
        Switch preserveAf=toggle(acq,"Preferisci blocco AF del driver",prefs.getBoolean("preserveAfExperimental",true));
        Switch flicker=toggle(acq,"Anti-sfarfallio manuale adattivo",prefs.getBoolean("antiFlickerExperimental",false));
        Switch faces=toggle(acq,"Notte · limita esposizione con volti rilevati",prefs.getBoolean("faceAwareExperimental",false));
        Switch motion=toggle(acq,"Notte · limita mosso da anteprima (prova)",prefs.getBoolean("motionMeteringExperimental",false));
        Switch io=toggle(acq,"Worker YUV separato",prefs.getBoolean("separateIoExperimental",false));
        Spinner isp=choice(acq,"Denoise ISP",new String[]{"Alta qualità · baseline","Rapido · FAST","Disattivato · OFF","Minimo · MINIMAL"},Math.max(0,Math.min(3,prefs.getInt("ispNoiseExperimental",0))));
        Spinner ois=choice(acq,"Stabilizzazione ottica · prova",new String[]{"Driver · predefinita","ON se supportata","OFF se supportata"},Math.max(0,Math.min(2,prefs.getInt("oisPreference",0))));
        Switch oisData=toggle(acq,"OIS · campioni diagnostici (prova)",prefs.getBoolean("oisTelemetry",false));
        Spinner edge=choice(acq,"Nitidezza ISP",new String[]{"OFF · baseline","FAST","HIGH_QUALITY","Adattiva · Dettaglio (compatibile)"},Math.max(0,Math.min(3,prefs.getInt("ispEdgeExperimental",0))));
        label(acq,"Maximum Resolution: selezione manuale, solo Dettaglio; i JPEG/RAW e le estensioni OEM sono per ora inventariati. Le impostazioni non supportate mantengono il comportamento di base.",false);

        Spinner benchmarkLevel=choice(diag,"Contenuto benchmark",new String[]{"Leggero · report e JPEG","Standard · anche fasi","Completo · anche raffica (ZIP separati)"},prefs.getInt("benchmarkLevel",1));
        Switch benchmark=toggle(diag,"Esporta benchmark (ZIP)",config.benchmarkEnabled),lossless=toggle(diag,"Fasi benchmark PNG",config.benchmarkLossless);lossless.setEnabled(benchmark.isChecked());benchmark.setOnCheckedChangeListener((v,on)->lossless.setEnabled(on));
        label(diag,"Benchmark più lento e ingombrante. Verifica i metadati dei file prima di condividere lo ZIP.",false);
        diag.addView(button("Analisi ultimo scatto",diagnostics));label(diag,budget,false);
        screen.footer.addView(button("Ripristina",()->{look.setSelection(1);original.setChecked(true);grid.setChecked(false);hist.setChecked(false);zebra.setChecked(false);peaking.setChecked(false);level.setChecked(false);quality.setSelection(2);cap.setSelection(1);portrait.setProgress(55);provisional.setChecked(false);early.setChecked(false);mixedAnchors.setChecked(false);frameCap.setSelection(0);nativeYuv.setSelection(0);spatial.setChecked(false);chroma.setSelection(0);ceiling.setSelection(0);sr.setChecked(false);scale.setSelection(3);sharp.setProgress(35);noise.setProgress(50);hdr.setProgress(65);ghost.setProgress(70);af.setChecked(true);awb.setChecked(true);best.setChecked(true);rotation.setChecked(true);hdrAdaptive.setChecked(true);nativeHdr.setChecked(false);nightAdaptive.setChecked(false);gpu.setChecked(false);bands.setChecked(false);nvRange.setSelection(0);maxRes.setChecked(true);reuseAf.setChecked(false);preserveAf.setChecked(true);edge.setSelection(0);flicker.setChecked(false);faces.setChecked(false);motion.setChecked(false);io.setChecked(false);isp.setSelection(0);ois.setSelection(0);oisData.setChecked(false);benchmark.setChecked(false);benchmarkLevel.setSelection(1);lossless.setChecked(false);}),new LinearLayout.LayoutParams(0,dp(56),1));
        screen.footer.addView(button("Salva",()->{
            prefs.edit().putBoolean("provisionalPreview",provisional.isChecked()).putBoolean("earlyStopExperimental",early.isChecked()).putInt("oisPreference",ois.getSelectedItemPosition()).putBoolean("oisTelemetry",oisData.isChecked()).putBoolean("maximumResolutionExperimental",maxRes.isChecked()).putBoolean("adaptiveFocusExperimental",reuseAf.isChecked()).putBoolean("preserveAfExperimental",preserveAf.isChecked()).putInt("ispEdgeExperimental",edge.getSelectedItemPosition()).putBoolean("antiFlickerExperimental",flicker.isChecked()).putBoolean("faceAwareExperimental",faces.isChecked()).putBoolean("motionMeteringExperimental",motion.isChecked()).putBoolean("separateIoExperimental",io.isChecked()).putInt("ispNoiseExperimental",isp.getSelectedItemPosition()).remove("camera2Enabled").remove("camera2NativePreview").putInt("portraitStrength",portrait.getProgress()).putBoolean("camera2MixedAnchors",mixedAnchors.isChecked()).putInt("camera2MaxFrames",frameCaps[frameCap.getSelectedItemPosition()]).remove("nativeYuvFusion").putInt("nightFusionPolicy",nativeYuv.getSelectedItemPosition()).putBoolean("adaptiveSpatialFusion",nativeYuv.getSelectedItemPosition()!=1&&spatial.isChecked()).putInt("chromaMethod",chroma.getSelectedItemPosition()).putInt("camera2CeilingMs",ceilings[ceiling.getSelectedItemPosition()]).putInt("lookProfile",look.getSelectedItemPosition()).putBoolean("original",original.isChecked()).putBoolean("grid",grid.isChecked()).putBoolean("histogram",hist.isChecked()).putBoolean("zebra",zebra.isChecked()).putBoolean("peaking",peaking.isChecked()).putBoolean("level",level.isChecked()).putInt("jpegQuality",qualities[quality.getSelectedItemPosition()]).putInt("cacheMiB",limits[cap.getSelectedItemPosition()]).putBoolean("super",sr.isChecked()).putInt("srScaleQuarter",scales[scale.getSelectedItemPosition()]).putInt("sharp",sharp.getProgress()).putInt("noise",noise.getProgress()).putInt("hdr",hdr.getProgress()).putInt("ghost",ghost.getProgress()).putBoolean("focusLock",af.isChecked()).putBoolean("whiteLock",awb.isChecked()).putBoolean("best",best.isChecked()).putBoolean("rotation",rotation.isChecked()).putBoolean("adaptiveHdr",hdrAdaptive.isChecked()).putBoolean("nativeHdrExperimental",nativeHdr.isChecked()).putBoolean("adaptiveNight",nightAdaptive.isChecked()).remove("engineMode").remove("decodedCacheMode").putBoolean("gpu",gpu.isChecked()).putBoolean("multiBand",bands.isChecked()).putInt("nvRangeMode",nvRange.getSelectedItemPosition()).putInt("benchmarkLevel",benchmarkLevel.getSelectedItemPosition()).putBoolean("benchmark",benchmark.isChecked()).putBoolean("benchmarkLossless",lossless.isChecked()).apply();
            screen.dismiss();onSaved.run();
        }),new LinearLayout.LayoutParams(0,dp(56),1));screen.show();
    }
}
