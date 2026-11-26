package it.nightstack.camera;
import java.io.*;
import java.util.zip.*;

/** Optional disk-backed lossless intermediate storage and streaming JPEG export. */
public final class BenchmarkStages implements AutoCloseable {
    private final File folder; private final RandomAccessFile[] files=new RandomAccessFile[3];
    private final int[] widths=new int[3],heights=new int[3];
    public static final String[] NAMES={"01_fusione_neutra.jpg","02_prima_denoise.jpg","03_dopo_denoise.jpg"};
    public BenchmarkStages(File folder){this.folder=folder;}
    private File file(int stage){return new File(folder,"stage"+stage+".argb");}
    public void write(int stage,int[] pixels,int w,int h,int x,int y,int left,int top,int cw,int ch,int fullW,int fullH){
        try{if(files[stage]==null){files[stage]=new RandomAccessFile(file(stage),"rw");files[stage].setLength((long)fullW*fullH*4);widths[stage]=fullW;heights[stage]=fullH;}
            if(widths[stage]!=fullW||heights[stage]!=fullH||x<0||y<0||x+cw>fullW||y+ch>fullH||left<0||top<0||left+cw>w||top+ch>h)throw new IOException("Stage geometry");
            byte[] row=new byte[cw*4];for(int j=0;j<ch;j++){for(int i=0;i<cw;i++){int p=pixels[(top+j)*w+left+i],k=i*4;row[k]=(byte)(p>>>24);row[k+1]=(byte)(p>>>16);row[k+2]=(byte)(p>>>8);row[k+3]=(byte)p;}files[stage].seek(((long)(y+j)*fullW+x)*4);files[stage].write(row);}
        }catch(IOException e){throw new UncheckedIOException(e);}
    }
    public void full(int stage,int[] p,int w,int h){write(stage,p,w,h,0,0,0,0,w,h,w,h);}
    public void export(ZipOutputStream zip,Runnable check)throws IOException{export(zip,check,false);}
    public void export(ZipOutputStream zip,Runnable check,boolean lossless)throws IOException{close();for(int i=0;i<3;i++){if(widths[i]==0)continue;check.run();zip.putNextEntry(new ZipEntry(lossless?NAMES[i].replace(".jpg",".png"):NAMES[i]));if(lossless)StreamingPng.encode(file(i),widths[i],heights[i],zip,check);else StreamingJpeg.encode(file(i),widths[i],heights[i],zip,check);zip.closeEntry();}}
    public void close()throws IOException{IOException error=null;for(int i=0;i<3;i++){if(files[i]!=null){try{files[i].close();}catch(IOException e){error=e;}files[i]=null;}}if(error!=null)throw error;}
}
