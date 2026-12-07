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
    /** Only fully calibrated distance is eligible for the legacy AF-to-manual handoff. */
    public static boolean manualHandoffAllowed(Integer calibration){return calibration!=null&&calibration==2;}
    public static boolean retainAf(boolean preferDriver,Integer calibration){return preferDriver||!manualHandoffAllowed(calibration);}
    /** Automatic edge is a conservative, opt-in capability-based candidate for Detail only. */
    public static int edgeMode(int preference,boolean detail,boolean sr,boolean mediatek,boolean uncalibrated,int[] modes){
        int requested=preference==1?1:preference==2?2:preference==3&&detail&&!sr&&mediatek&&uncalibrated?1:0;
        if(YuvPacking.contains(modes,requested))return requested;
        return YuvPacking.contains(modes,0)?0:-1;
    }
    public static int coordinatedSharp(int sharp,int preference,int requested,int[] effective){
        if(preference!=3||requested!=1||effective==null||effective.length==0)return sharp;
        for(int edge:effective)if(edge!=1)return sharp;
        return (int)Math.round(sharp*.70); // candidate, only confirmed hardware FAST, explicit overrides untouched
    }
    /** Missing metadata is unknown, not evidence of an unlocked lens. */
    public static int retainedAfStatus(Integer mode,Integer state,Integer lens){
        if(mode!=null&&mode!=1||state!=null&&state!=4||lens!=null&&lens==1)return -1;
        return mode!=null&&state!=null&&lens!=null?1:0;
    }
    /** Preview-only motion proxy; subtract global brightness shift, reject exposure jumps. */
    public static double previewMotion(int[] a,int[] b){
        if(a==null||b==null||a.length!=b.length||a.length<64)return Double.NaN;
        long sum=0;for(int i=0;i<a.length;i++)sum+=NoiseMap.luma(b[i])-NoiseMap.luma(a[i]);
        double offset=sum/(double)a.length;if(Math.abs(offset)>12)return Double.NaN;
        int changed=0;for(int i=0;i<a.length;i++)if(Math.abs(NoiseMap.luma(b[i])-NoiseMap.luma(a[i])-offset)>18)changed++;
        return changed/(double)a.length;
    }
    /** Localized apparent motion from a 4x3 grid; use median exposure shift to avoid suppressing small subjects. */
    public static final class MotionReading {
        public final double global,local;
        private MotionReading(double global,double local){this.global=global;this.local=local;}
        public static MotionReading unknown(){return new MotionReading(Double.NaN,Double.NaN);}
    }
    public static MotionReading previewMotion(int[] a,int[] b,int w,int h){
        if(a==null||b==null||w<32||h<24||(long)w*h!=a.length||a.length!=b.length)return MotionReading.unknown();
        int[] hist=new int[511];for(int i=0;i<a.length;i++)hist[255+NoiseMap.luma(b[i])-NoiseMap.luma(a[i])]++;
        int count=0,offset=0;for(int k=0;k<hist.length;k++){count+=hist[k];if(count>=(a.length+1)/2){offset=k-255;break;}}
        if(Math.abs(offset)>12)return MotionReading.unknown();
        int[] sizes=new int[12],changed=new int[12];int total=0;
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){int i=y*w+x,k=(3*y/h)*4+4*x/w;sizes[k]++;if(Math.abs(NoiseMap.luma(b[i])-NoiseMap.luma(a[i])-offset)>18){changed[k]++;total++;}}
        double local=0;for(int k=0;k<12;k++)local=Math.max(local,changed[k]/(double)sizes[k]);
        return new MotionReading(total/(double)a.length,local);
    }
    public static int motionCeiling(int configured,boolean stable,double motion){
        return motionCeiling(configured,stable,motion,Double.NaN);
    }
    public static int motionCeiling(int configured,boolean stable,double motion,double local){
        int cap=nightCeiling(configured,stable,false);
        boolean high=Double.isFinite(motion)&&(motion>=.18||motion>=.025&&Double.isFinite(local)&&local>=.35);
        return high?Math.min(cap,60):cap;
    }
    /** Opt-in Night only: wait for a whole, coherent group rather than aborting HAL requests. */
    public static int minimumNightFrames(int planned){return Math.max(4,(planned+1)/2);}
    public static boolean canFinishNight(int planned,int paired,boolean complete,boolean confirmedAf,boolean coherentExposure){
        return planned>=8&&paired>=minimumNightFrames(planned)&&paired<planned&&complete&&confirmedAf&&coherentExposure;
    }
    public static boolean optionalWork(int thermal){return thermal<3;} // Android THERMAL_STATUS_SEVERE=3, unknown=-1 preserves legacy.
}
