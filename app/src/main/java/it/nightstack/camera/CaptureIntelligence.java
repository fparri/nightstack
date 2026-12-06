package it.nightstack.camera;

/** Pure, conservative capture decisions. No vendor constants or Android dependencies. */
public final class CaptureIntelligence {
    private CaptureIntelligence() {}
    /** Snap only near a full light-modulation period, never exceed the original shutter cap.
     * Keep exposure product within 0.05 EV and ISO within advertised range. Short exposures stay intact. */
    public static Camera2Policy.Plan antiFlicker(Camera2Policy.Plan p,int hz,long min,long cap,int minIso,int maxIso){
        if(p==null||(hz!=50&&hz!=60)||min<=0||cap<min||minIso<=0||maxIso<minIso)return p;
        double period=1e9/(2.0*hz);
        if(p.ns<period*.85)return p;
        long n=Math.round(p.ns/period);
        if(n<1)return p;
        long t=Math.round(n*period);
        if(t>cap||t<min||Math.abs(t/(double)p.ns-1)>.15)return p;
        double product=p.ns*(double)p.iso;
        long iso=Math.round(product/t);
        if(iso<minIso||iso>maxIso||Math.abs(Math.log(t*(double)iso/product)/Math.log(2))>.05)return p;
        return new Camera2Policy.Plan(t,(int)iso);
    }
    public static boolean reusableFocus(boolean stable,boolean passive,boolean stationary,Float previous,Float current,long ageMs){
        return stable&&passive&&stationary&&ageMs>=0&&ageMs<=350&&previous!=null&&current!=null&&Float.isFinite(previous)&&Float.isFinite(current)&&previous>=0&&current>=0&&Math.abs(previous-current)<=Math.max(.05f,.04f*Math.abs(current));
    }
    public static int nightCeiling(int configured,boolean stable,boolean faces){
        int cap=Math.min(configured>0?configured:400,stable?400:100);
        return faces?Math.min(cap,80):cap;
    }
    public static boolean optionalWork(int thermal){return thermal<3;} // Android THERMAL_STATUS_SEVERE=3, unknown=-1 preserves legacy.
}
