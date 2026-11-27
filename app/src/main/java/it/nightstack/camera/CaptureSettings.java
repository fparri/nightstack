package it.nightstack.camera;

import android.content.SharedPreferences;

/** Single source of truth for persisted defaults and migration from older versions. */
final class CaptureSettings {
    static final String[] ENGINE_NAMES={"Automatico","RAM – Prestazioni","Ibrido – RAM + cache","Disco – Massima risoluzione"};
    final Fusion.Options options;
    final boolean lockFocus,lockWhite,keepOriginal,gpuEnabled,benchmarkEnabled,benchmarkLossless,smartFrames,adaptiveHdr;
    final int engineMode,cacheMiB,jpegQuality,cacheMode;
    private CaptureSettings(SharedPreferences p,boolean superAllowed){
        options=new Fusion.Options(p.getInt("sharp",35),p.getInt("noise",50),p.getInt("hdr",65),p.getInt("ghost",70),p.getBoolean("best",true),p.getBoolean("rotation",true),superAllowed&&p.getBoolean("super",false),p.getBoolean("multiBand",false),p.getBoolean("adaptiveNight",false),0,0,p.getInt("srScaleQuarter",8));
        lockFocus=p.getBoolean("focusLock",true);lockWhite=p.getBoolean("whiteLock",true);keepOriginal=p.getBoolean("original",true);
        gpuEnabled=p.getBoolean("gpu",false);benchmarkEnabled=p.getBoolean("benchmark",false);benchmarkLossless=p.getBoolean("benchmarkLossless",false);
        smartFrames=p.getBoolean("smartFrames",false);adaptiveHdr=p.getBoolean("adaptiveHdr",false);
        engineMode=Math.max(0,Math.min(3,p.getInt("engineMode",0)));cacheMiB=Math.max(512,Math.min(8192,p.getInt("cacheMiB",1024)));
        jpegQuality=Math.max(80,Math.min(99,p.getInt("jpegQuality",96)));
        cacheMode=CachePolicy.cacheMode(p.getInt("decodedCacheMode",p.getBoolean("decodedCache",false)?2:0));
    }
    static CaptureSettings read(SharedPreferences p,boolean superAllowed){return new CaptureSettings(p,superAllowed);}
}
