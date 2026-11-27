package it.nightstack.camera;
import android.hardware.Camera;
import java.util.*;
@SuppressWarnings("deprecation")
final class CameraCapabilities {
    static final class Iso {final String key;final List<String> values;Iso(String k,List<String> v){key=k;values=v;}}
    static Iso iso(Camera.Parameters p){String[][] pairs={{"iso-values","iso"},{"iso-mode-values","iso"},{"iso-speed-values","iso-speed"},{"nv-picture-iso-values","nv-picture-iso"}};for(String[] pair:pairs){String list=p.get(pair[0]);if(list==null||p.get(pair[1])==null)continue;List<String> values=new ArrayList<>();for(String v:list.split(",")){v=v.trim();if(!v.isEmpty()&&!values.contains(v))values.add(v);}if(values.size()>1)return new Iso(pair[1],values);}return null;}
    static String describe(Camera.Parameters p){Iso i=iso(p);return "ISO: "+(i==null?"nessuna estensione dichiarata":i.key+" = "+p.get(i.key)+" · "+i.values)+"\nZoom: "+(p.isZoomSupported()?p.getZoomRatios():"non disponibile")+"\nFocus disponibili: "+p.getSupportedFocusModes()+"\nScene: "+p.getSupportedSceneModes()+"\nFlash: "+p.getSupportedFlashModes()+"\nFormati anteprima: "+p.getSupportedPreviewFormats();}
}
