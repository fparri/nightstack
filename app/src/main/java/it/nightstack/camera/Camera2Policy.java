package it.nightstack.camera;

/** Conservative exposure and consistency rules, independently testable without Android. */
public final class Camera2Policy {
    private Camera2Policy(){}
    public static final class Plan {
        public final long ns; public final int iso;
        Plan(long ns,int iso){this.ns=ns;this.iso=iso;}
    }
    public static Plan night(long aeNs,int aeIso,double mean,double highlights,boolean stable,int ceilingMs,double ev,long minNs,long maxNs,int minIso,int maxIso){
        if(aeNs<=0||aeIso<=0||minNs<=0||maxNs<minNs||minIso<=0||maxIso<minIso)return null;
        long cap=Math.min(maxNs,(ceilingMs>0?ceilingMs:stable?400:100)*1_000_000L);
        if(cap<minNs)return null;
        // Prefer photons over amplification. For a dark preview, moderately lift the AE product.
        double lift=mean<25?3.2:mean<45?2:mean<65?1.3:1;
        if(highlights>.02)lift=Math.min(lift,1);
        if(highlights>.08)lift=Math.min(lift,.7);
        double product=aeNs*(double)aeIso*lift*Math.pow(2,Math.max(-2,Math.min(2,ev)));
        long ns=Math.max(minNs,Math.min(cap,Math.round(product/Math.max(minIso,Math.min(maxIso,800)))));
        int iso=(int)Math.max(minIso,Math.min(maxIso,Math.round(product/ns)));
        return new Plan(ns,iso);
    }
    public static boolean matches(Plan p,Long ns,Integer iso,Integer ae){return p==null||ns!=null&&iso!=null&&ae!=null&&ae==0&&Math.abs((double)ns-p.ns)<=Math.max(2_000_000,p.ns*.1)&&Math.abs((double)iso-p.iso)<=Math.max(20,p.iso*.1);}
    public static boolean focusConsistent(Float reference,Float current){return reference==null||current==null||Math.abs(reference-current)<=Math.max(.25f,Math.abs(reference)*.15f);}
    public static long requiredBytes(int w,int h,int frames,boolean benchmark){return Math.multiplyExact((long)w*h,8L+3L*frames+(benchmark?24L:0L))+32*1048576L;}
}
