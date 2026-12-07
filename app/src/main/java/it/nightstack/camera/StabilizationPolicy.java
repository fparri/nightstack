package it.nightstack.camera;

/** Camera2 integer constants OFF=0, ON=1. -1 means leave the template untouched. */
final class StabilizationPolicy {
    private StabilizationPolicy() {}
    static int requested(int preference,int[] modes,boolean key,boolean canDisableDigital, Integer digitalDefault) {
        if(!key || preference<1 || preference>2) return -1;
        int mode=preference==1?1:0;
        if(!YuvPacking.contains(modes,mode))return -1;
        if(mode==1 && !canDisableDigital && !Integer.valueOf(0).equals(digitalDefault))return -1;
        return mode;
    }
    static boolean telemetry(boolean enabled,int[] modes,boolean key){return enabled&&key&&YuvPacking.contains(modes,1);}
}
