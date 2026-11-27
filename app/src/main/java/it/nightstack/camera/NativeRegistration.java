package it.nightstack.camera;

/** Optional, dependency-free JNI registration kernel. The Java path is always available. */
public final class NativeRegistration {
    private static final boolean AVAILABLE;
    static {
        boolean ok=false;
        try {
            if (!Boolean.getBoolean("nightstack.javaOnly")) {
                System.loadLibrary("nightstack_native");
                ok=version()==3;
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
}
