package it.nightstack.camera;

import android.graphics.ImageFormat;
import android.hardware.camera2.*;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.os.Build;
import android.util.Size;
import org.json.*;
import java.util.*;

/** Read-only public Camera2 inventory. No hidden APIs, permissions or vendor writes. */
final class HardwareIntelligence {
    private HardwareIntelligence(){}
    static StreamConfigurationMap maximum(CameraCharacteristics c){
        if(Build.VERSION.SDK_INT<31)return null;
        try{int[] caps=c.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES);
            if(!YuvPacking.contains(caps,CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_ULTRA_HIGH_RESOLUTION_SENSOR))return null;
            if(!c.getAvailableCaptureRequestKeys().contains(CaptureRequest.SENSOR_PIXEL_MODE))return null;
            return c.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP_MAXIMUM_RESOLUTION);
        }catch(RuntimeException e){return null;}
    }
    static Set<Size> sizes(StreamConfigurationMap map,int format){
        LinkedHashSet<Size> out=new LinkedHashSet<>();if(map==null)return out;
        try{Size[] a=map.getOutputSizes(format);if(a!=null)Collections.addAll(out,a);}catch(RuntimeException ignored){}
        try{Size[] a=map.getHighResolutionOutputSizes(format);if(a!=null)Collections.addAll(out,a);}catch(RuntimeException ignored){}
        return out;
    }
    static boolean maximumOnly(CameraCharacteristics c,Size size){return size!=null&&!sizes(c.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP),ImageFormat.YUV_420_888).contains(size)&&sizes(maximum(c),ImageFormat.YUV_420_888).contains(size);}
    private static JSONArray streams(StreamConfigurationMap map,int format)throws JSONException{
        JSONArray a=new JSONArray();for(Size s:sizes(map,format)){
            JSONObject row=new JSONObject().put("size",s.toString());try{row.put("minFrameNs",map.getOutputMinFrameDuration(format,s)).put("stallNs",map.getOutputStallDuration(format,s));}catch(RuntimeException ignored){}a.put(row);
        }return a;
    }
    static boolean samsungA32(){return "samsung".equalsIgnoreCase(Build.MANUFACTURER)&&Objects.toString(Build.MODEL,"").toUpperCase(Locale.ROOT).startsWith("SM-A326");}
    /** Capability hint, not an identification of a particular SoC or phone. */
    static boolean mediaTekTags(CameraCharacteristics c){
        try{List<CaptureRequest.Key<?>> keys=c.getAvailableCaptureRequestKeys();if(keys!=null)for(CaptureRequest.Key<?> k:keys)if(k.getName().startsWith("com.mediatek."))return true;}catch(RuntimeException ignored){}return false;
    }
    static JSONObject describe(CameraManager manager,String id,CameraCharacteristics c){
        JSONObject j=new JSONObject();try{
            j.put("manufacturer",Build.MANUFACTURER).put("model",Build.MODEL).put("sdk",Build.VERSION.SDK_INT).put("a32Family",samsungA32()).put("mediatekRequestTags",mediaTekTags(c)).put("id",id);
            j.put("hardwareLevel",c.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL));j.put("facing",c.get(CameraCharacteristics.LENS_FACING));j.put("physicalIds",new JSONArray(c.getPhysicalCameraIds()));
            j.put("oisModes",array(c.get(CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION))).put("oisDataModes",array(c.get(CameraCharacteristics.STATISTICS_INFO_AVAILABLE_OIS_DATA_MODES)));
            JSONObject vendorChars=new JSONObject();for(CameraCharacteristics.Key<?> k:c.getKeys())if(UNISOC_CHARACTERISTICS.contains(k.getName()))try{Object v=diagnosticValue(c.get(k));if(v!=null)vendorChars.put(k.getName(),v);}catch(RuntimeException ignored){}j.put("vendorCharacteristics",vendorChars);
            j.put("capabilities",array(c.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES))).put("noiseModes",array(c.get(CameraCharacteristics.NOISE_REDUCTION_AVAILABLE_NOISE_REDUCTION_MODES))).put("edgeModes",array(c.get(CameraCharacteristics.EDGE_AVAILABLE_EDGE_MODES))).put("afModes",array(c.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES))).put("antiBandingModes",array(c.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_ANTIBANDING_MODES))).put("faceModes",array(c.get(CameraCharacteristics.STATISTICS_INFO_AVAILABLE_FACE_DETECT_MODES)));
            Camera2Burst.put(j,"exposureRange",Objects.toString(c.get(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE),null));Camera2Burst.put(j,"isoRange",Objects.toString(c.get(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE),null));Camera2Burst.put(j,"minimumFocusDiopters",c.get(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE));Camera2Burst.put(j,"timestampSource",c.get(CameraCharacteristics.SENSOR_INFO_TIMESTAMP_SOURCE));Camera2Burst.put(j,"focusCalibration",c.get(CameraCharacteristics.LENS_INFO_FOCUS_DISTANCE_CALIBRATION));
            StreamConfigurationMap standard=c.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP),max=maximum(c);
            j.put("yuv",streams(standard,ImageFormat.YUV_420_888)).put("jpeg",streams(standard,ImageFormat.JPEG)).put("raw",streams(standard,ImageFormat.RAW_SENSOR)).put("maximumYuv",streams(max,ImageFormat.YUV_420_888)).put("maximumJpeg",streams(max,ImageFormat.JPEG)).put("maximumRaw",streams(max,ImageFormat.RAW_SENSOR));
            JSONArray vendor=new JSONArray();List<CaptureResult.Key<?>> resultKeys=c.getAvailableCaptureResultKeys();if(resultKeys!=null)for(CaptureResult.Key<?> k:resultKeys)if(!k.getName().startsWith("android."))vendor.put(k.getName());j.put("vendorResultKeys",vendor);
            JSONArray request=new JSONArray();List<CaptureRequest.Key<?>> requestKeys=c.getAvailableCaptureRequestKeys();if(requestKeys!=null)for(CaptureRequest.Key<?> k:requestKeys)if(!k.getName().startsWith("android."))request.put(k.getName());j.put("vendorRequestKeys",request);
            JSONObject ae=new JSONObject();ae.put("compensationKey",requestKeys!=null&&requestKeys.contains(CaptureRequest.CONTROL_AE_EXPOSURE_COMPENSATION)).put("fpsRangeKey",requestKeys!=null&&requestKeys.contains(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE));android.util.Range<Integer> ec=c.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_RANGE);android.util.Rational es=c.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_STEP);if(ec!=null)ae.put("minIndex",ec.getLower()).put("maxIndex",ec.getUpper());if(es!=null&&Float.isFinite(es.floatValue()))ae.put("stepEv",(double)es.floatValue());JSONArray fps=new JSONArray();android.util.Range<Integer>[] ranges=c.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES);if(ranges!=null)for(android.util.Range<Integer> range:ranges)fps.put(new JSONObject().put("min",range.getLower()).put("max",range.getUpper()));ae.put("fpsRanges",fps).put("lockAvailable",Boolean.TRUE.equals(c.get(CameraCharacteristics.CONTROL_AE_LOCK_AVAILABLE)));j.put("publicAeControls",ae);
            if(Build.VERSION.SDK_INT>=31){JSONArray ex=new JSONArray();j.put("extensions",ex);try{CameraExtensionCharacteristics e=manager.getCameraExtensionCharacteristics(id);for(int x:e.getSupportedExtensions()){
                JSONObject row=new JSONObject().put("mode",x).put("name",extensionName(x));ex.put(row);
                try{row.put("jpeg",sizeNames(e.getExtensionSupportedSizes(x,ImageFormat.JPEG)));}catch(RuntimeException ignored){}
                try{row.put("yuv",sizeNames(e.getExtensionSupportedSizes(x,ImageFormat.YUV_420_888)));}catch(RuntimeException ignored){}
            }}catch(Exception err){j.put("extensionsError",err.getClass().getSimpleName());}}

        }catch(Exception e){try{j.put("inventoryError",e.getClass().getSimpleName());}catch(JSONException ignored){}}
        return j;
    }
    private static String extensionName(int id){return switch(id){case 0->"AUTOMATIC";case 1->"FACE_RETOUCH";case 2->"BOKEH";case 3->"HDR";case 4->"NIGHT";default->"OTHER";};}
    private static JSONArray sizeNames(List<Size> sizes){JSONArray a=new JSONArray();if(sizes!=null)for(Size size:sizes)a.put(size.toString());return a;}
    private static JSONArray array(int[] values){JSONArray a=new JSONArray();if(values!=null)for(int x:values)a.put(x);return a;}
    private static final Set<String> VENDOR_SUFFIX=new HashSet<>(Arrays.asList("focusLensPos","focusLensPosStall","focusLensInfo","captureTotalGain","drcRatio","captureEv","singleLuminance","brightnessValue","refFrameIndex","pafMode","noiseIndex","lightCondition","dynamicShotCondition","dynamicShotCaptureDuration","flickerDetectResult","sceneFlickerValue","nightModeSuggestion","nightIconState","wdrExposureTime","wdrSensitivity","overHeatHint","captureAvailableNotification","stillCaptureProgress","stillCaptureAnalysis","faceToneWeight","colorTemperature","validImageRegion"));
    private static final Set<String> MTK_RESULT=new HashSet<>(Arrays.asList(
        "com.mediatek.nrfeature.3dnrmode", "com.mediatek.hdrfeature.hdrDetectionResult", "com.mediatek.hdrfeature.vhdrResult",
        "com.mediatek.mfnrfeature.mfbmode", "com.mediatek.mfnrfeature.mfbresult", "com.mediatek.mfnrfeature.aismode", "com.mediatek.mfnrfeature.aisresult", "com.mediatek.mfnrfeature.goldenindex",
        "com.mediatek.3afeature.aeAverageBrightness", "com.mediatek.3afeature.aeCaptureSelectionShutter", "com.mediatek.3afeature.aeCaptureSelectionISO", "com.mediatek.3afeature.awbCct", "com.mediatek.3afeature.aeSensorGain", "com.mediatek.3afeature.aeIspGain", "com.mediatek.3afeature.aeLuxIndex", "com.mediatek.3afeature.aishutExistMotion", "com.mediatek.3afeature.aishutExposuretime", "com.mediatek.3afeature.aishutISO", "com.mediatek.control.capture.next.ready", "com.mediatek.control.capture.zsl.mode", "com.mediatek.control.capture.singleYuvNr.mode", "com.mediatek.control.capture.inSensorZoom.mode"));
    private static final Set<String> MTK_REQUEST=new HashSet<>(Arrays.asList(
        "com.mediatek.control.capture.highQualityYuv", "com.mediatek.control.capture.remosaicenable", "com.mediatek.control.capture.seamless.remosaicenable", "com.mediatek.control.capture.singleYuvNr", "com.mediatek.control.capture.singleYuvNr.mode", "com.mediatek.mfnrfeature.mfbmode", "com.mediatek.mfnrfeature.aismode"));
    private static final Set<String> UNISOC_CHARACTERISTICS=new HashSet<>(Arrays.asList("com.addParameters.sprdUtrlSize","com.addParameters.sprdCamFeatureList","com.addParameters.sprdAvailableAutoHdr","com.addParameters.sprd3availableAuto3dnr","com.addParameters.sprdAwbCtRange","com.addParameters.sprdSendorExposureLongTime"));
    private static final Set<String> UNISOC_RESULT=new HashSet<>(Arrays.asList("com.addParameters.sprdNotifyNextCapture","com.addParameters.sprdStabilityCurrent","com.addParameters.sprdAfStateEnable","com.addParameters.isHdrSceneForAuto","com.addParameters.sprd3is3dnrScene","com.addParameters.sprdAIScene","com.addParameters.sprdAwbCtValue"));
    private static final Set<String> UNISOC_REQUEST=new HashSet<>(Arrays.asList("com.addParameters.sprdZslEnabled","com.addParameters.sprdHdrPlusEnabled","com.addParameters.sprdEVArray","com.addParameters.sprdfastthumb","com.addParameters.sprdAppPictureNum","com.addParameters.uShutterTimeNanos","com.addParameters.sprdAwbCtValue"));
    private static boolean vendorRequest(String name){return MTK_REQUEST.contains(name)||UNISOC_REQUEST.contains(name);}
    private static Object diagnosticValue(Object v)throws JSONException{
        if(v instanceof Boolean||v instanceof Number&&Double.isFinite(((Number)v).doubleValue()))return v;
        if(v instanceof android.graphics.Rect r)return new JSONObject().put("left",r.left).put("top",r.top).put("right",r.right).put("bottom",r.bottom);
        if(v!=null&&v.getClass().isArray()){int n=java.lang.reflect.Array.getLength(v);JSONArray a=new JSONArray();for(int i=0;i<Math.min(n,64);i++){Object x=java.lang.reflect.Array.get(v,i);a.put(x instanceof Boolean||x instanceof Number&&Double.isFinite(((Number)x).doubleValue())?x:JSONObject.NULL);}return new JSONObject().put("length",n).put("values",a).put("truncated",n>64);}
        return null;
    }
    static void appendOis(JSONObject j,CaptureResult r)throws JSONException{
        Camera2Burst.put(j,"oisRequestMode",r.getRequest().get(CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE));
        Camera2Burst.put(j,"oisDataRequestMode",r.getRequest().get(CaptureRequest.STATISTICS_OIS_DATA_MODE));
        Camera2Burst.put(j,"oisMode",r.get(CaptureResult.LENS_OPTICAL_STABILIZATION_MODE));
        Camera2Burst.put(j,"digitalStabilizationMode",r.get(CaptureResult.CONTROL_VIDEO_STABILIZATION_MODE));
        Camera2Burst.put(j,"oisDataMode",r.get(CaptureResult.STATISTICS_OIS_DATA_MODE));
        android.hardware.camera2.params.OisSample[] samples=r.get(CaptureResult.STATISTICS_OIS_SAMPLES);
        if(samples!=null){JSONArray a=new JSONArray();for(int i=0;i<Math.min(64,samples.length);i++){android.hardware.camera2.params.OisSample x=samples[i];if(x!=null&&Float.isFinite(x.getXshift())&&Float.isFinite(x.getYshift()))a.put(new JSONObject().put("timestampNs",x.getTimestamp()).put("xPixels",x.getXshift()).put("yPixels",x.getYshift()));}j.put("oisSampleCount",samples.length).put("oisSamplesTruncated",samples.length>64).put("oisSamples",a);}
    }
    // Observe the actual still-capture template, never guess vendor enum values or construct hidden keys.
    static JSONObject requestValues(CameraCharacteristics chars,CaptureRequest request){
        JSONObject out=new JSONObject();
        Map<String,CaptureRequest.Key<?>> candidates=new LinkedHashMap<>();
        List<CaptureRequest.Key<?>> declared=chars.getAvailableCaptureRequestKeys();
        if(declared!=null)for(CaptureRequest.Key<?> k:declared)if(vendorRequest(k.getName()))candidates.put(k.getName(),k);
        for(CaptureRequest.Key<?> k:request.getKeys())if(vendorRequest(k.getName()))candidates.put(k.getName(),k);
        for(CaptureRequest.Key<?> k:candidates.values())try{
            Object v=request.get(k);JSONObject row=new JSONObject();
            row.put("present",v!=null).put("type",v==null?"unavailable":v.getClass().getName());
            Object value=diagnosticValue(v);if(value!=null)row.put("value",value);
            out.put(k.getName(),row);
        }catch(Exception err){try{out.put(k.getName(),new JSONObject().put("present",false).put("error",err.getClass().getSimpleName()));}catch(JSONException ignored){}}
        return out;
    }
    /** Flat fields preserve the legacy desktop replay's flat camera2Frames schema. */
    static void appendVendorValues(JSONObject j,CaptureResult result)throws JSONException{
        for(CaptureResult.Key<?> k:result.getKeys()){
            String n=k.getName();if(!MTK_RESULT.contains(n)&&!UNISOC_RESULT.contains(n)&&!(n.startsWith("samsung.android.")&&VENDOR_SUFFIX.contains(n.substring(n.lastIndexOf('.')+1))))continue;
            try{Object v=result.get(k);if(UNISOC_RESULT.contains(n)||v instanceof android.graphics.Rect){Object value=diagnosticValue(v);if(value!=null)j.put("vendor."+n,value);continue;}if(v instanceof Number&&Double.isFinite(((Number)v).doubleValue())||v instanceof Boolean)j.put("vendor."+n,v);else if(v!=null&&v.getClass().isArray()&&java.lang.reflect.Array.getLength(v)<=32){StringBuilder a=new StringBuilder();for(int i=0;i<java.lang.reflect.Array.getLength(v);i++){Object x=java.lang.reflect.Array.get(v,i);if(x instanceof Number&&Double.isFinite(((Number)x).doubleValue())||x instanceof Boolean){if(a.length()>0)a.append(',');a.append(x);}}if(a.length()>0)j.put("vendor."+n,a.toString());}}catch(RuntimeException ignored){}
        }
    }
}
