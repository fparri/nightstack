package it.nightstack.camera;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.*;
import android.hardware.camera2.*;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.media.Image;
import android.media.ImageReader;
import android.os.*;
import android.util.Size;
import android.view.Surface;
import org.json.*;
import java.io.*;
import java.nio.ByteBuffer;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.zip.*;

/** Opt-in isolated Camera2 diagnostic. Never changes photographic preferences or writes vendor tags. */
final class CameraSelfTest implements AutoCloseable {
    private final CameraManager manager; private final String id; private final CameraCharacteristics chars;
    private final BooleanSupplier cancelled; private final HandlerThread thread=new HandlerThread("NightStack-SelfTest"); private final Handler handler;
    private volatile boolean closed,collect; private volatile String fatal; private volatile TotalCaptureResult latest;
    private Float manualFocus; private CameraDevice device; private CameraCaptureSession session; private volatile ImageReader yuv,jpeg;
    private final Map<Long,int[]> ys=new ConcurrentHashMap<>(); private final Map<Long,byte[]> js=new ConcurrentHashMap<>();
    private final CountDownLatch deviceClosed=new CountDownLatch(1); private Size size; private int roi;
    CameraSelfTest(Context c,String id,BooleanSupplier cancelled)throws CameraAccessException{
        this.id=id;this.cancelled=cancelled;manager=c.getSystemService(CameraManager.class);chars=manager.getCameraCharacteristics(id);thread.start();handler=new Handler(thread.getLooper());
    }
    private void check()throws IOException{if(cancelled.getAsBoolean()||closed)throw new InterruptedIOException("Diagnostica annullata");if(fatal!=null)throw new IOException(fatal);}
    private <T>T await(CompletableFuture<T> f,int ms)throws Exception{long end=SystemClock.elapsedRealtime()+ms;while(SystemClock.elapsedRealtime()<end){check();try{return f.get(100,TimeUnit.MILLISECONDS);}catch(TimeoutException ignored){}}f.cancel(false);throw new IOException("Timeout diagnostica Camera2");}
    private <T>void set(CaptureRequest.Builder b,CaptureRequest.Key<T> k,T v){List<CaptureRequest.Key<?>> keys=chars.getAvailableCaptureRequestKeys();if(keys!=null&&keys.contains(k))b.set(k,v);}
    @SuppressLint("MissingPermission") private void open()throws Exception{
        CompletableFuture<CameraDevice> f=new CompletableFuture<>();manager.openCamera(id,new CameraDevice.StateCallback(){
            public void onOpened(CameraDevice d){if(closed||cancelled.getAsBoolean()||!f.complete(d))d.close();}
            public void onClosed(CameraDevice d){deviceClosed.countDown();}
            public void onDisconnected(CameraDevice d){fatal="Camera disconnessa";d.close();f.completeExceptionally(new IOException(fatal));}
            public void onError(CameraDevice d,int e){fatal="Camera2 errore "+e;d.close();f.completeExceptionally(new IOException(fatal));}
        },handler);try{device=await(f,6000);}catch(Exception e){if(!f.cancel(false)){try{CameraDevice d=f.getNow(null);if(d!=null)d.close();}catch(CompletionException ignored){}}throw e;}
    }
    private Size choose(long max){StreamConfigurationMap map=chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);Set<Size> common=new LinkedHashSet<>(HardwareIntelligence.sizes(map,ImageFormat.YUV_420_888));common.retainAll(HardwareIntelligence.sizes(map,ImageFormat.JPEG));return common.stream().filter(s->(long)s.getWidth()*s.getHeight()<=max&&s.getWidth()>=320&&s.getHeight()>=240&&(s.getWidth()&1)==0&&(s.getHeight()&1)==0).max(Comparator.<Size>comparingInt(s->Math.abs(s.getWidth()/(double)s.getHeight()-4./3)<.03?1:0).thenComparingLong(s->(long)s.getWidth()*s.getHeight())).orElse(null);}
    private void configure(Size q)throws Exception{
        size=q;roi=Math.min(512,Math.min(q.getWidth(),q.getHeight()))&~1;final int n=roi;
        yuv=ImageReader.newInstance(q.getWidth(),q.getHeight(),ImageFormat.YUV_420_888,2);jpeg=ImageReader.newInstance(q.getWidth(),q.getHeight(),ImageFormat.JPEG,2);
        yuv.setOnImageAvailableListener(r->{try(Image im=r.acquireNextImage()){if(im==null||!collect||r!=yuv)return;Rect crop=im.getCropRect();if(crop.width()!=q.getWidth()||crop.height()!=q.getHeight())throw new IOException("Crop YUV inatteso");Image.Plane p=im.getPlanes()[0];int[] a=new int[n*n];byte[] row=new byte[n];for(int j=0;j<n;j++){YuvPacking.row(p.getBuffer(),p.getRowStride(),p.getPixelStride(),crop.left+(q.getWidth()-n)/2,crop.top+(q.getHeight()-n)/2+j,n,row);for(int i=0;i<n;i++)a[j*n+i]=row[i]&255;}ys.put(im.getTimestamp(),a);if(ys.size()>4)ys.remove(Collections.min(ys.keySet()));}catch(Exception|OutOfMemoryError e){if(!closed&&r==yuv)fatal="YUV: "+e;}},handler);
        jpeg.setOnImageAvailableListener(r->{try(Image im=r.acquireNextImage()){if(im==null||!collect||r!=jpeg||js.size()>=1)return;ByteBuffer b=im.getPlanes()[0].getBuffer();if(b.remaining()>24*1024*1024)throw new IOException("JPEG oltre budget");byte[] a=new byte[b.remaining()];b.get(a);js.put(im.getTimestamp(),a);}catch(Exception|OutOfMemoryError e){if(!closed&&r==jpeg)fatal="JPEG: "+e;}},handler);
        CompletableFuture<CameraCaptureSession> f=new CompletableFuture<>();device.createCaptureSession(Arrays.asList(yuv.getSurface(),jpeg.getSurface()),new CameraCaptureSession.StateCallback(){public void onConfigured(CameraCaptureSession s){if(closed||cancelled.getAsBoolean()||!f.complete(s))s.close();}public void onConfigureFailed(CameraCaptureSession s){s.close();f.completeExceptionally(new IOException("Combinazione YUV/JPEG rifiutata"));}},handler);try{session=await(f,5000);}catch(Exception e){if(!f.cancel(false)){try{CameraCaptureSession c=f.getNow(null);if(c!=null)c.close();}catch(CompletionException ignored){}}throw e;}
    }
    private void closeStreams(){collect=false;if(session!=null){try{session.stopRepeating();session.abortCaptures();}catch(Exception ignored){}session.close();session=null;}if(yuv!=null)yuv.setOnImageAvailableListener(null,null);if(jpeg!=null)jpeg.setOnImageAvailableListener(null,null);CountDownLatch drain=new CountDownLatch(1);handler.post(drain::countDown);try{drain.await(1500,TimeUnit.MILLISECONDS);}catch(InterruptedException e){Thread.currentThread().interrupt();}if(yuv!=null){yuv.close();yuv=null;}if(jpeg!=null){jpeg.close();jpeg=null;}ys.clear();js.clear();}
    private CaptureRequest.Builder request(int template,boolean both)throws CameraAccessException{
        CaptureRequest.Builder b=device.createCaptureRequest(template);b.addTarget(yuv.getSurface());if(both)b.addTarget(jpeg.getSurface());set(b,CaptureRequest.CONTROL_MODE,CameraMetadata.CONTROL_MODE_AUTO);set(b,CaptureRequest.CONTROL_AE_MODE,CameraMetadata.CONTROL_AE_MODE_ON);set(b,CaptureRequest.CONTROL_AWB_MODE,CameraMetadata.CONTROL_AWB_MODE_AUTO);
        int[] modes=chars.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES);set(b,CaptureRequest.CONTROL_AF_MODE,YuvPacking.contains(modes,CameraMetadata.CONTROL_AF_MODE_AUTO)?CameraMetadata.CONTROL_AF_MODE_AUTO:YuvPacking.contains(modes,CameraMetadata.CONTROL_AF_MODE_CONTINUOUS_PICTURE)?CameraMetadata.CONTROL_AF_MODE_CONTINUOUS_PICTURE:CameraMetadata.CONTROL_AF_MODE_OFF);set(b,CaptureRequest.CONTROL_AF_TRIGGER,CameraMetadata.CONTROL_AF_TRIGGER_IDLE);if(manualFocus!=null){set(b,CaptureRequest.CONTROL_AF_MODE,CameraMetadata.CONTROL_AF_MODE_OFF);set(b,CaptureRequest.LENS_FOCUS_DISTANCE,manualFocus);}if(YuvPacking.contains(chars.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_ANTIBANDING_MODES),3))set(b,CaptureRequest.CONTROL_AE_ANTIBANDING_MODE,3);return b;
    }
    private final CameraCaptureSession.CaptureCallback warmCallback=new CameraCaptureSession.CaptureCallback(){public void onCaptureCompleted(CameraCaptureSession s,CaptureRequest r,TotalCaptureResult t){latest=t;}};
    private void warm()throws Exception{
        CaptureRequest.Builder b=request(CameraDevice.TEMPLATE_PREVIEW,false);session.setRepeatingRequest(b.build(),warmCallback,handler);long end=SystemClock.elapsedRealtime()+2200;while(SystemClock.elapsedRealtime()<end){check();TotalCaptureResult t=latest;if(t!=null&&Objects.equals(t.get(CaptureResult.CONTROL_AE_STATE),CameraMetadata.CONTROL_AE_STATE_CONVERGED))break;Thread.sleep(40);}
        if(YuvPacking.contains(chars.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES),CameraMetadata.CONTROL_AF_MODE_AUTO)){set(b,CaptureRequest.CONTROL_AF_TRIGGER,CameraMetadata.CONTROL_AF_TRIGGER_START);session.capture(b.build(),warmCallback,handler);set(b,CaptureRequest.CONTROL_AF_TRIGGER,CameraMetadata.CONTROL_AF_TRIGGER_IDLE);session.setRepeatingRequest(b.build(),warmCallback,handler);end=SystemClock.elapsedRealtime()+2200;while(SystemClock.elapsedRealtime()<end){check();TotalCaptureResult t=latest;if(t!=null&&(Objects.equals(t.get(CaptureResult.CONTROL_AF_STATE),CameraMetadata.CONTROL_AF_STATE_FOCUSED_LOCKED)||Objects.equals(t.get(CaptureResult.CONTROL_AF_STATE),CameraMetadata.CONTROL_AF_STATE_NOT_FOCUSED_LOCKED)))break;Thread.sleep(40);}}
        if(Boolean.TRUE.equals(chars.get(CameraCharacteristics.CONTROL_AE_LOCK_AVAILABLE)))set(b,CaptureRequest.CONTROL_AE_LOCK,true);if(Boolean.TRUE.equals(chars.get(CameraCharacteristics.CONTROL_AWB_LOCK_AVAILABLE)))set(b,CaptureRequest.CONTROL_AWB_LOCK,true);session.setRepeatingRequest(b.build(),warmCallback,handler);Thread.sleep(300);session.stopRepeating(); // all stills use same locks; actual values checked below
        CompletableFuture<Void> barrier=new CompletableFuture<>();handler.post(()->barrier.complete(null));await(barrier,1000);
    }
    private static Object finiteOrNull(double v){return Double.isFinite(v)?v:JSONObject.NULL;}
    private static JSONObject metrics(int[] a,int n)throws JSONException{SelfTestMetrics.Result m=SelfTestMetrics.measure(a,n,n);return new JSONObject().put("meanY",m.mean).put("gradient",m.gradient).put("focusProxy",m.focus).put("clippedFraction",m.clipped).put("flatResidualProxy",finiteOrNull(SelfTestMetrics.flatResidual(a,n,n))).put("laplacianVariance",SelfTestMetrics.laplacianVariance(a,n,n));}
    private static void png(ZipOutputStream zip,String name,int[] y,int n)throws IOException{int[] pixels=new int[y.length];for(int i=0;i<y.length;i++)pixels[i]=0xff000000|y[i]*0x010101;Bitmap b=Bitmap.createBitmap(pixels,n,n,Bitmap.Config.ARGB_8888);try{zip.putNextEntry(new ZipEntry(name));if(!b.compress(Bitmap.CompressFormat.PNG,100,zip))throw new IOException("PNG non scritto");zip.closeEntry();}finally{b.recycle();}}
    private JSONObject shot(ZipOutputStream zip,String name,int noise,int edge,JSONObject base)throws Exception{
        check();ys.clear();js.clear();CaptureRequest.Builder b=request(CameraDevice.TEMPLATE_STILL_CAPTURE,true);set(b,CaptureRequest.JPEG_ORIENTATION,0);set(b,CaptureRequest.JPEG_QUALITY,(byte)96);if(YuvPacking.contains(chars.get(CameraCharacteristics.NOISE_REDUCTION_AVAILABLE_NOISE_REDUCTION_MODES),noise))set(b,CaptureRequest.NOISE_REDUCTION_MODE,noise);if(YuvPacking.contains(chars.get(CameraCharacteristics.EDGE_AVAILABLE_EDGE_MODES),edge))set(b,CaptureRequest.EDGE_MODE,edge);if(Boolean.TRUE.equals(chars.get(CameraCharacteristics.CONTROL_AE_LOCK_AVAILABLE)))set(b,CaptureRequest.CONTROL_AE_LOCK,true);if(Boolean.TRUE.equals(chars.get(CameraCharacteristics.CONTROL_AWB_LOCK_AVAILABLE)))set(b,CaptureRequest.CONTROL_AWB_LOCK,true);
        CompletableFuture<TotalCaptureResult> f=new CompletableFuture<>();collect=true;long start=SystemClock.elapsedRealtime();try{CaptureRequest req=b.build();session.capture(req,new CameraCaptureSession.CaptureCallback(){public void onCaptureCompleted(CameraCaptureSession s,CaptureRequest r,TotalCaptureResult t){f.complete(t);}public void onCaptureFailed(CameraCaptureSession s,CaptureRequest r,CaptureFailure failure){f.completeExceptionally(new IOException("Scatto rifiutato"));}},handler);TotalCaptureResult t=await(f,5000);Long ts=t.get(CaptureResult.SENSOR_TIMESTAMP);if(ts==null)throw new IOException("Timestamp assente");long end=SystemClock.elapsedRealtime()+4000;while((!ys.containsKey(ts)||!js.containsKey(ts))&&SystemClock.elapsedRealtime()<end){check();Thread.sleep(25);}int[] y=ys.get(ts);byte[] j=js.get(ts);if(y==null||j==null)throw new IOException("YUV/JPEG non associabili allo stesso timestamp");collect=false;
            BitmapRegionDecoder d=BitmapRegionDecoder.newInstance(j,0,j.length,false);if(d==null)throw new IOException("JPEG non decodificabile");int[] p=new int[roi*roi];try{if(d.getWidth()!=size.getWidth()||d.getHeight()!=size.getHeight())throw new IOException("Geometria JPEG diversa");int x=(d.getWidth()-roi)/2,z=(d.getHeight()-roi)/2;Bitmap bm=d.decodeRegion(new Rect(x,z,x+roi,z+roi),new BitmapFactory.Options());if(bm==null)throw new IOException("ROI JPEG non decodificabile");try{bm.getPixels(p,0,roi,0,0,roi,roi);}finally{bm.recycle();}}finally{d.recycle();}
            int[] limited=new int[y.length];for(int i=0;i<y.length;i++){p[i]=SelfTestMetrics.luma(p[i]);limited[i]=SelfTestMetrics.limitedToFull(y[i]);}JSONObject out=new JSONObject().put("test",name).put("noiseRequested",noise).put("edgeRequested",edge).put("manualFocusRequested",manualFocus==null?JSONObject.NULL:manualFocus).put("matchedTimestampNs",ts).put("captureMs",SystemClock.elapsedRealtime()-start).put("yuvRaw",metrics(y,roi)).put("yuvLimitedExpanded",metrics(limited,roi)).put("jpegLuma",metrics(p,roi)).put("maeFull",SelfTestMetrics.mae(y,p)).put("maeLimited",SelfTestMetrics.mae(limited,p));
            Camera2Burst.put(out,"exposureNs",t.get(CaptureResult.SENSOR_EXPOSURE_TIME));Camera2Burst.put(out,"iso",t.get(CaptureResult.SENSOR_SENSITIVITY));Camera2Burst.put(out,"afState",t.get(CaptureResult.CONTROL_AF_STATE));Camera2Burst.put(out,"afMode",t.get(CaptureResult.CONTROL_AF_MODE));Camera2Burst.put(out,"lensState",t.get(CaptureResult.LENS_STATE));Camera2Burst.put(out,"focusDiopters",t.get(CaptureResult.LENS_FOCUS_DISTANCE));Camera2Burst.put(out,"noiseEffective",t.get(CaptureResult.NOISE_REDUCTION_MODE));Camera2Burst.put(out,"edgeEffective",t.get(CaptureResult.EDGE_MODE));Camera2Burst.put(out,"aeLocked",t.get(CaptureResult.CONTROL_AE_LOCK));Camera2Burst.put(out,"awbLocked",t.get(CaptureResult.CONTROL_AWB_LOCK));Camera2Burst.put(out,"sceneFlicker",t.get(CaptureResult.STATISTICS_SCENE_FLICKER));Camera2Burst.put(out,"cropRegion",Objects.toString(t.get(CaptureResult.SCALER_CROP_REGION),null));out.put("vendorRequestDefaults",HardwareIntelligence.requestValues(chars,req));try{HardwareIntelligence.appendOis(out,t);}catch(RuntimeException ignored){}HardwareIntelligence.appendVendorValues(out,t);
            out.put("exposureComparableToBaseline",base==null?JSONObject.NULL:SelfTestMetrics.exposureComparable(base.has("exposureNs")&&!base.isNull("exposureNs")?base.getLong("exposureNs"):null,base.has("iso")&&!base.isNull("iso")?base.getInt("iso"):null,t.get(CaptureResult.SENSOR_EXPOSURE_TIME),t.get(CaptureResult.SENSOR_SENSITIVITY)));
            png(zip,name+"_yuv_raw.png",y,roi);png(zip,name+"_jpeg.png",p,roi);return out;
        }finally{collect=false;ys.clear();js.clear();}
    }
    JSONObject run(ZipOutputStream zip,Consumer<String> progress)throws Exception{
        JSONObject report=new JSONObject().put("version","1.0.0-rc10").put("cameraId",id).put("hardware",HardwareIntelligence.describe(manager,id,chars)).put("method","same-request YUV/JPEG, center crop, grayscale; not CTS certification; no geometric registration or vendor writes");JSONArray rows=new JSONArray();report.put("tests",rows);open();Size first=choose(12_000_000);if(first==null)throw new IOException("Nessuna risoluzione YUV/JPEG comune");try{configure(first);}catch(Exception e){check();closeStreams();Size small=choose(2_100_000);if(small==null||small.equals(first))throw e;report.put("fallbackReason",String.valueOf(e.getMessage()));configure(small);}report.put("size",size.toString()).put("roi",roi);warm();
        int[] nr=chars.get(CameraCharacteristics.NOISE_REDUCTION_AVAILABLE_NOISE_REDUCTION_MODES),ed=chars.get(CameraCharacteristics.EDGE_AVAILABLE_EDGE_MODES);int baseline=YuvPacking.contains(nr,2)?2:YuvPacking.contains(nr,1)?1:nr!=null&&nr.length>0?nr[0]:-1,edge=YuvPacking.contains(ed,0)?0:YuvPacking.contains(ed,1)?1:ed!=null&&ed.length>0?ed[0]:-1;
        List<int[]> plan=new ArrayList<>();plan.add(new int[]{baseline,edge});for(int n:new int[]{0,1,3,2})if(n!=baseline&&YuvPacking.contains(nr,n))plan.add(new int[]{n,edge});for(int e:new int[]{1,2})if(e!=edge&&YuvPacking.contains(ed,e))plan.add(new int[]{baseline,e});plan.add(new int[]{baseline,edge});JSONObject base=null;int i=0;
        for(int[] test:plan){check();String name=String.format(Locale.US,"%02d_nr%d_edge%d",++i,test[0],test[1]);progress.accept("Prova "+i+" / "+plan.size());JSONObject row;try{row=shot(zip,name,test[0],test[1],base);if(base==null)base=row;}catch(Exception e){check();row=new JSONObject().put("test",name).put("error",String.valueOf(e.getMessage()));rows.put(row);break;}rows.put(row);}
        JSONObject last=rows.optJSONObject(rows.length()-1);String focusNote="not_available";
        if(last!=null&&!last.has("error")&&rows.length()==plan.size()&&last.optInt("afState",-1)==CameraMetadata.CONTROL_AF_STATE_FOCUSED_LOCKED&&last.optInt("lensState",-1)==CameraMetadata.LENS_STATE_STATIONARY&&chars.getAvailableCaptureRequestKeys().contains(CaptureRequest.LENS_FOCUS_DISTANCE)&&YuvPacking.contains(chars.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES),CameraMetadata.CONTROL_AF_MODE_OFF)){
            double d=last.optDouble("focusDiopters",Double.NaN);Float max=chars.get(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE);
            if(Double.isFinite(d)&&d>=0&&max!=null&&max>0&&d<=max){
                manualFocus=(float)d;progress.accept("Confronto blocco AF / manuale");focusNote="manual_settle_unconfirmed";
                try{CaptureRequest.Builder b=request(CameraDevice.TEMPLATE_PREVIEW,false);if(Boolean.TRUE.equals(chars.get(CameraCharacteristics.CONTROL_AE_LOCK_AVAILABLE)))set(b,CaptureRequest.CONTROL_AE_LOCK,true);if(Boolean.TRUE.equals(chars.get(CameraCharacteristics.CONTROL_AWB_LOCK_AVAILABLE)))set(b,CaptureRequest.CONTROL_AWB_LOCK,true);latest=null;session.setRepeatingRequest(b.build(),warmCallback,handler);
                    long end=SystemClock.elapsedRealtime()+1000,seen=-1;int consecutive=0;while(SystemClock.elapsedRealtime()<end){check();TotalCaptureResult t=latest;if(t!=null&&t.getFrameNumber()!=seen){seen=t.getFrameNumber();Float f=t.get(CaptureResult.LENS_FOCUS_DISTANCE);boolean ok=Objects.equals(t.get(CaptureResult.CONTROL_AF_MODE),CameraMetadata.CONTROL_AF_MODE_OFF)&&Objects.equals(t.get(CaptureResult.LENS_STATE),CameraMetadata.LENS_STATE_STATIONARY)&&f!=null&&Math.abs(f-manualFocus)<=Math.max(.05f,.04f*manualFocus);consecutive=ok?consecutive+1:0;if(consecutive>=2){focusNote="manual_settle_confirmed_metadata";break;}}Thread.sleep(25);}session.stopRepeating();
                    if(consecutive>=2){JSONObject row=shot(zip,"af_manual_same_distance",baseline,edge,last);rows.put(row);}
                }catch(Exception e){check();focusNote="manual_comparison_failed: "+String.valueOf(e.getMessage());}
            }
        }
        String recovery="not_attempted";
        if(manualFocus!=null){manualFocus=null;progress.accept("Ripristino autofocus e verifica");try{
            CaptureRequest.Builder b=request(CameraDevice.TEMPLATE_PREVIEW,false);Object tag=new Object();b.setTag(tag);
            if(Boolean.TRUE.equals(chars.get(CameraCharacteristics.CONTROL_AE_LOCK_AVAILABLE)))set(b,CaptureRequest.CONTROL_AE_LOCK,true);
            if(Boolean.TRUE.equals(chars.get(CameraCharacteristics.CONTROL_AWB_LOCK_AVAILABLE)))set(b,CaptureRequest.CONTROL_AWB_LOCK,true);
            set(b,CaptureRequest.CONTROL_AF_TRIGGER,CameraMetadata.CONTROL_AF_TRIGGER_CANCEL);session.capture(b.build(),warmCallback,handler);
            set(b,CaptureRequest.CONTROL_AF_TRIGGER,CameraMetadata.CONTROL_AF_TRIGGER_START);session.capture(b.build(),warmCallback,handler);
            set(b,CaptureRequest.CONTROL_AF_TRIGGER,CameraMetadata.CONTROL_AF_TRIGGER_IDLE);latest=null;session.setRepeatingRequest(b.build(),warmCallback,handler);
            long deadline=SystemClock.elapsedRealtime()+3000,seen=-1;int count=0;
            while(SystemClock.elapsedRealtime()<deadline){check();TotalCaptureResult t=latest;if(t!=null&&t.getRequest().getTag()==tag&&t.getFrameNumber()!=seen){seen=t.getFrameNumber();boolean ok=Objects.equals(t.get(CaptureResult.CONTROL_AF_STATE),CameraMetadata.CONTROL_AF_STATE_FOCUSED_LOCKED)&&Objects.equals(t.get(CaptureResult.CONTROL_AF_MODE),CameraMetadata.CONTROL_AF_MODE_AUTO)&&Objects.equals(t.get(CaptureResult.LENS_STATE),CameraMetadata.LENS_STATE_STATIONARY);count=ok?count+1:0;if(count>=2)break;}Thread.sleep(25);}
            session.stopRepeating();recovery=count>=2?"relocked_metadata":"relock_unconfirmed";
            if(count>=2)rows.put(shot(zip,"af_auto_recovered",baseline,edge,last));
        }catch(Exception e){check();recovery="relock_failed: "+String.valueOf(e.getMessage());}}
        report.put("focusRecovery",recovery);
        report.put("focusComparison",focusNote);
        report.put("completedPairs",(int)java.util.stream.IntStream.range(0,rows.length()).filter(k->!rows.optJSONObject(k).has("error")).count());zip.putNextEntry(new ZipEntry("report.json"));zip.write(report.toString(2).getBytes(java.nio.charset.StandardCharsets.UTF_8));zip.closeEntry();return report;
    }
    @Override public void close(){closed=true;closeStreams();if(device!=null){device.close();try{deviceClosed.await(2000,TimeUnit.MILLISECONDS);}catch(InterruptedException e){Thread.currentThread().interrupt();}}thread.quitSafely();try{thread.join(2500);}catch(InterruptedException e){Thread.currentThread().interrupt();}}
}
