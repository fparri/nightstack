package it.nightstack.camera;

/** Small, deterministic diagnostic metrics. Not an optical resolution or sensor SNR test. */
final class SelfTestMetrics {
    private SelfTestMetrics() {}
    static int luma(int p){return (77*((p>>16)&255)+150*((p>>8)&255)+29*(p&255)+128)>>8;}
    static int limitedToFull(int v){return Math.max(0,Math.min(255,((v-16)*255+109)/219));}
    static final class Result {
        final double mean,gradient,focus,clipped;
        Result(double m,double g,double f,double c){mean=m;gradient=g;focus=f;clipped=c;}
    }
    static Result measure(int[] y,int w,int h){
        if(w<32||h<32||(long)w*h!=y.length)throw new IllegalArgumentException("ROI non valida");
        long sum=0,edges=0,clip=0,n=0;
        for(int j=0;j<h;j++)for(int i=0;i<w;i++){int p=y[j*w+i];sum+=p;if(p<=1||p>=254)clip++;if(i>0){edges+=Math.abs(p-y[j*w+i-1]);n++;}if(j>0){edges+=Math.abs(p-y[(j-1)*w+i]);n++;}}
        return new Result(sum/(double)y.length,edges/(double)n,FocusMetric.score((x,z)->y[z*w+x],w,h,.5,.5),clip/(double)y.length);
    }
    /** Variance of the four-neighbour discrete Laplacian on an 8-bit ROI; noise-sensitive. */
    static double laplacianVariance(int[] a,int w,int h){
        if(w<3||h<3||(long)w*h!=a.length)throw new IllegalArgumentException("ROI non valida");
        long sum=0,squares=0,n=0;
        for(int y=1;y<h-1;y++)for(int x=1;x<w-1;x++){int i=y*w+x,v=4*a[i]-a[i-1]-a[i+1]-a[i-w]-a[i+w];sum+=v;squares+=(long)v*v;n++;}
        double mean=sum/(double)n;return Math.max(0,squares/(double)n-mean*mean);
    }
    /** High-frequency proxy on locally flat blocks; not calibrated sensor noise. */
    static double flatResidual(int[] a,int w,int h){
        double sum=0;int n=0;for(int y=1;y<h-1;y+=2)for(int x=1;x<w-1;x+=2){int i=y*w+x,l=a[i-1],r=a[i+1],u=a[i-w],d=a[i+w];int lo=Math.min(Math.min(l,r),Math.min(u,d)),hi=Math.max(Math.max(l,r),Math.max(u,d));if(hi-lo<=8){sum+=Math.abs(a[i]-(l+r+u+d)/4.0);n++;}}
        return n==0?Double.NaN:sum/n;
    }
    static double mae(int[] a,int[] b){if(a.length==0||a.length!=b.length)throw new IllegalArgumentException("ROI diverse");long sum=0;for(int i=0;i<a.length;i++)sum+=Math.abs(a[i]-b[i]);return sum/(double)a.length;}
    static boolean exposureComparable(Long a,Integer ai,Long b,Integer bi){return a!=null&&b!=null&&ai!=null&&bi!=null&&a>0&&b>0&&ai>0&&bi>0&&Math.abs(Math.log((double)b/a)/Math.log(2))<=.1&&Math.abs(Math.log((double)bi/ai)/Math.log(2))<=.1;}
}
