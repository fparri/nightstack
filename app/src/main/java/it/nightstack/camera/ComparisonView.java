package it.nightstack.camera;

import android.content.ContentResolver;
import android.content.Context;
import android.graphics.*;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.view.*;
import java.io.*;
import java.util.concurrent.*;

/** Synchronized viewport. Small overview bitmaps plus on-demand JPEG regions at native detail. */
@SuppressWarnings("deprecation")
final class ComparisonView extends View implements AutoCloseable {
    static final class Source {
        final Uri uri; final int width,height,orientation; final Bitmap preview;
        Source(ContentResolver resolver,Uri uri)throws IOException{
            this.uri=uri;BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;
            try(InputStream in=open(resolver,uri)){BitmapFactory.decodeStream(in,null,bounds);}
            width=bounds.outWidth;height=bounds.outHeight;if(width<=0||height<=0)throw new IOException("JPEG non valido");
            int o=1;try(InputStream in=open(resolver,uri)){o=new ExifInterface(in).getAttributeInt(ExifInterface.TAG_ORIENTATION,1);}catch(IOException ignored){}orientation=o>=1&&o<=8?o:1;
            BitmapFactory.Options opts=new BitmapFactory.Options();opts.inPreferredConfig=Bitmap.Config.ARGB_8888;opts.inSampleSize=1;
            while((long)width*height/(opts.inSampleSize*(long)opts.inSampleSize)>1000000L)opts.inSampleSize*=2;
            try(InputStream in=open(resolver,uri)){preview=BitmapFactory.decodeStream(in,null,opts);}if(preview==null)throw new IOException("Anteprima non disponibile");
        }
        int uprightWidth(){return CompareGeometry.swapped(orientation)?height:width;}
        int uprightHeight(){return CompareGeometry.swapped(orientation)?width:height;}
        private static InputStream open(ContentResolver resolver,Uri uri)throws IOException{InputStream in=resolver.openInputStream(uri);if(in==null)throw new IOException("Foto non disponibile");return in;}
        Tile region(ContentResolver resolver,double[] normalized,float screenWidth,float screenHeight)throws IOException{
            double[] b=CompareGeometry.rawBounds(orientation,normalized[0],normalized[1],normalized[2],normalized[3]);
            Rect raw=new Rect(Math.max(0,(int)Math.floor(b[0]*width)-2),Math.max(0,(int)Math.floor(b[1]*height)-2),Math.min(width,(int)Math.ceil(b[2]*width)+2),Math.min(height,(int)Math.ceil(b[3]*height)+2));
            if(raw.isEmpty())return null;
            BitmapFactory.Options opts=new BitmapFactory.Options();opts.inPreferredConfig=Bitmap.Config.ARGB_8888;opts.inSampleSize=1;
            float dw=CompareGeometry.swapped(orientation)?screenHeight:screenWidth,dh=CompareGeometry.swapped(orientation)?screenWidth:screenHeight;
            // Decode enough pixels for the screen (up to 2 MP per image), never upscale a tile.
            while((long)raw.width()*raw.height()/(opts.inSampleSize*(long)opts.inSampleSize)>2000000L || (raw.width()/(float)opts.inSampleSize>Math.max(1,dw)*2 && raw.height()/(float)opts.inSampleSize>Math.max(1,dh)*2))opts.inSampleSize*=2;
            try(InputStream in=open(resolver,uri)){
                BitmapRegionDecoder decoder=BitmapRegionDecoder.newInstance(in,false);if(decoder==null)throw new IOException("JPEG region decoder non disponibile");
                try{Bitmap bitmap=decoder.decodeRegion(raw,opts);if(bitmap==null)throw new IOException("Regione JPEG non disponibile");return new Tile(bitmap,raw,opts.inSampleSize);}finally{decoder.recycle();}
            }
        }
        Matrix transform(){Matrix m=new Matrix();float w=width,h=height;float[] v;
            switch(orientation){case 2:v=new float[]{-1,0,w,0,1,0,0,0,1};break;case 3:v=new float[]{-1,0,w,0,-1,h,0,0,1};break;case 4:v=new float[]{1,0,0,0,-1,h,0,0,1};break;case 5:v=new float[]{0,1,0,1,0,0,0,0,1};break;case 6:v=new float[]{0,-1,h,1,0,0,0,0,1};break;case 7:v=new float[]{0,-1,h,-1,0,w,0,0,1};break;case 8:v=new float[]{0,1,0,-1,0,w,0,0,1};break;default:v=new float[]{1,0,0,0,1,0,0,0,1};}m.setValues(v);return m;
        }
        void close(){preview.recycle();}
    }
    private static final class Tile {final Bitmap image;final Rect raw;final int sample;Tile(Bitmap image,Rect raw,int sample){this.image=image;this.raw=raw;this.sample=sample;}void close(){image.recycle();}}
    interface Listener {void changed(float zoom,String detail);}
    private final Source before,after;private final Listener listener;private final ContentResolver resolver;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);private final Handler ui=new Handler(Looper.getMainLooper());
    private final ExecutorService decoder=Executors.newSingleThreadExecutor();private final ScaleGestureDetector pinch;private final GestureDetector gesture;
    private final RectF image=new RectF();private float zoom=1,split=.5f,left,top,fitW,fitH;private Tile a,b;private boolean closed,running;private int revision;private String tileStatus="";
    private final Runnable request=this::loadDetail;
    ComparisonView(Context context,Source before,Source after,Listener listener){super(context);this.before=before;this.after=after;this.listener=listener;resolver=context.getContentResolver();setBackgroundColor(Color.BLACK);setContentDescription("Confronto sincronizzato. Pizzica per ingrandire, trascina per spostare, doppio tocco per zoom.");setFocusable(true);
        pinch=new ScaleGestureDetector(context,new ScaleGestureDetector.SimpleOnScaleGestureListener(){@Override public boolean onScale(ScaleGestureDetector d){zoomTo(zoom*d.getScaleFactor(),d.getFocusX(),d.getFocusY());return true;}});
        gesture=new GestureDetector(context,new GestureDetector.SimpleOnGestureListener(){@Override public boolean onDown(MotionEvent e){return true;}@Override public boolean onScroll(MotionEvent e1,MotionEvent e2,float dx,float dy){if(!pinch.isInProgress()&&e2.getPointerCount()==1&&zoom>1){left-=dx;top-=dy;changed();}return true;}@Override public boolean onDoubleTap(MotionEvent e){zoomTo(zoom>1?1:Math.min(4,maxZoom()),e.getX(),e.getY());return true;}@Override public boolean onSingleTapUp(MotionEvent e){performClick();return true;}});
    }
    @Override public boolean performClick(){super.performClick();return true;}
    private float maxZoom(){return Math.max(16,fitW>0?after.uprightWidth()/fitW:1);}
    @Override protected void onSizeChanged(int w,int h,int oldw,int oldh){super.onSizeChanged(w,h,oldw,oldh);if(w<=0||h<=0)return;float s=Math.min(w/(float)after.uprightWidth(),h/(float)after.uprightHeight());fitW=after.uprightWidth()*s;fitH=after.uprightHeight()*s;zoom=1;left=(w-fitW)/2;top=(h-fitH)/2;changed();}
    void split(float value){split=Math.max(0,Math.min(1,value));invalidate();}
    void zoomBy(float factor){zoomTo(zoom*factor,getWidth()/2f,getHeight()/2f);}
    void reset(){zoomTo(1,getWidth()/2f,getHeight()/2f);}
    void actualPixels(){if(fitW>0)zoomTo(after.uprightWidth()/fitW,getWidth()/2f,getHeight()/2f);}
    private void zoomTo(float next,float fx,float fy){if(fitW<=0)return;next=Math.max(1,Math.min(maxZoom(),next));float ratio=next/zoom;left=CompareGeometry.zoomOffset(left,fx,ratio);top=CompareGeometry.zoomOffset(top,fy,ratio);zoom=next;changed();}
    private void changed(){if(closed)return;float w=fitW*zoom,h=fitH*zoom;left=CompareGeometry.clampOffset(left,w,getWidth());top=CompareGeometry.clampOffset(top,h,getHeight());image.set(left,top,left+w,top+h);revision++;tileStatus="";listener.changed(zoom,zoom>1?"Dettaglio in caricamento…":"Vista intera");invalidate();ui.removeCallbacks(request);if(zoom>1)ui.postDelayed(request,140);else clearTiles();}
    private void clearTiles(){if(a!=null)a.close();if(b!=null)b.close();a=b=null;}
    private void loadDetail(){if(closed||running||zoom<=1||image.width()<=0)return;final int version=revision;final double[] region={Math.max(0,-image.left/image.width()),Math.max(0,-image.top/image.height()),Math.min(1,(getWidth()-image.left)/image.width()),Math.min(1,(getHeight()-image.top)/image.height())};final float sw=(float)((region[2]-region[0])*image.width()),sh=(float)((region[3]-region[1])*image.height());running=true;
        decoder.execute(()->{Tile x=null,y=null;try{x=before.region(resolver,region,sw,sh);y=after.region(resolver,region,sw,sh);}catch(Exception|OutOfMemoryError e){if(x!=null)x.close();if(y!=null)y.close();x=y=null;}final Tile aa=x,bb=y;ui.post(()->{running=false;if(closed||version!=revision){if(aa!=null)aa.close();if(bb!=null)bb.close();if(!closed&&zoom>1){ui.removeCallbacks(request);ui.postDelayed(request,80);}return;}clearTiles();a=aa;b=bb;tileStatus=a!=null&&b!=null?(a.sample==1&&b.sample==1?"Dettaglio JPEG nativo":"Dettaglio JPEG adattato allo schermo"):"Dettaglio non disponibile · anteprima";listener.changed(zoom,tileStatus);invalidate();});});
    }
    private void drawSource(Canvas c,Source source,Tile tile){c.save();c.translate(image.left,image.top);c.scale(image.width()/source.uprightWidth(),image.height()/source.uprightHeight());c.concat(source.transform());c.drawBitmap(source.preview,null,new RectF(0,0,source.width,source.height),paint);if(tile!=null)c.drawBitmap(tile.image,null,new RectF(tile.raw),paint);c.restore();}
    @Override protected void onDraw(Canvas c){super.onDraw(c);if(closed||image.isEmpty())return;float visibleL=Math.max(0,image.left),visibleR=Math.min(getWidth(),image.right),x=visibleL+(visibleR-visibleL)*split;float y1=Math.max(0,image.top),y2=Math.min(getHeight(),image.bottom);c.save();c.clipRect(visibleL,y1,visibleR,y2);drawSource(c,after,b);c.save();c.clipRect(visibleL,y1,x,y2);drawSource(c,before,a);c.restore();paint.setColor(Color.WHITE);paint.setStrokeWidth(getResources().getDisplayMetrics().density*2);if(split>0&&split<1)c.drawLine(x,y1,x,y2,paint);c.restore();}
    @Override public boolean onTouchEvent(MotionEvent e){if(closed)return false;pinch.onTouchEvent(e);gesture.onTouchEvent(e);return true;}
    @Override public void close(){if(closed)return;closed=true;ui.removeCallbacks(request);decoder.shutdown();clearTiles();before.close();after.close();}
}
