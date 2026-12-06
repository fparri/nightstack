package it.nightstack.camera;
import java.io.*;
/** NV21 direct input from repacked Camera2 planes. BT.601 selectable-range YUV to RGB, without JPEG in fusion. */
public final class Nv21Source implements DiskFusion.Source {
    public enum Range { FULL, LIMITED }
    private final Range range; private double reliability=1;
    public Nv21Source reliability(double value){reliability=Double.isFinite(value)?Math.max(.15,Math.min(1,value)):1;return this;}
    double reliability(){return reliability;} Range range(){return range;}
    private final File file;private final byte[] data;private final int rw,rh,rotation,w,h;
    public Nv21Source(File f,int rw,int rh,int rotation)throws IOException{this(f,rw,rh,rotation,Range.FULL);}
    public Nv21Source(File f,int rw,int rh,int rotation,Range range)throws IOException{this(null,f,rw,rh,rotation,range);if(f.length()!=length(rw,rh))throw new IOException("NV21 size mismatch");}
    public Nv21Source(byte[] bytes,int rw,int rh,int rotation)throws IOException{this(bytes,rw,rh,rotation,Range.FULL);}
    public Nv21Source(byte[] bytes,int rw,int rh,int rotation,Range range)throws IOException{this(bytes,null,rw,rh,rotation,range);if(bytes.length!=length(rw,rh))throw new IOException("NV21 size mismatch");}
    private Nv21Source(byte[] bytes,File f,int rw,int rh,int rotation,Range range){this.range=java.util.Objects.requireNonNull(range);if(rw<2||rh<2||rw%2!=0||rh%2!=0||rotation%90!=0)throw new IllegalArgumentException("NV21 layout");this.file=f;this.data=bytes;this.rw=rw;this.rh=rh;this.rotation=Math.floorMod(rotation,360);boolean swap=this.rotation%180!=0;w=swap?rh:rw;h=swap?rw:rh;}
    private static long length(int w,int h){return (long)w*h*3/2;}
    public int width(){return w;}public int height(){return h;}
    private static int clip(int v){return Math.max(0,Math.min(255,v));}
    private int pixel(byte[] b,int x,int y){int a=x,c=y;switch(rotation){case 90:a=y;c=rh-1-x;break;case 180:a=rw-1-x;c=rh-1-y;break;case 270:a=rw-1-y;c=x;break;}int i=rw*rh+(c/2)*rw+(a&~1);int yy=b[c*rw+a]&255,v=(b[i]&255)-128,u=(b[i+1]&255)-128;return rgb(yy,u,v,range);}
    static int rgb(int y,int u,int v,Range range){int r,g,b;if(range==Range.FULL){r=clip(y+((359*v+128)>>8));g=clip(y+((-88*u-183*v+128)>>8));b=clip(y+((454*u+128)>>8));}else{int yy=Math.max(0,y-16);r=clip((298*yy+409*v+128)>>8);g=clip((298*yy-100*u-208*v+128)>>8);b=clip((298*yy+516*u+128)>>8);}return 0xff000000|r<<16|g<<8|b;}
    /** Compare matching unrotated RGB samples from the platform JPEG converter. This calibrates agreement, not sensor colorimetry. */
    public static Range calibrate(byte[] bytes,int w,int h,int[] reference)throws IOException{if(reference.length!=w*h)throw new IOException("NV21 calibration dimensions");Nv21Source full=new Nv21Source(bytes,w,h,0,Range.FULL),limited=new Nv21Source(bytes,w,h,0,Range.LIMITED);long a=0,b=0;int n=0;for(int y=2;y<h-2;y+=13)for(int x=2;x<w-2;x+=13){int ref=reference[y*w+x];a+=error(ref,full.pixel(bytes,x,y));b+=error(ref,limited.pixel(bytes,x,y));n++;}return n>0&&b+3L*n<a?Range.LIMITED:Range.FULL;}
    private static int error(int a,int b){return Math.abs((a>>16&255)-(b>>16&255))+Math.abs((a>>8&255)-(b>>8&255))+Math.abs((a&255)-(b&255));}
    public int[] read(int x,int y,int ww,int hh)throws IOException{return readRegion(x,y,ww,hh,false);}
    int[] readYuv(int x,int y,int ww,int hh)throws IOException{return readRegion(x,y,ww,hh,true);}
    private int[] readRegion(int x,int y,int ww,int hh,boolean yuv)throws IOException{
        if(x<0||y<0||ww<1||hh<1||x+ww>w||y+hh>h)throw new IllegalArgumentException("NV21 region");
        int[] out=new int[ww*hh];if(data!=null){for(int j=0;j<hh;j++)for(int i=0;i<ww;i++)out[j*ww+i]=yuv?packed(data,rw,rh,rawX(x+i,y+j),rawY(x+i,y+j)):pixel(data,x+i,y+j);return out;}
        // Read just the Y and interleaved VU rows of the source rectangle; expand to even chroma boundaries.
        int x1=rawX(x,y),x2=rawX(x+ww-1,y+hh-1),y1=rawY(x,y),y2=rawY(x+ww-1,y+hh-1);
        int l=Math.min(x1,x2)&~1,t=Math.min(y1,y2)&~1,r=(Math.max(x1,x2)+2)&~1,b=(Math.max(y1,y2)+2)&~1,bw=r-l,bh=b-t;
        byte[] tile=new byte[bw*bh*3/2];try(RandomAccessFile in=new RandomAccessFile(file,"r")){if(in.length()!=length(rw,rh))throw new IOException("NV21 truncated");for(int j=0;j<bh;j++){in.seek((long)(t+j)*rw+l);in.readFully(tile,j*bw,bw);}for(int j=0;j<bh/2;j++){in.seek((long)rw*rh+(long)(t/2+j)*rw+l);in.readFully(tile,bw*bh+j*bw,bw);}}
        final int du=rotation==0?1:rotation==180?-1:0,dv=rotation==90?-1:rotation==270?1:0,uvBase=bw*bh;
        for(int j=0;j<hh;j++){
            int u=rawX(x,y+j)-l,v=rawY(x,y+j)-t,pos=j*ww;
            for(int i=0;i<ww;i++,u+=du,v+=dv){int k=uvBase+(v/2)*bw+(u&~1),yy=tile[v*bw+u]&255,cb=tile[k+1]&255,cr=tile[k]&255;out[pos+i]=yuv?(yy<<16|cb<<8|cr):rgb(yy,cb-128,cr-128,range);}
        }return out;
    }
    // Packed Y,U,V transport for the existing channel-independent warp, no RGB conversion.
    private static int packed(byte[] a,int w,int h,int x,int y){int k=w*h+(y/2)*w+(x&~1);return (a[y*w+x]&255)<<16|(a[k+1]&255)<<8|(a[k]&255);}
    int[] previewY(int ww,int hh)throws IOException{return sampledPreview(ww,hh,true);}
    private int rawX(int x,int y){return switch(rotation){case 90->y;case 180->rw-1-x;case 270->rw-1-y;default->x;};}
    private int rawY(int x,int y){return switch(rotation){case 90->rh-1-x;case 180->rh-1-y;case 270->x;default->y;};}
    public int[] preview(int ww,int hh)throws IOException{return sampledPreview(ww,hh,false);}
    private static int sample(int index,int source,int target){return Math.min(source-1,(int)((index+.5)*source/target));}
    /** Same nearest-neighbour coordinates as the old full-buffer preview. File sources need only two raw rows. */
    private int[] sampledPreview(int ww,int hh,boolean yOnly)throws IOException{
        if(ww<=0||hh<=0)throw new IllegalArgumentException("Preview size");int[] out=new int[Math.multiplyExact(ww,hh)];
        if(data!=null){for(int j=0;j<hh;j++)for(int i=0;i<ww;i++){int x=sample(i,w,ww),y=sample(j,h,hh);out[j*ww+i]=yOnly?(data[rawY(x,y)*rw+rawX(x,y)]&255)*0x010101:pixel(data,x,y);}return out;}
        boolean swap=rotation%180!=0;int outer=swap?ww:hh,inner=swap?hh:ww;byte[] yRow=new byte[rw],vu=yOnly?null:new byte[rw];int previousY=-1,previousUv=-1;
        try(RandomAccessFile in=new RandomAccessFile(file,"r")){
            if(in.length()!=length(rw,rh))throw new IOException("NV21 truncated");
            for(int o=0;o<outer;o++){
                int sy=swap?rawY(sample(o,w,ww),0):rawY(0,sample(o,h,hh));
                if(sy!=previousY){in.seek((long)sy*rw);in.readFully(yRow);previousY=sy;}
                if(!yOnly&&sy/2!=previousUv){in.seek((long)rw*rh+(long)(sy/2)*rw);in.readFully(vu);previousUv=sy/2;}
                for(int k=0;k<inner;k++){int i=swap?o:k,j=swap?k:o,x=rawX(sample(i,w,ww),sample(j,h,hh)),yy=yRow[x]&255;int c=x&~1;out[j*ww+i]=yOnly?yy*0x010101:rgb(yy,(vu[c+1]&255)-128,(vu[c]&255)-128,range);}
            }
        }return out;
    }
}
