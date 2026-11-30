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
import static it.nightstack.camera.CameraUi.*;
import it.nightstack.camera.CaptureSession.Shot;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@SuppressWarnings("deprecation")
public class MainActivity extends Activity implements TextureView.SurfaceTextureListener {
    private final CameraUi ui=new CameraUi(this);
    private static boolean cacheScavenged;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private TextureView texture;
    private FrameLayout viewfinder;
    private TextView status,detail,modeLabel,shutter,gallery,cancel,settings,resolutionButton;
    private ProgressBar progress;
    private TextView countControl,proControl,zoomControl,switchControl;
    private PreviewTools previewTools;
    private PopupWindow proPopup;
    private boolean rapidPreview, nv21Available;
    private int rapidWidth,rapidHeight;
    private boolean rapidApplied(){return nv21Available&&previewSize!=null&&(rapidWidth==0||(previewSize.width==rapidWidth&&previewSize.height==rapidHeight));}
    private int cameraId=-1;
    private boolean showGrid,showHistogram,showZebra,showPeaking,showLevel;
    private final TextView[] toneButtons=new TextView[5];
    private final int[] frameCounts={4,8,12};
    private static final String[] MODE_NAMES={"Auto","Notte","HDR","Dettaglio","Anti-rumore"};
    private static final String[] MODE_HINTS={"Sviluppo adattivo alla scena","Recupero ombre e fusione","Esposizioni multiple, se supportate","Nitidezza adattiva e risoluzione maggiore, se disponibile","Fusione e filtro preserva-bordi"};
    private Fusion.Mode mode=Fusion.Mode.NATURAL;
    private Camera camera;
    private Camera.CameraInfo cameraInfo;
    private Camera.Size previewSize,pictureSize;
    private int displayOrientation=90,deviceOrientation=0,selected=1,outputLimit=6000000,detailLimit=6000000;
    private boolean resumed=false,previewing=false,camera2Handoff=false,skipCamera2Once=false;
    private String fallbackReason="";
    private Camera2Burst nativePreview; private Camera.Parameters cachedParameters; private boolean nativeTransition,nativeSuppressed; private Runnable camera1Action; private String nativePreviewNote="";
    private Camera.Parameters currentParameters(){return camera!=null?camera.getParameters():cachedParameters;}
    private boolean cameraReady(){return camera!=null||nativePreview!=null;}
    private boolean nativeEligible(Camera.Parameters p){return p!=null&&!nativeSuppressed&&!skipCamera2Once&&getPreferences(0).getBoolean("camera2Enabled",true)&&getPreferences(0).getBoolean("camera2NativePreview",false)&&!rapidPreview&&mode!=Fusion.Mode.HDR&&mode!=Fusion.Mode.DETAIL&&cameraId==0&&cameraInfo.facing==Camera.CameraInfo.CAMERA_FACING_BACK&&engineMode!=1&&(!p.isZoomSupported()||p.getZoom()==0)&&(p.getSceneMode()==null||"auto".equals(p.getSceneMode()))&&Camera2Burst.supports(this,pictureSize.width,pictureSize.height,p.getFocalLength());}
    private void stopCamera1(){Camera c=camera;camera=null;if(c!=null){try{c.setPreviewCallback(null);c.setErrorCallback(null);c.stopPreview();}catch(RuntimeException ignored){}try{c.release();}catch(RuntimeException ignored){}}}
    private int nativeSensor=90,nativeBufferW,nativeBufferH;
    private int displayDegrees(){return getWindowManager().getDefaultDisplay().getRotation()*90;}
    private void nativeTransform(){int w=texture.getWidth(),h=texture.getHeight();if(w<=0||h<=0||nativePreview==null)return;Matrix m=new Matrix(); // TextureView already compensates SENSOR_ORIENTATION.
        int degrees=displayDegrees();if(degrees!=0){float[] a={0,0,w,0,w,h,0,h},b=new float[8];double angle=Math.toRadians(-degrees);for(int i=0;i<4;i++){double x=a[i*2]/w-.5,y=a[i*2+1]/h-.5;b[i*2]=(float)((.5+x*Math.cos(angle)-y*Math.sin(angle))*w);b[i*2+1]=(float)((.5+x*Math.sin(angle)+y*Math.cos(angle))*h);}m.setPolyToPoly(a,0,b,0,4);}texture.setTransform(m);}

    private boolean openNativePreview(Camera.Parameters p){
        if(!nativeEligible(p))return false;
        Surface surface=null;try{
            cachedParameters=p;CaptureSession boot=new CaptureSession(1,0,mode,pictureSize.width*pictureSize.height,options,lockFocus,lockWhite,false);boot.exactWidth=pictureSize.width;boot.exactHeight=pictureSize.height;boot.baseEv=p.getExposureCompensation();boot.evStep=p.getExposureCompensationStep();
            nativeSensor=Camera2Burst.sensorOrientation(this);android.util.Size nativeSize=Camera2Burst.previewSize(this,previewSize.width,previewSize.height);nativeBufferW=nativeSize.getWidth();nativeBufferH=nativeSize.getHeight();texture.setTransform(new Matrix());texture.getSurfaceTexture().setDefaultBufferSize(nativeBufferW,nativeBufferH);surface=new Surface(texture.getSurfaceTexture());Camera2Burst b=new Camera2Burst(this,boot,msg->{},gyro.history,surface);nativePreview=b;stopCamera1();previewing=false;status.setText("Camera2 · apertura anteprima");fitPreview();nativeTransform();refreshControls();
            worker.execute(()->{try{b.startPreview();main.post(()->{if(nativePreview==b&&resumed){previewing=true;nativePreviewNote="native_preview_ready";fitPreview();nativeTransform();status.setText("Pronto · Camera2");detail.setText(MODE_HINTS[mode.ordinal()]);refreshControls();}});}catch(Exception|OutOfMemoryError e){main.post(()->{if(nativePreview==b){nativeSuppressed=true;nativePreviewNote="native_preview_failed: "+message(e);releaseCamera();detail.setText("Anteprima Camera2: "+message(e));}});}});return true;
        }catch(Exception e){if(surface!=null)surface.release();if(texture.getSurfaceTexture()!=null&&previewSize!=null)texture.getSurfaceTexture().setDefaultBufferSize(previewSize.width,previewSize.height);nativeSuppressed=true;return false;}
    }
    private void withCamera1(Runnable action){if(nativePreview==null)return;nativeSuppressed=true;nativePreviewNote="camera1_controls_requested";camera1Action=action;releaseCamera();openCamera();}

    private OrientationEventListener orientation;
    private CaptureSession active;
    private Uri lastUri,lastOriginal;
    private Fusion.Options options;
    private int jpegQuality=96;
    private int decodedCacheMode=0;
    private boolean benchmarkLossless=false,smartFrames=true,adaptiveHdr=true;
    private int lookProfile=ParetoPolicy.BALANCED;
    private boolean lockFocus=true,lockWhite=true,keepOriginal=false;
    private boolean superAllowed,gpuEnabled,benchmarkEnabled;
    private String lastDiagnostics="Nessuna analisi disponibile";
    private int engineMode=0,cacheMiB=1024; // Auto, RAM, Ibrido, Disco
    
    private int srLimit=1000000,requestedWidth,requestedHeight;
    private android.app.Dialog comparisonDialog;
    private boolean loadingComparison;
    private LinearLayout root,controls,content;
    private View focusRing;
    
    private GyroTracker gyro;
    
    private void loadOptions(){
        CaptureSettings config=CaptureSettings.read(getPreferences(0),superAllowed);
        options=config.options;lookProfile=config.lookProfile;benchmarkLossless=config.benchmarkLossless;smartFrames=config.smartFrames;adaptiveHdr=config.adaptiveHdr;
        decodedCacheMode=config.cacheMode;jpegQuality=config.jpegQuality;lockFocus=config.lockFocus;lockWhite=config.lockWhite;keepOriginal=config.keepOriginal;
        gpuEnabled=config.gpuEnabled;benchmarkEnabled=config.benchmarkEnabled;engineMode=config.engineMode;cacheMiB=config.cacheMiB;
        lastDiagnostics=getPreferences(0).getString("lastDiagnostics","Nessuna analisi disponibile");
    }

    private int dp(float v){return ui.dp(v);}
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
        selected=Math.max(0,Math.min(2,getPreferences(0).getInt("count",2)));mode=Fusion.Mode.values()[Math.max(0,Math.min(4,getPreferences(0).getInt("mode",getPreferences(0).getBoolean("night",false)?1:0)))];
        String original=getPreferences(0).getString("lastOriginal",null);if(original!=null)lastOriginal=Uri.parse(original);
        loadOptions();requestedWidth=getPreferences(0).getInt("pictureWidth",0);requestedHeight=getPreferences(0).getInt("pictureHeight",0);
        if(!cacheScavenged){cacheScavenged=true;File cache=new File(getCacheDir(),"bursts");File[] abandoned=cache.listFiles();if(abandoned!=null)for(File dir:abandoned){File[] files=dir.listFiles();if(files!=null)for(File f:files)f.delete();dir.delete();}}
        gyro=new GyroTracker(this);
        buildUi();
        orientation=new OrientationEventListener(this){@Override public void onOrientationChanged(int degrees){if(degrees!=ORIENTATION_UNKNOWN)deviceOrientation=((degrees+45)/90*90)%360;}};
        if(checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.CAMERA},11);
    }
    private GradientDrawable shape(int color,float radius){return ui.shape(color,radius);}
    private GradientDrawable outline(int color,int border,float radius){return ui.outline(color,border,radius);}
    private android.graphics.drawable.RippleDrawable ripple(int color,float radius){return ui.ripple(color,radius);}
    private TextView text(String label,int sp,int color,boolean bold){return ui.text(label,sp,color,bold);}
    private TextView button(String label,Runnable action){return ui.button(label,action);}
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
        LinearLayout top=row();
        settings=ui.icon(R.drawable.ic_pro_settings,"Impostazioni",this::showSettings);
        proControl=ui.icon(R.drawable.ic_pro_pro,"Controlli fotografici Pro",this::showPro);
        
        resolutionButton=button("MP",this::showResolution);resolutionButton.setBackground(ripple(Color.TRANSPARENT,24));top.addView(resolutionButton,new LinearLayout.LayoutParams(0,dp(48),1));
        top.addView(proControl,new LinearLayout.LayoutParams(dp(48),dp(48)));top.addView(settings,new LinearLayout.LayoutParams(dp(48),dp(48)));root.addView(top,new LinearLayout.LayoutParams(-1,-2));
        content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);root.addView(content,new LinearLayout.LayoutParams(-1,0,1));
        viewfinder=new FrameLayout(this);viewfinder.setBackground(shape(Color.BLACK,4));viewfinder.setClipToOutline(true);
        texture=new TextureView(this);texture.setSurfaceTextureListener(this);viewfinder.addView(texture,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
        viewfinder.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{if(r-l!=or-ol||b-t!=ob-ot)fitPreview();});
        texture.setOnClickListener(v->focus());texture.setOnTouchListener((v,event)->{if(event.getAction()==MotionEvent.ACTION_UP){if(active==null){showFocusRing(event.getX()+texture.getLeft(),event.getY()+texture.getTop());focusAt(event.getX(),event.getY());}return true;}return true;});texture.setContentDescription("Anteprima fotocamera, tocca il punto da mettere a fuoco");
        previewTools=new PreviewTools(this);viewfinder.addView(previewTools,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
        modeLabel=text("NOTTE",11,INK,true);modeLabel.setPadding(dp(8),dp(5),dp(8),dp(5));modeLabel.setBackground(shape(0xcc0c0e11,6));FrameLayout.LayoutParams badge=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.START);badge.setMargins(dp(8),dp(8),0,0);viewfinder.addView(modeLabel,badge);
        LinearLayout.LayoutParams vp=new LinearLayout.LayoutParams(-1,0,1);vp.setMargins(0,dp(6),0,dp(8));content.addView(viewfinder,vp);
        focusRing=new View(this);GradientDrawable ring=outline(Color.TRANSPARENT,ACCENT,12);ring.setStroke(dp(2),ACCENT);focusRing.setBackground(ring);focusRing.setVisibility(View.GONE);focusRing.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);viewfinder.addView(focusRing,new FrameLayout.LayoutParams(dp(56),dp(56)));
        controls=new LinearLayout(this);controls.setOrientation(LinearLayout.VERTICAL);ScrollView controlsScroll=new ScrollView(this);controlsScroll.setFillViewport(false);controlsScroll.setVerticalScrollBarEnabled(false);controlsScroll.addView(controls,new ScrollView.LayoutParams(-1,-2));content.addView(controlsScroll,new LinearLayout.LayoutParams(-1,-2));
        status=text("Avvio fotocamera…",13,INK,true);status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);controls.addView(status,new LinearLayout.LayoutParams(-1,-2));
        detail=text("Tieni il telefono fermo durante la sequenza",12,MUTED,false);detail.setMinHeight(dp(22));controls.addView(detail,new LinearLayout.LayoutParams(-1,-2));
        progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);progress.setMax(8);progress.setProgressTintList(android.content.res.ColorStateList.valueOf(ACCENT));controls.addView(progress,new LinearLayout.LayoutParams(-1,dp(5)));progress.setVisibility(View.INVISIBLE);
        LinearLayout modes=row();HorizontalScrollView modeScroll=new HorizontalScrollView(this);modeScroll.setHorizontalScrollBarEnabled(false);modeScroll.setFillViewport(true);modeScroll.addView(modes,new HorizontalScrollView.LayoutParams(-2,-2));
        for(int i=0;i<MODE_NAMES.length;i++){final int j=i;toneButtons[i]=button(MODE_NAMES[i],()->setMode(Fusion.Mode.values()[j]));toneButtons[i].setTextSize(13);toneButtons[i].setContentDescription(MODE_NAMES[i]+". "+MODE_HINTS[i]);toneButtons[i].setMinWidth(dp(80));LinearLayout.LayoutParams chip=new LinearLayout.LayoutParams(-2,-2);chip.setMargins(dp(3),0,dp(3),0);modes.addView(toneButtons[i],chip);toneButtons[i].setVisibility(i<3?View.VISIBLE:View.GONE);}
        controls.addView(modeScroll,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout quick=row();countControl=button("8 frame",this::showFrameCount);zoomControl=button("1×",this::showZoom);countControl.setBackground(ripple(Color.TRANSPARENT,24));zoomControl.setBackground(ripple(Color.TRANSPARENT,24));weighted(quick,zoomControl);weighted(quick,countControl);controls.addView(quick,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout bottom=row();gallery=ui.icon(R.drawable.ic_pro_gallery,"Ultima foto e confronto",this::openLast);bottom.addView(gallery,new LinearLayout.LayoutParams(0,dp(56),1));
        FrameLayout shutterFrame=new FrameLayout(this);shutterFrame.setBackground(outline(BG,INK,50));
        shutter=button("",this::startCapture);shutter.setPadding(0,0,0,0);shutter.setBackground(ripple(INK,48));shutter.setContentDescription("Avvia scatto multifotogramma");FrameLayout.LayoutParams sp=new FrameLayout.LayoutParams(dp(62),dp(62),Gravity.CENTER);shutterFrame.addView(shutter,sp);
        LinearLayout.LayoutParams sf=new LinearLayout.LayoutParams(dp(74),dp(74));sf.setMargins(dp(18),0,dp(18),0);bottom.addView(shutterFrame,sf);
        FrameLayout trailing=new FrameLayout(this);switchControl=ui.icon(R.drawable.ic_pro_switch,"Seleziona fotocamera",this::showCameras);cancel=ui.icon(R.drawable.ic_pro_close,"Annulla sequenza",()->cancelCapture(true));trailing.addView(switchControl,new FrameLayout.LayoutParams(-1,-1));trailing.addView(cancel,new FrameLayout.LayoutParams(-1,-1));bottom.addView(trailing,new LinearLayout.LayoutParams(0,dp(56),1));controls.addView(bottom,new LinearLayout.LayoutParams(-1,-2));
        setContentView(root);root.requestApplyInsets();
        root.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->adaptLayout(controlsScroll,r-l,b-t));
        showGrid=getPreferences(0).getBoolean("grid",false);showHistogram=getPreferences(0).getBoolean("histogram",false);showZebra=getPreferences(0).getBoolean("zebra",false);showPeaking=getPreferences(0).getBoolean("peaking",false);showLevel=getPreferences(0).getBoolean("level",false);main.post(previewTick);
        refreshControls();
    }
    private void adaptLayout(ScrollView sc,int width,int height){if(width<=0||height<=0)return;boolean wide=width>=dp(600)&&width>height*.9;boolean compact=height<dp(620)||getResources().getConfiguration().fontScale>1.25f;int orientation=wide?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL;if(content.getOrientation()!=orientation)content.setOrientation(orientation);
        LinearLayout.LayoutParams p=(LinearLayout.LayoutParams)viewfinder.getLayoutParams();int vw=wide?0:-1,vh=wide?-1:0;if(p.width!=vw||p.height!=vh||p.weight!=1){p.width=vw;p.height=vh;p.weight=1;viewfinder.setLayoutParams(p);}
        LinearLayout.LayoutParams q=(LinearLayout.LayoutParams)sc.getLayoutParams();int cw=wide?Math.min(dp(380),width/2):-1,ch=wide?-1:compact?Math.max(dp(190),height/2):-2;if(q.width!=cw||q.height!=ch){q.width=cw;q.height=ch;sc.setLayoutParams(q);}}
    private void showFocusRing(float x,float y){if(focusRing==null)return;focusRing.setTranslationX(Math.max(0,Math.min(viewfinder.getWidth()-dp(56),x-dp(28))));focusRing.setTranslationY(Math.max(0,Math.min(viewfinder.getHeight()-dp(56),y-dp(28))));focusRing.animate().cancel();focusRing.setAlpha(1f);focusRing.setVisibility(View.VISIBLE);focusRing.animate().alpha(0f).setStartDelay(650).setDuration(250).withEndAction(()->focusRing.setVisibility(View.GONE)).start();}
    @Override public void onConfigurationChanged(android.content.res.Configuration config){super.onConfigurationChanged(config);if(cameraReady()||camera2Handoff||nativeTransition){if(active!=null)cancelCapture(false);else releaseCamera();openCamera();}root.requestLayout();}
    private void setCount(int i,boolean automatic){if(active!=null)return;selected=i;smartFrames=automatic;getPreferences(0).edit().putInt("count",i).putBoolean("smartFrames",automatic).apply();if(requestedWidth==0&&cameraReady()){releaseCamera();openCamera();}refreshControls();}
    private boolean srActive(){return mode==Fusion.Mode.DETAIL&&options.superResolution;}
    private int autoLimit(){return mode==Fusion.Mode.DETAIL?(srActive()?(engineMode==1?srLimit:12000000):detailLimit):outputLimit;}
    private int currentLimit(){return requestedWidth>0?(int)Math.min(Integer.MAX_VALUE,ResolutionPolicy.pixels(requestedWidth,requestedHeight)):autoLimit();}
    private int memoryLimit(int requested){Runtime rt=Runtime.getRuntime();return MemoryBudget.pixels(rt.maxMemory(),rt.totalMemory()-rt.freeMemory(),requested,srActive());}
    private int manualBudget(){return memoryLimit(srActive()?srLimit:Integer.MAX_VALUE);}
    private long freeDisk(){return Math.max(0,getCacheDir().getUsableSpace()-64*CachePolicy.MIB);}
    private long usedHeap(){Runtime rt=Runtime.getRuntime();return rt.totalMemory()-rt.freeMemory();}
    private int diskTile(){int n=CachePolicy.tile(Runtime.getRuntime().maxMemory(),usedHeap(),mode==Fusion.Mode.HDR);return engineMode==3?Math.min(n,256):n;}
    private long srExtra(int w,int h){return srActive()?(long)w*h*32:0;}
    private long benchmarkExtra(int w,int h){return benchmarkEnabled&&getPreferences(0).getInt("benchmarkLevel",1)>0?(long)w*h*(srActive()?100:24):0;}
    private boolean canDisk(int w,int h){long extra=benchmarkExtra(w,h);return engineMode!=1&&diskTile()>0&&(!srActive()||(w<=32767&&h<=32767))&&CachePolicy.fits(w,h,frameCounts[selected],Runtime.getRuntime().maxMemory(),usedHeap(),freeDisk()-extra-srExtra(w,h),cacheMiB*CachePolicy.MIB-extra-srExtra(w,h));}
    private boolean canRam(int w,int h){return (!srActive()||options.srScaleQuarter==8)&&engineMode<2&&ResolutionPolicy.fits(w,h,manualBudget())&&(!benchmarkEnabled||CachePolicy.estimate(w,h,frameCounts[selected])+benchmarkExtra(w,h)+srExtra(w,h)<=Math.min(freeDisk(),cacheMiB*CachePolicy.MIB));}
    private boolean availableSize(int w,int h){return canRam(w,h)||canDisk(w,h);}
    private String pathFor(int w,int h){return canRam(w,h)?"RAM":canDisk(w,h)?"cache · "+diskTile()+" px · stima "+((CachePolicy.estimate(w,h,frameCounts[selected])+benchmarkExtra(w,h)+srExtra(w,h))/CachePolicy.MIB)+" MiB":engineMode==1?"non disponibile · RAM":"non disponibile · stima cache "+((CachePolicy.estimate(w,h,frameCounts[selected])+benchmarkExtra(w,h)+srExtra(w,h))/CachePolicy.MIB)+" MiB";}
    private String budgetInfo(){return "Heap massimo: "+Runtime.getRuntime().maxMemory()/CachePolicy.MIB+" MiB · usato: "+usedHeap()/CachePolicy.MIB+" MiB\nSpazio cache utilizzabile: "+freeDisk()/CachePolicy.MIB+" MiB · limite: "+cacheMiB+" MiB\nMotore: "+CaptureSettings.ENGINE_NAMES[engineMode]+" · tessera: "+diskTile()+" px";}

    private static String mp(int w,int h){return String.format(Locale.ITALY,"%.1f MP",ResolutionPolicy.pixels(w,h)/1e6);}
    private void showResolution(){
        if(active!=null||!cameraReady()||!previewing)return;
        closePro();try{Camera.Parameters p=currentParameters();
            List<Camera.Size> pictures=new ArrayList<>(p.getSupportedPictureSizes()==null?Collections.singletonList(p.getPictureSize()):p.getSupportedPictureSizes());
            List<Camera.Size> previews=new ArrayList<>(p.getSupportedPreviewSizes()==null?Collections.singletonList(p.getPreviewSize()):p.getSupportedPreviewSizes());
            pictures.sort((a,b)->Long.compare((long)b.width*b.height,(long)a.width*a.height));previews.sort((a,b)->Long.compare((long)b.width*b.height,(long)a.width*a.height));
            boolean allowed=mode!=Fusion.Mode.HDR&&!srActive()&&p.getSupportedPreviewFormats()!=null&&p.getSupportedPreviewFormats().contains(ImageFormat.NV21);
            CameraScreen screen=new CameraScreen(this,"Acquisizione e risoluzione");
            LinearLayout tabs=new LinearLayout(this);screen.body.addView(tabs);LinearLayout items=new LinearLayout(this);items.setOrientation(LinearLayout.VERTICAL);screen.body.addView(items);
            TextView photo=button("Qualità (YUV/JPEG)",()->{}),rapid=button("Rapida (NV21)",()->{});tabs.addView(photo,new LinearLayout.LayoutParams(0,dp(48),1));tabs.addView(rapid,new LinearLayout.LayoutParams(0,dp(48),1));rapid.setEnabled(allowed);rapid.setAlpha(allowed?1:.4f);
            java.util.function.Consumer<Boolean> populate=fast->{items.removeAllViews();select(photo,!fast);select(rapid,fast);TextView hint=text(fast?"Raffica continua · risoluzione anteprima":"Massima risoluzione fotografica",13,MUTED,false);items.addView(hint);if(!fast)screen.option(items,"Automatica","Fino a 12 MP, secondo memoria",!rapidPreview&&requestedWidth==0,()->applyResolution(screen,false,0,0));
                for(Camera.Size q:fast?previews:pictures){if(q.width<=0||q.height<=0||(fast&&(q.width%2!=0||q.height%2!=0)))continue;boolean fits=availableSize(q.width,q.height);String desc=q.width+" × "+q.height+" · "+aspect(q.width,q.height)+(fits?"":" · memoria/cache insufficiente");TextView item=screen.option(items,mp(q.width,q.height),desc,fast?rapidPreview&&rapidApplied()&&previewSize.width==q.width&&previewSize.height==q.height:!rapidPreview&&requestedWidth==q.width&&requestedHeight==q.height,()->applyResolution(screen,fast,q.width,q.height));item.setEnabled(fits);item.setAlpha(fits?1:.45f);}
            };photo.setOnClickListener(v->populate.accept(false));rapid.setOnClickListener(v->populate.accept(true));populate.accept(rapidPreview&&allowed);screen.show();
        }catch(RuntimeException e){status.setText("Risoluzioni non disponibili");}}
    private static String aspect(int w,int h){int a=w,b=h;while(b!=0){int r=a%b;a=b;b=r;}return (w/a)+":"+(h/a);}
    private void applyResolution(CameraScreen screen,boolean fast,int w,int h){rapidPreview=fast;if(fast){rapidWidth=w;rapidHeight=h;}else{requestedWidth=w;requestedHeight=h;getPreferences(0).edit().putInt("pictureWidth",w).putInt("pictureHeight",h).apply();}screen.dismiss();releaseCamera();openCamera();}
    private static int findSize(List<Camera.Size> sizes,int w,int h){for(int i=0;i<sizes.size();i++)if(sizes.get(i).width==w&&sizes.get(i).height==h)return i;return -1;}
    private boolean requestedApplied(){return requestedWidth==0||(pictureSize!=null&&pictureSize.width==requestedWidth&&pictureSize.height==requestedHeight);}
    private boolean rapidActive(){return rapidPreview&&nv21Available&&previewSize!=null&&mode!=Fusion.Mode.HDR&&!srActive();}
    private String resolutionText(){if(rapidPreview)return rapidApplied()?"Rapida · "+mp(previewSize.width,previewSize.height):"Rapida · non disponibile";return (requestedWidth==0?"Auto · ":requestedApplied()?"":"! ")+(pictureSize==null?"MP":mp(pictureSize.width,pictureSize.height));}

    private void setMode(Fusion.Mode m){if(active!=null)return;boolean changeSize=mode!=m&&(mode==Fusion.Mode.DETAIL||m==Fusion.Mode.DETAIL||mode==Fusion.Mode.HDR||m==Fusion.Mode.HDR);mode=m;if(mode==Fusion.Mode.HDR||srActive())rapidPreview=false;getPreferences(0).edit().putInt("mode",m.ordinal()).apply();if(changeSize&&cameraReady()){releaseCamera();openCamera();}if(previewing&&requestedApplied())detail.setText(MODE_HINTS[m.ordinal()]);refreshControls();}
    private void select(TextView v,boolean selected){v.setBackground(ripple(Color.TRANSPARENT,24));v.setTextColor(selected?ACCENT:MUTED);v.setPaintFlags(selected?v.getPaintFlags()|Paint.UNDERLINE_TEXT_FLAG:v.getPaintFlags()&~Paint.UNDERLINE_TEXT_FLAG);v.setSelected(selected);if(Build.VERSION.SDK_INT>=30)v.setStateDescription(selected?"Selezionato":"Non selezionato");}
    private void refreshControls(){boolean busy=active!=null;settings.setEnabled(!busy);settings.setAlpha(busy?.5f:1f);countControl.setText(smartFrames?"Auto · max "+(getPreferences(0).getBoolean("nativeYuvFusion",false)&&getPreferences(0).getBoolean("camera2Enabled",true)?Math.max(frameCounts[selected],getPreferences(0).getInt("camera2MaxFrames",12)):frameCounts[selected]):frameCounts[selected]+" frame");countControl.setEnabled(!busy);proControl.setEnabled(!busy&&previewing);zoomControl.setEnabled(!busy&&previewing);switchControl.setEnabled(!busy&&Camera.getNumberOfCameras()>1);switchControl.setVisibility(busy?View.GONE:View.VISIBLE);cancel.setVisibility(busy?View.VISIBLE:View.GONE);for(int i=0;i<toneButtons.length;i++){toneButtons[i].setVisibility(i<3||i==mode.ordinal()?View.VISIBLE:View.GONE);select(toneButtons[i],i==mode.ordinal());toneButtons[i].setEnabled(!busy);toneButtons[i].setAlpha(busy?.55f:1f);}modeLabel.setText(MODE_NAMES[mode.ordinal()].toUpperCase(Locale.ITALY)+(srActive()?" · SR":""));resolutionButton.setText(resolutionText());resolutionButton.setEnabled(!busy&&previewing&&!loadingComparison);resolutionButton.setContentDescription("Risoluzione fotografica: "+resolutionText());shutter.setEnabled(!busy&&previewing&&!loadingComparison&&(rapidPreview?rapidActive()&&rapidApplied():requestedApplied()));shutter.setAlpha(shutter.isEnabled()?1f:.4f);gallery.setEnabled(!busy&&!loadingComparison&&lastUri!=null);gallery.setAlpha(gallery.isEnabled()?1f:.35f);cancel.setEnabled(busy);cancel.setAlpha(busy?1f:.35f);progress.setVisibility(busy?View.VISIBLE:View.GONE);}
    @Override protected void onResume(){super.onResume();resumed=true;gyro.start();if(orientation.canDetectOrientation())orientation.enable();openCamera();loadGalleryThumbnail();}
    @Override protected void onPause(){resumed=false;camera1Action=null;gyro.stop();orientation.disable();cancelCapture(false);releaseCamera();super.onPause();}
    @Override protected void onDestroy(){if(comparisonDialog!=null)comparisonDialog.dismiss();worker.shutdown();main.removeCallbacksAndMessages(null);super.onDestroy();}
    @Override public void onRequestPermissionsResult(int request,String[] p,int[] results){super.onRequestPermissionsResult(request,p,results);if(request==11){if(results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED)openCamera();else{status.setText("Permesso fotocamera negato");detail.setText("Concedilo nelle impostazioni Android");}}}
    @Override public void onSurfaceTextureAvailable(SurfaceTexture surface,int width,int height){openCamera();}
    @Override public void onSurfaceTextureSizeChanged(SurfaceTexture surface,int width,int height){if(nativePreview!=null)nativeTransform();}
    @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture surface){cancelCapture(false);releaseCamera();return true;}
    @Override public void onSurfaceTextureUpdated(SurfaceTexture surface){}
    private void fitPreview(){if(previewSize==null||viewfinder.getWidth()==0||viewfinder.getHeight()==0)return;int w=nativePreview!=null?nativeBufferW:previewSize.width,h=nativePreview!=null?nativeBufferH:previewSize.height;if((nativePreview!=null?(nativeSensor-displayDegrees()+360)%360:displayOrientation)%180!=0){int t=w;w=h;h=t;}float scale=Math.min((float)viewfinder.getWidth()/w,(float)viewfinder.getHeight()/h);texture.setLayoutParams(new FrameLayout.LayoutParams(Math.max(1,Math.round(w*scale)),Math.max(1,Math.round(h*scale)),Gravity.CENTER));if(previewTools!=null)previewTools.setLayoutParams(new FrameLayout.LayoutParams(Math.max(1,Math.round(w*scale)),Math.max(1,Math.round(h*scale)),Gravity.CENTER));}
    private Camera.Size choosePicture(List<Camera.Size> list,Camera.Size fallback,int target){if(list==null||list.isEmpty())return fallback;int exact=findSize(list,requestedWidth,requestedHeight);if(requestedWidth>0&&exact>=0)return list.get(exact);int[][] sizes=new int[list.size()][2];for(int i=0;i<list.size();i++){sizes[i][0]=list.get(i).width;sizes[i][1]=list.get(i).height;}int index=-1;long best=-1;for(int i=0;i<sizes.length;i++){int w=sizes[i][0],h=sizes[i][1];long area=(long)w*h;if(availableSize(w,h)&&area>best&&area<=(srActive()&&engineMode==1?target:12000000L)){best=area;index=i;}}if(index<0){long smallest=Long.MAX_VALUE;for(int i=0;i<sizes.length;i++){long area=(long)sizes[i][0]*sizes[i][1];if(availableSize(sizes[i][0],sizes[i][1])&&area<smallest){smallest=area;index=i;}}}if(index<0)index=ResolutionPolicy.automatic(sizes,target);return index<0?fallback:list.get(index);}
    private static Camera.Size choosePreview(List<Camera.Size> list,Camera.Size fallback,Camera.Size picture){if(list==null||list.isEmpty())return fallback;Camera.Size best=null;double score=Double.POSITIVE_INFINITY;for(Camera.Size s:list){double v=5*Math.abs(s.width/(double)s.height-picture.width/(double)picture.height)+Math.abs(Math.log(s.width*(double)s.height/900000.0))+(s.width>1920?3:0);if(v<score){score=v;best=s;}}return best;}
    private void openCamera(){
        if(!resumed||camera2Handoff||nativeTransition||cameraReady()||!texture.isAvailable()||checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED)return;
        try{
            int id=-1;Camera.CameraInfo ci=new Camera.CameraInfo();for(int i=0;i<Camera.getNumberOfCameras();i++){Camera.getCameraInfo(i,ci);if(ci.facing==Camera.CameraInfo.CAMERA_FACING_BACK){id=i;break;}}
            if(cameraId>=0&&cameraId<Camera.getNumberOfCameras())id=cameraId;if(id<0&&Camera.getNumberOfCameras()>0)id=0;if(id<0)throw new IllegalStateException("Fotocamera non disponibile");Camera.getCameraInfo(id,ci);cameraId=id;cameraInfo=ci;camera=Camera.open(id);
            int rotation=getWindowManager().getDefaultDisplay().getRotation();int degrees=rotation==Surface.ROTATION_90?90:rotation==Surface.ROTATION_180?180:rotation==Surface.ROTATION_270?270:0;displayOrientation=ci.facing==Camera.CameraInfo.CAMERA_FACING_FRONT?(360-(ci.orientation+degrees)%360)%360:(ci.orientation-degrees+360)%360;camera.setDisplayOrientation(displayOrientation);
            try{Camera.Parameters q=camera.getParameters();List<String> scenes=q.getSupportedSceneModes();String scene=mode==Fusion.Mode.HDR?"auto":getPreferences(0).getString(proKey("scene"),"auto");if(scenes!=null&&scenes.contains(scene)){q.setSceneMode(scene);camera.setParameters(q);}}catch(RuntimeException ignored){}
            try{Camera.Parameters p=camera.getParameters();Camera.Size s=choosePicture(p.getSupportedPictureSizes(),p.getPictureSize(),requestedWidth>0?autoLimit():memoryLimit(autoLimit()));Camera.Size v=choosePreview(p.getSupportedPreviewSizes(),p.getPreviewSize(),s);List<Camera.Size> pv=p.getSupportedPreviewSizes();if(rapidPreview&&pv!=null){int ix=findSize(pv,rapidWidth,rapidHeight);if(ix>=0)v=pv.get(ix);}p.setPictureSize(s.width,s.height);p.setPreviewSize(v.width,v.height);p.setJpegQuality(96);p.setPictureFormat(ImageFormat.JPEG);if(p.getSupportedPreviewFormats()!=null&&p.getSupportedPreviewFormats().contains(ImageFormat.NV21))p.setPreviewFormat(ImageFormat.NV21);
                List<String> f=p.getSupportedFlashModes();if(f!=null&&f.contains(Camera.Parameters.FLASH_MODE_OFF))p.setFlashMode(Camera.Parameters.FLASH_MODE_OFF);
                List<String> focus=p.getSupportedFocusModes();if(focus!=null&&focus.contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE))p.setFocusMode(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE);
                camera.setParameters(p);
            }catch(RuntimeException ignored){/* vendor default parameters may be the only supported combination */}
            // Ensure no flash even if optional resolution/focus negotiation failed.
            try{Camera.Parameters p=camera.getParameters();List<String> f=p.getSupportedFlashModes();if(f!=null&&f.contains(Camera.Parameters.FLASH_MODE_OFF)){p.setFlashMode(Camera.Parameters.FLASH_MODE_OFF);camera.setParameters(p);}}catch(RuntimeException ignored){}
            
            restoreProControls();Camera.Parameters applied=camera.getParameters();updateZoomLabel(applied);nv21Available=applied.getPreviewFormat()==ImageFormat.NV21;previewSize=applied.getPreviewSize();pictureSize=applied.getPictureSize();rememberCamera(applied);texture.getSurfaceTexture().setDefaultBufferSize(previewSize.width,previewSize.height);if(openNativePreview(applied))return;texture.setTransform(new Matrix());camera.setPreviewTexture(texture.getSurfaceTexture());
            camera.setErrorCallback((error,c)->{if(c==camera)fail("Errore driver fotocamera: "+error);});camera.startPreview();previewing=true;fitPreview();status.setText("Pronto per lo scatto");detail.setText(rapidPreview&&!rapidApplied()?"Anteprima non accettata · scegli un’altra risoluzione":!rapidPreview&&!requestedApplied()?"Risoluzione richiesta non accettata · scegli un’altra dimensione":MODE_HINTS[mode.ordinal()]);refreshControls();if(camera1Action!=null){Runnable action=camera1Action;camera1Action=null;main.post(action);}
        }catch(Exception e){camera1Action=null;releaseCamera();status.setText("Fotocamera non disponibile");detail.setText(message(e));refreshControls();}
    }
    private void releaseCamera(){closePro();previewing=false;stopCamera1();Camera2Burst b=nativePreview;nativePreview=null;cachedParameters=null;if(b!=null){b.requestStop();nativeTransition=true;worker.execute(()->{try{b.close();}finally{main.post(()->{nativeTransition=false;if(resumed)openCamera();});}});}if(texture!=null)texture.setTransform(new Matrix());if(shutter!=null)refreshControls();}
    private static String message(Throwable e){String s=e.getMessage();return s==null?e.getClass().getSimpleName():s;}
    private void focusAt(float x,float y){
        if(!cameraReady()||!previewing||active!=null||texture.getWidth()==0||texture.getHeight()==0)return;
        if(nativePreview!=null){Camera2Burst b=nativePreview;float[] p=PreviewGeometry.sensorPoint(x/texture.getWidth(),y/texture.getHeight(),nativeSensor,displayDegrees());int bw=nativeBufferW,bh=nativeBufferH;worker.execute(()->{try{b.focusAt(p[0],p[1],bw,bh);}catch(Exception ignored){}});return;}
        try{Camera.Parameters p=camera.getParameters();float u=2*x/texture.getWidth()-1,v=2*y/texture.getHeight()-1;if(cameraInfo.facing==Camera.CameraInfo.CAMERA_FACING_FRONT)u=-u;double rad=Math.toRadians(-displayOrientation);int sx=(int)(1000*(u*Math.cos(rad)-v*Math.sin(rad))),sy=(int)(1000*(u*Math.sin(rad)+v*Math.cos(rad)));sx=Math.max(-900,Math.min(900,sx));sy=Math.max(-900,Math.min(900,sy));Camera.Area area=new Camera.Area(new Rect(sx-100,sy-100,sx+100,sy+100),1000);
            camera.cancelAutoFocus();if(p.getMaxNumFocusAreas()>0)p.setFocusAreas(Collections.singletonList(area));if(p.getMaxNumMeteringAreas()>0)p.setMeteringAreas(Collections.singletonList(area));List<String> modes=p.getSupportedFocusModes();if(modes!=null&&modes.contains(Camera.Parameters.FOCUS_MODE_AUTO)&&!Camera.Parameters.FOCUS_MODE_MACRO.equals(p.getFocusMode())&&!Camera.Parameters.FOCUS_MODE_INFINITY.equals(p.getFocusMode())&&!Camera.Parameters.FOCUS_MODE_FIXED.equals(p.getFocusMode()))p.setFocusMode(Camera.Parameters.FOCUS_MODE_AUTO);camera.setParameters(p);
        }catch(RuntimeException ignored){}focus();
    }
    private void focus(){if(camera==null||!previewing||active!=null)return;try{Camera c=camera;status.setText("Messa a fuoco…");c.autoFocus((ok,source)->{if(camera==source&&active==null)status.setText(ok?"Fuoco acquisito":"Fuoco non confermato");});main.postDelayed(()->{if(camera==c&&active==null&&status.getText().toString().equals("Messa a fuoco…"))status.setText("Pronto per lo scatto");},1800);}catch(RuntimeException e){status.setText("Fuoco automatico non disponibile");}}
    private SmartCapturePolicy.Scene sampleScene(){
        Bitmap bitmap=null;
        try{bitmap=texture.getBitmap(160,120);if(bitmap==null)return SmartCapturePolicy.analyze(null);int[] pixels=new int[160*120];bitmap.getPixels(pixels,0,160,0,0,160,120);return SmartCapturePolicy.analyze(pixels);}
        catch(RuntimeException|OutOfMemoryError ignored){return SmartCapturePolicy.analyze(null);}finally{if(bitmap!=null)bitmap.recycle();}
    }
    private int thermalStatus(){try{PowerManager pm=(PowerManager)getSystemService(POWER_SERVICE);return pm==null?-1:pm.getCurrentThermalStatus();}catch(RuntimeException ignored){return -1;}}
    private void startCapture(){
        if(!cameraReady()||!previewing||active!=null||loadingComparison)return;
        closePro();boolean rapid=rapidActive();
        if(rapidPreview&&(!rapid||!rapidApplied())){status.setText("Anteprima richiesta non accettata · scegli un’altra risoluzione");return;}
        if(!rapid&&!requestedApplied()){status.setText("Risoluzione non accettata dal driver");return;}
        int w=rapid?previewSize.width:pictureSize.width,h=rapid?previewSize.height:pictureSize.height;boolean disk=!canRam(w,h)&&canDisk(w,h);
        if(!canRam(w,h)&&!disk){status.setText("Risoluzione non disponibile");detail.setText(srActive()?"SR: controlla RAM, cache e risoluzione sorgente. Fattori diversi da 2× richiedono il motore cache.":"Controlla spazio cache, limite e memoria nelle impostazioni.");return;}
        int limit=(int)((long)w*h);
        SmartCapturePolicy.Scene scene=sampleScene();
        Fusion.Mode effective=ParetoPolicy.effectiveMode(mode,scene);
        Fusion.Options effectiveOptions=ParetoPolicy.options(options,lookProfile,mode,scene);
        int planned=ParetoPolicy.frameCount(scene,frameCounts[selected],effective,srActive(),gyro.available()&&gyro.stable(),smartFrames);
        CaptureSession s=new CaptureSession(planned,(cameraInfo.orientation+(cameraInfo.facing==Camera.CameraInfo.CAMERA_FACING_FRONT?360-deviceOrientation:deviceOrientation))%360,effective,limit,effectiveOptions,lockFocus,lockWhite,keepOriginal);s.requestedMode=mode;s.lookProfile=lookProfile;s.rapid=rapid;s.nvRangeMode=getPreferences(0).getInt("nvRangeMode",0);s.adaptiveStop=smartFrames&&gyro.available()&&gyro.stable();s.scene=scene;s.selectedMaxFrames=frameCounts[selected];s.adaptiveHdr=adaptiveHdr;s.thermalStart=thermalStatus();s.decodedCacheRequested=disk&&!rapid&&CachePolicy.useRaster(decodedCacheMode,w,h,diskTile());s.jpegQuality=jpegQuality;s.benchmark=benchmarkEnabled;s.benchmarkLevel=Math.max(0,Math.min(2,getPreferences(0).getInt("benchmarkLevel",1)));s.benchmarkLossless=benchmarkLossless;s.gpuRequested=gpuEnabled&&(disk?s.mode!=Fusion.Mode.HDR:!s.benchmark);s.exactWidth=w;s.exactHeight=h;s.disk=disk;s.tile=diskTile();s.cacheCap=cacheMiB*CachePolicy.MIB;active=s;shutter.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);progress.setIndeterminate(false);progress.setMax(s.total);progress.setProgress(0);status.setText("Preparazione…");detail.setText(gyro.available()?(gyro.stable()?"Telefono stabile · mantieni la posizione":"Stabilizza il telefono") : "Resta fermo fino al completamento");refreshControls();
        if(nativePreview!=null){Camera.Parameters p=cachedParameters;s.baseEv=p.getExposureCompensation();s.evStep=p.getExposureCompensationStep();s.baseEvKnown=true;if(tryCamera2(s))return;active=null;skipCamera2Once=true;withCamera1(this::startCapture);return;}
        try{camera.cancelAutoFocus();}catch(RuntimeException ignored){}
        // Rotation is set separately from optional vendor controls.
        try{Camera.Parameters p=camera.getParameters();p.setRotation(s.rotation);camera.setParameters(p);}catch(RuntimeException ignored){}
        try{Camera.Parameters p=camera.getParameters();s.driverCapabilities=CameraCapabilities.describe(p);s.driverScene=p.getSceneMode();if(s.benchmark)s.driverParameters=CameraCapabilities.diagnostic(p);s.baseEv=p.getExposureCompensation();s.baseEvKnown=true;s.minEv=p.getMinExposureCompensation();s.maxEv=p.getMaxExposureCompensation();s.evStep=p.getExposureCompensationStep();s.bracketAvailable=s.mode==Fusion.Mode.HDR&&s.evStep>0&&Float.isFinite(s.evStep)&&(s.minEv<s.baseEv||s.maxEv>s.baseEv);
            if(p.isAutoExposureLockSupported())p.setAutoExposureLock(!s.bracketAvailable&&s.mode!=Fusion.Mode.NIGHT);if(p.isAutoWhiteBalanceLockSupported())p.setAutoWhiteBalanceLock(s.lockWhite&&s.mode!=Fusion.Mode.NIGHT);camera.setParameters(p);
        }catch(RuntimeException ignored){}
        if(tryCamera2(s))return;
        if(s.mode==Fusion.Mode.HDR&&!s.bracketAvailable)detail.setText("Bracketing non disponibile · fusione a esposizione singola");
        if(s.lockFocus){
            try{Camera.Parameters p=camera.getParameters();s.previousFocus=p.getFocusMode();List<String> modes=p.getSupportedFocusModes();
                if(modes!=null&&modes.contains(Camera.Parameters.FOCUS_MODE_AUTO)&&!Camera.Parameters.FOCUS_MODE_INFINITY.equals(p.getFocusMode())&&!Camera.Parameters.FOCUS_MODE_FIXED.equals(p.getFocusMode())&&!Camera.Parameters.FOCUS_MODE_MACRO.equals(p.getFocusMode())){p.setFocusMode(Camera.Parameters.FOCUS_MODE_AUTO);camera.setParameters(p);s.focusPending=true;status.setText("Messa a fuoco sequenza…");
                    camera.autoFocus((ok,c)->{if(current(s)&&c==camera)finishFocus(s,ok);});main.postDelayed(()->finishFocus(s,false),2200);return;}
            }catch(RuntimeException ignored){s.focusPending=false;}
        }
        scheduleFirstCapture(s);
    }
    /** First dual-API release: existing Camera1 viewfinder, Camera2 owns the device exclusively for compatible bursts. */
    private boolean tryCamera2(CaptureSession s){
        if(skipCamera2Once){skipCamera2Once=false;s.fallbackReason=fallbackReason;fallbackReason="";return false;}
        if(!getPreferences(0).getBoolean("camera2Enabled",true)||s.rapid||s.requestedMode==Fusion.Mode.HDR||s.requestedMode==Fusion.Mode.DETAIL||cameraId!=0||cameraInfo.facing!=Camera.CameraInfo.CAMERA_FACING_BACK||engineMode==1)return false;
        try{Camera.Parameters p=currentParameters();if(p.isZoomSupported()&&p.getZoom()!=0||!"auto".equals(p.getSceneMode())&&p.getSceneMode()!=null)return false;if(!Camera2Burst.supports(this,s.exactWidth,s.exactHeight,p.getFocalLength()))return false;}catch(RuntimeException e){return false;}
        if(diskTile()<=0||Camera2Policy.requiredBytes(s.exactWidth,s.exactHeight,s.total,s.benchmark&&s.benchmarkLevel>0)>Math.min(s.cacheCap,freeDisk()))return false;
        s.camera2=true;s.persistentPreview=nativePreview!=null;s.previewNote=nativePreviewNote+(s.persistentPreview?"; sensor="+nativeSensor+"; display="+displayDegrees()+"; buffer="+nativeBufferW+"x"+nativeBufferH+"; textureview_sensor_auto":"");s.nativeYuvRequested=getPreferences(0).getBoolean("nativeYuvFusion",false);s.adaptiveSpatialRequested=s.nativeYuvRequested&&getPreferences(0).getBoolean("adaptiveSpatialFusion",false);s.rapid=true;s.disk=true;s.tile=diskTile();s.adaptiveStop=false;s.decodedCacheRequested=false;s.gpuRequested=false;s.driverScene="Camera2";s.driverCapabilities="Camera2 ID 0; YUV_420_888; "+(s.persistentPreview?"Camera2 persistent preview":"Camera1 preview");s.driverParameters="";s.nvRange=s.nvRangeMode==2?Nv21Source.Range.LIMITED:Nv21Source.Range.FULL;s.nvRangeReason=s.nvRangeMode==0?"camera2_full_initial":"manual";
        boolean stable=gyro.available()&&gyro.stable();int ceiling=getPreferences(0).getInt("camera2CeilingMs",0);long budget=Math.min(s.cacheCap,freeDisk());s.mixedAnchors=s.benchmark&&s.benchmarkLevel==2&&getPreferences(0).getBoolean("camera2MixedAnchors",false)&&s.mode==Fusion.Mode.NIGHT;
        if(s.mixedAnchors)budget-=6L*s.exactWidth*s.exactHeight;
        int longer=Camera2Policy.extendedCount(s.total,getPreferences(0).getInt("camera2MaxFrames",12),smartFrames&&s.nativeYuvRequested&&s.mode==Fusion.Mode.NIGHT&&s.thermalStart<PowerManager.THERMAL_STATUS_SEVERE,stable,s.scene.valid&&s.scene.mean<35,s.exactWidth,s.exactHeight,s.benchmark&&s.benchmarkLevel>0,budget);s.total=longer;s.plannedFrames=longer;s.selectedMaxFrames=Math.max(s.selectedMaxFrames,longer);if(Camera2Policy.requiredBytes(s.exactWidth,s.exactHeight,s.total,s.benchmark&&s.benchmarkLevel>0)>budget){s.mixedAnchors=false;s.anchorReason="insufficient_cache_for_anchors";}
        Camera2Burst persistent=nativePreview;camera2Handoff=true;if(persistent==null)releaseCamera();status.setText(persistent==null?"Camera2 · apertura raffica":"Camera2 · raffica nativa");detail.setText("Mantieni il telefono fermo");
        worker.execute(()->runCamera2(s,stable,ceiling,persistent));return true;
    }
    private void runCamera2(CaptureSession s,boolean stable,int ceiling,Camera2Burst persistent){
        List<Camera2Burst.Frame> frames;
        try{
            File root=new File(getCacheDir(),"bursts");if(!root.isDirectory()&&!root.mkdirs())throw new IOException("Cache non disponibile");s.folder=new File(root,UUID.randomUUID().toString());if(!s.folder.mkdir())throw new IOException("Cache sequenza non disponibile");
            java.util.function.Consumer<String> updates=msg->main.post(()->{if(current(s)){status.setText(msg);progress.setIndeterminate(true);}});
            Camera2Burst burst=persistent==null?new Camera2Burst(this,s,updates,gyro.history):persistent;
            try{if(persistent!=null)burst.bind(s,updates);frames=burst.capture(stable,ceiling);s.camera2BurstNanos=burst.burstNanos;s.camera2Focus=burst.focusReason;s.camera2Awb=burst.awbReason;s.camera2Rejected=burst.rejectedFocus;if(persistent!=null)try{burst.resumePreview();}catch(Exception ex){if(s.cancelled)throw ex;s.previewRestoreError=message(ex);}}finally{if(persistent==null)burst.close();}
            s.acquisitionNanos=System.nanoTime()-s.startNanos;
            if(s.cancelled)throw new IOException("Annullato");
            // The source is YUV, JPEG copies are solely for EXIF, original comparison and benchmark.
            if(frames.size()>12&&!Camera2Policy.coherentFrames(frames.stream().map(f->f.result.get(android.hardware.camera2.CaptureResult.SENSOR_EXPOSURE_TIME)).toArray(Long[]::new),frames.stream().map(f->f.result.get(android.hardware.camera2.CaptureResult.SENSOR_SENSITIVITY)).toArray(Integer[]::new),frames.stream().map(f->f.result.get(android.hardware.camera2.CaptureResult.CONTROL_POST_RAW_SENSITIVITY_BOOST)).toArray(Integer[]::new)))throw new IOException("Raffica estesa non coerente");s.total=frames.size();s.captured=s.total;s.stopReason=s.camera2Rejected>0?"camera2_focus_rejection":"camera2_burst";
            for(int i=0;i<frames.size();i++){if(s.cancelled)throw new IOException("Annullato");Camera2Burst.Frame f=frames.get(i);org.json.JSONObject meta=f.metadata();try(RandomAccessFile y=new RandomAccessFile(f.raw,"r")){byte[] row=new byte[s.exactWidth];long sum=0,count=0;for(int j=0;j<s.exactHeight;j+=16){y.seek((long)j*s.exactWidth);y.readFully(row);for(int k=0;k<row.length;k+=16){sum+=row[k]&255;count++;}}meta.put("sampledYMean",sum/(double)Math.max(1,count));}s.camera2Metadata.put(meta);File jpeg=new File(s.folder,"frame"+i+".jpg");
                if(i==0&&s.nvRangeMode==0){byte[] raw=java.nio.file.Files.readAllBytes(f.raw.toPath());byte[] ref=previewJpeg(raw,s);calibrateCamera2(s,raw,ref);java.nio.file.Files.write(jpeg.toPath(),ref);writePreviewExif(jpeg,s);writeCamera2Exif(jpeg,s,i);}
                else if(s.benchmark&&s.benchmarkLevel==2){byte[] ref=previewJpeg(java.nio.file.Files.readAllBytes(f.raw.toPath()),s);java.nio.file.Files.write(jpeg.toPath(),ref);writePreviewExif(jpeg,s);writeCamera2Exif(jpeg,s,i);}
                Nv21Source source=new Nv21Source(f.raw,s.exactWidth,s.exactHeight,s.rotation,s.nvRange);double scale=Math.min(1,Math.sqrt(350000.0/(source.width()*(double)source.height())));int sw=Math.max(32,(int)(source.width()*scale)),sh=Math.max(32,(int)(source.height()*scale));double score=Fusion.sharpness(source.preview(sw,sh),sw,sh);double motion=f.motion==null?1:f.motion.reliability();Shot shot=new Shot(jpeg,f.raw,0,score*motion);shot.reliability=motion;s.shots.add(shot);
            }
        }catch(Exception|OutOfMemoryError e){s.cleanup();main.post(()->{camera2Handoff=false;if(current(s)){active=null;skipCamera2Once=true;fallbackReason=message(e);if(persistent!=null){nativeSuppressed=true;camera1Action=this::startCapture;releaseCamera();openCamera();}else{openCamera();if(camera!=null)startCapture();else{skipCamera2Once=false;detail.setText("Camera2: "+fallbackReason);}}}else if(resumed)openCamera();});return;}
        main.post(()->{camera2Handoff=false;if(persistent!=null&&!s.previewRestoreError.isEmpty()&&nativePreview==persistent){nativeSuppressed=true;nativePreviewNote="preview_restore_failed: "+s.previewRestoreError;releaseCamera();}if(resumed)openCamera();if(nativePreview!=null){fitPreview();nativeTransform();}if(current(s)){status.setText("Camera2 · sviluppo");progress.setIndeterminate(true);}});finishProcessing(s);
    }
    private void calibrateCamera2(CaptureSession s,byte[] raw,byte[] jpeg){
        // Bounded-memory comparison using small, original-coordinate patches from the JPEG.
        android.graphics.BitmapRegionDecoder decoder=null;
        try{decoder=android.graphics.BitmapRegionDecoder.newInstance(jpeg,0,jpeg.length,false);Nv21Source full=new Nv21Source(raw,s.exactWidth,s.exactHeight,0,Nv21Source.Range.FULL),limited=new Nv21Source(raw,s.exactWidth,s.exactHeight,0,Nv21Source.Range.LIMITED);long ea=0,eb=0,n=0;int size=32;
            for(int y=s.exactHeight/8;y+size<s.exactHeight;y+=Math.max(32,s.exactHeight/4))for(int x=s.exactWidth/8;x+size<s.exactWidth;x+=Math.max(32,s.exactWidth/4)){Bitmap b=decoder.decodeRegion(new Rect(x,y,x+size,y+size),null);if(b==null)continue;try{int[] rgb=readPixels(b),a=full.read(x,y,size,size),c=limited.read(x,y,size,size);for(int i=0;i<rgb.length;i++){int p=rgb[i];ea+=rgbError(p,a[i]);eb+=rgbError(p,c[i]);n++;}}finally{b.recycle();}}
            s.nvRange=n>0&&eb+3*n<ea?Nv21Source.Range.LIMITED:Nv21Source.Range.FULL;s.nvRangeReason=n>0?"camera2_platform_jpeg_patch_match":"camera2_full_fallback";
        }catch(Exception|OutOfMemoryError e){s.nvRange=Nv21Source.Range.FULL;s.nvRangeReason="camera2_full_fallback";}finally{if(decoder!=null)decoder.recycle();}
    }
    private static int rgbError(int a,int b){return Math.abs((a>>16&255)-(b>>16&255))+Math.abs((a>>8&255)-(b>>8&255))+Math.abs((a&255)-(b&255));}
    private void writeCamera2Exif(File jpeg,CaptureSession s,int index)throws IOException{
        org.json.JSONObject m=s.camera2Metadata.optJSONObject(index);if(m==null)return;ExifInterface ex=new ExifInterface(jpeg.getAbsolutePath());long ns=m.optLong("exposureNs",0);int iso=m.optInt("iso",0);if(ns>0)ex.setAttribute("ExposureTime",ns+"/1000000000");if(iso>0)ex.setAttribute("PhotographicSensitivity",Integer.toString(iso));double focal=m.optDouble("focalLength",0),aperture=m.optDouble("aperture",0);if(focal>0&&Double.isFinite(focal))ex.setAttribute("FocalLength",Math.round(focal*1000)+"/1000");if(aperture>0&&Double.isFinite(aperture))ex.setAttribute("FNumber",Math.round(aperture*1000)+"/1000");ex.setAttribute("Make",Build.MANUFACTURER);ex.setAttribute("Model",Build.MODEL);ex.setAttribute(ExifInterface.TAG_SOFTWARE,"NightStack 0.21.0 Camera2 YUV");ex.saveAttributes();
    }
    private void finishFocus(CaptureSession s,boolean ok){if(!current(s)||!s.focusPending)return;s.focusPending=false;detail.setText(ok?"Fuoco acquisito · mantieni fermo il telefono":"Fuoco non confermato dal driver");scheduleFirstCapture(s);}
    private void scheduleFirstCapture(CaptureSession s){
        if(s.mode!=Fusion.Mode.NIGHT){main.postDelayed(()->prepareNext(s),350);return;}
        status.setText("Stabilizzazione esposizione…");s.aeStart=System.nanoTime();
        main.postDelayed(()->settleNight(s),350);
    }
    private void settleNight(CaptureSession s){
        if(!current(s)||camera==null)return;
        SmartCapturePolicy.Scene now=sampleScene();double dt=(System.nanoTime()-s.aeStart)/1e9;
        if(now.valid){if(Double.isFinite(s.aeMean)&&Math.abs(now.mean-s.aeMean)<=Math.max(1,s.aeMean*.04))s.aeStable++;else s.aeStable=0;s.aeMean=now.mean;}
        else{s.aeStable=0;s.aeMean=Double.NaN;}
        if((dt>=.75&&s.aeStable>=2)||dt>=1.65){s.aeWait=dt;s.aeReason=s.aeStable>=2?"preview_stable_proxy":"timeout";prepareNext(s);}
        else main.postDelayed(()->settleNight(s),250);
    }
    private boolean current(CaptureSession s){return active==s&&!s.cancelled&&resumed;}
    private void prepareNext(CaptureSession s){
        if(!current(s)||camera==null)return;
        // Some HALs reset AE/AWB on restarting preview after takePicture.
        try{Camera.Parameters p=camera.getParameters();boolean changed=false;if(s.lockWhite&&p.isAutoWhiteBalanceLockSupported()&&!p.getAutoWhiteBalanceLock()){p.setAutoWhiteBalanceLock(true);changed=true;}if(!s.bracketAvailable&&p.isAutoExposureLockSupported()&&!p.getAutoExposureLock()){p.setAutoExposureLock(true);changed=true;}if(changed)camera.setParameters(p);}catch(RuntimeException ignored){}
        if(!s.bracketAvailable){captureNext(s,0);return;}
        int phase=s.captured%3;
        int desired=phase==0?s.baseEv:SmartCapturePolicy.exposureOffset(s.scene,phase==1,s.baseEv,s.minEv,s.maxEv,s.evStep,s.adaptiveHdr);
        if(phase!=0&&desired==s.baseEv)desired=SmartCapturePolicy.exposureOffset(s.scene,phase!=1,s.baseEv,s.minEv,s.maxEv,s.evStep,s.adaptiveHdr);
        try{Camera.Parameters p=camera.getParameters();if(p.isAutoExposureLockSupported())p.setAutoExposureLock(false);p.setExposureCompensation(desired);camera.setParameters(p);
            int applied=camera.getParameters().getExposureCompensation();double ev=Math.max(-2,Math.min(2,(applied-s.baseEv)*s.evStep));status.setText(String.format(Locale.ITALY,"Preparazione HDR · %+.1f EV",ev));main.postDelayed(()->captureNext(s,ev),700);
        }catch(RuntimeException e){
            // Restore baseline before falling back; never mix unknown exposure settings.
            try{Camera.Parameters p=camera.getParameters();p.setExposureCompensation(s.baseEv);if(p.isAutoExposureLockSupported())p.setAutoExposureLock(false);camera.setParameters(p);s.bracketAvailable=false;detail.setText("Compensazione EV rifiutata · fusione a esposizione singola");main.postDelayed(()->captureNext(s,0),700);}
            catch(RuntimeException restore){fail("Il driver non accetta la compensazione EV. Riprova in Auto o Notte.");}
        }
    }
    private void captureNext(CaptureSession s,double ev){
        if(!current(s)||camera==null)return;if(s.rapid){capturePreview(s);return;}int serial=++s.serial;status.setText("Scatto "+(s.captured+1)+" / "+s.total);
        try{Camera c=camera;gyro.begin();previewing=false;c.takePicture(null,null,(bytes,source)->{
            if(!current(s)||source!=camera||serial!=s.serial)return;s.serial++;s.captured++;double motion=gyro.degrees();if(Double.isFinite(motion)&&motion>2)s.movingWindows++;progress.setProgress(s.captured);status.setText("Acquisizione · "+s.captured+" / "+s.total);
            if(bytes==null||bytes.length==0){fail("Il driver ha restituito un JPEG vuoto");return;}
            try{source.startPreview();previewing=true;}catch(RuntimeException e){fail("Impossibile ripristinare anteprima: "+message(e));return;}
            final boolean last=s.captured==s.total;
            worker.execute(()->process(s,bytes,last,ev));
        });main.postDelayed(()->{if(current(s)&&s.serial==serial)fail("Timeout dello scatto. Driver non responsivo.");},18000);
        }catch(RuntimeException e){fail("Scatto non riuscito: "+message(e));}
    }
    /** Explicit lower-resolution preview acquisition. RGB fusion reads NV21; JPEG copies are only for viewing/export. */
    private void capturePreview(CaptureSession s){
        final int serial=++s.serial;status.setText("Rapida · "+(s.captured+1)+" / "+s.total);
        try{gyro.begin();camera.setOneShotPreviewCallback((bytes,source)->{
            if(!current(s)||source!=camera||serial!=s.serial)return;s.serial++;
            long required=(long)s.exactWidth*s.exactHeight*3/2;
            if(bytes==null||bytes.length!=required){fail("Formato NV21 inatteso: torna alla modalità JPEG");return;}
            s.captured++;double motion=gyro.degrees();if(Double.isFinite(motion)&&motion>2)s.movingWindows++;progress.setProgress(s.captured);final boolean last=s.captured==s.total;
            final byte[] copy;try{copy=bytes.clone();}catch(OutOfMemoryError e){fail("Memoria insufficiente per NV21");return;}worker.execute(()->{try{if(s.cancelled)return;byte[] jpeg=((s.benchmark&&s.benchmarkLevel==2)||s.shots.isEmpty())?previewJpeg(copy,s):null;if(s.shots.isEmpty())calibrateNv21(s,copy,jpeg);process(s,jpeg,last,0,copy);}catch(Exception|OutOfMemoryError e){main.post(()->{if(current(s))fail(message(e));});}});
        });main.postDelayed(()->{if(current(s)&&s.serial==serial)fail("Timeout anteprima NV21");},5000);}catch(RuntimeException e){fail("Acquisizione rapida: "+message(e));}
    }
    private void calibrateNv21(CaptureSession s,byte[] raw,byte[] jpeg){
        if(s.nvRangeMode!=0){s.nvRange=s.nvRangeMode==2?Nv21Source.Range.LIMITED:Nv21Source.Range.FULL;s.nvRangeReason="manual";return;}
        Bitmap b=null;try{b=BitmapFactory.decodeByteArray(jpeg,0,jpeg.length);if(b==null||b.getWidth()!=s.exactWidth||b.getHeight()!=s.exactHeight)throw new IOException("Calibration size");s.nvRange=Nv21Source.calibrate(raw,s.exactWidth,s.exactHeight,readPixels(b));s.nvRangeReason="platform_jpeg_match";}catch(Exception|OutOfMemoryError e){s.nvRange=Nv21Source.Range.FULL;s.nvRangeReason="full_fallback";}finally{if(b!=null)b.recycle();}
    }
    private static byte[] previewJpeg(byte[] bytes,CaptureSession s)throws IOException{ByteArrayOutputStream out=new ByteArrayOutputStream();YuvImage yuv=new YuvImage(bytes,ImageFormat.NV21,s.exactWidth,s.exactHeight,null);if(!yuv.compressToJpeg(new Rect(0,0,s.exactWidth,s.exactHeight),96,out))throw new IOException("Conversione NV21 non riuscita");return out.toByteArray();}
    private static void writePreviewExif(File f,CaptureSession s)throws IOException{ExifInterface ex=new ExifInterface(f.getAbsolutePath());ex.setAttribute(ExifInterface.TAG_ORIENTATION,Integer.toString(s.rotation==90?6:s.rotation==180?3:s.rotation==270?8:1));ex.setAttribute(ExifInterface.TAG_SOFTWARE,"NightStack 0.21.0 NV21 preview");ex.saveAttributes();}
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
    private static Shot reference(CaptureSession s){
        if(!s.options.best)return s.shots.get(0);
        double[] scores=new double[s.shots.size()],ev=new double[s.shots.size()];
        for(int i=0;i<s.shots.size();i++){scores[i]=s.shots.get(i).score;ev[i]=s.shots.get(i).ev;}
        return s.shots.get(Fusion.bestIndex(scores,ev,s.mode==Fusion.Mode.HDR));
    }
    private void process(CaptureSession s,byte[] jpeg,boolean last,double ev){process(s,jpeg,last,ev,null);}
    private void process(CaptureSession s,byte[] jpeg,boolean last,double ev,byte[] raw){
        if(s.cancelled)return;
        try{
            if(s.folder==null){File root=new File(getCacheDir(),"bursts");if(!root.isDirectory()&&!root.mkdirs())throw new IOException("Cache non disponibile");s.folder=new File(root,UUID.randomUUID().toString());if(!s.folder.mkdir())throw new IOException("Cache sequenza non disponibile");}
            if(s.disk||s.benchmark||s.rapid){long used=0;for(Shot q:s.shots)used+=q.file.length()+(q.raw==null?0:q.raw.length());long incoming=(jpeg==null?0:jpeg.length)+(raw==null?0:raw.length);if(used+incoming>s.cacheCap||incoming>freeDisk())throw new IOException("Limite cache o spazio disco esaurito");}
            File file=new File(s.folder,"frame"+s.shots.size()+".jpg");if(jpeg!=null){try(FileOutputStream stream=new FileOutputStream(file)){stream.write(jpeg);}if(s.rapid)writePreviewExif(file,s);}
            File rawFile=null;double score;if(raw!=null){rawFile=new File(s.folder,"frame"+s.shots.size()+".nv21");java.nio.file.Files.write(rawFile.toPath(),raw);Nv21Source source=new Nv21Source(raw,s.exactWidth,s.exactHeight,s.rotation,s.nvRange);double scale=Math.min(1,Math.sqrt(350000.0/(source.width()*(double)source.height())));int sw=Math.max(32,(int)(source.width()*scale)),sh=Math.max(32,(int)(source.height()*scale));score=Fusion.sharpness(source.preview(sw,sh),sw,sh);}else score=measure(jpeg);s.shots.add(new Shot(file,rawFile,ev,score));jpeg=null;
            if(s.cancelled){s.cleanup();return;}
            if(!last&&s.adaptiveStop){double[] scores=new double[s.shots.size()];for(int i=0;i<scores.length;i++)scores[i]=s.shots.get(i).score;if(SmartCapturePolicy.stopEarly(s.scene,s.mode,s.mode==Fusion.Mode.DETAIL&&s.options.superResolution,true,s.movingWindows,scores,s.plannedFrames)){s.total=s.shots.size();s.stopReason="stable_sharpness_proxy";last=true;}}
            if(!last){final int count=s.shots.size();main.post(()->{if(current(s)){detail.setText(count+" fotogrammi acquisiti · resta fermo");main.postDelayed(()->prepareNext(s),s.rapid?50:180);}});return;}
            finishProcessing(s);
        }catch(Exception|OutOfMemoryError e){s.cleanup();main.post(()->{if(current(s))fail("Acquisizione: "+message(e));});}
    }
    private static boolean camera2ExposureCoherent(CaptureSession s){
        double first=-1;for(int i=0;i<s.camera2Metadata.length();i++){org.json.JSONObject j=s.camera2Metadata.optJSONObject(i);if(j==null)return false;long ns=j.optLong("exposureNs",0);int iso=j.optInt("iso",0);if(ns<=0||iso<=0)return false;double gain=j.optInt("postRawBoost",100);if(gain<=0)gain=100;double product=ns*(double)iso*gain;if(first<0)first=product;else if(Math.abs(Math.log(product/first))>Math.log(1.15))return false;}return first>0;
    }
    private void finishProcessing(CaptureSession s){
        Uri saved=null,original=null,benchmarkUri=null;BenchmarkStages stages=null;
        try{
            if(s.cancelled){s.cleanup();return;}
            if(s.acquisitionNanos==0)s.acquisitionNanos=System.nanoTime()-s.startNanos;long processStart=System.nanoTime();Shot chosen=reference(s);final int refIndex=s.shots.indexOf(chosen)+1;if(s.rapid&&!chosen.file.isFile()){byte[] refBytes=previewJpeg(java.nio.file.Files.readAllBytes(chosen.raw.toPath()),s);java.nio.file.Files.write(chosen.file.toPath(),refBytes);writePreviewExif(chosen.file,s);if(s.camera2)writeCamera2Exif(chosen.file,s,refIndex-1);}
            if(s.mode==Fusion.Mode.NIGHT){int iso=0;double exposure=0;try{ExifInterface ex=new ExifInterface(chosen.file.getAbsolutePath());iso=ex.getAttributeInt("PhotographicSensitivity",ex.getAttributeInt("ISOSpeedRatings",0));exposure=ex.getAttributeDouble("ExposureTime",0);}catch(IOException|RuntimeException ignored){}if(s.camera2){org.json.JSONObject meta=s.camera2Metadata.optJSONObject(refIndex-1);if(meta!=null){iso=meta.optInt("iso",iso);long ns=meta.optLong("exposureNs",0);if(ns>0)exposure=ns/1e9;}}Fusion.Options o=s.options;s.options=new Fusion.Options(o.sharp,o.noise,o.hdr,o.ghost,o.best,o.rotation,o.superResolution,s.camera2?false:o.multiBand,o.adaptiveNight,iso,exposure,o.srScaleQuarter);if(s.camera2)s.options=s.nativeYuvRequested&&camera2ExposureCoherent(s)?(s.adaptiveSpatialRequested?s.options.adaptiveSpatialNight():s.options.nativeYuvNight()):s.options.preciseNight();}
            main.post(()->{if(current(s)){progress.setIndeterminate(true);status.setText("Sviluppo immagine…");detail.setText("Fotogramma di riferimento: "+refIndex);}});
            ArrayList<Shot> ordered=new ArrayList<>(s.shots);ordered.remove(chosen);ordered.add(0,chosen);
            int rejectedInGroup=0;
            int accepted,bracketed,blur,outW,outH;boolean sr;double meanWeight;CoverageGrid coverage=null;boolean[] usedFrames=new boolean[s.shots.size()];usedFrames[refIndex-1]=true;
            if(s.benchmark&&s.benchmarkLevel>0){long used=0;for(File anchor:s.anchorFiles)used+=anchor.length();for(Shot shot:ordered)used+=shot.file.length()+(shot.raw==null?0:shot.raw.length());long need=(long)s.exactWidth*s.exactHeight*(s.options.superResolution&&s.mode==Fusion.Mode.DETAIL?108:32)+32*CachePolicy.MIB;if(need+used>s.cacheCap||need>freeDisk())throw new IOException("Spazio insufficiente per esportazione benchmark; disattivala o aumenta il limite cache");stages=new BenchmarkStages(s.folder);}
            final BenchmarkStages sink=stages;
            if(s.disk){
                ArrayList<JpegRegionSource> opened=new ArrayList<>();ArrayList<DecodedRasterSource> decoded=new ArrayList<>();ArrayList<DiskFusion.Source> sources=new ArrayList<>();ArrayList<Double> evs=new ArrayList<>();
                GpuTemporal temporal=null;
                try{
                    for(Shot shot:ordered){if(s.cancelled)throw new java.util.concurrent.CancellationException();DiskFusion.Source source;if(shot.raw!=null)source=new Nv21Source(shot.raw,s.exactWidth,s.exactHeight,s.rotation,s.nvRange).reliability(shot.reliability);else{JpegRegionSource j=new JpegRegionSource(shot.file);opened.add(j);source=j;}int sw=source.width(),sh=source.height();if(!((sw==s.exactWidth&&sh==s.exactHeight)||(sw==s.exactHeight&&sh==s.exactWidth)))throw new IOException("Il driver ha restituito una risoluzione diversa da quella richiesta");sources.add(source);evs.add(shot.ev-chosen.ev);}
                    long used=0;for(File anchor:s.anchorFiles)used+=anchor.length();for(Shot shot:ordered)used+=shot.file.length()+(shot.raw==null?0:shot.raw.length());long needed=(long)s.exactWidth*s.exactHeight*(s.options.superResolution&&s.mode==Fusion.Mode.DETAIL?40:8)+(s.benchmark&&s.benchmarkLevel>0?(long)s.exactWidth*s.exactHeight*24:0)+32*CachePolicy.MIB;if(needed>freeDisk()||used+needed>s.cacheCap)throw new IOException("Spazio cache insufficiente per fusione e JPEG finale");
                    if(s.decodedCacheRequested){long extra=(long)s.exactWidth*s.exactHeight*4*sources.size(),reserve=(long)s.exactWidth*s.exactHeight*(s.benchmark&&s.benchmarkLevel>0?32:8)+(s.options.superResolution&&s.mode==Fusion.Mode.DETAIL?(long)s.exactWidth*s.exactHeight*32:0)+32*CachePolicy.MIB;
                        if(extra+reserve<=freeDisk()&&extra+reserve+used<=s.cacheCap){long cacheStart=System.nanoTime();progressUpdate(s,"Preparazione cache raster…");try{for(int k=0;k<sources.size();k++){if(s.cancelled)throw new java.util.concurrent.CancellationException();decoded.add(new DecodedRasterSource(sources.get(k),new File(s.folder,"decoded_"+k+".argb"),CachePolicy.rasterBandPixels(s.exactWidth,s.exactHeight,Runtime.getRuntime().maxMemory(),usedHeap()),()->s.cancelled));}sources.clear();sources.addAll(decoded);s.decodedCacheUsed=true;s.decodedCacheNote="Cache raster attiva";}catch(IOException|OutOfMemoryError ex){for(DecodedRasterSource d:decoded)try{d.close();}catch(IOException ignored){}decoded.clear();s.decodedCacheNote="Cache raster non disponibile: percorso JPEG regionale";}finally{s.decodedCacheNanos=System.nanoTime()-cacheStart;}}
                        else s.decodedCacheNote="Cache raster non utilizzata: spazio insufficiente";
                    }
                    File raster=new File(s.folder,"result.argb");progressUpdate(s,"Allineamento globale · cache");if(s.gpuRequested)temporal=GpuTemporal.open();DiskFusion.Result result=DiskFusion.run(sources,evs,s.mode,s.options,s.tile,raster,()->s.cancelled,n->fusionProgress(s,n),sink,temporal);if(temporal!=null){s.gpuTemporalNote=temporal.status();s.gpuTemporalDispatches=temporal.dispatches();}
                    s.timing=result.timing;s.processingNanos=System.nanoTime()-processStart;accepted=result.accepted;meanWeight=result.meanWeight;coverage=result.coverage;for(int i:result.acceptedIndices)usedFrames[s.shots.indexOf(ordered.get(i))]=true;bracketed=result.bracketed;blur=0;outW=result.width;outH=result.height;sr=result.superApplied;s.superCoverage=result.superCoverage;s.srReason=result.srReason;s.tile=result.tile;s.srPilotPasses=result.srPilotPasses;s.srPilotSamples=result.srPilotSamples;progressUpdate(s,"Codifica JPEG a piena risoluzione…");
                    long encodeStart=System.nanoTime();saved=saveEncoded(s,chosen.file,outW,outH,stream->StreamingJpeg.encode(raster,outW,outH,stream,s.jpegQuality,()->{if(s.cancelled)throw new java.util.concurrent.CancellationException();}));s.encodeNanos=System.nanoTime()-encodeStart;
                }finally{if(temporal!=null)temporal.close();for(DecodedRasterSource d:decoded)try{d.close();}catch(IOException ignored){}for(JpegRegionSource source:opened)source.close();}
            }else{
            for(int index=0;index<ordered.size();index++){
                if(s.cancelled){s.cleanup();return;}
                Shot shot=ordered.get(index);
                if(index>0&&s.options.best&&s.mode==Fusion.Mode.HDR){double groupBest=shot.score;for(Shot other:ordered)if(Math.abs(other.ev-shot.ev)<.2)groupBest=Math.max(groupBest,other.score);if(groupBest>.25&&shot.score<groupBest*.48){rejectedInGroup++;continue;}}
                int w,h;int[] pixels;if(shot.raw!=null){Nv21Source source=new Nv21Source(shot.raw,s.exactWidth,s.exactHeight,s.rotation,s.nvRange).reliability(shot.reliability);w=source.width();h=source.height();pixels=source.read(0,0,w,h);}else{
                byte[] data=java.nio.file.Files.readAllBytes(shot.file.toPath());if(s.exactWidth>0){BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(data,0,data.length,bounds);if(!((bounds.outWidth==s.exactWidth&&bounds.outHeight==s.exactHeight)||(bounds.outWidth==s.exactHeight&&bounds.outHeight==s.exactWidth)))throw new IOException("Il driver ha restituito un JPEG di dimensioni diverse da quelle richieste");}Bitmap b=decode(data,s.maxPixels);w=b.getWidth();h=b.getHeight();if(s.exactWidth>0&&!((w==s.exactWidth&&h==s.exactHeight)||(h==s.exactWidth&&w==s.exactHeight))){b.recycle();throw new IOException("Il driver ha restituito una dimensione JPEG diversa da quella richiesta");}try{pixels=readPixels(b);}finally{b.recycle();}}

                if(s.fusion==null){s.fusion=new Fusion(pixels,w,h,s.mode,s.options);s.fusion.setCancellation(()->s.cancelled);}else if(w==s.fusion.width()&&h==s.fusion.height())usedFrames[s.shots.indexOf(shot)]=s.fusion.add(pixels,shot.ev-chosen.ev);
                final int done=index+1;main.post(()->{if(current(s)){detail.setText("Fusione "+done+" / "+s.total+" · riferimento "+refIndex);}});
            }
            accepted=s.fusion.accepted();meanWeight=s.fusion.meanWeight(0,0,s.fusion.width(),s.fusion.height());if(s.benchmark){coverage=new CoverageGrid(s.fusion.width(),s.fusion.height());coverage.add(s.fusion,0,0,0,0,s.fusion.width(),s.fusion.height());}bracketed=s.fusion.bracketed();blur=s.fusion.rejectedBlur()+rejectedInGroup;int[] out=s.fusion.finish(s.gpuRequested?(pixels,w,h,noise,sharp,check)->{s.gpuUsed=GpuDevelop.develop(pixels,w,h,noise,sharp,check);return s.gpuUsed;}:null,sink==null?null:sink::full);outW=s.fusion.outputWidth();outH=s.fusion.outputHeight();sr=s.fusion.superApplied();s.fusion=null;
            if(s.cancelled)throw new java.util.concurrent.CancellationException();
            s.processingNanos=System.nanoTime()-processStart;long encodeStart=System.nanoTime();Bitmap result=Bitmap.createBitmap(out,outW,outH,Bitmap.Config.ARGB_8888);try{saved=save(result,s,chosen.file);}finally{result.recycle();}s.encodeNanos=System.nanoTime()-encodeStart;
            }
            if(s.keepOriginal&&!s.cancelled)original=saveOriginal(chosen.file,s);
            if(s.cancelled)throw new java.util.concurrent.CancellationException();
            s.thermalEnd=thermalStatus();double seconds=(System.nanoTime()-s.startNanos)/1e9;long bytes=0;File[] temp=s.folder.listFiles();if(temp!=null)for(File f:temp)bytes+=f.length();
            String summary=String.format(Locale.ITALY,"%d × %d · %d/%d frame ammessi\nPeso medio: %.2f unità-frame (non SNR)\n%s · %.1f s acquisizione + sviluppo\nCache prima della pulizia: %.1f MiB",outW,outH,accepted,s.total,meanWeight,s.disk?(s.gpuTemporalDispatches>0?"GPU/CPU + cache":"CPU + cache"):s.gpuUsed?"GPU sviluppo":"CPU",seconds,bytes/(double)CachePolicy.MIB);
            summary+=String.format(Locale.ITALY,"\nAcquisizione %.1f s · elaborazione %.1f s · salvataggio %.1f s",s.acquisitionNanos/1e9,s.processingNanos/1e9,s.encodeNanos/1e9);
            if(s.timing!=null)summary+=String.format(Locale.ITALY,"\nRegistrazione %.1f s · decodifica regioni %.1f s · allineamento locale/warp %.1f s · accumulo %.1f s · sviluppo %.1f s · scrittura raster %.1f s",s.timing.previewRegistration/1e9,s.timing.regionDecode/1e9,s.timing.alignment/1e9,s.timing.accumulation/1e9,s.timing.development/1e9,s.timing.rasterWrite/1e9);
            if(s.rapid)summary+="\n"+(s.camera2?"Camera2 YUV · "+s.camera2Plan:"Acquisizione rapida NV21")+" · "+s.nvRange+" · "+s.nvRangeReason;
            if(s.camera2)summary+="\nAnteprima: "+(s.persistentPreview?"Camera2 persistente":"Camera1")+" · ancore: "+s.anchorReason;
            if(s.camera2)summary+=String.format(Locale.ITALY,"\nRaffica Camera2 %.2f s · AF %s · AWB %s · esclusi per fuoco %d",s.camera2BurstNanos/1e9,s.camera2Focus,s.camera2Awb,s.camera2Rejected);
            if(!s.fallbackReason.isEmpty())summary+="\nFallback Camera1: "+s.fallbackReason;
            summary+="\nStato termico Android: "+s.thermalStart+" → "+s.thermalEnd;
            if(s.decodedCacheRequested)summary+="\n"+s.decodedCacheNote+String.format(Locale.ITALY," · preparazione %.1f s",s.decodedCacheNanos/1e9);
            if(s.requestedMode!=s.mode)summary+="\nAuto · sviluppo "+(s.mode==Fusion.Mode.NIGHT?"Notte":s.mode==Fusion.Mode.DENOISE?"Anti-rumore":"neutro");
            if(s.disk&&s.options.superResolution&&s.mode==Fusion.Mode.DETAIL)summary+="\nSR: "+srExplanation(s.srReason);
            if(s.disk&&s.gpuRequested)summary+="\nFusione GPU: "+s.gpuTemporalNote;
            if(s.disk)summary+="\nBackend registrazione disponibile: "+NativeRegistration.backend()+(s.mode==Fusion.Mode.DETAIL&&s.options.superResolution?String.format(Locale.ITALY," · Copertura tessere SR %.1f%%",100*s.superCoverage):"");
            if(s.timing!=null&&s.timing.confidenceCount>0)summary+=String.format(Locale.ITALY,"\nCoefficiente medio registrazione locale: %.3f (non probabilità)",s.timing.meanConfidence());
            String exportMessage="";
            if(s.benchmark){progressUpdate(s,"Esportazione benchmark…");try{benchmarkUri=exportBenchmark(s,sink,saved,refIndex,usedFrames,accepted,bracketed,meanWeight,outW,outH,seconds,bytes,coverage);exportMessage="\nZIP in Download/NightStack"+(s.benchmarkParts.isEmpty()?"":" · "+s.benchmarkParts.size()+" parti raffica");}catch(Exception|OutOfMemoryError e){if(s.cancelled)throw new java.util.concurrent.CancellationException();exportMessage="\nZIP non salvato: "+message(e);android.util.Log.w("NightStack","Benchmark export",e);}}
            final String diagnostic=summary+exportMessage;final Uri zipUri=benchmarkUri;
            if(stages!=null)stages.close();s.cleanup();
            final Uri uri=saved,orig=original;final boolean metadataFailed=s.exifWarning;
            if(s.cancelled){delete(uri);delete(orig);delete(zipUri);for(Uri part:s.benchmarkParts)delete(part);return;}
            main.post(()->{if(current(s)){lastUri=uri;lastOriginal=orig;lastDiagnostics=diagnostic;getPreferences(0).edit().putString("lastDiagnostics",diagnostic).putInt("lastWidth",outW).putInt("lastHeight",outH).putInt("lastAccepted",accepted).putInt("lastCount",s.total).putLong("lastAcquisitionMs",s.acquisitionNanos/1000000).putLong("lastProcessingMs",s.processingNanos/1000000).putLong("lastEncodingMs",s.encodeNanos/1000000).putString("lastBenchmark",zipUri==null?null:zipUri.toString()).putString("lastBenchmarkParts",android.text.TextUtils.join("\n",s.benchmarkParts)).putString("last",uri.toString()).putString("lastOriginal",orig==null?null:orig.toString()).apply();active=null;unlock(s);loadGalleryThumbnail();status.setText(metadataFailed?"Foto salvata · EXIF non copiato":"Foto salvata");detail.setText(mp(outW,outH)+" · "+accepted+"/"+s.total+" frame"+(s.mode==Fusion.Mode.DETAIL&&s.options.superResolution?(sr?" · SR":" · SR non applicata"):""));refreshControls();}else{delete(uri);delete(orig);delete(zipUri);for(Uri part:s.benchmarkParts)delete(part);}});
        }catch(Exception|OutOfMemoryError e){delete(saved);delete(original);delete(benchmarkUri);for(Uri part:s.benchmarkParts)delete(part);if(stages!=null)try{stages.close();}catch(IOException ignored){}s.cleanup();main.post(()->{if(current(s))fail("Elaborazione: "+message(e));});}
    }
    private Uri exportBenchmark(CaptureSession s,BenchmarkStages stages,Uri finalPhoto,int refIndex,boolean[] used,int accepted,int bracketed,double weight,int w,int h,double seconds,long cacheBytes,CoverageGrid coverage)throws Exception{
        String stamp=new SimpleDateFormat("yyyyMMdd_HHmmss_SSS",Locale.US).format(new Date());ContentValues cv=new ContentValues();cv.put(MediaStore.Downloads.DISPLAY_NAME,"NightStack_BENCHMARK_"+stamp+".zip");cv.put(MediaStore.Downloads.MIME_TYPE,"application/zip");cv.put(MediaStore.Downloads.RELATIVE_PATH,"Download/NightStack");cv.put(MediaStore.Downloads.IS_PENDING,1);
        Uri uri=getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,cv);if(uri==null)throw new IOException("Impossibile creare ZIP");Runnable check=()->{if(s.cancelled)throw new java.util.concurrent.CancellationException();};
        try{try(OutputStream stream=getContentResolver().openOutputStream(uri)){if(stream==null)throw new IOException("ZIP non scrivibile");try(java.util.zip.ZipOutputStream zip=new java.util.zip.ZipOutputStream(stream)){zip.setLevel(0);
            org.json.JSONObject report=new org.json.JSONObject();report.put("nv21Range",s.rapid?s.nvRange.name():"not_applicable").put("nv21RangeReason",s.nvRangeReason);report.put("version","0.21.0").put("benchmarkLevel",s.benchmarkLevel).put("framePartsPrefix",s.benchmarkLevel==2?"NightStack_BENCHMARK_"+stamp+"_part":"").put("nightColorEngine","adaptive_gamut_v1").put("mode",s.mode.name()).put("requestedMode",s.requestedMode.name()).put("lookProfile",s.lookProfile).put("width",w).put("height",h).put("requestedFrames",s.total).put("plannedFrames",s.plannedFrames).put("stopReason",s.stopReason).put("selectedMaxFrames",s.selectedMaxFrames).put("adaptiveHdr",s.adaptiveHdr).put("previewMean",s.scene.mean).put("previewShadows",s.scene.shadows).put("previewHighlights",s.scene.highlights).put("previewValid",s.scene.valid).put("thermalStart",s.thermalStart).put("thermalEnd",s.thermalEnd).put("acceptedFrames",accepted).put("referenceFrame",refIndex).put("meanFrameWeightUnits",weight).put("hdrBracketed",bracketed).put("engine",s.disk?"disk":"cpu").put("captureAndProcessingSeconds",seconds).put("cacheBytesBeforeExport",cacheBytes).put("sharp",s.options.sharp).put("noise",s.options.noise).put("hdr",s.options.hdr).put("ghost",s.options.ghost).put("best",s.options.best).put("rotation",s.options.rotation).put("superResolution",s.options.superResolution).put("lockFocus",s.lockFocus).put("lockWhite",s.lockWhite).put("tile",s.tile).put("note","Native YUV Night fuses Y and UV separately; other NV21 modes use converted RGB; JPEG copies are for viewing and export. Frame weights are expressed in full-frame units (legacy RGB uses internal steps of 15); not effective independent samples. Stages are exported as JPEG or lossless PNG; stage 01 is neutral NIGHT only; for Night Engine Pro stage 02 is an unfiltered tonal preview and stage 03 is pre-tone luma/chroma cleanup plus tone and post-tone cleanup. Final includes contrast and sharpening. Tiled HDR RGB pyramid and SR, if used, are applied to final output; intermediate stages remain native resolution.");
            org.json.JSONArray frames=new org.json.JSONArray();for(int i=0;i<s.shots.size();i++){Shot shot=s.shots.get(i);check.run();String name=String.format(Locale.US,"frames/frame_%02d.jpg",i+1);frames.put(new org.json.JSONObject().put("name",name).put("requestedRelativeEv",shot.ev).put("gyroWeight",shot.reliability).put("sharpnessScore",shot.score).put("acceptedForFusion",used[i]).put("reference",i+1==refIndex));}
            if(s.timing!=null)report.put("fineAlignmentSeconds",s.timing.fineAlignment/1e9).put("coordinateMapSeconds",s.timing.coordinateMap/1e9).put("resamplingPassSeconds",s.timing.resampling/1e9);
            report.put("camera2PersistentPreview",s.persistentPreview).put("camera2PreviewNote",s.previewNote).put("camera2PreviewRestoreError",s.previewRestoreError).put("camera2AnchorReason",s.anchorReason).put("camera2ShortAnchors",s.anchorMetadata);
            report.put("nativeYuvRequested",s.nativeYuvRequested).put("nativeYuvFusion",s.options.nativeYuv).put("adaptiveSpatialFusion",s.options.adaptiveSpatial).put("highPrecisionNight",s.options.highPrecision).put("camera2Plan",s.camera2Plan).put("camera2BurstSeconds",s.camera2BurstNanos/1e9).put("camera2Focus",s.camera2Focus).put("camera2Awb",s.camera2Awb).put("camera2RejectedFocus",s.camera2Rejected).put("camera2Frames",s.camera2Metadata).put("camera2AllFrames",s.camera2AllMetadata).put("camera2FallbackReason",s.fallbackReason);
            report.put("nightAeWaitSeconds",s.aeWait).put("nightAeReason",s.aeReason).put("nightEngine",s.mode==Fusion.Mode.NIGHT?(s.options.adaptiveSpatial?"adaptive_yuv_directional_v1":s.options.nativeYuv?"direct_yuv_local_mad_v1":s.options.highPrecision?"precision16_float_tone_v2":"percentile_chroma_local_v1"):"not_applicable").put("captureSource",s.camera2?"Camera2_YUV_direct":s.rapid?"NV21_preview_direct":"Camera1_JPEG").put("sourceWidth",s.exactWidth).put("sourceHeight",s.exactHeight).put("captureRotation",s.rotation).put("driverScene",s.driverScene).put("driverParameters",s.driverParameters).put("adaptiveNight",s.options.adaptiveNight).put("nightIso",s.options.nightIso).put("nightExposureSeconds",s.options.nightExposure).put("cameraCapabilities",s.driverCapabilities).put("baseEvIndex",s.baseEv).put("evStep",Float.isFinite(s.evStep)?s.evStep:0).put("stageFormat",s.benchmarkLossless?"PNG lossless RGB":"JPEG").put("decodedCacheRequested",s.decodedCacheRequested).put("decodedCacheUsed",s.decodedCacheUsed).put("decodedCacheSeconds",s.decodedCacheNanos/1e9).put("decodedCacheNote",s.decodedCacheNote).put("jpegQuality",s.jpegQuality).put("effectiveSpatialNoise",s.mode==Fusion.Mode.NIGHT?s.options.noise:s.mode==Fusion.Mode.DENOISE?s.options.noise:0).put("acquisitionSeconds",s.acquisitionNanos/1e9).put("processingSeconds",s.processingNanos/1e9).put("encodeAndSaveSeconds",s.encodeNanos/1e9);
            if(s.timing!=null)report.put("diskTiming",new org.json.JSONObject().put("previewRegistrationSeconds",s.timing.previewRegistration/1e9).put("regionDecodeSeconds",s.timing.regionDecode/1e9).put("localAlignmentWarpSeconds",s.timing.alignment/1e9).put("accumulationSeconds",s.timing.accumulation/1e9).put("developmentAndStagesSeconds",s.timing.development/1e9).put("rasterWriteSeconds",s.timing.rasterWrite/1e9).put("nativeWarpTiles",s.timing.nativeWarpTiles));
            if(s.timing!=null&&s.timing.confidenceCount>0)report.put("localRegistrationConfidenceMean",s.timing.meanConfidence()).put("localRegistrationConfidenceSamples",s.timing.confidenceCount);
            report.put("srScaleQuarter",s.options.srScaleQuarter).put("srActualScale",Math.max(w,h)/(double)Math.max(s.exactWidth,s.exactHeight)).put("multiBand",s.options.multiBand).put("gpuTemporalDispatches",s.gpuTemporalDispatches).put("gpuTemporalNote",s.gpuTemporalNote).put("registrationBackend",NativeRegistration.backend()).put("srTileCoverage",s.superCoverage).put("srReason",s.srReason).put("srPilotPasses",s.srPilotPasses).put("srPilotSamples",s.srPilotSamples);report.put("frames",frames);if(coverage!=null){org.json.JSONArray values=new org.json.JSONArray();for(double value:coverage.values)values.put(value);report.put("coverageGrid",new org.json.JSONObject().put("cellPx",CoverageGrid.CELL).put("columns",coverage.cols).put("rows",coverage.rows).put("valuesRowMajor",values).put("note","Reference resolution, not SR output; average weight in units of one full-weight sample, not probability"));}try(InputStream in=new FileInputStream(s.shots.get(refIndex-1).file)){zipEntry(zip,"reference.jpg",in,check);}if(stages!=null)stages.export(zip,check,s.benchmarkLossless);try(InputStream in=getContentResolver().openInputStream(finalPhoto)){if(in==null)throw new IOException("Foto finale non leggibile");zipEntry(zip,"04_finale.jpg",in,check);}zip.putNextEntry(new java.util.zip.ZipEntry("report.json"));zip.write(report.toString(2).getBytes(java.nio.charset.StandardCharsets.UTF_8));zip.closeEntry();}}
            if(s.benchmarkLevel==2)exportFrameParts(s,stamp,check);check.run();ContentValues done=new ContentValues();done.put(MediaStore.Downloads.IS_PENDING,0);getContentResolver().update(uri,done,null,null);return uri;
        }catch(Exception|OutOfMemoryError e){delete(uri);for(Uri part:s.benchmarkParts)delete(part);s.benchmarkParts.clear();throw e;}
    }
    private void exportFrameParts(CaptureSession s,String stamp,Runnable check)throws IOException{
        java.util.LinkedHashMap<String,File> files=new java.util.LinkedHashMap<>();for(int i=0;i<s.shots.size();i++){Shot shot=s.shots.get(i);if(shot.file.isFile())files.put(String.format(Locale.US,"frames/frame_%02d.jpg",i+1),shot.file);if(shot.raw!=null)files.put(String.format(Locale.US,"frames/frame_%02d.nv21",i+1),shot.raw);}for(int i=0;i<s.anchorFiles.size();i++)files.put(String.format(Locale.US,"anchors/short_%02d.nv21",i+1),s.anchorFiles.get(i));
        int index=0;for(java.util.List<String> group:BenchmarkParts.group(files)){check.run();ContentValues cv=new ContentValues();cv.put(MediaStore.Downloads.DISPLAY_NAME,String.format(Locale.US,"NightStack_BENCHMARK_%s_part%02d.zip",stamp,++index));cv.put(MediaStore.Downloads.MIME_TYPE,"application/zip");cv.put(MediaStore.Downloads.RELATIVE_PATH,"Download/NightStack");cv.put(MediaStore.Downloads.IS_PENDING,1);Uri uri=getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,cv);if(uri==null)throw new IOException("Impossibile creare parte ZIP");s.benchmarkParts.add(uri);try(OutputStream out=getContentResolver().openOutputStream(uri)){if(out==null)throw new IOException("Parte ZIP non scrivibile");try(java.util.zip.ZipOutputStream zip=new java.util.zip.ZipOutputStream(out)){zip.setLevel(0);for(String name:group)try(InputStream in=new FileInputStream(files.get(name))){zipEntry(zip,name,in,check);}}}ContentValues done=new ContentValues();done.put(MediaStore.Downloads.IS_PENDING,0);getContentResolver().update(uri,done,null,null);}
    }
    private static void zipEntry(java.util.zip.ZipOutputStream zip,String name,InputStream in,Runnable check)throws IOException{zip.putNextEntry(new java.util.zip.ZipEntry(name));byte[] b=new byte[65536];for(int n;(n=in.read(b))!=-1;){check.run();zip.write(b,0,n);}zip.closeEntry();}
    private static String srExplanation(String reason){return switch(reason){case "insufficient_frames"->"fotogrammi insufficienti";case "insufficient_global_phase_diversity"->"spostamenti sub-pixel insufficienti";case "insufficient_local_pilot_support"->"campioni locali insufficienti";case "insufficient_final_tile_coverage"->"copertura finale insufficiente";case "insufficient_sr_memory"->"memoria insufficiente per SR";case "dimensions_exceed_jpeg_limit"->"dimensioni oltre il limite JPEG";case "applied"->"ricostruzione applicata";default->"non richiesta";};}
    private void progressUpdate(CaptureSession s,String message){main.post(()->{if(current(s)){detail.setText(message);status.setText("Elaborazione");progress.setIndeterminate(true);}});}
    private void fusionProgress(CaptureSession s,int percent){main.post(()->{if(current(s)){progress.setIndeterminate(false);progress.setMax(100);progress.setProgress(percent);status.setText("Fusione · "+percent+"%");detail.setText("Elaborazione a piena risoluzione");}});}
    private void delete(Uri uri){if(uri!=null)try{getContentResolver().delete(uri,null,null);}catch(Exception ignored){}}
    private Uri saveOriginal(File file,CaptureSession s)throws IOException{
        String stamp=new SimpleDateFormat("yyyyMMdd_HHmmss_SSS",Locale.US).format(new Date());ContentValues cv=new ContentValues();cv.put(MediaStore.Images.Media.DISPLAY_NAME,"NightStack_ORIGINAL_"+stamp+".jpg");cv.put(MediaStore.Images.Media.MIME_TYPE,"image/jpeg");cv.put(MediaStore.Images.Media.RELATIVE_PATH,"Pictures/NightStack");cv.put(MediaStore.Images.Media.IS_PENDING,1);Uri uri=getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,cv);if(uri==null)throw new IOException("Memoria non disponibile");
        try{try(InputStream input=new FileInputStream(file);OutputStream output=getContentResolver().openOutputStream(uri)){if(output==null)throw new IOException("Scrittura originale fallita");byte[] buffer=new byte[65536];for(int n;(n=input.read(buffer))!=-1;)output.write(buffer,0,n);}if(s.cancelled){delete(uri);return null;}ContentValues ready=new ContentValues();ready.put(MediaStore.Images.Media.IS_PENDING,0);getContentResolver().update(uri,ready,null,null);return uri;}catch(Exception e){delete(uri);throw new IOException(e);}
    }
    private interface JpegWriter {void write(OutputStream output)throws IOException;}
    private Uri save(Bitmap b,CaptureSession s,File reference)throws IOException{return saveEncoded(s,reference,b.getWidth(),b.getHeight(),stream->{if(!b.compress(Bitmap.CompressFormat.JPEG,s.jpegQuality,stream))throw new IOException("Scrittura JPEG fallita");});}
    private Uri saveEncoded(CaptureSession s,File reference,int w,int h,JpegWriter writer)throws IOException{
        s.exifWarning=false;
        String stamp=new SimpleDateFormat("yyyyMMdd_HHmmss_SSS",Locale.US).format(new Date());ContentValues cv=new ContentValues();cv.put(MediaStore.Images.Media.DISPLAY_NAME,"NightStack_"+s.mode.name()+"_"+stamp+".jpg");cv.put(MediaStore.Images.Media.MIME_TYPE,"image/jpeg");cv.put(MediaStore.Images.Media.RELATIVE_PATH,"Pictures/NightStack");cv.put(MediaStore.Images.Media.IS_PENDING,1);Uri uri=getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,cv);if(uri==null)throw new IOException("Memoria non disponibile");
        try{try(OutputStream stream=getContentResolver().openOutputStream(uri)){if(stream==null)throw new IOException("Scrittura JPEG fallita");writer.write(stream);}if(s.cancelled){getContentResolver().delete(uri,null,null);return null;}try{ExifMetadata.copy(getContentResolver(),uri,reference,w,h);}catch(IOException|RuntimeException metadataError){s.exifWarning=true;android.util.Log.w("NightStack","EXIF non conservato",metadataError);}ContentValues ready=new ContentValues();ready.put(MediaStore.Images.Media.IS_PENDING,0);getContentResolver().update(uri,ready,null,null);return uri;}catch(Exception e){getContentResolver().delete(uri,null,null);throw new IOException(e);}
    }
    private void unlock(CaptureSession s){if(camera==null)return;try{Camera.Parameters p=camera.getParameters();if(p.isAutoExposureLockSupported())p.setAutoExposureLock(false);if(p.isAutoWhiteBalanceLockSupported())p.setAutoWhiteBalanceLock(false);if(s.baseEvKnown)p.setExposureCompensation(s.baseEv);if(s.previousFocus!=null)p.setFocusMode(s.previousFocus);camera.cancelAutoFocus();camera.setParameters(p);}catch(RuntimeException ignored){}}
    private void cancelCapture(boolean reopen){CaptureSession s=active;if(s==null)return;s.cancelled=true;active=null;worker.execute(s::cleanup);unlock(s);releaseCamera();if(reopen&&resumed){openCamera();status.setText("Sequenza annullata");}refreshControls();}
    private void fail(String error){cancelCapture(false);releaseCamera();if(resumed)openCamera();status.setText("Operazione non riuscita");detail.setText(error);refreshControls();}
    private void openLast(){if(lastUri==null)return;CameraScreen screen=new CameraScreen(this,"Ultimo scatto");if(lastOriginal!=null){screen.option(screen.body,"Confronto interattivo","Zoom sincronizzato",false,()->{screen.dismiss();compareLast();});screen.option(screen.body,"Originale di riferimento","",false,()->{screen.dismiss();openPhoto(lastOriginal);});}screen.option(screen.body,"Foto elaborata","",false,()->{screen.dismiss();openPhoto(lastUri);});screen.option(screen.body,"Analisi scatto","",false,()->{screen.dismiss();showDiagnostics();});screen.show();}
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
    private void loadGalleryThumbnail(){Uri uri=lastUri;if(uri==null||gallery==null||worker.isShutdown())return;int size=dp(48);worker.execute(()->{try{Bitmap b=getContentResolver().loadThumbnail(uri,new android.util.Size(size,size),null);main.post(()->{if(!isFinishing()&&uri.equals(lastUri)){android.graphics.drawable.BitmapDrawable d=new android.graphics.drawable.BitmapDrawable(getResources(),b);d.setGravity(Gravity.CENTER);gallery.setForeground(d);}else b.recycle();});}catch(IOException|RuntimeException|OutOfMemoryError ignored){}});}
    private void showFrameCount(){if(active!=null)return;closePro();CameraScreen screen=new CameraScreen(this,"Fotogrammi");screen.option(screen.body,"Auto","Da 4 a 12; fino a 24 in Notte YUV se abilitato nel Laboratorio",smartFrames,()->{screen.dismiss();setCount(2,true);});for(int i=0;i<frameCounts.length;i++){final int k=i;screen.option(screen.body,frameCounts[i]+" fotogrammi","Numero fisso",!smartFrames&&selected==i,()->{screen.dismiss();setCount(k,false);});}screen.show();}
    private void updateZoomLabel(Camera.Parameters p){if(zoomControl==null)return;try{zoomControl.setVisibility(p.isZoomSupported()?View.VISIBLE:View.GONE);zoomControl.setText(p.isZoomSupported()?String.format(Locale.ITALY,"%.1f×",p.getZoomRatios().get(p.getZoom())/100f):"1×");zoomControl.setContentDescription("Zoom fotografico "+zoomControl.getText());}catch(RuntimeException ignored){zoomControl.setText("1×");}}
    private void showZoom(){if(nativePreview!=null&&active==null){withCamera1(this::showZoom);return;}if(camera==null||active!=null)return;try{Camera.Parameters p=camera.getParameters();if(!p.isZoomSupported()){Toast.makeText(this,"Zoom non disponibile",Toast.LENGTH_SHORT).show();return;}List<Integer> ratios=p.getZoomRatios();String[] labels=new String[ratios.size()];for(int i=0;i<labels.length;i++)labels[i]=String.format(Locale.ITALY,"%.2f×",ratios.get(i)/100f);new AlertDialog.Builder(this).setTitle("Zoom digitale Camera1").setSingleChoiceItems(labels,p.getZoom(),(d,i)->{applyCamera(q->q.setZoom(i));d.dismiss();}).setNegativeButton("Chiudi",null).show();}catch(RuntimeException ex){status.setText("Zoom non disponibile");}}
    private interface CameraChange {void apply(Camera.Parameters p);}
    private void applyCamera(CameraChange change){if(camera==null||active!=null)return;try{Camera.Parameters p=camera.getParameters();change.apply(p);camera.setParameters(p);Camera.Parameters applied=camera.getParameters();updateZoomLabel(applied);rememberProControls(applied);}catch(RuntimeException e){Toast.makeText(this,"Impostazione rifiutata dal driver",Toast.LENGTH_SHORT).show();}}
    private String proKey(String name){return "camera_"+cameraId+"_"+name;}
    private void rememberProControls(Camera.Parameters p){android.content.SharedPreferences.Editor e=getPreferences(0).edit();e.putInt(proKey("ev"),p.getExposureCompensation());if(p.isZoomSupported())e.putInt(proKey("zoom"),p.getZoom());e.putString(proKey("focus"),p.getFocusMode());CameraCapabilities.Iso iso=CameraCapabilities.iso(p);if(iso!=null)e.putString(proKey("iso"),p.get(iso.key));e.apply();}
    private void restoreProControls(){android.content.SharedPreferences prefs=getPreferences(0);try{Camera.Parameters p=camera.getParameters();int ev=prefs.getInt(proKey("ev"),p.getExposureCompensation());p.setExposureCompensation(Math.max(p.getMinExposureCompensation(),Math.min(p.getMaxExposureCompensation(),ev)));if(p.isZoomSupported())p.setZoom(Math.max(0,Math.min(p.getMaxZoom(),prefs.getInt(proKey("zoom"),p.getZoom()))));String focus=prefs.getString(proKey("focus"),p.getFocusMode());List<String> modes=p.getSupportedFocusModes();if(modes!=null&&modes.contains(focus))p.setFocusMode(focus);camera.setParameters(p);}catch(RuntimeException ignored){}try{Camera.Parameters p=camera.getParameters();CameraCapabilities.Iso iso=CameraCapabilities.iso(p);if(iso!=null){String val=prefs.getString(proKey("iso"),null);if(iso.values.contains(val)){p.set(iso.key,val);camera.setParameters(p);}}}catch(RuntimeException ignored){}}
    private void rememberCamera(Camera.Parameters p){try{long max=0;List<Camera.Size> sizes=p.getSupportedPictureSizes();if(sizes!=null)for(Camera.Size size:sizes)max=Math.max(max,(long)size.width*size.height);float focal=p.getFocalLength(),angle=p.getHorizontalViewAngle();String desc=String.format(Locale.ITALY,"%.1f MP max",max/1e6)+(focal>0&&Float.isFinite(focal)?String.format(Locale.ITALY," · %.1f mm",focal):"")+(angle>0&&Float.isFinite(angle)?String.format(Locale.ITALY," · %.0f°",angle):"");getPreferences(0).edit().putString("cameraSummary_"+cameraId,desc).apply();}catch(RuntimeException ignored){}}
    private void showCameras(){if(active!=null)return;CameraScreen screen=new CameraScreen(this,"Fotocamera");int front=0,back=0;for(int i=0;i<Camera.getNumberOfCameras();i++){final int id=i;Camera.CameraInfo ci=new Camera.CameraInfo();try{Camera.getCameraInfo(i,ci);}catch(RuntimeException e){continue;}boolean f=ci.facing==Camera.CameraInfo.CAMERA_FACING_FRONT;int n=f?++front:++back;screen.option(screen.body,(f?"Anteriore ":"Posteriore ")+n,getPreferences(0).getString("cameraSummary_"+i,"Caratteristiche non ancora rilevate"),cameraId==i,()->{screen.dismiss();if(id!=cameraId){cameraId=id;rapidPreview=false;rapidWidth=rapidHeight=0;requestedWidth=requestedHeight=0;getPreferences(0).edit().putInt("pictureWidth",0).putInt("pictureHeight",0).apply();releaseCamera();openCamera();}});}screen.show();}
    private void closePro(){if(proPopup!=null){proPopup.dismiss();proPopup=null;}}
    private void showPro(){
        if(nativePreview!=null&&active==null){withCamera1(this::showPro);return;}if(camera==null||active!=null)return;
        if(proPopup!=null&&proPopup.isShowing()){closePro();return;}
        try{
            Camera.Parameters p=camera.getParameters();
            ProPanel panel=new ProPanel(this,ui);
            panel.header(this::closePro);
            int min=p.getMinExposureCompensation(),max=p.getMaxExposureCompensation();float step=p.getExposureCompensationStep();
            if(max>min&&Float.isFinite(step)&&step>0)panel.exposure(min,max,p.getExposureCompensation(),step,index->{applyCamera(q->{if(q.isAutoExposureLockSupported())q.setAutoExposureLock(false);q.setExposureCompensation(index);});try{return camera.getParameters().getExposureCompensation();}catch(RuntimeException e){return index;}});
            panel.choice(R.drawable.ic_pro_focus,"Fuoco",p.getSupportedFocusModes(),p.getFocusMode(),CameraCapabilities::focusLabel,value->{applyCamera(q->q.setFocusMode(value));return camera.getParameters().getFocusMode();});
            if(mode!=Fusion.Mode.HDR)panel.choice(R.drawable.ic_pro_scene,"Scena driver",p.getSupportedSceneModes(),p.getSceneMode(),CameraCapabilities::sceneLabel,value->{applyScene(value);return camera.getParameters().getSceneMode();});
            CameraCapabilities.Iso iso=CameraCapabilities.iso(p);
            if(iso!=null)panel.choice(R.drawable.ic_pro_iso,"ISO · driver",iso.values,p.get(iso.key),v->v,value->{applyCamera(q->q.set(iso.key,value));return camera.getParameters().get(iso.key);});
            panel.choice(R.drawable.ic_pro_pro,"Resa",java.util.Arrays.asList("0","1","2","3"),Integer.toString(lookProfile),v->CaptureSettings.LOOK_NAMES[Integer.parseInt(v)],v->{lookProfile=Integer.parseInt(v);getPreferences(0).edit().putInt("lookProfile",lookProfile).apply();return v;});
            panel.tools(new boolean[]{showGrid,showHistogram,showZebra,showPeaking,showLevel},gyro.levelAvailable(),(k,on)->{switch(k){case 0:showGrid=on;break;case 1:showHistogram=on;break;case 2:showZebra=on;break;case 3:showPeaking=on;break;case 4:showLevel=on;break;}getPreferences(0).edit().putBoolean("grid",showGrid).putBoolean("histogram",showHistogram).putBoolean("zebra",showZebra).putBoolean("peaking",showPeaking).putBoolean("level",showLevel).apply();});
            ScrollView scroll=new ScrollView(this);scroll.setFillViewport(false);scroll.setBackground(shape(BG,18));scroll.addView(panel,new ScrollView.LayoutParams(-1,-2));
            int width=Math.min(root.getWidth()-dp(16),dp(440)),maxHeight=Math.max(dp(160),root.getHeight()/2);scroll.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(maxHeight,View.MeasureSpec.AT_MOST));
            proPopup=new PopupWindow(scroll,width,Math.min(maxHeight,scroll.getMeasuredHeight()),true);proPopup.setBackgroundDrawable(shape(BG,18));proPopup.setOutsideTouchable(true);proPopup.setElevation(dp(8));proPopup.setOnDismissListener(()->proPopup=null);proPopup.showAtLocation(root,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL,0,root.getPaddingBottom()+dp(8));
        }catch(RuntimeException e){closePro();Toast.makeText(this,"Controlli non disponibili",Toast.LENGTH_SHORT).show();}
    }
    private void applyScene(String value){if(camera==null||active!=null)return;try{Camera.Parameters p=camera.getParameters();if(p.getSupportedSceneModes()==null||!p.getSupportedSceneModes().contains(value))return;p.setSceneMode(value);camera.setParameters(p);getPreferences(0).edit().putString(proKey("scene"),camera.getParameters().getSceneMode()).apply();releaseCamera();openCamera();}catch(RuntimeException e){Toast.makeText(this,"Scena non accettata dal driver",Toast.LENGTH_SHORT).show();}}
    private final Runnable previewTick=new Runnable(){public void run(){if(isFinishing())return;if(previewTools!=null){Bitmap sample=null;try{if(resumed&&previewing&&active==null&&(showHistogram||showZebra||showPeaking))sample=texture.getBitmap(160,120);previewTools.update(sample,resumed&&active==null&&showGrid,showHistogram,showZebra,showPeaking);previewTools.level(resumed&&previewing&&active==null&&showLevel?gyro.roll():Float.NaN);}catch(RuntimeException|OutOfMemoryError ignored){}finally{if(sample!=null)sample.recycle();}}main.postDelayed(this,350);}};
    private void showSettings(){
        if(active!=null)return;
        new SettingsPanel(this,options,superAllowed,mode,budgetInfo(),()->{
            loadOptions();showGrid=getPreferences(0).getBoolean("grid",false);showHistogram=getPreferences(0).getBoolean("histogram",false);showZebra=getPreferences(0).getBoolean("zebra",false);showPeaking=getPreferences(0).getBoolean("peaking",false);showLevel=getPreferences(0).getBoolean("level",false);if(srActive()||mode==Fusion.Mode.HDR)rapidPreview=false;if(cameraReady()){nativeSuppressed=false;nativePreviewNote="";releaseCamera();openCamera();}refreshControls();
        },this::showDiagnostics,this::showInfo,this::setMode).show();
    }
    private void showDiagnostics(){String path=getPreferences(0).getString("lastBenchmark",null);CameraScreen screen=new CameraScreen(this,"Analisi dello scatto");
        android.content.SharedPreferences prefs=getPreferences(0);int w=prefs.getInt("lastWidth",0),h=prefs.getInt("lastHeight",0);if(w>0&&h>0){screen.body.addView(text(mp(w,h)+" · "+prefs.getInt("lastAccepted",0)+"/"+prefs.getInt("lastCount",0)+" frame",24,ACCENT,true));long[] ms={prefs.getLong("lastAcquisitionMs",0),prefs.getLong("lastProcessingMs",0),prefs.getLong("lastEncodingMs",0)};long total=Math.max(1,ms[0]+ms[1]+ms[2]);String[] labels={"Acquisizione","Elaborazione","Salvataggio"};for(int i=0;i<3;i++){TextView t=text(labels[i]+" · "+String.format(Locale.ITALY,"%.1f s",ms[i]/1000.0),14,INK,false);t.setGravity(Gravity.START);screen.body.addView(t);ProgressBar bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);bar.setMax(1000);bar.setProgress((int)(ms[i]*1000/total));bar.setProgressTintList(android.content.res.ColorStateList.valueOf(ACCENT));screen.body.addView(bar,new LinearLayout.LayoutParams(-1,dp(8)));}}
        for(String line:lastDiagnostics.split("\n")){if(line.trim().isEmpty())continue;TextView t=text(line,14,INK,false);t.setGravity(Gravity.START);t.setPadding(dp(8),dp(8),dp(8),dp(8));screen.body.addView(t);}
        if(path!=null){screen.footer.addView(button("Condividi report ZIP",()->shareBenchmarks(path,false)));if(!prefs.getString("lastBenchmarkParts","").isEmpty())screen.body.addView(button("Condividi anche tutte le parti",()->shareBenchmarks(path,true)));}screen.show();}
    private void shareBenchmarks(String path,boolean all){ArrayList<Uri> uris=new ArrayList<>();uris.add(Uri.parse(path));if(all)for(String part:getPreferences(0).getString("lastBenchmarkParts","").split("\n"))if(!part.isEmpty())uris.add(Uri.parse(part));Intent share=new Intent(uris.size()>1?Intent.ACTION_SEND_MULTIPLE:Intent.ACTION_SEND).setType("application/zip").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);if(uris.size()>1)share.putParcelableArrayListExtra(Intent.EXTRA_STREAM,uris);else share.putExtra(Intent.EXTRA_STREAM,uris.get(0));android.content.ClipData clip=android.content.ClipData.newRawUri("NightStack",uris.get(0));for(int i=1;i<uris.size();i++)clip.addItem(new android.content.ClipData.Item(uris.get(i)));share.setClipData(clip);try{startActivity(Intent.createChooser(share,"Condividi benchmark"));}catch(RuntimeException e){Toast.makeText(this,"ZIP non disponibile",Toast.LENGTH_SHORT).show();}}
    private void showInfo(){CameraScreen screen=new CameraScreen(this,"Informazioni fotocamera");screen.body.addView(text("NightStack 0.21.0 · Camera1 / Camera2",18,INK,true));if(cameraReady())try{Camera.Parameters p=currentParameters();screen.body.addView(text("Foto · "+mp(pictureSize.width,pictureSize.height)+"\nAnteprima · "+mp(previewSize.width,previewSize.height),16,INK,false));if(p.isZoomSupported()){List<Integer> ratios=p.getZoomRatios();screen.body.addView(text("Zoom digitale · "+ratios.get(0)/100f+"–"+ratios.get(ratios.size()-1)/100f+"×",14,INK,false));}screen.body.addView(text("EV · "+p.getMinExposureCompensation()*p.getExposureCompensationStep()+" / "+p.getMaxExposureCompensation()*p.getExposureCompensationStep(),14,INK,false));screen.body.addView(text("NV21 · "+(nv21Available?"Disponibile":"Non disponibile"),14,INK,false));}catch(RuntimeException ignored){}screen.body.addView(text(budgetInfo(),13,MUTED,false));screen.body.addView(text("Elaborazione locale · nessuna libreria esterna",13,MUTED,false));screen.footer.addView(button("Riprova fotocamera",()->{screen.dismiss();if(active==null){releaseCamera();openCamera();}}));screen.show();}
}
