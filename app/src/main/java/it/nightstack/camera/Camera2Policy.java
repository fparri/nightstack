package it.nightstack.camera;

/** Conservative exposure and consistency rules, independently testable without Android. */
public final class Camera2Policy {
    private Camera2Policy(){}
    /** Same public request-key gate in Self-Test and production; MANUAL_SENSOR is diagnostic only. */
    public static String manualGate(boolean exposure,boolean sensitivity,boolean aeKey,boolean aeOff){
        if(!exposure)return "exposure_key_unavailable";
        if(!sensitivity)return "sensitivity_key_unavailable";
        if(!aeKey)return "ae_mode_key_unavailable";
        if(!aeOff)return "manual_ae_unavailable";
        return "request_keys_available";
    }
    /** Zero diopters is valid for distant subjects; at night only request one extra AF attempt. */
    public static boolean retryNightFocus(boolean night,boolean locked,Float diopters){
        return night&&locked&&diopters!=null&&Float.isFinite(diopters)&&diopters==0f;
    }
    public static final class Plan {
        public final long ns; public final int iso;
        Plan(long ns,int iso){this.ns=ns;this.iso=iso;}
    }
    public static Plan night(long aeNs,int aeIso,double mean,double highlights,boolean stable,int ceilingMs,double ev,long minNs,long maxNs,int minIso,int maxIso){
        if(aeNs<=0||aeIso<=0||minNs<=0||maxNs<minNs||minIso<=0||maxIso<minIso)return null;
        long cap=Math.min(maxNs,Math.min(ceilingMs>0?ceilingMs:400,stable?400:100)*1_000_000L);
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
    /** Bracket uses measured AE baseline; avoid excessive shutter in moving scenes. */
    public static Plan[] hdr(long ns,int iso,long minNs,long maxNs,int minIso,int maxIso,boolean stable,double dark,double light){if(ns<=0||iso<=0||minNs<=0||maxNs<minNs||minIso<=0||maxIso<minIso)return null;long cap=Math.max(minNs,Math.min(maxNs,stable?400_000_000L:100_000_000L));double base=ns*(double)iso;Plan[] out=new Plan[3];double[] offsets={0,-dark,light};for(int i=0;i<3;i++){double product=base*Math.pow(2,offsets[i]);long t=Math.max(minNs,Math.min(cap,Math.round(product/Math.max(minIso,Math.min(maxIso,iso)))));int sensitivity=(int)Math.max(minIso,Math.min(maxIso,Math.round(product/t)));out[i]=new Plan(t,sensitivity);}double a=out[0].ns*(double)out[0].iso,b=out[1].ns*(double)out[1].iso,c=out[2].ns*(double)out[2].iso;return Math.log(a/b)/Math.log(2)>.25&&Math.log(c/a)/Math.log(2)>.25?out:null;}
    /** Equal-exposure focus probes only; never alters final AE/bracket policy. */
    public static Plan focusExposure(long ns,int iso,long minNs,long maxNs,int minIso,int maxIso){
        if(ns<=0||iso<=0||minNs<=0||maxNs<minNs||minIso<=0||maxIso<minIso)return null;
        long t=Math.max(minNs,Math.min(Math.min(maxNs,200_000_000L),Math.max(ns,60_000_000L)));
        int sensitivity=(int)Math.max(minIso,Math.min(maxIso,Math.round(ns*(double)iso/t)));return new Plan(t,sensitivity);
    }
    public static boolean matches(Plan p,Long ns,Integer iso,Integer ae){return p==null||ns!=null&&iso!=null&&ae!=null&&ae==0&&Math.abs((double)ns-p.ns)<=Math.max(2_000_000,p.ns*.1)&&Math.abs((double)iso-p.iso)<=Math.max(20,p.iso*.1);}
    public static boolean completeBracket(double[] evs){boolean dark=false,base=false,light=false;for(double ev:evs){if(!Double.isFinite(ev))continue;if(ev<-.25)dark=true;else if(ev>.25)light=true;else base=true;}return dark&&base&&light;}
    public static boolean focusConsistent(Float reference,Float current){return reference==null||current==null||Math.abs(reference-current)<=Math.max(.25f,Math.abs(reference)*.15f);}
    /** Extra frames only in stable, dark, direct-YUV automatic capture. Never exceed storage budget. */
    public static int extendedCount(int base,int ceiling,boolean eligible,boolean stable,boolean dark,int w,int h,boolean benchmark,long budget){
        if(!eligible||!stable||!dark||ceiling<=base)return base;
        for(int n=Math.min(24,ceiling);n>base;n--)if(requiredBytes(w,h,n,benchmark)<=budget)return n;
        return base;
    }
    /** Separate short anchor group: do not feed a different ISP exposure into the normal fusion. */
    public static Plan shortAnchor(Plan main,long minNs){
        if(main==null||main.ns<100_000_000L)return null;
        long ns=Math.max(minNs,main.ns/4);return ns<main.ns/2?new Plan(ns,main.iso):null;
    }
    public static boolean coherentFrames(Long[] times,Integer[] isos,Integer[] boosts){
        if(times.length==0||times.length!=isos.length||times.length!=boosts.length)return false;double first=-1;for(int i=0;i<times.length;i++){if(times[i]==null||isos[i]==null||times[i]<=0||isos[i]<=0)return false;int boost=boosts[i]==null||boosts[i]<=0?100:boosts[i];double p=times[i]*(double)isos[i]*boost;if(first<0)first=p;else if(Math.abs(Math.log(p/first))>Math.log(1.15))return false;}return true;
    }
    public static long requiredBytes(int w,int h,int frames,boolean benchmark){return Math.multiplyExact((long)w*h,8L+3L*frames+(benchmark?24L:0L))+32*1048576L;}
}
