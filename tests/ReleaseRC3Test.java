package it.nightstack.camera;
import java.util.*;
/** Exact comparison hashes from RC2 on identical odd-sized input; tests the parallel path. */
public final class ReleaseRC3Test {
 static void req(boolean ok,String message){if(!ok)throw new AssertionError(message);}
 public static void main(String[] args){
  int w=513,h=387,n=w*h;Random rnd=new Random(31);int[] a=new int[n];for(int i=0;i<n;i++)a[i]=0xff000000|rnd.nextInt(1<<24);
  int[] p=a.clone();TextureDevelop.denoise(p,w,h,50,true,()->{});TextureDevelop.sharpen(p,w,h,35,()->{});req(Arrays.hashCode(p)==-1630371317,"RC2 texture parity");
  MultiscaleExposure m=new MultiscaleExposure(a,w,h,()->{});for(int k=0;k<4;k++){double ev=k%2==0?-1.5:1.5;int[] f=new int[n];for(int i=0;i<n;i++){int v=a[i];f[i]=i%29==0?-1:ReleaseRC2Test.scale(v>>16&255,ev)<<16|ReleaseRC2Test.scale(v>>8&255,ev)<<8|ReleaseRC2Test.scale(v&255,ev);}m.add(f,ev,()->{});}int[] o=a.clone();req(m.blend(o,65,()->{}),"HDR blend");req(Arrays.hashCode(o)==-1130836136,"RC2 pyramid parity");
  Camera2Policy.Plan focus=Camera2Policy.focusExposure(30_000_000L,600,100_000,400_000_000,100,3200);req(focus.ns==60_000_000&&focus.iso==300,"probe exposure");req(Camera2Policy.focusExposure(0,600,100_000,400_000_000,100,3200)==null,"bad probe metadata");
  int[] preview=new int[160*120];Arrays.fill(preview,0xff323232);SmartCapturePolicy.Scene scene=SmartCapturePolicy.analyze(preview,160,120);req(SmartCapturePolicy.plannedFrames(scene,12,Fusion.Mode.NIGHT,Fusion.Mode.NIGHT,false,true,true)==8,"moderate night cap");req(SmartCapturePolicy.plannedFrames(scene,12,Fusion.Mode.NIGHT,Fusion.Mode.NIGHT,false,true,false)==12,"manual cap unchanged");
  int ww=160,hh=240;int[] guide=new int[ww*hh];for(int y=0;y<hh;y++)for(int x=0;x<ww;x++)guide[y*ww+x]=((x-80)*(x-80)/900.0+(y-55)*(y-55)/2025.0<1||y>110&&Math.abs(x-80)<60)?0xffcaa68d:0xff385078;
  float[] mask=PortraitDevelop.matte(guide,ww,hh,.5,.46,.38,.50,true,()->{});req(mask[55*ww+80]<.05&&mask[5*ww+5]>.95&&mask[180*ww+80]<.05,"face and torso protection");
  System.out.println("PASS: RC3 exact RC2 texture/pyramid hashes, focus exposure, portrait seed protection");
 }
}
