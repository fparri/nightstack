package it.nightstack.camera;

/** Optional, dependency-free JNI registration kernel. The Java path is always available. */
public final class NativeRegistration {
    private static final boolean AVAILABLE;
    static {
        boolean ok=false;
        try {
            if (!Boolean.getBoolean("nightstack.javaOnly")) {
                System.loadLibrary("nightstack_native");
                ok=version()==4;
            }
        } catch (LinkageError | SecurityException ignored) { /* optional accelerator */ }
        AVAILABLE=ok;
    }
    private NativeRegistration(){}
    public static boolean available(){return AVAILABLE;}
    public static String backend(){return AVAILABLE?(System.getProperty("os.arch","").matches("aarch64|arm64")?"C++ JNI / ARM64 NEON":"C++ JNI"):"Java";}
    private static native int version();
    private static native boolean cubic(int[] raw,int w,int h,double[] x,double[] y,int[] output);
    /** One JNI call per tile, never per pixel. Result is bit-exact with Java Catmull-Rom. */
    public static boolean resample(int[] raw,int w,int h,double[] x,double[] y,int[] output){
        if(!AVAILABLE)return false;
        try{return cubic(raw,w,h,x,y,output);}catch(LinkageError|OutOfMemoryError ignored){return false;}
    }
    private static native boolean warpTile(int[] raw,int rw,int rh,int w,int h,int l,int t,int a,int b,double sx,double sy,double[] transform,int[] fineInfo,float[] fdx,float[] fdy,float[] fc,int[] coarseInfo,float[] cdx,float[] cdy,int[] out,byte[] conf);
    static boolean warp(int[] raw,int rw,int rh,int w,int h,int l,int t,int a,int b,double sx,double sy,Fusion.Registration m,FineTileAlignment fine,int[] out,byte[] conf){
        if(!AVAILABLE)return false;LocalAlignment coarse=m.local;
        try{return warpTile(raw,rw,rh,w,h,l,t,a,b,sx,sy,new double[]{m.dx,m.dy,m.cos,m.sin,m.w,m.h},fine==null?null:new int[]{fine.nx,fine.ny,fine.gx,fine.gy},fine==null?null:fine.dx,fine==null?null:fine.dy,fine==null?null:fine.confidence,coarse==null?null:new int[]{coarse.nx,coarse.ny,coarse.cell},coarse==null?null:coarse.dx,coarse==null?null:coarse.dy,out,conf);}catch(LinkageError|OutOfMemoryError ignored){return false;}
    }
    private static native boolean projection(int[] observations,int w,int h,float[] estimate,float[] sums,float[] weights);
    static boolean project(int[] observations,int w,int h,float[] estimate,float[] sums,float[] weights){
        if(!AVAILABLE)return false;
        try{return projection(observations,w,h,estimate,sums,weights);}catch(LinkageError|OutOfMemoryError ignored){return false;}
    }
    private static native boolean refine(short[] reference,short[] source,int w,int h,int left,int top,int gx,int gy,int nx,int ny,float[] dx,float[] dy,float[] confidence);
    static boolean run(short[] a,short[] b,int w,int h,int left,int top,int gx,int gy,int nx,int ny,float[] dx,float[] dy,float[] confidence){
        if(!AVAILABLE)return false;
        try{return refine(a,b,w,h,left,top,gx,gy,nx,ny,dx,dy,confidence);}catch(LinkageError|OutOfMemoryError ignored){return false;}
    }
    private static native boolean nightFilterTile(float[] r,float[] g,float[] b,int w,int h,float[] sigma,int nx,int ny,double amount,double a,double b0,double weight);
    static boolean nightFilter(float[] r,float[] g,float[] b,int w,int h,NoiseMap map,double amount,double[] model,double weight){
        if(!AVAILABLE||Boolean.getBoolean("nightstack.javaNight"))return false;
        try{return nightFilterTile(r,g,b,w,h,map.grid(),map.columns(),map.rows(),amount,model[0],model[1],weight);}catch(LinkageError|OutOfMemoryError ignored){return false;}
    }
    private static native boolean yuvAccumulate(int[] ref,int[] p,byte[] conf,int w,int h,double reliability,double[] threshold,float[] su,float[] sv,float[] ys,float[] yw,float[] ysq,float[] us,float[] vs,float[] cw,float[] weights);
    static boolean accumulateYuv(int[] ref,int[] p,byte[] conf,int w,int h,double reliability,double[] threshold,float[] su,float[] sv,float[] ys,float[] yw,float[] ysq,float[] us,float[] vs,float[] cw,float[] weights){if(!AVAILABLE||Boolean.getBoolean("nightstack.javaYuv"))return false;try{return yuvAccumulate(ref,p,conf,w,h,reliability,threshold,su,sv,ys,yw,ysq,us,vs,cw,weights);}catch(LinkageError|OutOfMemoryError e){return false;}}
    private static native int hdrAccumulate(int w,int h,int[] ref,int[] frame,short[] r,short[] g,short[] b,byte[] n,byte[] conf,float[] dir,int[] lut,int[] rad,int[] match,int[] light,int[] dark,double ev);
    static int accumulateHdr(int w,int h,int[] ref,int[] frame,short[] r,short[] g,short[] b,byte[] n,byte[] conf,DirectionMap dir,int[] lut,int[] rad,int[] match,int[] light,int[] dark,double ev){if(!AVAILABLE||Boolean.getBoolean("nightstack.javaHdr"))return -1;try{return hdrAccumulate(w,h,ref,frame,r,g,b,n,conf,dir.grid(),lut,rad,match,light,dark,ev);}catch(LinkageError|OutOfMemoryError ex){return -1;}}
    private static native boolean coarseLuma(byte[] raw,int rw,int rh,int w,int h,int l,int t,int a,int b,double sx,double sy,double[] transform,int[] coarseInfo,float[] cdx,float[] cdy,short[] out);
    static short[] coarseLuma(byte[] raw,int rw,int rh,int w,int h,int l,int t,int a,int b,double sx,double sy,Fusion.Registration m){if(!AVAILABLE||Boolean.getBoolean("nightstack.javaCoarse"))return null;try{short[] out=new short[w*h];LocalAlignment c=m.local;return coarseLuma(raw,rw,rh,w,h,l,t,a,b,sx,sy,new double[]{m.dx,m.dy,m.cos,m.sin,m.w,m.h},c==null?null:new int[]{c.nx,c.ny,c.cell},c==null?null:c.dx,c==null?null:c.dy,out)?out:null;}catch(LinkageError|OutOfMemoryError ex){return null;}}
}
