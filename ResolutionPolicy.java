package it.nightstack.camera;

/** Pure Java sizing policy. Explicit sizes must not be silently downsampled. */
public final class ResolutionPolicy {
    private ResolutionPolicy() {}
    /** Nominal 12 MP class, with 5% tolerance; callers still enforce their memory/cache budgets. */
    public static final int NOMINAL_12MP_LIMIT=12_600_000;
    public static long pixels(int width,int height){return (long)width*height;}
    public static boolean fits(int width,int height,int budget){return width>0&&height>0&&pixels(width,height)<=budget;}
    public static int automatic(int[][] sizes,int target){
        int best=-1;double score=Double.POSITIVE_INFINITY;
        for(int i=0;i<sizes.length;i++){
            int w=sizes[i][0],h=sizes[i][1];if(w<=0||h<=0)continue;
            long n=pixels(w,h);double s=Math.abs(Math.log(n/(double)Math.max(1,target)))+.25*Math.abs(w/(double)h-4.0/3);
            if(n>target)s+=100;
            if(s<score){score=s;best=i;}
        }return best;
    }
}
