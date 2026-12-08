package it.nightstack.camera;

import java.io.File;
import java.util.ArrayList;

/** One burst: immutable capture choices, runtime measurements and owned cache files. */
final class CaptureSession {
        String cameraId="0",portraitNote="";
        boolean maximumResolution, adaptiveFocus, antiFlicker, faceAware, separateIo,separateIoUsed; double previewMotion=Double.NaN,previewMotionLocal=Double.NaN; boolean motionMetering; int motionCeilingMs;
        boolean preserveAf; int afConfirmedFrames,afUnconfirmedFrames,afUnknownFrames,softwareSharpBeforeIsp=-1; int ispEdge=0,requestedEdge=-1; String focusSettleNote="not_requested"; long focusSettleMs; org.json.JSONObject vendorRequestDefaults=new org.json.JSONObject();
        int oisPreference,initialOisPreference,requestedOis=-1; boolean oisTelemetry;
        int ispNoise=0,sceneFlicker=-1,faceCount=-1,requestedNoise=-1;
        String antiFlickerNote="not_requested",focusReuseNote="not_requested",thermalNote="normal";
        long warmupNanos, imageWriteNanos; int imageWrites; volatile int captureProgress;
        org.json.JSONObject hardware=new org.json.JSONObject();float zoom=1,portraitX=.5f,portraitY=.38f,portraitRx=.27f,portraitRy=.43f;boolean portraitTapped,fastAuto;long portraitNanos;int portraitStrength=55;
        int total;int plannedFrames,rotation,maxPixels;boolean adaptiveStop;String stopReason="planned_count"; final Fusion.Mode mode; Fusion.Mode requestedMode; int lookProfile=ParetoPolicy.MANUAL;
        boolean camera2,persistentPreview,mixedAnchors; final java.util.ArrayList<File> anchorFiles=new java.util.ArrayList<>(); final org.json.JSONArray focusProbes=new org.json.JSONArray(); final org.json.JSONArray anchorMetadata=new org.json.JSONArray(); String anchorReason="not_requested", previewRestoreError="", previewNote=""; boolean nativeYuvRequested,adaptiveSpatialRequested; int chromaMethodRequested; String camera2Plan="",camera2Focus="",camera2Awb="",fallbackReason="",manualGate="not_checked",edgeGate="not_checked"; boolean stableAtCapture; long camera2BurstNanos; int camera2Rejected,camera2Dropped,camera2LostBuffers;boolean forceAuto; final org.json.JSONArray camera2Metadata=new org.json.JSONArray(),camera2AllMetadata=new org.json.JSONArray();
        boolean rapid; Nv21Source.Range nvRange=Nv21Source.Range.FULL; String nvRangeReason="not_applicable"; int nvRangeMode; String driverParameters="",driverScene="";
        int benchmarkLevel=1; final java.util.ArrayList<android.net.Uri> benchmarkParts=new java.util.ArrayList<>(); int exactWidth,exactHeight,tile; long cacheCap; boolean disk,benchmark,benchmarkLossless,decodedCacheRequested,decodedCacheUsed; long decodedCacheNanos; String driverCapabilities=""; String decodedCacheNote="",gpuTemporalNote=""; int gpuTemporalDispatches; long startNanos=System.nanoTime(); int jpegQuality=96; long acquisitionNanos,processingNanos,encodeNanos; DiskFusion.Timing timing; double superCoverage; String srReason="not_requested"; int srPilotPasses; int srPilotSamples;
        int baseEv,minEv,maxEv,selectedMaxFrames; boolean adaptiveHdr; SmartCapturePolicy.Scene scene; int thermalStart=-1,thermalEnd=-1;float evStep;boolean bracketAvailable,baseEvKnown,exifWarning,gpuRequested,gpuUsed;
        boolean earlyStopEnabled,earlyStopUsed,provisionalPreview; volatile boolean earlyStopAvailable,earlyStopRequested;
        volatile boolean cancelled;
        int captured,serial,movingWindows;
        Fusion fusion; // accessed only on worker
        final ArrayList<Shot> shots=new ArrayList<>();
        Fusion.Options options;final boolean lockFocus,lockWhite,keepOriginal;
        long aeStart; double aeMean=Double.NaN,aeWait; int aeStable; String aeReason="not_applicable";
        boolean focusPending=false;String previousFocus;
        File folder;
        void cleanup(){for(Shot x:shots){x.file.delete();if(x.raw!=null)x.raw.delete();}shots.clear();if(folder!=null){File[] files=folder.listFiles();if(files!=null)for(File f:files)f.delete();folder.delete();folder=null;}fusion=null;}
        CaptureSession(int n,int rotation,Fusion.Mode mode,int maxPixels,Fusion.Options options,boolean af,boolean awb,boolean original){this.total=n;this.plannedFrames=n;this.rotation=rotation;this.mode=mode;this.requestedMode=mode;this.maxPixels=maxPixels;this.options=options;lockFocus=af;lockWhite=awb;keepOriginal=original;}
        static final class Shot {
        final File file,raw;final double ev,score;double reliability=1;
        Shot(File f,File raw,double ev,double score){this.raw=raw;this.file=f;this.ev=ev;this.score=score;}
    }
}
