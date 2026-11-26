package it.nightstack.camera;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.hardware.Camera;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@SuppressWarnings("deprecation")
public class MainActivity extends Activity implements TextureView.SurfaceTextureListener {
    private static final int BG=0xff101418,PANEL=0xff242a32,INK=0xffeef2f7,MUTED=0xffbdc6d0,ACCENT=0xffb9dfff,ON_ACCENT=0xff123347;
    private static boolean cacheScavenged;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private TextureView texture;
    private FrameLayout viewfinder;
    private TextView status,detail,modeLabel,shutter,gallery,info,cancel,settings,resolutionButton;
    private ProgressBar progress;
    private final TextView[] countButtons=new TextView[3], toneButtons=new TextView[5];
    private final int[] frameCounts={4,8,12};
    private static final String[] MODE_NAMES={"Naturale","Notte","HDR+","Dettaglio","Anti-rumore"};
    private static final String[] MODE_HINTS={"Fusione neutra","Recupero ombre e fusione","Esposizioni multiple, se supportate","Nitidezza adattiva e risoluzione maggiore, se disponibile","Fusione e filtro preserva-bordi"};
    private Fusion.Mode mode=Fusion.Mode.NIGHT;
    private Camera camera;
    private Camera.CameraInfo cameraInfo;
    private Camera.Size previewSize,pictureSize;
    private int displayOrientation=90,deviceOrientation=0,selected=1,outputLimit=6000000,detailLimit=6000000;
    private boolean resumed=false,previewing=false;
    private OrientationEventListener orientation;
    private Session active;
    private Uri lastUri,lastOriginal;
    private Fusion.Options options;
    private int jpegQuality=96;
    private boolean decodedCacheEnabled=false,benchmarkLossless=false;
    private boolean lockFocus=true,lockWhite=true,keepOriginal=false;
    private boolean superAllowed,gpuEnabled,benchmarkEnabled;
    private String lastDiagnostics="Nessuna analisi disponibile";
    private int engineMode=0,cacheMiB=1024; // Auto, RAM, Ibrido, Disco
    private static final String[] ENGINE_NAMES={"Automatico","RAM – Prestazioni","Ibrido – RAM + cache","Disco – Massima risoluzione"};
    private int srLimit=1000000,requestedWidth,requestedHeight;
    private android.app.Dialog comparisonDialog;
    private boolean loadingComparison;
    private LinearLayout root,controls,content;
    private View focusRing;
    
    private GyroTracker gyro;
    
    private static final class Shot {
        final File file;final double ev,score;
        Shot(File f,double ev,double score){this.file=f;this.ev=ev;this.score=score;}
    }
    private void loadOptions(){android.content.SharedPreferences p=getPreferences(0);benchmarkLossless=p.getBoolean("benchmarkLossless",false);decodedCacheEnabled=p.getBoolean("decodedCache",false);jpegQuality=Math.max(80,Math.min(99,p.getInt("jpegQuality",96)));options=new Fusion.Options(p.getInt("sharp",35),p.getInt("noise",50),p.getInt("hdr",65),p.getInt("ghost",70),p.getBoolean("best",true),p.getBoolean("rotation",true),superAllowed&&p.getBoolean("super",false),p.getBoolean("multiBand",false));lockFocus=p.getBoolean("focusLock",true);lockWhite=p.getBoolean("whiteLock",true);keepOriginal=p.getBoolean("original",true);gpuEnabled=p.getBoolean("gpu",false);benchmarkEnabled=p.getBoolean("benchmark",false);lastDiagnostics=p.getString("lastDiagnostics","Nessuna analisi disponibile");engineMode=Math.max(0,Math.min(3,p.getInt("engineMode",0)));cacheMiB=Math.max(512,Math.min(8192,p.getInt("cacheMiB",1024)));}

    private static final class Session {
        final int total,rotation,maxPixels; final Fusion.Mode mode;
        int exactWidth,exactHeight,tile; long cacheCap; boolean disk,benchmark,benchmarkLossless,decodedCacheRequested,decodedCacheUsed; long decodedCacheNanos; String decodedCacheNote="",gpuTemporalNote=""; int gpuTemporalDispatches; long startNanos=System.nanoTime(); int jpegQuality=96; long acquisitionNanos,processingNanos,encodeNanos; DiskFusion.Timing timing; double superCoverage;
        int baseEv,minEv,maxEv;float evStep;boolean bracketAvailable,baseEvKnown,exifWarning,gpuRequested,gpuUsed;
        volatile boolean cancelled;
        int captured,serial,movingWindows;
        Fusion fusion; // accessed only on worker
        final ArrayList<Shot> shots=new ArrayList<>();
        final Fusion.Options options;final boolean lockFocus,lockWhite,keepOriginal;
        boolean focusPending=false;String previousFocus;
        File folder;
        void cleanup(){for(Shot x:shots)x.file.delete();shots.clear();if(folder!=null){File[] files=folder.listFiles();if(files!=null)for(File f:files)f.delete();folder.delete();folder=null;}fusion=null;}
        Session(int n,int rotation,Fusion.Mode mode,int maxPixels,Fusion.Options options,boolean af,boolean awb,boolean original){this.total=n;this.rotation=rotation;this.mode=mode;this.maxPixels=maxPixels;this.options=options;lockFocus=af;lockWhite=awb;keepOriginal=original;}
    }
    private int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        android.app.ActivityManager am=(android.app.ActivityManager)getSystemService(ACTIVITY_SERVICE);
        if(am!=null){int heap=am.getMemoryClass();superAllowed=heap>=128;srLimit=heap>=512?3000000:heap>=384?2500000:heap>=256?1800000:1000000;if(heap<192)outputLimit=3000000;detailLimit=heap>=384?10000000:heap>=256?8000000:outputLimit;}
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if(Build.VERSION.SDK_INT>=30)getWindow().setDecorFitsSystemWindows(false);
        else getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        getWindow().setStatusBarColor(Color.TRANSPARENT);getWindow().setNavigationBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarContrastEnforced(false);
        String uri=getPreferences(0).getString("last",null);if(uri!=null)lastUri=Uri.parse(uri);
        selected=Math.max(0,Math.min(2,getPreferences(0).getInt("count",1)));mode=Fusion.Mode.values()[Math.max(0,Math.min(4,getPreferences(0).getInt("mode",getPreferences(0).getBoolean("night",true)?1:0)))];
        String original=getPreferences(0).getString("lastOriginal",null);if(original!=null)lastOriginal=Uri.parse(original);
        loadOptions();requestedWidth=getPreferences(0).getInt("pictureWidth",0);requestedHeight=getPreferences(0).getInt("pictureHeight",0);
        if(!cacheScavenged){cacheScavenged=true;File cache=new File(getCacheDir(),"bursts");File[] abandoned=cache.listFiles();if(abandoned!=null)for(File dir:abandoned){File[] files=dir.listFiles();if(files!=null)for(File f:files)f.delete();dir.delete();}}
        gyro=new GyroTracker(this);
        buildUi();
        orientation=new OrientationEventListener(this){@Override public void onOrientationChanged(int degrees){if(degrees!=ORIENTATION_UNKNOWN)deviceOrientation=((degrees+45)/90*90)%360;}};
        if(checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.CAMERA},11);
    }
    private GradientDrawable shape(int color,float radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    private GradientDrawable outline(int color,int border,float radius){GradientDrawable d=shape(color,radius);d.setStroke(dp(1),border);return d;}
    private android.graphics.drawable.RippleDrawable ripple(int color,float radius){return new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x3888b9d4),shape(color,radius),shape(Color.WHITE,radius));}
    private TextView text(String label,int sp,int color,boolean bold){TextView t=new TextView(this);t.setText(label);t.setTextSize(sp);t.setTextColor(color);t.setGravity(Gravity.CENTER);if(bold)t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));return t;}
    private TextView button(String label,Runnable action){android.widget.Button t=new android.widget.Button(this);t.setText(label);t.setAllCaps(false);t.setTextSize(14);t.setTextColor(INK);t.setGravity(Gravity.CENTER);t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));t.setStateListAnimator(null);t.setMinimumWidth(0);t.setMinWidth(0);t.setMinHeight(dp(48));t.setMinimumHeight(dp(48));t.setPadding(dp(10),dp(6),dp(10),dp(6));t.setBackground(ripple(PANEL,24));t.setClickable(true);t.setFocusable(true);t.setOnClickListener(v->action.run());return t;}
    private LinearLayout row(){LinearLayout r=new LinearLayout(this);r.setOrientation(LinearLayout.HORIZONTAL);r.setGravity(Gravity.CENTER_VERTICAL);return r;}
    private void weighted(LinearLayout r,View v){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);p.setMargins(dp(3),0,dp(3),0);r.addView(v,p);}
    private void buildUi(){
        root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(BG);root.setPadding(dp(12),dp(6),dp(12),dp(8));
        root.setOnApplyWindowInsetsListener((v,insets)->{
            int l,t,r,b;
            if(Build.VERSION.SDK_INT>=30){android.graphics.Insets i=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());l=i.left;t=i.top;r=i.right;b=i.bottom;}
            else{l=insets.getSystemWindowInsetLeft();t=insets.getSystemWindowInsetTop();r=insets.getSystemWindowInsetRight();b=insets.getSystemWindowInsetBottom();}
            v.setPadding(l+dp(12),t+dp(6),r+dp(12),b+dp(8));return insets;
        });
        LinearLayout top=row();LinearLayout brand=new LinearLayout(this);brand.setOrientation(LinearLayout.VERTICAL);
        TextView title=text("NightStack",22,INK,true);title.setGravity(Gravity.START);brand.addView(title);
        TextView sub=text("Camera computazionale",12,MUTED,true);sub.setGravity(Gravity.START);sub.setLetterSpacing(.02f);brand.addView(sub);
        top.addView(brand,new LinearLayout.LayoutParams(0,-2,1));info=button("?",this::showInfo);info.setContentDescription("Informazioni e diagnostica");top.addView(info,new LinearLayout.LayoutParams(dp(48),dp(48)));settings=button("⚙",this::showSettings);settings.setContentDescription("Impostazioni avanzate");top.addView(settings,new LinearLayout.LayoutParams(dp(48),dp(48)));root.addView(top,new LinearLayout.LayoutParams(-1,-2));
        content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);root.addView(content,new LinearLayout.LayoutParams(-1,0,1));
        viewfinder=new FrameLayout(this);viewfinder.setBackground(shape(Color.BLACK,22));viewfinder.setClipToOutline(true);
        texture=new TextureView(this);texture.setSurfaceTextureListener(this);viewfinder.addView(texture,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
        viewfinder.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{if(r-l!=or-ol||b-t!=ob-ot)fitPreview();});
        texture.setOnClickListener(v->focus());texture.setOnTouchListener((v,event)->{if(event.getAction()==MotionEvent.ACTION_UP){if(active==null){showFocusRing(event.getX()+texture.getLeft(),event.getY()+texture.getTop());focusAt(event.getX(),event.getY());}return true;}return true;});texture.setContentDescription("Anteprima fotocamera, tocca il punto da mettere a fuoco");
        modeLabel=text("●  NIGHT  ·  1×",11,ACCENT,true);modeLabel.setPadding(dp(12),dp(7),dp(12),dp(7));modeLabel.setBackground(shape(0xd91d252d,20));FrameLayout.LayoutParams badge=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.START);badge.setMargins(dp(12),dp(12),0,0);viewfinder.addView(modeLabel,badge);
        resolutionButton=button("Auto",this::showResolution);resolutionButton.setContentDescription("Scegli risoluzione fotografica");FrameLayout.LayoutParams rp=new FrameLayout.LayoutParams(-2,dp(48),Gravity.TOP|Gravity.END);rp.setMargins(0,dp(6),dp(8),0);viewfinder.addView(resolutionButton,rp);
        LinearLayout.LayoutParams vp=new LinearLayout.LayoutParams(-1,0,1);vp.setMargins(0,dp(6),0,dp(8));content.addView(viewfinder,vp);
        focusRing=new View(this);GradientDrawable ring=outline(Color.TRANSPARENT,ACCENT,12);ring.setStroke(dp(2),ACCENT);focusRing.setBackground(ring);focusRing.setVisibility(View.GONE);focusRing.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);viewfinder.addView(focusRing,new FrameLayout.LayoutParams(dp(56),dp(56)));
        controls=new LinearLayout(this);controls.setOrientation(LinearLayout.VERTICAL);ScrollView controlsScroll=new ScrollView(this);controlsScroll.setFillViewport(false);controlsScroll.setVerticalScrollBarEnabled(false);controlsScroll.addView(controls,new ScrollView.LayoutParams(-1,-2));content.addView(controlsScroll,new LinearLayout.LayoutParams(-1,-2));
        status=text("Avvio fotocamera…",15,INK,true);status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);controls.addView(status,new LinearLayout.LayoutParams(-1,-2));
        detail=text("Tieni il telefono fermo durante la sequenza",12,MUTED,false);detail.setMinHeight(dp(34));controls.addView(detail,new LinearLayout.LayoutParams(-1,-2));
        progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);progress.setMax(8);progress.setProgressTintList(android.content.res.ColorStateList.valueOf(ACCENT));controls.addView(progress,new LinearLayout.LayoutParams(-1,dp(5)));progress.setVisibility(View.INVISIBLE);
        LinearLayout modes=row(),moreModes=row();
        for(int i=0;i<MODE_NAMES.length;i++){final int j=i;toneButtons[i]=button(MODE_NAMES[i],()->setMode(Fusion.Mode.values()[j]));toneButtons[i].setTextSize(13);toneButtons[i].setContentDescription(MODE_NAMES[i]+". "+MODE_HINTS[i]);weighted(i<3?modes:moreModes,toneButtons[i]);}
        controls.addView(modes,new LinearLayout.LayoutParams(-1,-2));controls.addView(moreModes,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout counts=row();String[] labels={"4 · Rapido","8 · Equilibrato","12 · Profondo"};for(int i=0;i<3;i++){final int j=i;countButtons[i]=button(labels[i],()->setCount(j));weighted(counts,countButtons[i]);}controls.addView(counts,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout bottom=row();gallery=button("Ultima\nfoto",this::openLast);bottom.addView(gallery,new LinearLayout.LayoutParams(0,-2,1));
        FrameLayout shutterFrame=new FrameLayout(this);shutterFrame.setBackground(outline(BG,ACCENT,50));
        shutter=button("Scatta",this::startCapture);shutter.setTextColor(ON_ACCENT);shutter.setBackground(ripple(ACCENT,48));shutter.setContentDescription("Avvia scatto multifotogramma");FrameLayout.LayoutParams sp=new FrameLayout.LayoutParams(dp(72),dp(72),Gravity.CENTER);shutterFrame.addView(shutter,sp);
        LinearLayout.LayoutParams sf=new LinearLayout.LayoutParams(dp(80),dp(80));sf.setMargins(dp(18),0,dp(18),0);bottom.addView(shutterFrame,sf);
        cancel=button("Annulla",()->cancelCapture(true));bottom.addView(cancel,new LinearLayout.LayoutParams(0,-2,1));controls.addView(bottom,new LinearLayout.LayoutParams(-1,-2));
        setContentView(root);root.requestApplyInsets();
        root.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->adaptLayout(controlsScroll,r-l,b-t));
        refreshControls();
    }
    private void adaptLayout(ScrollView sc,int width,int height){if(width<=0||height<=0)return;boolean wide=width>=dp(600)&&width>height*.9;boolean compact=height<dp(620)||getResources().getConfiguration().fontScale>1.25f;int orientation=wide?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL;if(content.getOrientation()!=orientation)content.setOrientation(orientation);
        LinearLayout.LayoutParams p=(LinearLayout.LayoutParams)viewfinder.getLayoutParams();int vw=wide?0:-1,vh=wide?-1:0;if(p.width!=vw||p.height!=vh||p.weight!=1){p.width=vw;p.height=vh;p.weight=1;viewfinder.setLayoutParams(p);}
        LinearLayout.LayoutParams q=(LinearLayout.LayoutParams)sc.getLayoutParams();int cw=wide?Math.min(dp(380),width/2):-1,ch=wide?-1:compact?Math.max(dp(190),height/2):-2;if(q.width!=cw||q.height!=ch){q.width=cw;q.height=ch;sc.setLayoutParams(q);}}
    private void showFocusRing(float x,float y){if(focusRing==null)return;focusRing.setTranslationX(Math.max(0,Math.min(viewfinder.getWidth()-dp(56),x-dp(28))));focusRing.setTranslationY(Math.max(0,Math.min(viewfinder.getHeight()-dp(56),y-dp(28))));focusRing.animate().cancel();focusRing.setAlpha(1f);focusRing.setVisibility(View.VISIBLE);focusRing.animate().alpha(0f).setStartDelay(650).setDuration(250).withEndAction(()->focusRing.setVisibility(View.GONE)).start();}
    @Override public void onConfigurationChanged(android.content.res.Configuration config){super.onConfigurationChanged(config);if(camera!=null){if(active!=null)cancelCapture(false);else releaseCamera();openCamera();}root.requestLayout();}
    private void setCount(int i){if(active!=null)return;selected=i;getPreferences(0).edit().putInt("count",i).apply();if(requestedWidth==0&&camera!=null){releaseCamera();openCamera();}refreshControls();}
    private boolean srActive(){return mode==Fusion.Mode.DETAIL&&options.superResolution;}
    private int autoLimit(){return mode==Fusion.Mode.DETAIL?(srActive()?(engineMode==1?srLimit:12000000):detailLimit):outputLimit;}
    private int currentLimit(){return requestedWidth>0?(int)Math.min(Integer.MAX_VALUE,ResolutionPolicy.pixels(requestedWidth,requestedHeight)):autoLimit();}
    private int memoryLimit(int requested){Runtime rt=Runtime.getRuntime();return MemoryBudget.pixels(rt.maxMemory(),rt.totalMemory()-rt.freeMemory(),requested,srActive());}
    private int manualBudget(){return memoryLimit(srActive()?srLimit:Integer.MAX_VALUE);}
    private long freeDisk(){return Math.max(0,getCacheDir().getUsableSpace()-64*CachePolicy.MIB);}
    private long usedHeap(){Runtime rt=Runtime.getRuntime();return rt.totalMemory()-rt.freeMemory();}
    private int diskTile(){int n=CachePolicy.tile(Runtime.getRuntime().maxMemory(),usedHeap(),mode==Fusion.Mode.HDR);return srActive()?Math.min(n,128):engineMode==3?Math.min(n,256):n;}
    private long srExtra(int w,int h){return srActive()?(long)w*h*32:0;}
    private long benchmarkExtra(int w,int h){return benchmarkEnabled?(long)w*h*(srActive()?100:24):0;}
    private boolean canDisk(int w,int h){long extra=benchmarkExtra(w,h);return engineMode!=1&&diskTile()>0&&(!srActive()||(w<=32767&&h<=32767))&&CachePolicy.fits(w,h,frameCounts[selected],Runtime.getRuntime().maxMemory(),usedHeap(),freeDisk()-extra-srExtra(w,h),cacheMiB*CachePolicy.MIB-extra-srExtra(w,h));}
    private boolean canRam(int w,int h){return engineMode<2&&ResolutionPolicy.fits(w,h,manualBudget())&&(!benchmarkEnabled||CachePolicy.estimate(w,h,frameCounts[selected])+benchmarkExtra(w,h)+srExtra(w,h)<=Math.min(freeDisk(),cacheMiB*CachePolicy.MIB));}
    private boolean availableSize(int w,int h){return canRam(w,h)||canDisk(w,h);}
    private String pathFor(int w,int h){return canRam(w,h)?"RAM":canDisk(w,h)?"cache · "+diskTile()+" px · stima "+((CachePolicy.estimate(w,h,frameCounts[selected])+benchmarkExtra(w,h)+srExtra(w,h))/CachePolicy.MIB)+" MiB":engineMode==1?"non disponibile · RAM":"non disponibile · stima cache "+((CachePolicy.estimate(w,h,frameCounts[selected])+benchmarkExtra(w,h)+srExtra(w,h))/CachePolicy.MIB)+" MiB";}
    private String budgetInfo(){return "Heap massimo: "+Runtime.getRuntime().maxMemory()/CachePolicy.MIB+" MiB · usato: "+usedHeap()/CachePolicy.MIB+" MiB\nSpazio cache utilizzabile: "+freeDisk()/CachePolicy.MIB+" MiB · limite: "+cacheMiB+" MiB\nMotore: "+ENGINE_NAMES[engineMode]+" · tessera: "+diskTile()+" px";}

    private static String mp(int w,int h){return String.format(Locale.ITALY,"%.1f MP",ResolutionPolicy.pixels(w,h)/1e6);}
    private void showResolution(){
        if(active!=null||camera==null||!previewing)return;
        List<Camera.Size> sizes;try{Camera.Parameters p=camera.getParameters();List<Camera.Size> supported=p.getSupportedPictureSizes();sizes=supported==null||supported.isEmpty()?new ArrayList<>(Collections.singletonList(p.getPictureSize())):new ArrayList<>(supported);}catch(RuntimeException e){status.setText("Risoluzioni non disponibili");return;}
        sizes.sort((a,b)->Long.compare(ResolutionPolicy.pixels(b.width,b.height),ResolutionPolicy.pixels(a.width,a.height)));
        int checked=requestedWidth==0?0:-1;String[] labels=new String[sizes.size()+1];labels[0]="Automatica · fino a 12 MP (se disponibili)";
        for(int i=0;i<sizes.size();i++){Camera.Size q=sizes.get(i);labels[i+1]=mp(q.width,q.height)+" · "+q.width+" × "+q.height+" · "+pathFor(q.width,q.height);if(q.width==requestedWidth&&q.height==requestedHeight)checked=i+1;}
        AlertDialog d=new AlertDialog.Builder(this).setTitle("Risoluzione sorgente").setSingleChoiceItems(labels,checked,(dlg,i)->{if(i>0){Camera.Size q=sizes.get(i-1);if(!availableSize(q.width,q.height)){Toast.makeText(this,"RAM/cache insufficiente o limite SR. Verifica le impostazioni.",Toast.LENGTH_LONG).show();((AlertDialog)dlg).getListView().setItemChecked(requestedWidth==0?0:findSize(sizes,requestedWidth,requestedHeight)+1,true);return;}requestedWidth=q.width;requestedHeight=q.height;}else{requestedWidth=requestedHeight=0;}getPreferences(0).edit().putInt("pictureWidth",requestedWidth).putInt("pictureHeight",requestedHeight).apply();dlg.dismiss();releaseCamera();openCamera();}).setNegativeButton("Chiudi",null).create();d.show();
    }
    private static int findSize(List<Camera.Size> sizes,int w,int h){for(int i=0;i<sizes.size();i++)if(sizes.get(i).width==w&&sizes.get(i).height==h)return i;return -1;}
    private boolean requestedApplied(){return requestedWidth==0||(pictureSize!=null&&pictureSize.width==requestedWidth&&pictureSize.height==requestedHeight);}
    private String resolutionText(){return (requestedWidth==0?"Auto · ":requestedApplied()?"":"! ")+(pictureSize==null?"MP":mp(pictureSize.width,pictureSize.height));}

    private void setMode(Fusion.Mode m){if(active!=null)return;boolean changeSize=(mode==Fusion.Mode.DETAIL)!=(m==Fusion.Mode.DETAIL);mode=m;getPreferences(0).edit().putInt("mode",m.ordinal()).apply();if(changeSize&&camera!=null){releaseCamera();openCamera();}if(previewing&&requestedApplied())detail.setText(MODE_HINTS[m.ordinal()]);refreshControls();}
    private void select(TextView v,boolean selected){v.setBackground(ripple(selected?ACCENT:PANEL,24));v.setTextColor(selected?ON_ACCENT:INK);v.setSelected(selected);if(Build.VERSION.SDK_INT>=30)v.setStateDescription(selected?"Selezionato":"Non selezionato");}
    private void refreshControls(){boolean busy=active!=null;settings.setEnabled(!busy);settings.setAlpha(busy?.5f:1f);for(int i=0;i<3;i++){select(countButtons[i],i==selected);countButtons[i].setEnabled(!busy);countButtons[i].setAlpha(busy?.55f:1f);}for(int i=0;i<toneButtons.length;i++){select(toneButtons[i],i==mode.ordinal());toneButtons[i].setEnabled(!busy);toneButtons[i].setAlpha(busy?.55f:1f);}modeLabel.setText("●  "+MODE_NAMES[mode.ordinal()].toUpperCase(Locale.ITALY));resolutionButton.setText(resolutionText());resolutionButton.setEnabled(!busy&&previewing&&!loadingComparison);resolutionButton.setContentDescription("Risoluzione fotografica: "+resolutionText());shutter.setEnabled(!busy&&previewing&&!loadingComparison&&requestedApplied());shutter.setAlpha(shutter.isEnabled()?1f:.4f);gallery.setEnabled(!busy&&!loadingComparison&&lastUri!=null);gallery.setAlpha(gallery.isEnabled()?1f:.35f);cancel.setEnabled(busy);cancel.setAlpha(busy?1f:.35f);progress.setVisibility(busy?View.VISIBLE:View.INVISIBLE);}
    @Override protected void onResume(){super.onResume();resumed=true;gyro.start();if(orientation.canDetectOrientation())orientation.enable();openCamera();}
    @Override protected void onPause(){resumed=false;gyro.stop();orientation.disable();cancelCapture(false);releaseCamera();super.onPause();}
    @Override protected void onDestroy(){if(comparisonDialog!=null)comparisonDialog.dismiss();worker.shutdown();main.removeCallbacksAndMessages(null);super.onDestroy();}
    @Override public void onRequestPermissionsResult(int request,String[] p,int[] results){super.onRequestPermissionsResult(request,p,results);if(request==11){if(results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED)openCamera();else{status.setText("Permesso fotocamera negato");detail.setText("Concedilo nelle impostazioni Android");}}}
    @Override public void onSurfaceTextureAvailable(SurfaceTexture surface,int width,int height){openCamera();}
    @Override public void onSurfaceTextureSizeChanged(SurfaceTexture surface,int width,int height){}
    @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture surface){cancelCapture(false);releaseCamera();return true;}
    @Override public void onSurfaceTextureUpdated(SurfaceTexture surface){}
    private void fitPreview(){if(previewSize==null||viewfinder.getWidth()==0||viewfinder.getHeight()==0)return;int w=previewSize.width,h=previewSize.height;if(displayOrientation%180!=0){int t=w;w=h;h=t;}float scale=Math.min((float)viewfinder.getWidth()/w,(float)viewfinder.getHeight()/h);texture.setLayoutParams(new FrameLayout.LayoutParams(Math.max(1,Math.round(w*scale)),Math.max(1,Math.round(h*scale)),Gravity.CENTER));}
    private Camera.Size choosePicture(List<Camera.Size> list,Camera.Size fallback,int target){if(list==null||list.isEmpty())return fallback;int exact=findSize(list,requestedWidth,requestedHeight);if(requestedWidth>0&&exact>=0)return list.get(exact);int[][] sizes=new int[list.size()][2];for(int i=0;i<list.size();i++){sizes[i][0]=list.get(i).width;sizes[i][1]=list.get(i).height;}int index=-1;long best=-1;for(int i=0;i<sizes.length;i++){int w=sizes[i][0],h=sizes[i][1];long area=(long)w*h;if(availableSize(w,h)&&area>best&&area<=(srActive()&&engineMode==1?target:12000000L)){best=area;index=i;}}if(index<0){long smallest=Long.MAX_VALUE;for(int i=0;i<sizes.length;i++){long area=(long)sizes[i][0]*sizes[i][1];if(availableSize(sizes[i][0],sizes[i][1])&&area<smallest){smallest=area;index=i;}}}if(index<0)index=ResolutionPolicy.automatic(sizes,target);return index<0?fallback:list.get(index);}
    private static Camera.Size choosePreview(List<Camera.Size> list,Camera.Size fallback,Camera.Size picture){if(list==null||list.isEmpty())return fallback;Camera.Size best=null;double score=Double.POSITIVE_INFINITY;for(Camera.Size s:list){double v=5*Math.abs(s.width/(double)s.height-picture.width/(double)picture.height)+Math.abs(Math.log(s.width*(double)s.height/900000.0))+(s.width>1920?3:0);if(v<score){score=v;best=s;}}return best;}
    private void openCamera(){
        if(!resumed||camera!=null||!texture.isAvailable()||checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED)return;
        try{
            int id=-1;Camera.CameraInfo ci=new Camera.CameraInfo();for(int i=0;i<Camera.getNumberOfCameras();i++){Camera.getCameraInfo(i,ci);if(ci.facing==Camera.CameraInfo.CAMERA_FACING_BACK){id=i;break;}}
            if(id<0)throw new IllegalStateException("Fotocamera posteriore non disponibile");cameraInfo=ci;camera=Camera.open(id);
            int rotation=getWindowManager().getDefaultDisplay().getRotation();int degrees=rotation==Surface.ROTATION_90?90:rotation==Surface.ROTATION_180?180:rotation==Surface.ROTATION_270?270:0;displayOrientation=(ci.orientation-degrees+360)%360;camera.setDisplayOrientation(displayOrientation);
            try{Camera.Parameters p=camera.getParameters();Camera.Size s=choosePicture(p.getSupportedPictureSizes(),p.getPictureSize(),requestedWidth>0?autoLimit():memoryLimit(autoLimit()));Camera.Size v=choosePreview(p.getSupportedPreviewSizes(),p.getPreviewSize(),s);p.setPictureSize(s.width,s.height);p.setPreviewSize(v.width,v.height);p.setJpegQuality(96);p.setPictureFormat(ImageFormat.JPEG);
                List<String> f=p.getSupportedFlashModes();if(f!=null&&f.contains(Camera.Parameters.FLASH_MODE_OFF))p.setFlashMode(Camera.Parameters.FLASH_MODE_OFF);
                List<String> focus=p.getSupportedFocusModes();if(focus!=null&&focus.contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE))p.setFocusMode(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE);
                camera.setParameters(p);
            }catch(RuntimeException ignored){/* vendor default parameters may be the only supported combination */}
            // Ensure no flash even if optional resolution/focus negotiation failed.
            try{Camera.Parameters p=camera.getParameters();List<String> f=p.getSupportedFlashModes();if(f!=null&&f.contains(Camera.Parameters.FLASH_MODE_OFF)){p.setFlashMode(Camera.Parameters.FLASH_MODE_OFF);camera.setParameters(p);}}catch(RuntimeException ignored){}
            Camera.Parameters applied=camera.getParameters();previewSize=applied.getPreviewSize();pictureSize=applied.getPictureSize();texture.getSurfaceTexture().setDefaultBufferSize(previewSize.width,previewSize.height);camera.setPreviewTexture(texture.getSurfaceTexture());
            camera.setErrorCallback((error,c)->{if(c==camera)fail("Errore driver fotocamera: "+error);});camera.startPreview();previewing=true;fitPreview();status.setText("Pronto per lo scatto");detail.setText(!requestedApplied()?"Risoluzione richiesta non accettata dal driver · seleziona un’altra dimensione":String.format(Locale.ITALY,"Camera1 · %s · %d × %d%s",mp(pictureSize.width,pictureSize.height),pictureSize.width,pictureSize.height,srActive()?" · SR sperimentale":" · "+pathFor(pictureSize.width,pictureSize.height)));refreshControls();
        }catch(Exception e){releaseCamera();status.setText("Fotocamera non disponibile");detail.setText(message(e));refreshControls();}
    }
    private void releaseCamera(){Camera c=camera;camera=null;previewing=false;if(c!=null){try{c.setErrorCallback(null);c.stopPreview();}catch(RuntimeException ignored){}try{c.release();}catch(RuntimeException ignored){}}if(shutter!=null)refreshControls();}
    private static String message(Throwable e){String s=e.getMessage();return s==null?e.getClass().getSimpleName():s;}
    private void focusAt(float x,float y){
        if(camera==null||!previewing||active!=null||texture.getWidth()==0||texture.getHeight()==0)return;
        try{Camera.Parameters p=camera.getParameters();float u=2*x/texture.getWidth()-1,v=2*y/texture.getHeight()-1;double rad=Math.toRadians(-displayOrientation);int sx=(int)(1000*(u*Math.cos(rad)-v*Math.sin(rad))),sy=(int)(1000*(u*Math.sin(rad)+v*Math.cos(rad)));sx=Math.max(-900,Math.min(900,sx));sy=Math.max(-900,Math.min(900,sy));Camera.Area area=new Camera.Area(new Rect(sx-100,sy-100,sx+100,sy+100),1000);
            camera.cancelAutoFocus();if(p.getMaxNumFocusAreas()>0)p.setFocusAreas(Collections.singletonList(area));if(p.getMaxNumMeteringAreas()>0)p.setMeteringAreas(Collections.singletonList(area));List<String> modes=p.getSupportedFocusModes();if(modes!=null&&modes.contains(Camera.Parameters.FOCUS_MODE_AUTO))p.setFocusMode(Camera.Parameters.FOCUS_MODE_AUTO);camera.setParameters(p);
        }catch(RuntimeException ignored){}focus();
    }
    private void focus(){if(camera==null||!previewing||active!=null)return;try{Camera c=camera;status.setText("Messa a fuoco…");c.autoFocus((ok,source)->{if(camera==source&&active==null)status.setText(ok?"Fuoco acquisito":"Fuoco non confermato");});main.postDelayed(()->{if(camera==c&&active==null&&status.getText().toString().equals("Messa a fuoco…"))status.setText("Pronto per lo scatto");},1800);}catch(RuntimeException e){status.setText("Fuoco automatico non disponibile");}}
    private void startCapture(){
        if(camera==null||!previewing||active!=null||loadingComparison)return;
        if(!requestedApplied()){status.setText("Risoluzione non accettata dal driver");return;}
        int w=pictureSize.width,h=pictureSize.height;boolean disk=!canRam(w,h)&&canDisk(w,h);
        if(!canRam(w,h)&&!disk){status.setText("Risoluzione non disponibile");detail.setText(srActive()?"SR: controlla RAM, cache e risoluzione sorgente.":"Controlla spazio cache, limite e memoria nelle impostazioni.");return;}
        int limit=(int)((long)w*h);
        Session s=new Session(frameCounts[selected],(cameraInfo.orientation+deviceOrientation)%360,mode,limit,options,lockFocus,lockWhite,keepOriginal);s.decodedCacheRequested=decodedCacheEnabled;s.jpegQuality=jpegQuality;s.benchmark=benchmarkEnabled;s.benchmarkLossless=benchmarkLossless;s.gpuRequested=gpuEnabled&&(disk?s.mode!=Fusion.Mode.HDR:!s.benchmark);s.exactWidth=w;s.exactHeight=h;s.disk=disk;s.tile=diskTile();s.cacheCap=cacheMiB*CachePolicy.MIB;active=s;shutter.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);progress.setMax(s.total);progress.setProgress(0);status.setText("Preparazione…");detail.setText(gyro.available()?(gyro.stable()?"Telefono stabile · mantieni la posizione":"Stabilizza il telefono") : "Resta fermo fino al completamento");refreshControls();
        try{camera.cancelAutoFocus();}catch(RuntimeException ignored){}
        // Rotation is set separately from optional vendor controls.
        try{Camera.Parameters p=camera.getParameters();p.setRotation(s.rotation);camera.setParameters(p);}catch(RuntimeException ignored){}
        try{Camera.Parameters p=camera.getParameters();s.baseEv=p.getExposureCompensation();s.baseEvKnown=true;s.minEv=p.getMinExposureCompensation();s.maxEv=p.getMaxExposureCompensation();s.evStep=p.getExposureCompensationStep();s.bracketAvailable=s.mode==Fusion.Mode.HDR&&s.evStep>0&&Float.isFinite(s.evStep)&&(s.minEv<s.baseEv||s.maxEv>s.baseEv);
            if(p.isAutoExposureLockSupported())p.setAutoExposureLock(!s.bracketAvailable);if(p.isAutoWhiteBalanceLockSupported())p.setAutoWhiteBalanceLock(s.lockWhite);camera.setParameters(p);
        }catch(RuntimeException ignored){}
        if(s.mode==Fusion.Mode.HDR&&!s.bracketAvailable)detail.setText("Bracketing non disponibile · fusione a esposizione singola");
        if(s.lockFocus){
            try{Camera.Parameters p=camera.getParameters();s.previousFocus=p.getFocusMode();List<String> modes=p.getSupportedFocusModes();
                if(modes!=null&&modes.contains(Camera.Parameters.FOCUS_MODE_AUTO)){p.setFocusMode(Camera.Parameters.FOCUS_MODE_AUTO);camera.setParameters(p);s.focusPending=true;status.setText("Messa a fuoco sequenza…");
                    camera.autoFocus((ok,c)->{if(current(s)&&c==camera)finishFocus(s,ok);});main.postDelayed(()->finishFocus(s,false),2200);return;}
            }catch(RuntimeException ignored){s.focusPending=false;}
        }
        main.postDelayed(()->prepareNext(s),350);
    }
    private void finishFocus(Session s,boolean ok){if(!current(s)||!s.focusPending)return;s.focusPending=false;detail.setText(ok?"Fuoco acquisito · mantieni fermo il telefono":"Fuoco non confermato dal driver");main.postDelayed(()->prepareNext(s),350);}
    private boolean current(Session s){return active==s&&!s.cancelled&&resumed;}
    private void prepareNext(Session s){
        if(!current(s)||camera==null)return;
        // Some HALs reset AE/AWB on restarting preview after takePicture.
        try{Camera.Parameters p=camera.getParameters();boolean changed=false;if(s.lockWhite&&p.isAutoWhiteBalanceLockSupported()&&!p.getAutoWhiteBalanceLock()){p.setAutoWhiteBalanceLock(true);changed=true;}if(!s.bracketAvailable&&p.isAutoExposureLockSupported()&&!p.getAutoExposureLock()){p.setAutoExposureLock(true);changed=true;}if(changed)camera.setParameters(p);}catch(RuntimeException ignored){}
        if(!s.bracketAvailable){captureNext(s,0);return;}
        int step=Math.max(1,Math.round(1.5f/s.evStep)),phase=s.captured%3;
        int desired=phase==0?s.baseEv:phase==1?Math.max(s.minEv,s.baseEv-step):Math.min(s.maxEv,s.baseEv+step);
        if(phase!=0&&desired==s.baseEv)desired=phase==1?Math.min(s.maxEv,s.baseEv+step):Math.max(s.minEv,s.baseEv-step);
        try{Camera.Parameters p=camera.getParameters();if(p.isAutoExposureLockSupported())p.setAutoExposureLock(false);p.setExposureCompensation(desired);camera.setParameters(p);
            int applied=camera.getParameters().getExposureCompensation();double ev=Math.max(-2,Math.min(2,(applied-s.baseEv)*s.evStep));status.setText(String.format(Locale.ITALY,"Preparazione HDR · %+.1f EV",ev));main.postDelayed(()->captureNext(s,ev),700);
        }catch(RuntimeException e){
            // Restore baseline before falling back; never mix unknown exposure settings.
            try{Camera.Parameters p=camera.getParameters();p.setExposureCompensation(s.baseEv);if(p.isAutoExposureLockSupported())p.setAutoExposureLock(false);camera.setParameters(p);s.bracketAvailable=false;detail.setText("Compensazione EV rifiutata · fusione a esposizione singola");main.postDelayed(()->captureNext(s,0),700);}
            catch(RuntimeException restore){fail("Il driver non accetta la compensazione EV. Riprova in Naturale o Notte.");}
        }
    }
    private void captureNext(Session s,double ev){
        if(!current(s)||camera==null)return;int serial=++s.serial;status.setText("Scatto "+(s.captured+1)+" / "+s.total);
        try{Camera c=camera;gyro.begin();previewing=false;c.takePicture(null,null,(bytes,source)->{
            if(!current(s)||source!=camera||serial!=s.serial)return;s.serial++;s.captured++;double motion=gyro.degrees();if(Double.isFinite(motion)&&motion>2)s.movingWindows++;progress.setProgress(s.captured);status.setText("Acquisizione · "+s.captured+" / "+s.total);
            if(bytes==null||bytes.length==0){fail("Il driver ha restituito un JPEG vuoto");return;}
            try{source.startPreview();previewing=true;}catch(RuntimeException e){fail("Impossibile ripristinare anteprima: "+message(e));return;}
            final boolean last=s.captured==s.total;
            worker.execute(()->process(s,bytes,last,ev));
        });main.postDelayed(()->{if(current(s)&&s.serial==serial)fail("Timeout dello scatto. Driver non responsivo.");},18000);
        }catch(RuntimeException e){fail("Scatto non riuscito: "+message(e));}
    }
    private static Bitmap decode(byte[] jpeg,int maxPixels)throws IOException{
        BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(jpeg,0,jpeg.length,bounds);if(bounds.outWidth<=0||bounds.outHeight<=0)throw new IOException("JPEG non valido");
        BitmapFactory.Options opts=new BitmapFactory.Options();opts.inPreferredConfig=Bitmap.Config.ARGB_8888;opts.inSampleSize=1;while((long)bounds.outWidth*bounds.outHeight/(opts.inSampleSize*(long)opts.inSampleSize)>maxPixels*2L)opts.inSampleSize*=2;
        Bitmap b=BitmapFactory.decodeByteArray(jpeg,0,jpeg.length,opts);if(b==null)throw new IOException("Decodifica JPEG fallita");
        long max=maxPixels;long pixels=(long)b.getWidth()*b.getHeight();if(pixels>max){double ratio=Math.sqrt(max/(double)pixels);Bitmap scaled=Bitmap.createScaledBitmap(b,Math.max(1,(int)(b.getWidth()*ratio)),Math.max(1,(int)(b.getHeight()*ratio)),true);if(scaled!=b){b.recycle();b=scaled;}}
        int exif=ExifInterface.ORIENTATION_NORMAL;try{exif=new ExifInterface(new ByteArrayInputStream(jpeg)).getAttributeInt(ExifInterface.TAG_ORIENTATION,ExifInterface.ORIENTATION_NORMAL);}catch(IOException ignored){}
        Matrix m=new Matrix();switch(exif){case ExifInterface.ORIENTATION_FLIP_HORIZONTAL:m.setScale(-1,1);break;case ExifInterface.ORIENTATION_ROTATE_180:m.setRotate(180);break;case ExifInterface.ORIENTATION_FLIP_VERTICAL:m.setScale(1,-1);break;case ExifInterface.ORIENTATION_TRANSPOSE:m.setRotate(90);m.postScale(-1,1);break;case ExifInterface.ORIENTATION_ROTATE_90:m.setRotate(90);break;case ExifInterface.ORIENTATION_TRANSVERSE:m.setRotate(-90);m.postScale(-1,1);break;case ExifInterface.ORIENTATION_ROTATE_270:m.setRotate(-90);break;default:break;}
        if(!m.isIdentity()){Bitmap rotated=Bitmap.createBitmap(b,0,0,b.getWidth(),b.getHeight(),m,true);if(rotated!=b){b.recycle();b=rotated;}}return b;
    }
    private int[] readPixels(Bitmap b){int[] pixels=new int[b.getWidth()*b.getHeight()];b.getPixels(pixels,0,b.getWidth(),0,0,b.getWidth(),b.getHeight());return pixels;}
    private double measure(byte[] jpeg)throws IOException{Bitmap b=decode(jpeg,350000);try{return Fusion.sharpness(readPixels(b),b.getWidth(),b.getHeight());}finally{b.recycle();}}
    private static Shot reference(Session s){
        if(!s.options.best)return s.shots.get(0);
        double[] scores=new double[s.shots.size()],ev=new double[s.shots.size()];
        for(int i=0;i<s.shots.size();i++){scores[i]=s.shots.get(i).score;ev[i]=s.shots.get(i).ev;}
        return s.shots.get(Fusion.bestIndex(scores,ev,s.mode==Fusion.Mode.HDR));
    }
    private void process(Session s,byte[] jpeg,boolean last,double ev){
        if(s.cancelled)return;
        Uri saved=null,original=null,benchmarkUri=null;BenchmarkStages stages=null;
        try{
            if(s.folder==null){File root=new File(getCacheDir(),"bursts");if(!root.isDirectory()&&!root.mkdirs())throw new IOException("Cache non disponibile");s.folder=new File(root,UUID.randomUUID().toString());if(!s.folder.mkdir())throw new IOException("Cache sequenza non disponibile");}
            if(s.disk||s.benchmark){long used=0;for(Shot q:s.shots)used+=q.file.length();if(used+jpeg.length>s.cacheCap||jpeg.length>freeDisk())throw new IOException("Limite cache o spazio disco esaurito");}
            File file=new File(s.folder,"frame"+s.shots.size()+".jpg");try(FileOutputStream stream=new FileOutputStream(file)){stream.write(jpeg);}
            double score=measure(jpeg);s.shots.add(new Shot(file,ev,score));jpeg=null;
            if(s.cancelled){s.cleanup();return;}
            if(!last){final int count=s.shots.size();main.post(()->{if(current(s)){detail.setText(count+" fotogrammi acquisiti · resta fermo");main.postDelayed(()->prepareNext(s),180);}});return;}
            s.acquisitionNanos=System.nanoTime()-s.startNanos;long processStart=System.nanoTime();Shot chosen=reference(s);final int refIndex=s.shots.indexOf(chosen)+1;
            main.post(()->{if(current(s)){status.setText("Sviluppo immagine…");detail.setText("Fotogramma di riferimento: "+refIndex);}});
            ArrayList<Shot> ordered=new ArrayList<>(s.shots);ordered.remove(chosen);ordered.add(0,chosen);
            int rejectedInGroup=0;
            int accepted,bracketed,blur,outW,outH;boolean sr;double meanWeight;CoverageGrid coverage=null;boolean[] usedFrames=new boolean[s.shots.size()];usedFrames[refIndex-1]=true;
            if(s.benchmark){long used=0;for(Shot shot:ordered)used+=shot.file.length();long need=(long)s.exactWidth*s.exactHeight*(s.options.superResolution&&s.mode==Fusion.Mode.DETAIL?108:32)+32*CachePolicy.MIB;if(need+used>s.cacheCap||need>freeDisk())throw new IOException("Spazio insufficiente per esportazione benchmark; disattivala o aumenta il limite cache");stages=new BenchmarkStages(s.folder);}
            final BenchmarkStages sink=stages;
            if(s.disk){
                ArrayList<JpegRegionSource> opened=new ArrayList<>();ArrayList<DecodedRasterSource> decoded=new ArrayList<>();ArrayList<DiskFusion.Source> sources=new ArrayList<>();ArrayList<Double> evs=new ArrayList<>();
                GpuTemporal temporal=null;
                try{
                    for(Shot shot:ordered){if(s.cancelled)throw new java.util.concurrent.CancellationException();JpegRegionSource source=new JpegRegionSource(shot.file);opened.add(source);int sw=source.width(),sh=source.height();if(!((sw==s.exactWidth&&sh==s.exactHeight)||(sw==s.exactHeight&&sh==s.exactWidth)))throw new IOException("Il driver ha restituito una risoluzione diversa da quella richiesta");sources.add(source);evs.add(shot.ev-chosen.ev);}
                    long used=0;for(Shot shot:ordered)used+=shot.file.length();long needed=(long)s.exactWidth*s.exactHeight*(s.options.superResolution&&s.mode==Fusion.Mode.DETAIL?40:8)+(s.benchmark?(long)s.exactWidth*s.exactHeight*24:0)+32*CachePolicy.MIB;if(needed>freeDisk()||used+needed>s.cacheCap)throw new IOException("Spazio cache insufficiente per fusione e JPEG finale");
                    if(s.decodedCacheRequested){long extra=(long)s.exactWidth*s.exactHeight*4*sources.size(),reserve=(long)s.exactWidth*s.exactHeight*(s.benchmark?32:8)+(s.options.superResolution&&s.mode==Fusion.Mode.DETAIL?(long)s.exactWidth*s.exactHeight*32:0)+32*CachePolicy.MIB;
                        if(extra+reserve<=freeDisk()&&extra+reserve+used<=s.cacheCap){long cacheStart=System.nanoTime();progressUpdate(s,"Preparazione cache raster…");try{for(int k=0;k<sources.size();k++){if(s.cancelled)throw new java.util.concurrent.CancellationException();decoded.add(new DecodedRasterSource(sources.get(k),new File(s.folder,"decoded_"+k+".argb"),Math.max(Math.max(s.exactWidth,s.exactHeight),s.tile*s.tile),()->s.cancelled));}sources.clear();sources.addAll(decoded);s.decodedCacheUsed=true;s.decodedCacheNote="Cache raster attiva";}catch(IOException|OutOfMemoryError ex){for(DecodedRasterSource d:decoded)try{d.close();}catch(IOException ignored){}decoded.clear();s.decodedCacheNote="Cache raster non disponibile: percorso JPEG regionale";}finally{s.decodedCacheNanos=System.nanoTime()-cacheStart;}}
                        else s.decodedCacheNote="Cache raster non utilizzata: spazio insufficiente";
                    }
                    File raster=new File(s.folder,"result.argb");progressUpdate(s,"Allineamento globale · cache");if(s.gpuRequested)temporal=GpuTemporal.open();DiskFusion.Result result=DiskFusion.run(sources,evs,s.mode,s.options,s.tile,raster,()->s.cancelled,n->progressUpdate(s,"Fusione su cache · "+n+"%"),sink,temporal);if(temporal!=null){s.gpuTemporalNote=temporal.status();s.gpuTemporalDispatches=temporal.dispatches();}
                    s.timing=result.timing;s.processingNanos=System.nanoTime()-processStart;accepted=result.accepted;meanWeight=result.meanWeight;coverage=result.coverage;for(int i:result.acceptedIndices)usedFrames[s.shots.indexOf(ordered.get(i))]=true;bracketed=result.bracketed;blur=0;outW=result.width;outH=result.height;sr=result.superApplied;s.superCoverage=result.superCoverage;progressUpdate(s,"Codifica JPEG a piena risoluzione…");
                    long encodeStart=System.nanoTime();saved=saveEncoded(s,chosen.file,outW,outH,stream->StreamingJpeg.encode(raster,outW,outH,stream,s.jpegQuality,()->{if(s.cancelled)throw new java.util.concurrent.CancellationException();}));s.encodeNanos=System.nanoTime()-encodeStart;
                }finally{if(temporal!=null)temporal.close();for(DecodedRasterSource d:decoded)try{d.close();}catch(IOException ignored){}for(JpegRegionSource source:opened)source.close();}
            }else{
            for(int index=0;index<ordered.size();index++){
                if(s.cancelled){s.cleanup();return;}
                Shot shot=ordered.get(index);
                if(index>0&&s.options.best&&s.mode==Fusion.Mode.HDR){double groupBest=shot.score;for(Shot other:ordered)if(Math.abs(other.ev-shot.ev)<.2)groupBest=Math.max(groupBest,other.score);if(groupBest>.25&&shot.score<groupBest*.48){rejectedInGroup++;continue;}}
                byte[] data=java.nio.file.Files.readAllBytes(shot.file.toPath());if(s.exactWidth>0){BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(data,0,data.length,bounds);if(!((bounds.outWidth==s.exactWidth&&bounds.outHeight==s.exactHeight)||(bounds.outWidth==s.exactHeight&&bounds.outHeight==s.exactWidth)))throw new IOException("Il driver ha restituito un JPEG di dimensioni diverse da quelle richieste");}Bitmap b=decode(data,s.maxPixels);int w=b.getWidth(),h=b.getHeight();if(s.exactWidth>0&&!((w==s.exactWidth&&h==s.exactHeight)||(h==s.exactWidth&&w==s.exactHeight))){b.recycle();throw new IOException("Il driver ha restituito una dimensione JPEG diversa da quella richiesta");}int[] pixels;try{pixels=readPixels(b);}finally{b.recycle();}
                if(s.fusion==null){s.fusion=new Fusion(pixels,w,h,s.mode,s.options);s.fusion.setCancellation(()->s.cancelled);}else if(w==s.fusion.width()&&h==s.fusion.height())usedFrames[s.shots.indexOf(shot)]=s.fusion.add(pixels,shot.ev-chosen.ev);
                final int done=index+1;main.post(()->{if(current(s)){detail.setText("Fusione "+done+" / "+s.total+" · riferimento "+refIndex);}});
            }
            accepted=s.fusion.accepted();meanWeight=s.fusion.meanWeight(0,0,s.fusion.width(),s.fusion.height());if(s.benchmark){coverage=new CoverageGrid(s.fusion.width(),s.fusion.height());coverage.add(s.fusion,0,0,0,0,s.fusion.width(),s.fusion.height());}bracketed=s.fusion.bracketed();blur=s.fusion.rejectedBlur()+rejectedInGroup;int[] out=s.fusion.finish(s.gpuRequested?(pixels,w,h,noise,sharp,check)->{s.gpuUsed=GpuDevelop.develop(pixels,w,h,noise,sharp,check);return s.gpuUsed;}:null,sink==null?null:sink::full);outW=s.fusion.outputWidth();outH=s.fusion.outputHeight();sr=s.fusion.superApplied();s.fusion=null;
            if(s.cancelled)throw new java.util.concurrent.CancellationException();
            s.processingNanos=System.nanoTime()-processStart;long encodeStart=System.nanoTime();Bitmap result=Bitmap.createBitmap(out,outW,outH,Bitmap.Config.ARGB_8888);try{saved=save(result,s,chosen.file);}finally{result.recycle();}s.encodeNanos=System.nanoTime()-encodeStart;
            }
            if(s.keepOriginal&&!s.cancelled)original=saveOriginal(chosen.file,s);
            if(s.cancelled)throw new java.util.concurrent.CancellationException();
            double seconds=(System.nanoTime()-s.startNanos)/1e9;long bytes=0;File[] temp=s.folder.listFiles();if(temp!=null)for(File f:temp)bytes+=f.length();
            String summary=String.format(Locale.ITALY,"%d × %d · %d/%d frame ammessi\nPeso medio: %.2f unità-frame (non SNR)\n%s · %.1f s acquisizione + sviluppo\nCache prima della pulizia: %.1f MiB",outW,outH,accepted,s.total,meanWeight,s.disk?(s.gpuTemporalDispatches>0?"GPU/CPU + cache":"CPU + cache"):s.gpuUsed?"GPU sviluppo":"CPU",seconds,bytes/(double)CachePolicy.MIB);
            summary+=String.format(Locale.ITALY,"\nAcquisizione %.1f s · elaborazione %.1f s · salvataggio %.1f s",s.acquisitionNanos/1e9,s.processingNanos/1e9,s.encodeNanos/1e9);
            if(s.timing!=null)summary+=String.format(Locale.ITALY,"\nRegistrazione %.1f s · decodifica regioni %.1f s · allineamento locale/warp %.1f s · accumulo %.1f s · sviluppo %.1f s · scrittura raster %.1f s",s.timing.previewRegistration/1e9,s.timing.regionDecode/1e9,s.timing.alignment/1e9,s.timing.accumulation/1e9,s.timing.development/1e9,s.timing.rasterWrite/1e9);
            if(s.decodedCacheRequested)summary+="\n"+s.decodedCacheNote+String.format(Locale.ITALY," · preparazione %.1f s",s.decodedCacheNanos/1e9);
            if(s.disk&&s.gpuRequested)summary+="\nFusione GPU: "+s.gpuTemporalNote;
            if(s.disk)summary+="\nBackend registrazione disponibile: "+NativeRegistration.backend()+(s.mode==Fusion.Mode.DETAIL&&s.options.superResolution?String.format(Locale.ITALY," · Copertura tessere SR %.1f%%",100*s.superCoverage):"");
            if(s.timing!=null&&s.timing.confidenceCount>0)summary+=String.format(Locale.ITALY,"\nCoefficiente medio registrazione locale: %.3f (non probabilità)",s.timing.meanConfidence());
            String exportMessage="";
            if(s.benchmark){progressUpdate(s,"Esportazione benchmark…");try{benchmarkUri=exportBenchmark(s,sink,saved,refIndex,usedFrames,accepted,bracketed,meanWeight,outW,outH,seconds,bytes,coverage);exportMessage="\nZIP in Download/NightStack";}catch(Exception|OutOfMemoryError e){if(s.cancelled)throw new java.util.concurrent.CancellationException();exportMessage="\nZIP non salvato: "+message(e);android.util.Log.w("NightStack","Benchmark export",e);}}
            final String diagnostic=summary+exportMessage;final Uri zipUri=benchmarkUri;
            if(stages!=null)stages.close();s.cleanup();
            final Uri uri=saved,orig=original;final boolean metadataFailed=s.exifWarning;
            if(s.cancelled){delete(uri);delete(orig);delete(zipUri);return;}
            main.post(()->{if(current(s)){lastUri=uri;lastOriginal=orig;lastDiagnostics=diagnostic;getPreferences(0).edit().putString("lastDiagnostics",diagnostic).putString("lastBenchmark",zipUri==null?null:zipUri.toString()).putString("last",uri.toString()).putString("lastOriginal",orig==null?null:orig.toString()).apply();active=null;unlock(s);status.setText(metadataFailed?"Foto salvata · EXIF non copiato":"Foto salvata");detail.setText(accepted+" / "+s.total+" frame · "+outW+" × "+outH+(s.disk?" · CPU + cache":s.gpuUsed?" · GPU sviluppo":" · CPU")+(blur>0?" · "+blur+" mossi esclusi":"")+(s.movingWindows>0?" · mov. "+s.movingWindows:"")+(s.mode==Fusion.Mode.HDR?(bracketed==0?" · HDR: EV non distinte":" · HDR: "+bracketed+" EV variate"):"")+(s.mode==Fusion.Mode.DETAIL&&s.options.superResolution?(sr?" · SR 2×":" · SR non applicata"):""));refreshControls();}else{delete(uri);delete(orig);delete(zipUri);}});
        }catch(Exception|OutOfMemoryError e){delete(saved);delete(original);delete(benchmarkUri);if(stages!=null)try{stages.close();}catch(IOException ignored){}s.cleanup();main.post(()->{if(current(s))fail("Elaborazione: "+message(e));});}
    }
    private Uri exportBenchmark(Session s,BenchmarkStages stages,Uri finalPhoto,int refIndex,boolean[] used,int accepted,int bracketed,double weight,int w,int h,double seconds,long cacheBytes,CoverageGrid coverage)throws Exception{
        String stamp=new SimpleDateFormat("yyyyMMdd_HHmmss_SSS",Locale.US).format(new Date());ContentValues cv=new ContentValues();cv.put(MediaStore.Downloads.DISPLAY_NAME,"NightStack_BENCHMARK_"+stamp+".zip");cv.put(MediaStore.Downloads.MIME_TYPE,"application/zip");cv.put(MediaStore.Downloads.RELATIVE_PATH,"Download/NightStack");cv.put(MediaStore.Downloads.IS_PENDING,1);
        Uri uri=getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,cv);if(uri==null)throw new IOException("Impossibile creare ZIP");Runnable check=()->{if(s.cancelled)throw new java.util.concurrent.CancellationException();};
        try{try(OutputStream stream=getContentResolver().openOutputStream(uri)){if(stream==null)throw new IOException("ZIP non scrivibile");try(java.util.zip.ZipOutputStream zip=new java.util.zip.ZipOutputStream(stream)){zip.setLevel(0);
            org.json.JSONObject report=new org.json.JSONObject();report.put("version","0.10.0").put("mode",s.mode.name()).put("width",w).put("height",h).put("requestedFrames",s.total).put("acceptedFrames",accepted).put("referenceFrame",refIndex).put("meanFrameWeightUnits",weight).put("hdrBracketed",bracketed).put("engine",s.disk?"disk":"cpu").put("captureAndProcessingSeconds",seconds).put("cacheBytesBeforeExport",cacheBytes).put("sharp",s.options.sharp).put("noise",s.options.noise).put("hdr",s.options.hdr).put("ghost",s.options.ghost).put("best",s.options.best).put("rotation",s.options.rotation).put("superResolution",s.options.superResolution).put("lockFocus",s.lockFocus).put("lockWhite",s.lockWhite).put("tile",s.tile).put("note","Frame weights are normalized to 15, not effective independent samples. Stages are exported as JPEG or lossless PNG; stage 02 includes tone and SR in RAM mode, stage 01 is neutral NIGHT only. Tiled HDR RGB pyramid and SR, if used, are applied to final output; intermediate stages remain native resolution.");
            org.json.JSONArray frames=new org.json.JSONArray();for(int i=0;i<s.shots.size();i++){Shot shot=s.shots.get(i);check.run();String name=String.format(Locale.US,"frames/frame_%02d.jpg",i+1);frames.put(new org.json.JSONObject().put("name",name).put("requestedRelativeEv",shot.ev).put("sharpnessScore",shot.score).put("acceptedForFusion",used[i]).put("reference",i+1==refIndex));try(InputStream in=new FileInputStream(shot.file)){zipEntry(zip,name,in,check);}}
            report.put("stageFormat",s.benchmarkLossless?"PNG lossless RGB":"JPEG").put("decodedCacheRequested",s.decodedCacheRequested).put("decodedCacheUsed",s.decodedCacheUsed).put("decodedCacheSeconds",s.decodedCacheNanos/1e9).put("decodedCacheNote",s.decodedCacheNote).put("jpegQuality",s.jpegQuality).put("effectiveSpatialNoise",s.mode==Fusion.Mode.NIGHT?s.options.noise/2:s.mode==Fusion.Mode.DENOISE?s.options.noise:0).put("acquisitionSeconds",s.acquisitionNanos/1e9).put("processingSeconds",s.processingNanos/1e9).put("encodeAndSaveSeconds",s.encodeNanos/1e9);
            if(s.timing!=null)report.put("diskTiming",new org.json.JSONObject().put("previewRegistrationSeconds",s.timing.previewRegistration/1e9).put("regionDecodeSeconds",s.timing.regionDecode/1e9).put("localAlignmentWarpSeconds",s.timing.alignment/1e9).put("accumulationSeconds",s.timing.accumulation/1e9).put("developmentAndStagesSeconds",s.timing.development/1e9).put("rasterWriteSeconds",s.timing.rasterWrite/1e9));
            if(s.timing!=null&&s.timing.confidenceCount>0)report.put("localRegistrationConfidenceMean",s.timing.meanConfidence()).put("localRegistrationConfidenceSamples",s.timing.confidenceCount);
            report.put("multiBand",s.options.multiBand).put("gpuTemporalDispatches",s.gpuTemporalDispatches).put("gpuTemporalNote",s.gpuTemporalNote).put("registrationBackend",NativeRegistration.backend()).put("srTileCoverage",s.superCoverage);report.put("frames",frames);if(coverage!=null){org.json.JSONArray values=new org.json.JSONArray();for(double value:coverage.values)values.put(value);report.put("coverageGrid",new org.json.JSONObject().put("cellPx",CoverageGrid.CELL).put("columns",coverage.cols).put("rows",coverage.rows).put("valuesRowMajor",values).put("note","Reference resolution, not SR output; average weight in units of one full-weight sample, not probability"));}try(InputStream in=new FileInputStream(s.shots.get(refIndex-1).file)){zipEntry(zip,"reference.jpg",in,check);}stages.export(zip,check,s.benchmarkLossless);try(InputStream in=getContentResolver().openInputStream(finalPhoto)){if(in==null)throw new IOException("Foto finale non leggibile");zipEntry(zip,"04_finale.jpg",in,check);}zip.putNextEntry(new java.util.zip.ZipEntry("report.json"));zip.write(report.toString(2).getBytes(java.nio.charset.StandardCharsets.UTF_8));zip.closeEntry();}}
            check.run();ContentValues done=new ContentValues();done.put(MediaStore.Downloads.IS_PENDING,0);getContentResolver().update(uri,done,null,null);return uri;
        }catch(Exception|OutOfMemoryError e){delete(uri);throw e;}
    }
    private static void zipEntry(java.util.zip.ZipOutputStream zip,String name,InputStream in,Runnable check)throws IOException{zip.putNextEntry(new java.util.zip.ZipEntry(name));byte[] b=new byte[65536];for(int n;(n=in.read(b))!=-1;){check.run();zip.write(b,0,n);}zip.closeEntry();}
    private void progressUpdate(Session s,String message){main.post(()->{if(current(s))detail.setText(message);});}
    private void delete(Uri uri){if(uri!=null)try{getContentResolver().delete(uri,null,null);}catch(Exception ignored){}}
    private Uri saveOriginal(File file,Session s)throws IOException{
        String stamp=new SimpleDateFormat("yyyyMMdd_HHmmss_SSS",Locale.US).format(new Date());ContentValues cv=new ContentValues();cv.put(MediaStore.Images.Media.DISPLAY_NAME,"NightStack_ORIGINAL_"+stamp+".jpg");cv.put(MediaStore.Images.Media.MIME_TYPE,"image/jpeg");cv.put(MediaStore.Images.Media.RELATIVE_PATH,"Pictures/NightStack");cv.put(MediaStore.Images.Media.IS_PENDING,1);Uri uri=getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,cv);if(uri==null)throw new IOException("Memoria non disponibile");
        try{try(InputStream input=new FileInputStream(file);OutputStream output=getContentResolver().openOutputStream(uri)){if(output==null)throw new IOException("Scrittura originale fallita");byte[] buffer=new byte[65536];for(int n;(n=input.read(buffer))!=-1;)output.write(buffer,0,n);}if(s.cancelled){delete(uri);return null;}ContentValues ready=new ContentValues();ready.put(MediaStore.Images.Media.IS_PENDING,0);getContentResolver().update(uri,ready,null,null);return uri;}catch(Exception e){delete(uri);throw new IOException(e);}
    }
    private interface JpegWriter {void write(OutputStream output)throws IOException;}
    private Uri save(Bitmap b,Session s,File reference)throws IOException{return saveEncoded(s,reference,b.getWidth(),b.getHeight(),stream->{if(!b.compress(Bitmap.CompressFormat.JPEG,s.jpegQuality,stream))throw new IOException("Scrittura JPEG fallita");});}
    private Uri saveEncoded(Session s,File reference,int w,int h,JpegWriter writer)throws IOException{
        s.exifWarning=false;
        String stamp=new SimpleDateFormat("yyyyMMdd_HHmmss_SSS",Locale.US).format(new Date());ContentValues cv=new ContentValues();cv.put(MediaStore.Images.Media.DISPLAY_NAME,"NightStack_"+s.mode.name()+"_"+stamp+".jpg");cv.put(MediaStore.Images.Media.MIME_TYPE,"image/jpeg");cv.put(MediaStore.Images.Media.RELATIVE_PATH,"Pictures/NightStack");cv.put(MediaStore.Images.Media.IS_PENDING,1);Uri uri=getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,cv);if(uri==null)throw new IOException("Memoria non disponibile");
        try{try(OutputStream stream=getContentResolver().openOutputStream(uri)){if(stream==null)throw new IOException("Scrittura JPEG fallita");writer.write(stream);}if(s.cancelled){getContentResolver().delete(uri,null,null);return null;}try{ExifMetadata.copy(getContentResolver(),uri,reference,w,h);}catch(IOException|RuntimeException metadataError){s.exifWarning=true;android.util.Log.w("NightStack","EXIF non conservato",metadataError);}ContentValues ready=new ContentValues();ready.put(MediaStore.Images.Media.IS_PENDING,0);getContentResolver().update(uri,ready,null,null);return uri;}catch(Exception e){getContentResolver().delete(uri,null,null);throw new IOException(e);}
    }
    private void unlock(Session s){if(camera==null)return;try{Camera.Parameters p=camera.getParameters();if(p.isAutoExposureLockSupported())p.setAutoExposureLock(false);if(p.isAutoWhiteBalanceLockSupported())p.setAutoWhiteBalanceLock(false);if(s.baseEvKnown)p.setExposureCompensation(s.baseEv);if(s.previousFocus!=null)p.setFocusMode(s.previousFocus);camera.cancelAutoFocus();camera.setParameters(p);}catch(RuntimeException ignored){}}
    private void cancelCapture(boolean reopen){Session s=active;if(s==null)return;s.cancelled=true;active=null;worker.execute(s::cleanup);unlock(s);releaseCamera();if(reopen&&resumed){openCamera();status.setText("Sequenza annullata");}refreshControls();}
    private void fail(String error){cancelCapture(false);releaseCamera();if(resumed)openCamera();status.setText("Operazione non riuscita");detail.setText(error);refreshControls();}
    private void openLast(){if(lastUri==null)return;if(lastOriginal!=null){new AlertDialog.Builder(this).setTitle("Confronta scatti").setItems(new String[]{"Confronto interattivo","Foto elaborata","Originale di riferimento","Analisi scatto"},(d,i)->{if(i==0)compareLast();else if(i==3)showDiagnostics();else openPhoto(i==1?lastUri:lastOriginal);}).show();return;}openPhoto(lastUri);}
    private void compareLast(){
        if(loadingComparison||active!=null||lastUri==null||lastOriginal==null)return;
        final Uri resultUri=lastUri,originalUri=lastOriginal;loadingComparison=true;refreshControls();status.setText("Caricamento confronto…");
        worker.execute(()->{ComparisonView.Source before=null,after=null;try{before=new ComparisonView.Source(getContentResolver(),originalUri);after=new ComparisonView.Source(getContentResolver(),resultUri);final ComparisonView.Source a=before,b=after;main.post(()->{loadingComparison=false;if(!isFinishing()&&!isDestroyed())refreshControls();if(!resumed||isFinishing()||isDestroyed()||active!=null){a.close();b.close();return;}status.setText("Pronto per lo scatto");showComparison(a,b);});}catch(Exception|OutOfMemoryError e){if(before!=null)before.close();if(after!=null)after.close();main.post(()->{loadingComparison=false;if(resumed&&!isDestroyed()){status.setText("Confronto non disponibile");refreshControls();}});}});
    }
    private void showComparison(ComparisonView.Source before,ComparisonView.Source after){
        android.app.Dialog dialog=new android.app.Dialog(this,R.style.AppTheme);comparisonDialog=dialog;
        LinearLayout layout=new LinearLayout(this);layout.setOrientation(LinearLayout.VERTICAL);layout.setBackgroundColor(BG);layout.setPadding(dp(12),dp(8),dp(12),dp(8));
        LinearLayout header=row();TextView title=text("Confronto",20,INK,true);title.setGravity(Gravity.START);header.addView(title,new LinearLayout.LayoutParams(0,-2,1));header.addView(button("Chiudi",dialog::dismiss));layout.addView(header);
        TextView dimensions=text("Originale: "+before.uprightWidth()+" × "+before.uprightHeight()+"   |   Elaborata: "+after.uprightWidth()+" × "+after.uprightHeight(),12,MUTED,false);layout.addView(dimensions);
        TextView zoomText=text("Vista intera",13,INK,true);layout.addView(zoomText);
        ComparisonView image=new ComparisonView(this,before,after,(z,detail)->zoomText.setText(String.format(Locale.ITALY,"%.1f× · %s",z,detail)));
        layout.addView(image,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout labels=row();TextView original=text("Originale",14,INK,true);original.setGravity(Gravity.START);TextView result=text("Elaborata",14,INK,true);result.setGravity(Gravity.END);labels.addView(original,new LinearLayout.LayoutParams(0,-2,1));labels.addView(result,new LinearLayout.LayoutParams(0,-2,1));layout.addView(labels);
        SeekBar bar=new SeekBar(this);bar.setMax(100);bar.setProgress(50);bar.setContentDescription("Separazione originale e foto elaborata");layout.addView(bar,new LinearLayout.LayoutParams(-1,dp(48)));bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int value,boolean user){image.split(value/100f);}public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}});
        LinearLayout tools=row();TextView minus=button("−",()->image.zoomBy(1/1.5f)),plus=button("+",()->image.zoomBy(1.5f));minus.setContentDescription("Riduci ingrandimento");plus.setContentDescription("Aumenta ingrandimento");weighted(tools,minus);weighted(tools,plus);TextView actual=button("100%",image::actualPixels);actual.setContentDescription("Dimensione pixel al 100 per cento della foto elaborata");weighted(tools,actual);weighted(tools,button("Adatta",image::reset));layout.addView(tools);
        TextView hint=text("Pizzica per zoom · trascina per spostare · doppio tocco per ingrandire",12,MUTED,false);layout.addView(hint);
        layout.setOnApplyWindowInsetsListener((v,insets)->{int l,t,r,b;if(Build.VERSION.SDK_INT>=30){android.graphics.Insets i=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());l=i.left;t=i.top;r=i.right;b=i.bottom;}else{l=insets.getSystemWindowInsetLeft();t=insets.getSystemWindowInsetTop();r=insets.getSystemWindowInsetRight();b=insets.getSystemWindowInsetBottom();}v.setPadding(l+dp(12),t+dp(8),r+dp(12),b+dp(8));return insets;});
        dialog.setContentView(layout);dialog.setOnDismissListener(d->{image.close();comparisonDialog=null;});dialog.show();Window window=dialog.getWindow();if(window!=null){window.setLayout(-1,-1);if(Build.VERSION.SDK_INT>=30)window.setDecorFitsSystemWindows(false);else window.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);}layout.requestApplyInsets();
    }
    private void openPhoto(Uri uri){try{Intent i=new Intent(Intent.ACTION_VIEW);i.setDataAndType(uri,"image/jpeg");i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(i);}catch(Exception e){new AlertDialog.Builder(this).setTitle("Ultima foto").setMessage("Apri Pictures/NightStack dalla galleria o dal file manager.").setPositiveButton("OK",null).show();}}
    private SeekBar settingSlider(LinearLayout root,String name,int value){TextView label=text(name+" · "+value+"%",14,INK,true);label.setGravity(Gravity.START);root.addView(label);SeekBar bar=new SeekBar(this);bar.setMax(100);bar.setProgress(value);bar.setContentDescription(name);bar.setProgressTintList(android.content.res.ColorStateList.valueOf(ACCENT));bar.setThumbTintList(android.content.res.ColorStateList.valueOf(ACCENT));root.addView(bar,new LinearLayout.LayoutParams(-1,dp(48)));bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int p,boolean user){label.setText(name+" · "+p+"%");}public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}});return bar;}
    private Switch settingSwitch(LinearLayout root,String name,boolean checked){Switch sw=new Switch(this);sw.setText(name);sw.setTextColor(INK);sw.setTextSize(14);sw.setPadding(0,dp(8),0,dp(8));sw.setMinHeight(dp(48));sw.setChecked(checked);root.addView(sw,new LinearLayout.LayoutParams(-1,-2));return sw;}
    private void showSettings(){if(active!=null)return;ScrollView scroll=new ScrollView(this);LinearLayout body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(dp(24),dp(8),dp(24),dp(12));scroll.addView(body);
        SeekBar sharp=settingSlider(body,"Nitidezza multiscala",options.sharp),noise=settingSlider(body,"Filtro anti-rumore (Notte / Anti-rumore)",options.noise),hdr=settingSlider(body,"Intensità HDR",options.hdr),ghost=settingSlider(body,"Correzione movimento",options.ghost);
        TextView noteNoise=text("In modalità Notte il filtro spaziale usa metà del valore mostrato. La fusione temporale rimane indipendente.",12,MUTED,false);noteNoise.setGravity(Gravity.START);body.addView(noteNoise);
        TextView presetLabel=text("Profili di sviluppo · modifica i valori sopra",14,INK,true);presetLabel.setGravity(Gravity.START);body.addView(presetLabel);
        body.addView(button("Naturale · texture",()->{noise.setProgress(35);sharp.setProgress(65);}));body.addView(button("Equilibrato",()->{noise.setProgress(60);sharp.setProgress(45);}));body.addView(button("Notte estrema · pulizia",()->{noise.setProgress(90);sharp.setProgress(35);}));
        Switch benchmark=settingSwitch(body,"Esporta raffica e fasi di sviluppo (ZIP)",benchmarkEnabled);
        Switch lossless=settingSwitch(body,"Fasi benchmark in PNG senza perdita",benchmarkLossless);
        TextView benchmarkHint=text("Salva tutti i JPEG, le fasi intermedie e un report in Download/NightStack. Richiede più spazio e tempo; disattiva lo sviluppo GPU per questo scatto. I JPEG originali possono contenere metadati personali.",12,MUTED,false);benchmarkHint.setGravity(Gravity.START);body.addView(benchmarkHint);
        body.addView(button("Analisi dell’ultimo scatto",()->showDiagnostics()));
        Switch af=settingSwitch(body,"Mantieni autofocus durante la sequenza",lockFocus),awb=settingSwitch(body,"Blocca bilanciamento del bianco",lockWhite),best=settingSwitch(body,"Scegli lo scatto migliore e scarta i mossi",options.best),rotation=settingSwitch(body,"Compensa piccole rotazioni",options.rotation),original=settingSwitch(body,"Conserva il JPEG originale di riferimento",keepOriginal),sr=settingSwitch(body,"Super-risoluzione 2× (Dettaglio, sperimentale)",options.superResolution);sr.setEnabled(superAllowed);Switch gpu=settingSwitch(body,"GPU sperimentale (fusione cache / sviluppo RAM)",gpuEnabled);
        Switch bands=settingSwitch(body,"Fusione multifrequenza sperimentale (Notte / Dettaglio su cache)",options.multiBand);
        TextView engineLabel=text("Memoria e prestazioni",16,INK,true);engineLabel.setGravity(Gravity.START);body.addView(engineLabel);
        Spinner engine=new Spinner(this);engine.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,ENGINE_NAMES));engine.setSelection(engineMode);engine.setMinimumHeight(dp(48));engine.setContentDescription("Motore di elaborazione");body.addView(engine);
        Switch rawCache=settingSwitch(body,"Cache raster decodificati (sperimentale)",decodedCacheEnabled);
        TextView rawNote=text("Decodifica ogni JPEG in fasce una sola volta. Usa fino a 4 byte/pixel per fotogramma su disco. Se lo spazio non basta, torna alla decodifica regionale. Confronta i tempi sul tuo dispositivo.",12,MUTED,false);rawNote.setGravity(Gravity.START);body.addView(rawNote);
        TextView qualityLabel=text("Qualità JPEG finale",14,INK,true);qualityLabel.setGravity(Gravity.START);body.addView(qualityLabel);
        int[] qualities={90,94,96,98,99};Spinner quality=new Spinner(this);quality.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"90 · compatto","94 · alta","96 · predefinita","98 · molto alta","99 · massima"}));int qi=2;for(int i=0;i<qualities.length;i++)if(qualities[i]==jpegQuality)qi=i;quality.setSelection(qi);quality.setMinimumHeight(dp(48));quality.setContentDescription("Qualità JPEG finale");body.addView(quality);
        TextView qualityNote=text("Cache: JPEG 4:4:4, scala interna non identica al JPEG Android. Valori elevati aumentano lo spazio occupato.",12,MUTED,false);qualityNote.setGravity(Gravity.START);body.addView(qualityNote);
        TextView capLabel=text("Limite cache temporanea",14,INK,true);capLabel.setGravity(Gravity.START);body.addView(capLabel);
        int[] limits={512,1024,2048,4096,8192};Spinner cap=new Spinner(this);cap.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"512 MiB","1 GiB","2 GiB","4 GiB","8 GiB"}));for(int i=0;i<limits.length;i++)if(limits[i]==cacheMiB)cap.setSelection(i);cap.setMinimumHeight(dp(48));cap.setContentDescription("Limite cache");body.addView(cap);
        TextView diagnostics=text(budgetInfo()+"\nCache eliminata al termine della sequenza. SR 2× disponibile anche su cache; verifica spazio e diversità dei campioni.",12,MUTED,false);diagnostics.setGravity(Gravity.START);body.addView(diagnostics);
        TextView warning=text("SR: fino a 3 MP in RAM; su cache può usare la risoluzione nativa con tessere da 128 px. GPU: accumulo temporale GLES 3.1 su cache non HDR; sviluppo precedente in RAM. Fallback CPU. Se i campioni sono insufficienti, rimane la risoluzione sorgente. Autofocus e AWB dipendono dal driver.",12,MUTED,false);warning.setGravity(Gravity.START);body.addView(warning);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Elaborazione avanzata").setView(scroll).setNegativeButton("Annulla",null).setNeutralButton("Ripristina",null).setPositiveButton("Salva",(d,k)->{boolean changed=benchmarkEnabled!=benchmark.isChecked()||options.superResolution!=sr.isChecked()||engineMode!=engine.getSelectedItemPosition()||cacheMiB!=limits[cap.getSelectedItemPosition()];getPreferences(0).edit().putBoolean("decodedCache",rawCache.isChecked()).putInt("jpegQuality",qualities[quality.getSelectedItemPosition()]).putInt("sharp",sharp.getProgress()).putInt("noise",noise.getProgress()).putInt("hdr",hdr.getProgress()).putInt("ghost",ghost.getProgress()).putBoolean("focusLock",af.isChecked()).putBoolean("whiteLock",awb.isChecked()).putBoolean("best",best.isChecked()).putBoolean("rotation",rotation.isChecked()).putBoolean("original",original.isChecked()).putBoolean("super",sr.isChecked()&&superAllowed).putBoolean("gpu",gpu.isChecked()).putBoolean("multiBand",bands.isChecked()).putBoolean("benchmarkLossless",lossless.isChecked()).putBoolean("benchmark",benchmark.isChecked()).putInt("engineMode",engine.getSelectedItemPosition()).putInt("cacheMiB",limits[cap.getSelectedItemPosition()]).apply();loadOptions();if(changed){releaseCamera();openCamera();}}).create();dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v->{sharp.setProgress(35);noise.setProgress(50);hdr.setProgress(65);ghost.setProgress(70);af.setChecked(true);awb.setChecked(true);best.setChecked(true);rotation.setChecked(true);original.setChecked(true);sr.setChecked(false);gpu.setChecked(false);bands.setChecked(false);benchmark.setChecked(false);lossless.setChecked(false);engine.setSelection(0);rawCache.setChecked(false);quality.setSelection(2);cap.setSelection(1);}));dialog.show();
    }
    private void showDiagnostics(){String path=getPreferences(0).getString("lastBenchmark",null);AlertDialog.Builder d=new AlertDialog.Builder(this).setTitle("Analisi ultimo scatto").setMessage(lastDiagnostics).setPositiveButton("OK",null);if(path!=null)d.setNeutralButton("Condividi ZIP",(dialog,which)->{Uri uri=Uri.parse(path);Intent share=new Intent(Intent.ACTION_SEND).setType("application/zip").putExtra(Intent.EXTRA_STREAM,uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);try{startActivity(Intent.createChooser(share,"Condividi benchmark"));}catch(RuntimeException e){Toast.makeText(this,"ZIP non disponibile",Toast.LENGTH_SHORT).show();}});d.show();}
    private void showInfo(){String cameraDetails="Fotocamera non aperta";if(camera!=null)try{Camera.Parameters p=camera.getParameters();cameraDetails="Sorgente: "+pictureSize.width+" × "+pictureSize.height+"\nAnteprima: "+previewSize.width+" × "+previewSize.height+"\nAE lock: "+p.isAutoExposureLockSupported()+" · AWB lock: "+p.isAutoWhiteBalanceLockSupported()+"\nEV: "+p.getMinExposureCompensation()+" … "+p.getMaxExposureCompensation()+" · step "+p.getExposureCompensationStep()+"\nFocus: "+p.getFocusMode();}catch(RuntimeException ignored){}
        new AlertDialog.Builder(this).setTitle("NightStack 0.10.0").setMessage("Camera1 · Java + C++ opzionale · nessuna libreria esterna\n\n"+cameraDetails+"\n\n"+budgetInfo()+"\n\nNotte: fusione JPEG e recupero ombre. HDR+: bracketing EV e fusione JPEG, se supportato. Dettaglio: nitidezza adattiva. Anti-rumore: fusione e filtro preserva-bordi. Naturale: sola fusione. Giroscopio: indicatore approssimativo, non sincronizzato con esposizione. Mantieni la scena ferma; le rotazioni ampie, la forte parallasse e i soggetti in movimento possono ridurre il numero di frame utilizzabili.\n\nSalvataggio: Pictures/NightStack. Nessuna connessione Internet.").setPositiveButton("OK",null).setNeutralButton("Riprova fotocamera",(d,w)->{if(active==null){releaseCamera();openCamera();}}).show();}
}
