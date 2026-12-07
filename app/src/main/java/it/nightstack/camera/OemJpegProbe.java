package it.nightstack.camera;

import android.annotation.TargetApi;
import android.graphics.ImageFormat;
import android.hardware.camera2.*;
import android.hardware.camera2.params.OutputConfiguration;
import android.hardware.camera2.params.ExtensionSessionConfiguration;
import android.media.Image;
import android.media.ImageReader;
import android.os.Build;
import android.os.Handler;
import android.os.SystemClock;
import android.util.Size;
import org.json.*;
import java.io.*;
import java.nio.ByteBuffer;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;
import java.util.zip.*;

/** Explicit diagnostic only. JPEG-only sessions, no preview/3A warmup, no silent
 * fallback to a different engine. Original JPEGs, not inputs to YUV fusion. */
final class OemJpegProbe {
    interface Check {void run() throws IOException;}
    private static <T>T await(CompletableFuture<T> f,int timeout,Check check)throws Exception{
        long end=SystemClock.elapsedRealtime()+timeout;
        while(SystemClock.elapsedRealtime()<end){check.run();try{return f.get(100,TimeUnit.MILLISECONDS);}catch(TimeoutException ignored){}}
        throw new IOException("Timeout OEM JPEG");
    }
    private static Size select(Collection<Size> sizes){
        return sizes.stream().filter(s->ResolutionPolicy.fits(s.getWidth(),s.getHeight(),ResolutionPolicy.NOMINAL_12MP_LIMIT))
            .max(Comparator.<Size>comparingInt(s->Math.abs(s.getWidth()/(double)s.getHeight()-4./3)<.03?1:0)
                .thenComparingLong(s->ResolutionPolicy.pixels(s.getWidth(),s.getHeight()))).orElse(null);
    }
    static JSONArray run(CameraManager manager,String id,CameraDevice device,CameraCharacteristics chars,Handler handler,Check check,ZipOutputStream zip,Consumer<String> progress)throws Exception{
        JSONArray rows=new JSONArray();
        Set<Size> standard=HardwareIntelligence.sizes(chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP),ImageFormat.JPEG);
        Size size=select(standard);
        for(int mode=0;mode<2;mode++){
            String name=mode==0?"jpeg_standard":"jpeg_scene_hdr";JSONObject row=new JSONObject().put("path",name);rows.put(row);check.run();
            if(size==null||mode==1&&(!YuvPacking.contains(chars.get(CameraCharacteristics.CONTROL_AVAILABLE_SCENE_MODES),CameraMetadata.CONTROL_SCENE_MODE_HDR)||!chars.getAvailableCaptureRequestKeys().contains(CaptureRequest.CONTROL_SCENE_MODE)||!chars.getAvailableCaptureRequestKeys().contains(CaptureRequest.CONTROL_MODE))){row.put("status","not_supported");continue;}
            progress.accept("OEM: "+name);
            try{standard(device,chars,handler,check,zip,name,size,mode==1,row);}catch(Exception e){check.run();row.put("status","failed").put("error",String.valueOf(e.getMessage()));}
        }
        if(Build.VERSION.SDK_INT>=31)Api31.run(manager,id,device,handler,check,zip,progress,rows,size);
        return rows;
    }
    private static final class JpegInput implements AutoCloseable {
        final ImageReader reader;final CompletableFuture<byte[]> data=new CompletableFuture<>();volatile long timestamp;
        JpegInput(Size q,Handler h){reader=ImageReader.newInstance(q.getWidth(),q.getHeight(),ImageFormat.JPEG,2);
            reader.setOnImageAvailableListener(r->{try(Image im=r.acquireNextImage()){if(im==null||data.isDone())return;ByteBuffer b=im.getPlanes()[0].getBuffer();if(b.remaining()>24*1024*1024)throw new IOException("JPEG oltre 24 MiB");byte[] a=new byte[b.remaining()];b.get(a);timestamp=im.getTimestamp();data.complete(a);}catch(Exception|OutOfMemoryError e){data.completeExceptionally(e);}},h);}
        public void close(){data.cancel(false);reader.setOnImageAvailableListener(null,null);reader.close();}
    }
    private static void save(ZipOutputStream zip,String name,Size size,JpegInput in,byte[] bytes,long start,JSONObject row)throws Exception{
        if(bytes.length<4||(bytes[0]&255)!=255||(bytes[1]&255)!=216)throw new IOException("JPEG non valido");
        android.graphics.BitmapFactory.Options options=new android.graphics.BitmapFactory.Options();options.inJustDecodeBounds=true;android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.length,options);
        if(options.outWidth<=0||options.outHeight<=0)throw new IOException("JPEG non decodificabile");
        long captureMs=SystemClock.elapsedRealtime()-start;zip.putNextEntry(new ZipEntry("oem/"+name+".jpg"));zip.write(bytes);zip.closeEntry();
        row.put("status","captured").put("requestedSize",size.toString()).put("jpegWidth",options.outWidth).put("jpegHeight",options.outHeight).put("bytes",bytes.length).put("imageTimestampNs",in.timestamp).put("captureMs",captureMs).put("warmup",false);
    }
    private static void standard(CameraDevice device,CameraCharacteristics chars,Handler handler,Check check,ZipOutputStream zip,String name,Size size,boolean hdr,JSONObject row)throws Exception{
        try(JpegInput in=new JpegInput(size,handler)){
            CompletableFuture<CameraCaptureSession> configured=new CompletableFuture<>();CountDownLatch closed=new CountDownLatch(1);CameraCaptureSession session=null;
            try{
                device.createCaptureSession(Collections.singletonList(in.reader.getSurface()),new CameraCaptureSession.StateCallback(){
                    public void onConfigured(CameraCaptureSession s){if(!configured.complete(s))s.close();}
                    public void onConfigureFailed(CameraCaptureSession s){s.close();configured.completeExceptionally(new IOException("Sessione JPEG rifiutata"));}
                    public void onClosed(CameraCaptureSession s){closed.countDown();}
                },handler);
                session=await(configured,6000,check);CaptureRequest.Builder b=device.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE);b.addTarget(in.reader.getSurface());
                if(hdr){b.set(CaptureRequest.CONTROL_MODE,CameraMetadata.CONTROL_MODE_USE_SCENE_MODE);b.set(CaptureRequest.CONTROL_SCENE_MODE,CameraMetadata.CONTROL_SCENE_MODE_HDR);}
                CompletableFuture<TotalCaptureResult> result=new CompletableFuture<>();long start=SystemClock.elapsedRealtime();
                session.capture(b.build(),new CameraCaptureSession.CaptureCallback(){
                    public void onCaptureCompleted(CameraCaptureSession s,CaptureRequest r,TotalCaptureResult t){result.complete(t);}
                    public void onCaptureFailed(CameraCaptureSession s,CaptureRequest r,CaptureFailure f){result.completeExceptionally(new IOException("Scatto JPEG rifiutato"));in.data.completeExceptionally(new IOException("Scatto JPEG rifiutato"));}
                },handler);
                TotalCaptureResult t=await(result,8000,check);byte[] bytes=await(in.data,8000,check);Long ts=t.get(CaptureResult.SENSOR_TIMESTAMP);if(ts==null||ts!=in.timestamp)throw new IOException("Timestamp JPEG non associabile");
                Camera2Burst.put(row,"sceneModeEffective",t.get(CaptureResult.CONTROL_SCENE_MODE));Camera2Burst.put(row,"exposureNs",t.get(CaptureResult.SENSOR_EXPOSURE_TIME));Camera2Burst.put(row,"iso",t.get(CaptureResult.SENSOR_SENSITIVITY));Camera2Burst.put(row,"afState",t.get(CaptureResult.CONTROL_AF_STATE));save(zip,name,size,in,bytes,start,row);
            }finally{if(session!=null){session.close();closed.await(1500,TimeUnit.MILLISECONDS);}else if(!configured.cancel(false)){try{CameraCaptureSession s=configured.getNow(null);if(s!=null)s.close();}catch(CompletionException ignored){}}}
        }
    }
    @TargetApi(31) private static final class Api31 {
        static void run(CameraManager manager,String id,CameraDevice device,Handler handler,Check check,ZipOutputStream zip,Consumer<String> progress,JSONArray rows,Size standardSize)throws Exception{
            CameraExtensionCharacteristics c=manager.getCameraExtensionCharacteristics(id);
            Executor executor=r->handler.post(r);
            for(int extension:new int[]{CameraExtensionCharacteristics.EXTENSION_AUTOMATIC,CameraExtensionCharacteristics.EXTENSION_HDR}){
                String name=extension==CameraExtensionCharacteristics.EXTENSION_HDR?"extension_hdr":"extension_automatic";JSONObject row=new JSONObject().put("path",name).put("extensionId",extension);rows.put(row);check.run();
                try{
                    if(!c.getSupportedExtensions().contains(extension)){row.put("status","not_supported");continue;}
                    List<Size> sizes=c.getExtensionSupportedSizes(extension,ImageFormat.JPEG);Size size=standardSize!=null&&sizes.contains(standardSize)?standardSize:select(sizes);
                    if(size==null){row.put("status","no_jpeg_within_budget");continue;}
                    progress.accept("OEM: "+name);
                    try(JpegInput in=new JpegInput(size,handler)){
                        CompletableFuture<CameraExtensionSession> configured=new CompletableFuture<>();CountDownLatch closed=new CountDownLatch(1);CameraExtensionSession session=null;
                        try{
                            device.createExtensionSession(new ExtensionSessionConfiguration(extension,Collections.singletonList(new OutputConfiguration(in.reader.getSurface())),executor,new CameraExtensionSession.StateCallback(){
                                @Override public void onConfigured(CameraExtensionSession s){
                                    if(!configured.complete(s)){
                                        try{s.close();}
                                        catch(CameraAccessException e){android.util.Log.w("NightStack","Chiusura Extension tardiva fallita",e);}
                                    }
                                }
                                @Override public void onConfigureFailed(CameraExtensionSession s){
                                    IOException failure=new IOException("Sessione Extension rifiutata");
                                    try{s.close();}
                                    catch(CameraAccessException e){failure.addSuppressed(e);}
                                    finally{configured.completeExceptionally(failure);}
                                }
                                public void onClosed(CameraExtensionSession s){closed.countDown();}
                            }));
                            session=await(configured,8000,check);CaptureRequest.Builder b=device.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE);b.addTarget(in.reader.getSurface());
                            long start=SystemClock.elapsedRealtime();
                            session.capture(b.build(),executor,new CameraExtensionSession.ExtensionCaptureCallback(){
                                public void onCaptureFailed(CameraExtensionSession s,CaptureRequest r){in.data.completeExceptionally(new IOException("Extension capture failed"));}
                                public void onCaptureSequenceAborted(CameraExtensionSession s,int sequenceId){in.data.completeExceptionally(new IOException("Extension sequence aborted"));}
                            });
                            byte[] bytes=await(in.data,15000,check);check.run();save(zip,name,size,in,bytes,start,row);
                        }finally{if(session!=null){session.close();closed.await(1500,TimeUnit.MILLISECONDS);}else if(!configured.cancel(false)){try{CameraExtensionSession s=configured.getNow(null);if(s!=null)s.close();}catch(CompletionException ignored){}}}
                    }
                }catch(Exception e){check.run();row.put("status","failed").put("error",String.valueOf(e.getMessage()));}
            }
        }
    }
}
