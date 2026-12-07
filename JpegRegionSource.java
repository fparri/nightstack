package it.nightstack.camera;

import android.graphics.*;
import android.media.ExifInterface;
import java.io.*;

/** One native JPEG decoder per frame, never a full-resolution bitmap. */
@SuppressWarnings("deprecation")
final class JpegRegionSource implements DiskFusion.Source,AutoCloseable {
    private final BitmapRegionDecoder decoder;private final File file;private final int rw,rh,o,w,h;
    JpegRegionSource(File f)throws IOException{file=f;o=new ExifInterface(f.getAbsolutePath()).getAttributeInt(ExifInterface.TAG_ORIENTATION,1);decoder=BitmapRegionDecoder.newInstance(f.getAbsolutePath(),false);if(decoder==null)throw new IOException("Decoder JPEG non disponibile");rw=decoder.getWidth();rh=decoder.getHeight();w=CompareGeometry.swapped(o)?rh:rw;h=CompareGeometry.swapped(o)?rw:rh;}
    public int width(){return w;}public int height(){return h;}
    // Integer pixel mapping, including mirrored EXIF orientations.
    private int rawX(int x,int y){switch(o){case 2:case 3:return rw-1-x;case 5:case 6:return y;case 7:case 8:return rw-1-y;default:return x;}}
    private int rawY(int x,int y){switch(o){case 3:case 4:return rh-1-y;case 5:case 8:return x;case 6:case 7:return rh-1-x;default:return y;}}
    public int[] read(int x,int y,int ww,int hh)throws IOException{int ax=rawX(x,y),ay=rawY(x,y),bx=rawX(x+ww-1,y+hh-1),by=rawY(x+ww-1,y+hh-1);int l=Math.min(ax,bx),t=Math.min(ay,by),r=Math.max(ax,bx)+1,b=Math.max(ay,by)+1;BitmapFactory.Options opts=new BitmapFactory.Options();opts.inPreferredConfig=Bitmap.Config.ARGB_8888;Bitmap bm=decoder.decodeRegion(new Rect(l,t,r,b),opts);if(bm==null)throw new IOException("Regione JPEG non leggibile");try{int bw=r-l,bh=b-t;if(bm.getWidth()!=bw||bm.getHeight()!=bh)throw new IOException("Decoder regionale: dimensioni inattese");int[] raw=new int[bw*bh];bm.getPixels(raw,0,bw,0,0,bw,bh);if(o==1||o==0)return raw;int[] result=new int[ww*hh];for(int j=0;j<hh;j++)for(int i=0;i<ww;i++)result[j*ww+i]=raw[(rawY(x+i,y+j)-t)*bw+rawX(x+i,y+j)-l];return result;}finally{bm.recycle();}}
    public int[] preview(int ww,int hh)throws IOException{BitmapFactory.Options opts=new BitmapFactory.Options();opts.inPreferredConfig=Bitmap.Config.ARGB_8888;opts.inSampleSize=1;while(Math.max(rw,rh)/(opts.inSampleSize*2)>=Math.max(ww,hh))opts.inSampleSize*=2;Bitmap bm=BitmapFactory.decodeFile(file.getAbsolutePath(),opts);if(bm==null)throw new IOException("Anteprima JPEG non leggibile");try{int bw=CompareGeometry.swapped(o)?hh:ww,bh=CompareGeometry.swapped(o)?ww:hh;Bitmap sm=Bitmap.createScaledBitmap(bm,bw,bh,true);try{int[] raw=new int[bw*bh],out=new int[ww*hh];sm.getPixels(raw,0,bw,0,0,bw,bh);for(int y=0;y<hh;y++)for(int x=0;x<ww;x++){double[] q=CompareGeometry.toRaw(o,(x+.5)/ww,(y+.5)/hh);out[y*ww+x]=raw[Math.min(bh-1,(int)(q[1]*bh))*bw+Math.min(bw-1,(int)(q[0]*bw))];}return out;}finally{if(sm!=bm)sm.recycle();}}finally{bm.recycle();}}
    public void close(){decoder.recycle();}
}
