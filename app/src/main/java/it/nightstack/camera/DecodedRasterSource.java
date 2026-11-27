package it.nightstack.camera;
import java.io.*;
import java.util.function.BooleanSupplier;
import java.util.concurrent.CancellationException;

/** Optional raw RGB cache. Decode each native-size frame in bounded horizontal bands once.
 * No mapped whole-frame buffers and no dependency on Android. */
public final class DecodedRasterSource implements DiskFusion.Source,AutoCloseable {
    private final DiskFusion.Source original;private final File file;private final RandomAccessFile reader;private final int w,h;
    public DecodedRasterSource(DiskFusion.Source source,File file,int maxBandPixels,BooleanSupplier cancel)throws IOException{
        original=source;this.file=file;w=source.width();h=source.height();if(w<=0||h<=0||maxBandPixels<w)throw new IOException("Decoded cache band budget too small");int band=Math.max(1,Math.min(h,maxBandPixels/w));boolean complete=false;
        try(DataOutputStream out=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(file),65536))){byte[] row=new byte[w*4];java.nio.IntBuffer packed=java.nio.ByteBuffer.wrap(row).asIntBuffer();for(int y=0;y<h;y+=band){if(cancel.getAsBoolean())throw new CancellationException();int rows=Math.min(band,h-y);int[] a=source.read(0,y,w,rows);for(int j=0;j<rows;j++){if(cancel.getAsBoolean())throw new CancellationException();packed.clear();packed.put(a,j*w,w);out.write(row);}}complete=true;}finally{if(!complete)file.delete();}
        reader=new RandomAccessFile(file,"r");if(reader.length()!=(long)w*h*4){reader.close();file.delete();throw new IOException("Decoded raster incomplete");}
    }
    public int width(){return w;}public int height(){return h;}
    public int[] preview(int w,int h)throws IOException{return original.preview(w,h);}
    public int[] read(int x,int y,int ww,int hh)throws IOException{if(x<0||y<0||ww<=0||hh<=0||x+ww>w||y+hh>h)throw new IOException("Invalid raster region");int[] out=new int[ww*hh];byte[] row=new byte[ww*4];java.nio.IntBuffer packed=java.nio.ByteBuffer.wrap(row).asIntBuffer();for(int j=0;j<hh;j++){reader.seek(((long)(y+j)*w+x)*4);reader.readFully(row);packed.clear();packed.get(out,j*ww,ww);}return out;}
    public void close()throws IOException{try{reader.close();}finally{file.delete();}}
}
