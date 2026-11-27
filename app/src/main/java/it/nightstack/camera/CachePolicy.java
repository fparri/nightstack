package it.nightstack.camera;

/** Conservative budget for the out-of-core path. No full-sized RGB bitmap. */
public final class CachePolicy {
    public static final long MIB=1048576L;
    public static int tile(long heap,long used){return tile(heap,used,false);}
    public static int tile(long heap,long used,boolean hdr){long free=heap-used-32*MIB;for(int n:new int[]{512,256,128})if(free>=(long)(n+128)*(n+128)*(hdr?160:120)+8*MIB)return n;return 0;}
    /** 0 auto, 1 regional JPEG, 2 raster when space permits. */
    public static int cacheMode(int value){return Math.max(0,Math.min(2,value));}
    public static boolean useRaster(int mode,int w,int h,int tile){
        if(mode==1||tile<=0)return false;
        long regions=((w+tile-1L)/tile)*((h+tile-1L)/tile);
        return mode==2||regions>=24;
    }
    public static int rasterBandPixels(int w,int h,long heap,long used){
        long pixels=(long)w*h,free=Math.max(0,heap-used-48*MIB);
        return (int)Math.min(Integer.MAX_VALUE,Math.max(Math.max(w,h),Math.min(pixels,free/20)));
    }
    // RGB disk buffer + conservative allowance for compressed burst, export and metadata rewrite.
    public static long estimate(int w,int h,int frames){return Math.multiplyExact((long)w*h, 8L+3L*frames)+32*MIB;}
    public static boolean fits(int w,int h,int frames,long heap,long used,long space,long cap){return w>=32&&h>=32&&w<=65535&&h<=65535&&tile(heap,used)>0&&estimate(w,h,frames)<=Math.min(space,cap);}
}
