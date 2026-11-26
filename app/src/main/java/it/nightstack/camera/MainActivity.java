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
    private static final int BG=0xff101418,PANEL=0xff1d252d,INK=0xffedf3f8,MUTED=0xffa7b7c4,ACCENT=0xffc6e7ff,ON_ACCENT=0xff123347;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private TextureView texture;
    private FrameLayout viewfinder;
    private TextView status,detail,modeLabel,shutter,gallery,info,cancel;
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
    private Uri lastUri;
    private static final class Session {
        final int total,rotation,maxPixels; final Fusion.Mode mode;
        int baseEv,minEv,maxEv;float evStep;boolean bracketAvailable;
        volatile boolean cancelled;
        int captured,serial;
        Fusion fusion; // accessed only on worker
        Session(int n,int rotation,Fusion.Mode mode,int maxPixels){this.total=n;this.rotation=rotation;this.mode=mode;this.maxPixels=maxPixels;}
    }
    private int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        android.app.ActivityManager am=(android.app.ActivityManager)getSystemService(ACTIVITY_SERVICE);
        if(am!=null){int heap=am.getMemoryClass();if(heap<192)outputLimit=3000000;detailLimit=heap>=384?10000000:heap>=256?8000000:outputLimit;}
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if(Build.VERSION.SDK_INT>=30)getWindow().setDecorFitsSystemWindows(false);
        else getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        getWindow().setStatusBarColor(Color.TRANSPARENT);getWindow().setNavigationBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarContrastEnforced(false);
        String uri=getPreferences(0).getString("last",null);if(uri!=null)lastUri=Uri.parse(uri);
        selected=Math.max(0,Math.min(2,getPreferences(0).getInt("count",1)));mode=Fusion.Mode.values()[Math.max(0,Math.min(4,getPreferences(0).getInt("mode",getPreferences(0).getBoolean("night",true)?1:0)))];
        buildUi();
        orientation=new OrientationEventListener(this){@Override public void onOrientationChanged(int degrees){if(degrees!=ORIENTATION_UNKNOWN)deviceOrientation=((degrees+45)/90*90)%360;}};
        if(checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.CAMERA},11);
    }
    private GradientDrawable shape(int color,float radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    private GradientDrawable outline(int color,int border,float radius){GradientDrawable d=shape(color,radius);d.setStroke(dp(1),border);return d;}
    private android.graphics.drawable.RippleDrawable ripple(int color,float radius){return new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x3888b9d4),shape(color,radius),shape(Color.WHITE,radius));}
    private TextView text(String label,int sp,int color,boolean bold){TextView t=new TextView(this);t.setText(label);t.setTextSize(sp);t.setTextColor(color);t.setGravity(Gravity.CENTER);if(bold)t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));return t;}
    private TextView button(String label,Runnable action){TextView t=text(label,14,INK,true);t.setMinHeight(dp(48));t.setPadding(dp(10),dp(6),dp(10),dp(6));t.setBackground(ripple(PANEL,24));t.setClickable(true);t.setFocusable(true);t.setOnClickListener(v->action.run());return t;}
    private LinearLayout row(){LinearLayout r=new LinearLayout(this);r.setOrientation(LinearLayout.HORIZONTAL);r.setGravity(Gravity.CENTER_VERTICAL);return r;}
    private void weighted(LinearLayout r,View v){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(48),1);p.setMargins(dp(3),0,dp(3),0);r.addView(v,p);}
    private void buildUi(){
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(BG);root.setPadding(dp(12),dp(6),dp(12),dp(8));
        root.setOnApplyWindowInsetsListener((v,insets)->{
            int l,t,r,b;
            if(Build.VERSION.SDK_INT>=30){android.graphics.Insets i=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());l=i.left;t=i.top;r=i.right;b=i.bottom;}
            else{l=insets.getSystemWindowInsetLeft();t=insets.getSystemWindowInsetTop();r=insets.getSystemWindowInsetRight();b=insets.getSystemWindowInsetBottom();}
            v.setPadding(l+dp(12),t+dp(6),r+dp(12),b+dp(8));return insets;
        });
        LinearLayout top=row();LinearLayout brand=new LinearLayout(this);brand.setOrientation(LinearLayout.VERTICAL);
        TextView title=text("NightStack",23,INK,true);title.setGravity(Gravity.START);brand.addView(title);
        TextView sub=text("FOTOGRAFIA COMPUTAZIONALE",10,MUTED,true);sub.setGravity(Gravity.START);sub.setLetterSpacing(.09f);brand.addView(sub);
        top.addView(brand,new LinearLayout.LayoutParams(0,-2,1));info=button("?",this::showInfo);info.setContentDescription("Informazioni e diagnostica");top.addView(info,new LinearLayout.LayoutParams(dp(48),dp(48)));root.addView(top,new LinearLayout.LayoutParams(-1,dp(54)));
        viewfinder=new FrameLayout(this);viewfinder.setBackground(shape(Color.BLACK,22));viewfinder.setClipToOutline(true);
        texture=new TextureView(this);texture.setSurfaceTextureListener(this);viewfinder.addView(texture,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
        viewfinder.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{if(r-l!=or-ol||b-t!=ob-ot)fitPreview();});
        texture.setOnClickListener(v->focus());texture.setContentDescription("Anteprima fotocamera, tocca per mettere a fuoco al centro");
        modeLabel=text("●  NIGHT  ·  1×",11,ACCENT,true);modeLabel.setPadding(dp(12),dp(7),dp(12),dp(7));modeLabel.setBackground(shape(0xd91d252d,20));FrameLayout.LayoutParams badge=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.START);badge.setMargins(dp(12),dp(12),0,0);viewfinder.addView(modeLabel,badge);
        LinearLayout.LayoutParams vp=new LinearLayout.LayoutParams(-1,0,1);vp.setMargins(0,dp(6),0,dp(8));root.addView(viewfinder,vp);
        status=text("Avvio fotocamera…",15,INK,true);status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);root.addView(status,new LinearLayout.LayoutParams(-1,-2));
        detail=text("Tieni il telefono fermo durante la sequenza",12,MUTED,false);detail.setMaxLines(2);root.addView(detail,new LinearLayout.LayoutParams(-1,dp(34)));
        progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);progress.setMax(8);progress.setProgressTintList(android.content.res.ColorStateList.valueOf(ACCENT));root.addView(progress,new LinearLayout.LayoutParams(-1,dp(5)));progress.setVisibility(View.INVISIBLE);
        LinearLayout modes=row(),moreModes=row();
        for(int i=0;i<MODE_NAMES.length;i++){final int j=i;toneButtons[i]=button(MODE_NAMES[i],()->setMode(Fusion.Mode.values()[j]));toneButtons[i].setTextSize(13);toneButtons[i].setContentDescription(MODE_NAMES[i]+". "+MODE_HINTS[i]);weighted(i<3?modes:moreModes,toneButtons[i]);}
        root.addView(modes,new LinearLayout.LayoutParams(-1,dp(50)));root.addView(moreModes,new LinearLayout.LayoutParams(-1,dp(50)));
        LinearLayout counts=row();String[] labels={"4 · Rapido","8 · Equilibrato","12 · Profondo"};for(int i=0;i<3;i++){final int j=i;countButtons[i]=button(labels[i],()->setCount(j));weighted(counts,countButtons[i]);}root.addView(counts,new LinearLayout.LayoutParams(-1,dp(52)));
        LinearLayout bottom=row();gallery=button("Ultima\nfoto",this::openLast);bottom.addView(gallery,new LinearLayout.LayoutParams(0,dp(54),1));
        FrameLayout shutterFrame=new FrameLayout(this);shutterFrame.setBackground(outline(BG,ACCENT,50));
        shutter=button("Scatta",this::startCapture);shutter.setTextColor(ON_ACCENT);shutter.setBackground(ripple(ACCENT,48));shutter.setContentDescription("Avvia scatto multifotogramma");FrameLayout.LayoutParams sp=new FrameLayout.LayoutParams(dp(68),dp(68),Gravity.CENTER);shutterFrame.addView(shutter,sp);
        LinearLayout.LayoutParams sf=new LinearLayout.LayoutParams(dp(80),dp(80));sf.setMargins(dp(18),0,dp(18),0);bottom.addView(shutterFrame,sf);
        cancel=button("Annulla",()->cancelCapture(true));bottom.addView(cancel,new LinearLayout.LayoutParams(0,dp(54),1));root.addView(bottom,new LinearLayout.LayoutParams(-1,dp(88)));
        setContentView(root);root.requestApplyInsets();refreshControls();
    }
    private void setCount(int i){if(active!=null)return;selected=i;getPreferences(0).edit().putInt("count",i).apply();refreshControls();}
    private int currentLimit(){return mode==Fusion.Mode.DETAIL?detailLimit:outputLimit;}
    private void setMode(Fusion.Mode m){if(active!=null)return;boolean changeSize=(mode==Fusion.Mode.DETAIL)!=(m==Fusion.Mode.DETAIL);mode=m;getPreferences(0).edit().putInt("mode",m.ordinal()).apply();if(changeSize&&camera!=null){releaseCamera();openCamera();}if(previewing)detail.setText(MODE_HINTS[m.ordinal()]);refreshControls();}
    private void select(TextView v,boolean selected){v.setBackground(ripple(selected?ACCENT:PANEL,24));v.setTextColor(selected?ON_ACCENT:INK);v.setSelected(selected);}
    private void refreshControls(){boolean busy=active!=null;for(int i=0;i<3;i++){select(countButtons[i],i==selected);countButtons[i].setEnabled(!busy);countButtons[i].setAlpha(busy?.55f:1f);}for(int i=0;i<toneButtons.length;i++){select(toneButtons[i],i==mode.ordinal());toneButtons[i].setEnabled(!busy);toneButtons[i].setAlpha(busy?.55f:1f);}modeLabel.setText("●  "+MODE_NAMES[mode.ordinal()].toUpperCase(Locale.ITALY)+"  ·  1×");shutter.setEnabled(!busy&&previewing);shutter.setAlpha(shutter.isEnabled()?1f:.4f);gallery.setEnabled(!busy&&lastUri!=null);gallery.setAlpha(gallery.isEnabled()?1f:.35f);cancel.setEnabled(busy);cancel.setAlpha(busy?1f:.35f);progress.setVisibility(busy?View.VISIBLE:View.INVISIBLE);}
    @Override protected void onResume(){super.onResume();resumed=true;if(orientation.canDetectOrientation())orientation.enable();openCamera();}
    @Override protected void onPause(){resumed=false;orientation.disable();cancelCapture(false);releaseCamera();super.onPause();}
    @Override protected void onDestroy(){worker.shutdown();main.removeCallbacksAndMessages(null);super.onDestroy();}
    @Override public void onRequestPermissionsResult(int request,String[] p,int[] results){super.onRequestPermissionsResult(request,p,results);if(request==11){if(results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED)openCamera();else{status.setText("Permesso fotocamera negato");detail.setText("Concedilo nelle impostazioni Android");}}}
    @Override public void onSurfaceTextureAvailable(SurfaceTexture surface,int width,int height){openCamera();}
    @Override public void onSurfaceTextureSizeChanged(SurfaceTexture surface,int width,int height){}
    @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture surface){cancelCapture(false);releaseCamera();return true;}
    @Override public void onSurfaceTextureUpdated(SurfaceTexture surface){}
    private void fitPreview(){if(previewSize==null||viewfinder.getWidth()==0||viewfinder.getHeight()==0)return;int w=previewSize.width,h=previewSize.height;if(displayOrientation%180!=0){int t=w;w=h;h=t;}float scale=Math.min((float)viewfinder.getWidth()/w,(float)viewfinder.getHeight()/h);texture.setLayoutParams(new FrameLayout.LayoutParams(Math.max(1,Math.round(w*scale)),Math.max(1,Math.round(h*scale)),Gravity.CENTER));}
    private static Camera.Size choosePicture(List<Camera.Size> list,Camera.Size fallback,int target){if(list==null||list.isEmpty())return fallback;Camera.Size best=null;double score=Double.POSITIVE_INFINITY;for(Camera.Size s:list){double mp=s.width*(double)s.height/1e6;double v=Math.abs(Math.log(mp/(target/1e6)))+.6*Math.abs(s.width/(double)s.height-4.0/3)+(mp>16?3:0);if(v<score){score=v;best=s;}}return best;}
    private static Camera.Size choosePreview(List<Camera.Size> list,Camera.Size fallback,Camera.Size picture){if(list==null||list.isEmpty())return fallback;Camera.Size best=null;double score=Double.POSITIVE_INFINITY;for(Camera.Size s:list){double v=5*Math.abs(s.width/(double)s.height-picture.width/(double)picture.height)+Math.abs(Math.log(s.width*(double)s.height/900000.0))+(s.width>1920?3:0);if(v<score){score=v;best=s;}}return best;}
    private void openCamera(){
        if(!resumed||camera!=null||!texture.isAvailable()||checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED)return;
        try{
            int id=-1;Camera.CameraInfo ci=new Camera.CameraInfo();for(int i=0;i<Camera.getNumberOfCameras();i++){Camera.getCameraInfo(i,ci);if(ci.facing==Camera.CameraInfo.CAMERA_FACING_BACK){id=i;break;}}
            if(id<0)throw new IllegalStateException("Fotocamera posteriore non disponibile");cameraInfo=ci;camera=Camera.open(id);
            int rotation=getWindowManager().getDefaultDisplay().getRotation();int degrees=rotation==Surface.ROTATION_90?90:rotation==Surface.ROTATION_180?180:rotation==Surface.ROTATION_270?270:0;displayOrientation=(ci.orientation-degrees+360)%360;camera.setDisplayOrientation(displayOrientation);
            try{Camera.Parameters p=camera.getParameters();Camera.Size s=choosePicture(p.getSupportedPictureSizes(),p.getPictureSize(),currentLimit());Camera.Size v=choosePreview(p.getSupportedPreviewSizes(),p.getPreviewSize(),s);p.setPictureSize(s.width,s.height);p.setPreviewSize(v.width,v.height);p.setJpegQuality(96);p.setPictureFormat(ImageFormat.JPEG);
                List<String> f=p.getSupportedFlashModes();if(f!=null&&f.contains(Camera.Parameters.FLASH_MODE_OFF))p.setFlashMode(Camera.Parameters.FLASH_MODE_OFF);
                List<String> focus=p.getSupportedFocusModes();if(focus!=null&&focus.contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE))p.setFocusMode(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE);
                camera.setParameters(p);
            }catch(RuntimeException ignored){/* vendor default parameters may be the only supported combination */}
            // Ensure no flash even if optional resolution/focus negotiation failed.
            try{Camera.Parameters p=camera.getParameters();List<String> f=p.getSupportedFlashModes();if(f!=null&&f.contains(Camera.Parameters.FLASH_MODE_OFF)){p.setFlashMode(Camera.Parameters.FLASH_MODE_OFF);camera.setParameters(p);}}catch(RuntimeException ignored){}
            Camera.Parameters applied=camera.getParameters();previewSize=applied.getPreviewSize();pictureSize=applied.getPictureSize();texture.getSurfaceTexture().setDefaultBufferSize(previewSize.width,previewSize.height);camera.setPreviewTexture(texture.getSurfaceTexture());
            camera.setErrorCallback((error,c)->{if(c==camera)fail("Errore driver fotocamera: "+error);});camera.startPreview();previewing=true;fitPreview();status.setText("Pronto per lo scatto");detail.setText(String.format(Locale.ITALY,"Camera1 · %.1f MP sorgente · max %d MP output",pictureSize.width*(double)pictureSize.height/1e6,currentLimit()/1000000));refreshControls();
        }catch(Exception e){releaseCamera();status.setText("Fotocamera non disponibile");detail.setText(message(e));refreshControls();}
    }
    private void releaseCamera(){Camera c=camera;camera=null;previewing=false;if(c!=null){try{c.setErrorCallback(null);c.stopPreview();}catch(RuntimeException ignored){}try{c.release();}catch(RuntimeException ignored){}}if(shutter!=null)refreshControls();}
    private static String message(Throwable e){String s=e.getMessage();return s==null?e.getClass().getSimpleName():s;}
    private void focus(){if(camera==null||!previewing||active!=null)return;try{Camera c=camera;status.setText("Messa a fuoco…");c.autoFocus((ok,source)->{if(camera==source&&active==null)status.setText(ok?"Fuoco acquisito":"Fuoco non confermato");});main.postDelayed(()->{if(camera==c&&active==null&&status.getText().toString().equals("Messa a fuoco…"))status.setText("Pronto per lo scatto");},1800);}catch(RuntimeException e){status.setText("Fuoco automatico non disponibile");}}
    private void startCapture(){
        if(camera==null||!previewing||active!=null)return;
        Session s=new Session(frameCounts[selected],(cameraInfo.orientation+deviceOrientation)%360,mode,currentLimit());active=s;progress.setMax(s.total);progress.setProgress(0);status.setText("Preparazione…");detail.setText("Resta fermo fino al completamento");refreshControls();
        try{camera.cancelAutoFocus();}catch(RuntimeException ignored){}
        // Rotation is set separately from optional vendor controls.
        try{Camera.Parameters p=camera.getParameters();p.setRotation(s.rotation);camera.setParameters(p);}catch(RuntimeException ignored){}
        try{Camera.Parameters p=camera.getParameters();s.baseEv=p.getExposureCompensation();s.minEv=p.getMinExposureCompensation();s.maxEv=p.getMaxExposureCompensation();s.evStep=p.getExposureCompensationStep();s.bracketAvailable=s.mode==Fusion.Mode.HDR&&s.evStep>0&&Float.isFinite(s.evStep)&&(s.minEv<s.baseEv||s.maxEv>s.baseEv);
            if(p.isAutoExposureLockSupported())p.setAutoExposureLock(!s.bracketAvailable);if(p.isAutoWhiteBalanceLockSupported())p.setAutoWhiteBalanceLock(true);camera.setParameters(p);
        }catch(RuntimeException ignored){}
        if(s.mode==Fusion.Mode.HDR&&!s.bracketAvailable)detail.setText("Bracketing non disponibile · fusione a esposizione singola");
        main.postDelayed(()->prepareNext(s),350);
    }
    private boolean current(Session s){return active==s&&!s.cancelled&&resumed;}
    private void prepareNext(Session s){
        if(!current(s)||camera==null)return;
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
        try{Camera c=camera;previewing=false;c.takePicture(null,null,(bytes,source)->{
            if(!current(s)||source!=camera||serial!=s.serial)return;s.serial++;s.captured++;progress.setProgress(s.captured);status.setText("Allineamento · "+s.captured+" / "+s.total);
            if(bytes==null||bytes.length==0){fail("Il driver ha restituito un JPEG vuoto");return;}
            try{source.startPreview();previewing=true;}catch(RuntimeException e){fail("Impossibile ripristinare anteprima: "+message(e));return;}
            final boolean last=s.captured==s.total;
            worker.execute(()->process(s,bytes,last,ev));
        });main.postDelayed(()->{if(current(s)&&s.serial==serial)fail("Timeout dello scatto. Driver non responsivo.");},18000);
        }catch(RuntimeException e){fail("Scatto non riuscito: "+message(e));}
    }
    private static Bitmap decode(byte[] jpeg,int maxPixels)throws IOException{
        BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(jpeg,0,jpeg.length,bounds);if(bounds.outWidth<=0||bounds.outHeight<=0)throw new IOException("JPEG non valido");
        BitmapFactory.Options opts=new BitmapFactory.Options();opts.inPreferredConfig=Bitmap.Config.ARGB_8888;opts.inSampleSize=1;while((long)bounds.outWidth*bounds.outHeight/(opts.inSampleSize*(long)opts.inSampleSize)>Math.min(16000000L,maxPixels*3L))opts.inSampleSize*=2;
        Bitmap b=BitmapFactory.decodeByteArray(jpeg,0,jpeg.length,opts);if(b==null)throw new IOException("Decodifica JPEG fallita");
        long max=maxPixels;long pixels=(long)b.getWidth()*b.getHeight();if(pixels>max){double ratio=Math.sqrt(max/(double)pixels);Bitmap scaled=Bitmap.createScaledBitmap(b,Math.max(1,(int)(b.getWidth()*ratio)),Math.max(1,(int)(b.getHeight()*ratio)),true);if(scaled!=b){b.recycle();b=scaled;}}
        int exif=ExifInterface.ORIENTATION_NORMAL;try{exif=new ExifInterface(new ByteArrayInputStream(jpeg)).getAttributeInt(ExifInterface.TAG_ORIENTATION,ExifInterface.ORIENTATION_NORMAL);}catch(IOException ignored){}
        Matrix m=new Matrix();switch(exif){case ExifInterface.ORIENTATION_FLIP_HORIZONTAL:m.setScale(-1,1);break;case ExifInterface.ORIENTATION_ROTATE_180:m.setRotate(180);break;case ExifInterface.ORIENTATION_FLIP_VERTICAL:m.setScale(1,-1);break;case ExifInterface.ORIENTATION_TRANSPOSE:m.setRotate(90);m.postScale(-1,1);break;case ExifInterface.ORIENTATION_ROTATE_90:m.setRotate(90);break;case ExifInterface.ORIENTATION_TRANSVERSE:m.setRotate(-90);m.postScale(-1,1);break;case ExifInterface.ORIENTATION_ROTATE_270:m.setRotate(-90);break;default:break;}
        if(!m.isIdentity()){Bitmap rotated=Bitmap.createBitmap(b,0,0,b.getWidth(),b.getHeight(),m,true);if(rotated!=b){b.recycle();b=rotated;}}return b;
    }
    private void process(Session s,byte[] jpeg,boolean last,double ev){
        if(s.cancelled)return;
        try{
            Bitmap b=decode(jpeg,s.maxPixels);int w=b.getWidth(),h=b.getHeight();int[] pixels=new int[w*h];try{b.getPixels(pixels,0,w,0,0,w,h);}finally{b.recycle();}
            if(s.cancelled)return;
            if(s.fusion==null)s.fusion=new Fusion(pixels,w,h,s.mode);else if(w==s.fusion.width()&&h==s.fusion.height())s.fusion.add(pixels,ev);
            int accepted=s.fusion.accepted(),bracketed=s.fusion.bracketed();if(s.cancelled)return;
            if(!last){main.post(()->{if(current(s)){detail.setText(accepted+" fotogrammi utilizzati · resta fermo");main.postDelayed(()->prepareNext(s),220);}});return;}
            main.post(()->{if(current(s)){status.setText("Sviluppo immagine…");detail.setText(accepted+" / "+s.total+" fotogrammi utilizzati");}});
            int outW=s.fusion.width(),outH=s.fusion.height();int[] out=s.fusion.finish();s.fusion=null;pixels=null;if(s.cancelled)return;
            Bitmap result=Bitmap.createBitmap(out,outW,outH,Bitmap.Config.ARGB_8888);Uri uri;try{uri=save(result,s);}finally{result.recycle();}
            if(s.cancelled){if(uri!=null)getContentResolver().delete(uri,null,null);return;}
            main.post(()->{if(current(s)){lastUri=uri;getPreferences(0).edit().putString("last",uri.toString()).apply();active=null;unlock(s);status.setText("Foto salvata");detail.setText(accepted+" / "+s.total+" fotogrammi · "+outW+" × "+outH+(s.mode==Fusion.Mode.HDR?(bracketed==0?" · HDR: nessuna EV distinta utilizzata":" · HDR: "+bracketed+" frame a EV variata stimati"):(accepted==1?" · solo un frame utilizzabile":"")));refreshControls();}else if(uri!=null){getContentResolver().delete(uri,null,null);}});
        }catch(Exception|OutOfMemoryError e){s.fusion=null;main.post(()->{if(current(s))fail("Elaborazione: "+message(e));});}
    }
    private Uri save(Bitmap b,Session s)throws IOException{
        String stamp=new SimpleDateFormat("yyyyMMdd_HHmmss_SSS",Locale.US).format(new Date());ContentValues cv=new ContentValues();cv.put(MediaStore.Images.Media.DISPLAY_NAME,"NightStack_"+s.mode.name()+"_"+stamp+".jpg");cv.put(MediaStore.Images.Media.MIME_TYPE,"image/jpeg");cv.put(MediaStore.Images.Media.RELATIVE_PATH,"Pictures/NightStack");cv.put(MediaStore.Images.Media.IS_PENDING,1);Uri uri=getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,cv);if(uri==null)throw new IOException("Memoria non disponibile");
        try{try(OutputStream stream=getContentResolver().openOutputStream(uri)){if(stream==null||!b.compress(Bitmap.CompressFormat.JPEG,96,stream))throw new IOException("Scrittura JPEG fallita");}if(s.cancelled){getContentResolver().delete(uri,null,null);return null;}ContentValues ready=new ContentValues();ready.put(MediaStore.Images.Media.IS_PENDING,0);getContentResolver().update(uri,ready,null,null);return uri;}catch(Exception e){getContentResolver().delete(uri,null,null);throw new IOException(e);}
    }
    private void unlock(Session s){if(camera==null)return;try{Camera.Parameters p=camera.getParameters();if(p.isAutoExposureLockSupported())p.setAutoExposureLock(false);if(p.isAutoWhiteBalanceLockSupported())p.setAutoWhiteBalanceLock(false);if(s.bracketAvailable)p.setExposureCompensation(s.baseEv);camera.setParameters(p);}catch(RuntimeException ignored){}}
    private void cancelCapture(boolean reopen){Session s=active;if(s==null)return;s.cancelled=true;active=null;worker.execute(()->s.fusion=null);unlock(s);releaseCamera();if(reopen&&resumed){openCamera();status.setText("Sequenza annullata");}refreshControls();}
    private void fail(String error){cancelCapture(false);releaseCamera();if(resumed)openCamera();status.setText("Operazione non riuscita");detail.setText(error);refreshControls();}
    private void openLast(){if(lastUri==null)return;try{Intent i=new Intent(Intent.ACTION_VIEW);i.setDataAndType(lastUri,"image/jpeg");i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(i);}catch(Exception e){new AlertDialog.Builder(this).setTitle("Ultima foto").setMessage("Apri Pictures/NightStack dalla galleria o dal file manager.").setPositiveButton("OK",null).show();}}
    private void showInfo(){String cameraDetails="Fotocamera non aperta";if(camera!=null)try{Camera.Parameters p=camera.getParameters();cameraDetails="Sorgente: "+pictureSize.width+" × "+pictureSize.height+"\nAnteprima: "+previewSize.width+" × "+previewSize.height+"\nAE lock: "+p.isAutoExposureLockSupported()+" · AWB lock: "+p.isAutoWhiteBalanceLockSupported()+"\nEV: "+p.getMinExposureCompensation()+" … "+p.getMaxExposureCompensation()+" · step "+p.getExposureCompensationStep()+"\nFocus: "+p.getFocusMode();}catch(RuntimeException ignored){}
        new AlertDialog.Builder(this).setTitle("NightStack 0.2.1").setMessage("Camera1 · Java nativo · nessuna libreria esterna\n\n"+cameraDetails+"\n\nNotte: fusione JPEG e recupero ombre. HDR+: bracketing EV e fusione JPEG, se supportato. Dettaglio: nitidezza adattiva. Anti-rumore: fusione e filtro preserva-bordi. Naturale: sola fusione. Mantieni la scena ferma; la rotazione, la forte parallasse e i soggetti in movimento possono ridurre il numero di frame utilizzabili.\n\nSalvataggio: Pictures/NightStack. Nessuna connessione Internet.").setPositiveButton("OK",null).setNeutralButton("Riprova fotocamera",(d,w)->{if(active==null){releaseCamera();openCamera();}}).show();}
}
