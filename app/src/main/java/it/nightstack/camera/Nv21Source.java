package it.nightstack.camera;
import java.io.*;
import java.nio.file.Files;
/** Camera1 NV21 direct input. BT.601 limited-range YUV to RGB, without JPEG in fusion. */
public final class Nv21Source implements DiskFusion.Source {
    private final File file;private final byte[] data;private final int rw,rh,rotation,w,h;
    public Nv21Source(File f,int rw,int rh,int rotation)throws IOException{this(null,f,rw,rh,rotation);if(f.length()!=length(rw,rh))throw new IOException("NV21 size mismatch");}
    public Nv21Source(byte[] bytes,int rw,int rh,int rotation)throws IOException{this(bytes,null,rw,rh,rotation);if(bytes.length!=length(rw,rh))throw new IOException("NV21 size mismatch");}
    private Nv21Source(byte[] bytes,File f,int rw,int rh,int rotation){if(rw<2||rh<2||rw%2!=0||rh%2!=0||rotation%90!=0)throw new IllegalArgumentException("NV21 layout");this.file=f;this.data=bytes;this.rw=rw;this.rh=rh;this.rotation=Math.floorMod(rotation,360);boolean swap=this.rotation%180!=0;w=swap?rh:rw;h=swap?rw:rh;}
    private static long length(int w,int h){return (long)w*h*3/2;}
    public int width(){return w;}public int height(){return h;}
    private byte[] bytes()throws IOException{byte[] b=data!=null?data:Files.readAllBytes(file.toPath());if(b.length!=length(rw,rh))throw new IOException("NV21 truncated");return b;}
    private static int clip(int v){return Math.max(0,Math.min(255,v));}
    private int pixel(byte[] b,int x,int y){int a=x,c=y;switch(rotation){case 90:a=y;c=rh-1-x;break;case 180:a=rw-1-x;c=rh-1-y;break;case 270:a=rw-1-y;c=x;break;}int i=rw*rh+(c/2)*rw+(a&~1);int yy=Math.max(0,(b[c*rw+a]&255)-16),v=(b[i]&255)-128,u=(b[i+1]&255)-128;int r=clip((298*yy+409*v+128)>>8),g=clip((298*yy-100*u-208*v+128)>>8),bl=clip((298*yy+516*u+128)>>8);return 0xff000000|r<<16|g<<8|bl;}
    public int[] read(int x,int y,int ww,int hh)throws IOException{if(x<0||y<0||ww<1||hh<1||x+ww>w||y+hh>h)throw new IllegalArgumentException("NV21 region");byte[] b=bytes();int[] out=new int[ww*hh];for(int j=0;j<hh;j++)for(int i=0;i<ww;i++)out[j*ww+i]=pixel(b,x+i,y+j);return out;}
    public int[] preview(int ww,int hh)throws IOException{byte[] b=bytes();int[] out=new int[ww*hh];for(int j=0;j<hh;j++)for(int i=0;i<ww;i++)out[j*ww+i]=pixel(b,Math.min(w-1,(int)((i+.5)*w/ww)),Math.min(h-1,(int)((j+.5)*h/hh)));return out;}
}
