import it.nightstack.camera.*;
import java.util.Arrays;
public class ParetoPolicyTest {
 static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}
 static SmartCapturePolicy.Scene scene(int y){int[] a=new int[1200];Arrays.fill(a,0xff000000|y*0x10101);return SmartCapturePolicy.analyze(a);}
 public static void main(String[] args){
  var dark=scene(20);var bright=scene(160);var invalid=SmartCapturePolicy.analyze(null);
  var base=new Fusion.Options(50,60,65,70,true,true,true,false,false,0,0,6);
  check(ParetoPolicy.effectiveMode(Fusion.Mode.NATURAL,dark)==Fusion.Mode.NIGHT,"dark auto");
  check(ParetoPolicy.effectiveMode(Fusion.Mode.NATURAL,bright)==Fusion.Mode.DENOISE,"bright auto");
  check(ParetoPolicy.effectiveMode(Fusion.Mode.NATURAL,invalid)==Fusion.Mode.NATURAL,"invalid auto neutral");
  for(var mode:Fusion.Mode.values())if(mode!=Fusion.Mode.NATURAL&&mode!=Fusion.Mode.PORTRAIT)check(ParetoPolicy.effectiveMode(mode,dark)==mode,"explicit mode preserved");
  var low=ParetoPolicy.options(base,ParetoPolicy.NATURAL,Fusion.Mode.NATURAL,bright);
  var high=ParetoPolicy.options(base,ParetoPolicy.CLEAN,Fusion.Mode.NATURAL,bright);
  check(low.noise<high.noise&&low.sharp>high.sharp&&high.noise<85,"adaptive profile");
  check(ParetoPolicy.options(base,ParetoPolicy.MANUAL,Fusion.Mode.NIGHT,dark)==base,"manual exact");
  check(ParetoPolicy.options(base,ParetoPolicy.CLEAN,Fusion.Mode.DETAIL,bright)==base,"SR benchmark exact");
  check(ParetoPolicy.frameCount(bright,12,Fusion.Mode.DENOISE,false,true,true)==4,"auto daylight");
  check(ParetoPolicy.frameCount(bright,12,Fusion.Mode.DENOISE,false,true,false)==12,"manual count");
  check(ParetoPolicy.frameCount(bright,12,Fusion.Mode.HDR,false,true,true)==12,"HDR unchanged");
  check(ParetoPolicy.frameCount(bright,12,Fusion.Mode.DETAIL,true,true,true)==12,"SR unchanged");
  check(ParetoPolicy.frameCount(dark,12,Fusion.Mode.NIGHT,false,true,true)==12,"dark keeps frames");
  check(ParetoPolicy.frameCount(bright,12,Fusion.Mode.DENOISE,false,false,true)==12,"unstable keeps frames");
  System.out.println("PASS: Pareto scene, profiles, legacy modes, manual overrides and automatic frame planning");
 }
}
