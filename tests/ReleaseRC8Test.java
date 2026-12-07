package it.nightstack.camera;
import java.util.Arrays;
public final class ReleaseRC8Test {
 private static void check(boolean ok){if(!ok)throw new AssertionError("RC8 policy");}
 public static void main(String[] args){
  check(CaptureIntelligence.retainAf(false,0));check(CaptureIntelligence.retainAf(false,null));check(CaptureIntelligence.retainAf(false,1));check(!CaptureIntelligence.retainAf(false,2));check(CaptureIntelligence.retainAf(true,2));
  check(CaptureIntelligence.retainedAfStatus(1,4,0)==1);check(CaptureIntelligence.retainedAfStatus(1,4,1)==-1);check(CaptureIntelligence.retainedAfStatus(0,4,0)==-1);check(CaptureIntelligence.retainedAfStatus(1,null,0)==0);check(CaptureIntelligence.retainedAfStatus(1,4,null)==0);
  int[] modes={0,1,2};check(CaptureIntelligence.edgeMode(3,true,false,true,true,modes)==1);check(CaptureIntelligence.edgeMode(3,true,true,true,true,modes)==0);check(CaptureIntelligence.edgeMode(3,false,false,true,true,modes)==0);check(CaptureIntelligence.edgeMode(3,true,false,false,true,modes)==0);check(CaptureIntelligence.edgeMode(3,true,false,true,true,new int[]{0})==0);check(CaptureIntelligence.edgeMode(1,true,false,true,true,new int[]{2})==-1);
  check(CaptureIntelligence.coordinatedSharp(35,3,1,new int[]{1,1})==25);check(CaptureIntelligence.coordinatedSharp(0,3,1,new int[]{1})==0);check(CaptureIntelligence.coordinatedSharp(35,3,1,new int[]{1,-1})==35);check(CaptureIntelligence.coordinatedSharp(35,1,1,new int[]{1})==35);
  int[] a=new int[100],b=new int[100];Arrays.fill(a,0xff444444);Arrays.fill(b,0xff444444);check(CaptureIntelligence.previewMotion(a,b)==0);for(int i=0;i<25;i++)b[i]=0xff666666;check(CaptureIntelligence.previewMotion(a,b)==.25);check(CaptureIntelligence.motionCeiling(400,true,.25)==60);check(CaptureIntelligence.motionCeiling(40,true,.25)==40);check(CaptureIntelligence.motionCeiling(400,true,Double.NaN)==400);Arrays.fill(b,0xff888888);check(Double.isNaN(CaptureIntelligence.previewMotion(a,b)));
  int[] flat=new int[64*64];Arrays.fill(flat,128);check(SelfTestMetrics.flatResidual(flat,64,64)==0);
  Fusion.Options original=Fusion.Options.defaults().nativeYuvNight();Fusion.Options altered=original.withSharp(25);check(altered.nativeYuv&&altered.highPrecision&&altered.sharp==25&&altered.noise==original.noise);
  System.out.println("PASS: RC8 AF calibration, retained lock, ISP fallback/coordination, preview motion, flat residual and options invariants");
 }
}
