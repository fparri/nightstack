import it.nightstack.camera.*;
import java.util.Arrays;
public class SmartCaptureTest {
 static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}
 public static void main(String[] args){
  int[] bright=new int[1200],dark=new int[1200];Arrays.fill(bright,0xffcccccc);Arrays.fill(dark,0xff161616);
  SmartCapturePolicy.Scene a=SmartCapturePolicy.analyze(bright),b=SmartCapturePolicy.analyze(dark),none=SmartCapturePolicy.analyze(null);
  check(SmartCapturePolicy.frames(a,12,Fusion.Mode.NIGHT,false,true)==4,"bright stable");
  check(SmartCapturePolicy.frames(b,12,Fusion.Mode.NIGHT,false,true)==12,"dark");
  check(SmartCapturePolicy.frames(a,12,Fusion.Mode.HDR,false,true)==12,"HDR fixed");
  check(SmartCapturePolicy.frames(a,12,Fusion.Mode.DETAIL,true,true)==12,"SR fixed");
  check(SmartCapturePolicy.frames(none,8,Fusion.Mode.NIGHT,false,true)==8,"invalid preview");
  check(SmartCapturePolicy.frames(a,12,Fusion.Mode.NIGHT,false,false)==12,"unstable");
  check(SmartCapturePolicy.exposureOffset(b,false,0,-5,5,.5f,true)==4,"dark HDR");
  check(SmartCapturePolicy.exposureOffset(b,false,0,-2,2,.5f,true)==2,"EV clamp");
  check(SmartCapturePolicy.exposureOffset(a,true,0,-5,5,.5f,false)==-3,"fixed HDR");
  double base=Fusion.nightGain(12,120,0,0,false),adaptive=Fusion.nightGain(12,120,800,.06,true),highIso=Fusion.nightGain(12,120,6400,.06,true);check(adaptive>base&&highIso<adaptive&&Fusion.nightGain(12,250,800,.06,true)<=3&&Fusion.nightGain(12,120,0,0,true)==base,"bounded adaptive night curve");
  check(CachePolicy.useRaster(0,3000,4000,512)&&!CachePolicy.useRaster(1,3000,4000,512),"cache policy");
  check(CachePolicy.rasterBandPixels(4000,3000,128*CachePolicy.MIB,20*CachePolicy.MIB)<12000000,"band budget");
  System.out.println("PASS: adaptive capture, EV bounds, preview fallback, raster selection/budget");
 }
}
