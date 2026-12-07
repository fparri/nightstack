package it.nightstack.camera;

/** Pure session planner: no Android dependencies, no changes to legacy mode ordinals. */
public final class ParetoPolicy {
    private ParetoPolicy() {}
    public static final int NATURAL=0, BALANCED=1, CLEAN=2, MANUAL=3;
    public static int profile(int value){return Math.max(0,Math.min(3,value));}
    public static Fusion.Mode effectiveMode(Fusion.Mode requested, SmartCapturePolicy.Scene scene){
        if(requested==Fusion.Mode.PORTRAIT)return Fusion.Mode.DENOISE;
        if(requested!=Fusion.Mode.NATURAL)return requested;
        if(!scene.valid)return Fusion.Mode.NATURAL;
        if(scene.mean>=35&&((scene.highlights>=.035&&scene.shadows>=.20)||(scene.highlights>=.05&&scene.highlights<.40&&scene.mean<220)))return Fusion.Mode.HDR;
        if(scene.mean<45 || scene.mean<65 && scene.shadows>.55)return Fusion.Mode.NIGHT;
        return Fusion.Mode.DENOISE;
    }
    public static boolean fastAuto(SmartCapturePolicy.Scene scene,Fusion.Mode requested,Fusion.Mode effective,int profile,boolean automatic){return automatic&&profile!=MANUAL&&profile!=CLEAN&&requested==Fusion.Mode.NATURAL&&effective==Fusion.Mode.DENOISE&&scene.valid&&scene.mean>=125&&scene.shadows<.08&&scene.highlights<.025&&Double.isFinite(scene.snrProxy)&&scene.snrProxy>=45;}
    public static Fusion.Options options(Fusion.Options base, int profile, Fusion.Mode requested, SmartCapturePolicy.Scene scene){
        if(profile==MANUAL || requested==Fusion.Mode.DETAIL || requested==Fusion.Mode.DENOISE)return base;
        int sharp=profile==NATURAL?65:profile==CLEAN?35:45;
        int noise=profile==NATURAL?35:profile==CLEAN?85:60;
        Fusion.Mode effective=effectiveMode(requested,scene);
        if(effective==Fusion.Mode.DENOISE && scene.valid){
            double strength=scene.mean>=100?.35:scene.mean>=65?.55:.75;
            noise=(int)Math.round(noise*strength);
        }
        if(effective!=Fusion.Mode.NIGHT && Double.isFinite(scene.snrProxy)){double q=Math.max(0,Math.min(1,(scene.snrProxy-8)/40));noise=(int)Math.round(noise*(1-.22*q));sharp=(int)Math.round(sharp*(.70+.30*q));}
        return new Fusion.Options(sharp,noise,base.hdr,base.ghost,base.best,base.rotation,base.superResolution,base.multiBand,base.adaptiveNight,base.nightIso,base.nightExposure,base.srScaleQuarter);
    }
    public static int frameCount(SmartCapturePolicy.Scene scene,int maximum,Fusion.Mode effective,boolean sr,boolean stable,boolean automatic){
        return automatic?SmartCapturePolicy.frames(scene,maximum,effective,sr,stable):maximum;
    }
}
