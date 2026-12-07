package it.nightstack.camera;
import java.io.*;
import java.util.zip.*;

/** RGB PNG from a disk ARGB raster. Uses bounded scanline and IDAT buffers, no bitmap. */
public final class StreamingPng {
    private static void chunk(DataOutputStream out,String type,byte[] data,int size)throws IOException{byte[] t=type.getBytes(java.nio.charset.StandardCharsets.US_ASCII);CRC32 crc=new CRC32();crc.update(t);crc.update(data,0,size);out.writeInt(size);out.write(t);out.write(data,0,size);out.writeInt((int)crc.getValue());}
    private static final class Idat extends OutputStream {final DataOutputStream out;final byte[] buffer=new byte[65536];int used;Idat(DataOutputStream o){out=o;}public void write(int b)throws IOException{buffer[used++]=(byte)b;if(used==buffer.length)flush();}public void write(byte[] b,int off,int len)throws IOException{while(len>0){int n=Math.min(len,buffer.length-used);System.arraycopy(b,off,buffer,used,n);used+=n;off+=n;len-=n;if(used==buffer.length)flush();}}public void flush()throws IOException{if(used>0){chunk(out,"IDAT",buffer,used);used=0;}}}
    public static void encode(File raster,int w,int h,OutputStream output,Runnable check)throws IOException{
        if(w<=0||h<=0||w>65535||h>65535)throw new IOException("PNG dimensions");DataOutputStream out=new DataOutputStream(output);out.write(new byte[]{(byte)137,80,78,71,13,10,26,10});ByteArrayOutputStream b=new ByteArrayOutputStream(13);DataOutputStream header=new DataOutputStream(b);header.writeInt(w);header.writeInt(h);header.write(new byte[]{8,2,0,0,0});chunk(out,"IHDR",b.toByteArray(),13);Idat idat=new Idat(out);Deflater def=new Deflater(3);
        try(RandomAccessFile f=new RandomAccessFile(raster,"r")){if(f.length()!=(long)w*h*4)throw new IOException("Incomplete PNG raster");DeflaterOutputStream zip=new DeflaterOutputStream(idat,def,32768);byte[] row=new byte[w*4],line=new byte[w*3+1];line[0]=1;for(int y=0;y<h;y++){check.run();f.readFully(row);int r=0,g=0,bl=0;for(int x=0;x<w;x++){int k=x*4,i=x*3+1,rr=row[k+1]&255,gg=row[k+2]&255,bb=row[k+3]&255;line[i]=(byte)(rr-r);line[i+1]=(byte)(gg-g);line[i+2]=(byte)(bb-bl);r=rr;g=gg;bl=bb;}zip.write(line);}zip.finish();idat.flush();}finally{def.end();}chunk(out,"IEND",new byte[0],0);out.flush();
    }
}
