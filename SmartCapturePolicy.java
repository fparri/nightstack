package it.nightstack.camera;

/** Scene heuristics from a small RGB preview, not calibrated sensor metering. */
public final class SmartCapturePolicy {
    private SmartCapturePolicy() {}

    public static final class Scene {
        public final double mean, shadows, highlights, snrProxy;
        public final boolean valid;
        private Scene(double mean, double shadows, double highlights, boolean valid) {this(mean,shadows,highlights,valid,Double.NaN);}
        private Scene(double mean,double shadows,double highlights,boolean valid,double snrProxy){
            this.mean=mean; this.shadows=shadows; this.highlights=highlights; this.valid=valid;this.snrProxy=snrProxy;
        }
    }

    public static Scene analyze(int[] pixels) {
        if (pixels==null || pixels.length<64) return new Scene(0,0,0,false);
        long sum=0; int dark=0,bright=0,nonzero=0;
        for (int p:pixels) {
            int y=NoiseMap.luma(p); sum+=y;
            if(y>0)nonzero++;
            if(y<32)dark++;
            if(y>=235)bright++;
        }
        return new Scene(sum/(double)pixels.length,dark/(double)pixels.length,
                bright/(double)pixels.length,nonzero>pixels.length/20);
    }

    /** Preview proxy, not sensor SNR: spatially robust MAD at preview resolution. */
    public static Scene analyze(int[] pixels,int w,int h){
        Scene s=analyze(pixels);
        if(!s.valid||w<16||h<16||(long)w*h!=pixels.length)return s;
        NoiseMap map=new NoiseMap(pixels,w,h);float[] values=map.grid().clone();
        java.util.Arrays.sort(values);double sigma=values[values.length/2];
        return new Scene(s.mean,s.shadows,s.highlights,true,s.mean/Math.max(.7,sigma));
    }
    /** Auto uses a small burst in good light, portrait is capped to reduce motion.
     * Explicit counts remain untouched. HDR needs all three bracket levels. */
    public static int plannedFrames(Scene scene,int maximum,Fusion.Mode requested,Fusion.Mode effective,boolean sr,boolean stable,boolean automatic){
        if(!automatic)return maximum;
        if(requested==Fusion.Mode.PORTRAIT)return Math.min(maximum,scene.valid&&scene.mean>=100?3:4);
        if(effective==Fusion.Mode.HDR)return Math.min(maximum,scene.valid&&scene.shadows>.35?9:6);
        if(effective==Fusion.Mode.NIGHT&&stable&&!sr&&scene.valid&&scene.mean>=45&&scene.mean<55&&scene.shadows<.50&&scene.highlights<.02&&Double.isFinite(scene.snrProxy)&&scene.snrProxy>=18)return Math.min(maximum,8);
        if(requested==Fusion.Mode.NATURAL&&effective==Fusion.Mode.DENOISE&&scene.valid&&scene.mean>=125&&scene.shadows<.15)return Math.min(maximum,stable?3:4);
        return frames(scene,maximum,effective,sr,stable);
    }
    /** The chosen frame count is an upper limit only when adaptive capture is enabled. */
    public static int frames(Scene scene,int maximum,Fusion.Mode mode,boolean sr,boolean stable) {
        if(!scene.valid||mode==Fusion.Mode.HDR||sr||!stable)return maximum;
        if(scene.mean>=100&&scene.shadows<.20)return Math.min(maximum,4);
        if(scene.mean>=55&&scene.shadows<.55)return Math.min(maximum,8);
        return maximum;
    }

    /** Conservative early stop for well-lit, stable bursts only. Sharpness is a proxy,
     * not a measured gain in SNR. Dark scenes, HDR and SR always keep the planned count. */
    public static boolean stopEarly(Scene scene,Fusion.Mode mode,boolean sr,boolean stable,int movingWindows,double[] scores,int planned){
        int n=scores.length;if(!scene.valid||scene.mean<75||scene.shadows>.35||mode==Fusion.Mode.HDR||sr||!stable||movingWindows>0||n<6||n>=planned)return false;
        double lo=Double.POSITIVE_INFINITY,hi=0;for(int i=n-3;i<n;i++){double v=scores[i];if(!Double.isFinite(v)||v<.25)return false;lo=Math.min(lo,v);hi=Math.max(hi,v);}
        return lo>=hi*.88;
    }
    /** Keep at least one distinct step if the driver supports it. */
    public static int exposureOffset(Scene scene,boolean negative,int base,int min,int max,float evStep,boolean adaptive) {
        if(!Float.isFinite(evStep)||evStep<=0)return base;
        double magnitude=1.5;
        if(adaptive&&scene.valid){
            if(negative)magnitude=scene.highlights>=.08?2:scene.highlights<.005?1:1.5;
            else magnitude=scene.shadows>=.40?2:scene.shadows<.025?1:1.5;
        }
        int steps=Math.max(1,(int)Math.round(magnitude/evStep));
        return Math.max(min,Math.min(max,base+(negative?-steps:steps)));
    }
}
