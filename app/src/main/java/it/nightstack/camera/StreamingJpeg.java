package it.nightstack.camera;

import java.io.*;

/** Baseline JFIF, 8-bit 4:4:4, bounded 8-row buffer, original implementation.
 * Simple legal canonical Huffman tables trade compression efficiency for predictable memory. */
public final class StreamingJpeg {
    private static final int[] Z={0,1,8,16,9,2,3,10,17,24,32,25,18,11,4,5,12,19,26,33,40,48,41,34,27,20,13,6,7,14,21,28,35,42,49,56,57,50,43,36,29,22,15,23,30,37,44,51,58,59,52,45,38,31,39,46,53,60,61,54,47,55,62,63};
    private static final double[][] C=new double[8][8];
    static{for(int k=0;k<8;k++)for(int i=0;i<8;i++)C[k][i]=.5*(k==0?1/Math.sqrt(2):1)*Math.cos((2*i+1)*k*Math.PI/16);}
    private final DataOutputStream out;private int bits,nb;private final int[] dc=new int[3],ac=new int[256],quant=new int[64];
    private final double[] block=new double[64],tmp=new double[64];private final int[] coeff=new int[64];
    private StreamingJpeg(OutputStream o,int quality){out=new DataOutputStream(new BufferedOutputStream(o,65536));int code=0;ac[0]=code++;ac[240]=code++;for(int run=0;run<16;run++)for(int size=1;size<=10;size++)ac[run*16+size]=code++;for(int i=0;i<64;i++){int base=2+i%8+i/8;quant[i]=Math.max(1,Math.min(255,(int)Math.round(base*(100-Math.max(80,Math.min(99,quality)))/4.0)));}}
    public static void encode(File raster,int w,int h,OutputStream output,Runnable check)throws IOException{encode(raster,w,h,output,96,check);}
    public static void encode(File raster,int w,int h,OutputStream output,int quality,Runnable check)throws IOException{
        validateDimensions(w,h);StreamingJpeg j=new StreamingJpeg(output,quality);j.header(w,h);byte[] row=new byte[w*8*4];
        try(RandomAccessFile f=new RandomAccessFile(raster,"r")){if(f.length()!=(long)w*h*4)throw new IOException("Raster incompleto");for(int y=0;y<h;y+=8){check.run();int rows=Math.min(8,h-y);f.readFully(row,0,rows*w*4);j.band(row,w,rows,check);}}j.finish();
    }
    /** Full-resolution reference JPEG from a regional source, no full NV21/RGB allocation. */
    public static void encode(DiskFusion.Source source,OutputStream output,int quality,Runnable check)throws IOException{
        int w=source.width(),h=source.height();validateDimensions(w,h);StreamingJpeg j=new StreamingJpeg(output,quality);j.header(w,h);byte[] row=new byte[w*8*4];
        for(int y=0;y<h;y+=8){check.run();int rows=Math.min(8,h-y);int[] rgb=source.read(0,y,w,rows);if(rgb.length!=w*rows)throw new IOException("Regione JPEG incompleta");for(int i=0;i<rgb.length;i++){int p=rgb[i],k=i*4;row[k]=(byte)(p>>>24);row[k+1]=(byte)(p>>>16);row[k+2]=(byte)(p>>>8);row[k+3]=(byte)p;}j.band(row,w,rows,check);}j.finish();
    }
    private static void validateDimensions(int w,int h)throws IOException{if(w<1||h<1||w>65535||h>65535)throw new IOException("JPEG baseline: dimensioni non supportate");}
    private void band(byte[] row,int w,int rows,Runnable check)throws IOException{
        for(int x=0;x<w;x+=8){if((x&255)==0)check.run();for(int c=0;c<3;c++){for(int yy=0;yy<8;yy++)for(int xx=0;xx<8;xx++){int p=(Math.min(yy,rows-1)*w+Math.min(x+xx,w-1))*4,r=row[p+1]&255,g=row[p+2]&255,b=row[p+3]&255;block[yy*8+xx]=c==0?.299*r+.587*g+.114*b-128:c==1?-.168736*r-.331264*g+.5*b:.5*r-.418688*g-.081312*b;}dct();writeBlock(c);}}
    }
    private void finish()throws IOException{if(nb>0)put((1<<(8-nb))-1,8-nb);marker(0xd9);out.flush();}
    private void marker(int m)throws IOException{out.writeByte(255);out.writeByte(m);}
    private void header(int w,int h)throws IOException{marker(0xd8);marker(0xe0);out.writeShort(16);out.write(new byte[]{'J','F','I','F',0,1,1,0,0,1,0,1,0,0});byte[] icc=java.util.Base64.getDecoder().decode("AAACTGxjbXMEQAAAbW50clJHQiBYWVogB+oACwAeABYADQAcYWNzcEFQUEwAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAPbWAAEAAAAA0y1sY21zAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAALZGVzYwAAAQgAAAA2Y3BydAAAAUAAAABMd3RwdAAAAYwAAAAUY2hhZAAAAaAAAAAsclhZWgAAAcwAAAAUYlhZWgAAAeAAAAAUZ1hZWgAAAfQAAAAUclRSQwAAAggAAAAgZ1RSQwAAAggAAAAgYlRSQwAAAggAAAAgY2hybQAAAigAAAAkbWx1YwAAAAAAAAABAAAADGVuVVMAAAAaAAAAHABzAFIARwBCACAAYgB1AGkAbAB0AC0AaQBuAABtbHVjAAAAAAAAAAEAAAAMZW5VUwAAADAAAAAcAE4AbwAgAGMAbwBwAHkAcgBpAGcAaAB0ACwAIAB1AHMAZQAgAGYAcgBlAGUAbAB5WFlaIAAAAAAAAPbWAAEAAAAA0y1zZjMyAAAAAAABDEIAAAXe///zJQAAB5MAAP2Q///7of///aIAAAPcAADAblhZWiAAAAAAAABvoAAAOPUAAAOQWFlaIAAAAAAAACSfAAAPhAAAtsNYWVogAAAAAAAAYpcAALeHAAAY2XBhcmEAAAAAAAMAAAACZmYAAPKnAAANWQAAE9AAAApbY2hybQAAAAAAAwAAAACj1wAAVHsAAEzNAACZmgAAJmYAAA9c");marker(0xe2);out.writeShort(icc.length+16);out.write(new byte[]{73,67,67,95,80,82,79,70,73,76,69,0,1,1});out.write(icc);marker(0xdb);out.writeShort(67);out.writeByte(0);for(int i:Z)out.writeByte(quant[i]);marker(0xc0);out.writeShort(17);out.writeByte(8);out.writeShort(h);out.writeShort(w);out.writeByte(3);for(int c=1;c<=3;c++){out.writeByte(c);out.writeByte(0x11);out.writeByte(0);}marker(0xc4);out.writeShort(2+1+16+12+1+16+162);out.writeByte(0);for(int i=1;i<=16;i++)out.writeByte(i==4?12:0);for(int i=0;i<12;i++)out.writeByte(i);out.writeByte(0x10);for(int i=1;i<=16;i++)out.writeByte(i==8?162:0);out.writeByte(0);out.writeByte(240);for(int run=0;run<16;run++)for(int size=1;size<=10;size++)out.writeByte(run*16+size);marker(0xda);out.writeShort(12);out.writeByte(3);for(int i=1;i<=3;i++){out.writeByte(i);out.writeByte(0);}out.writeByte(0);out.writeByte(63);out.writeByte(0);}
    private void dct(){
        for(int y=0;y<8;y++){int row=y*8;for(int u=0;u<8;u++){double sum=0,sign=(u&1)==0?1:-1;for(int x=0;x<4;x++)sum+=(block[row+x]+sign*block[row+7-x])*C[u][x];tmp[row+u]=sum;}}
        for(int v=0;v<8;v++){double sign=(v&1)==0?1:-1;for(int u=0;u<8;u++){double sum=0;for(int y=0;y<4;y++)sum+=(tmp[y*8+u]+sign*tmp[(7-y)*8+u])*C[v][y];coeff[v*8+u]=(int)Math.round(sum/quant[v*8+u]);}}
    }
    private static int size(int v){return v==0?0:32-Integer.numberOfLeadingZeros(Math.abs(v));}
    private void amplitude(int v,int n)throws IOException{if(n>0)put(v<0?v+(1<<n)-1:v,n);}
    private void writeBlock(int c)throws IOException{int delta=coeff[0]-dc[c];dc[c]=coeff[0];int n=size(delta);put(n,4);amplitude(delta,n);int run=0;for(int i=1;i<64;i++){int v=coeff[Z[i]];if(v==0){run++;continue;}while(run>=16){put(ac[240],8);run-=16;}v=Math.max(-1023,Math.min(1023,v));n=size(v);put(ac[run*16+n],8);amplitude(v,n);run=0;}if(run>0)put(ac[0],8);}
    private void put(int v,int n)throws IOException{bits=(bits<<n)|(v&((1<<n)-1));nb+=n;while(nb>=8){nb-=8;int b=(bits>>>nb)&255;out.writeByte(b);if(b==255)out.writeByte(0);}bits&=(1<<nb)-1;}
}
