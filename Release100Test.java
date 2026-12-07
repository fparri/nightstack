package it.nightstack.camera;
import java.util.*;
public final class Release100Test {
 static void require(boolean v,String m){if(!v)throw new AssertionError(m);}
 public static void main(String[] args){
  int w=128,h=96;int[] g=new int[w*h];
  for(int y=0;y<h;y++)for(int x=0;x<w;x++)g[y*w+x]=x>=44&&x<84&&y>=18&&y<80?0xffdc3030:0xff2050b0;
  float[] m=PortraitDevelop.matte(g,w,h,.5,.5,.22,.38,()->{});
  require(m[48*w+64]==0&&m[0]==1,"matte seeds");
  int[] b=PortraitDevelop.aperture(g,m,w,h,10,()->{});
  require((b[48*w+90]>>16&255)<100,"foreground bleed suppressed");
  float[] exact=new float[g.length];for(int i=0;i<exact.length;i++)exact[i]=g[i]==0xff2050b0?1:0;
  int[] bb=PortraitDevelop.aperture(g,exact,w,h,10,()->{});
  require(bb[48*w+84]==0xff2050b0,"normalized aperture no foreground contamination");
  int[] flat=new int[w*h];Arrays.fill(flat,0xff556677);
  require(Arrays.equals(flat,PortraitDevelop.blur(flat,w,h,18)),"uniform color");
  int[] scene=new int[160*120];Arrays.fill(scene,0xff909090);
  SmartCapturePolicy.Scene s=SmartCapturePolicy.analyze(scene,160,120);
  require(Double.isFinite(s.snrProxy)&&s.snrProxy>16,"SNR proxy");
  require(SmartCapturePolicy.plannedFrames(s,12,Fusion.Mode.NATURAL,Fusion.Mode.DENOISE,false,true,true)==3,"daylight burst");
  require(SmartCapturePolicy.plannedFrames(s,12,Fusion.Mode.PORTRAIT,Fusion.Mode.DENOISE,false,false,true)==3,"portrait burst");
  require(SmartCapturePolicy.plannedFrames(s,12,Fusion.Mode.PORTRAIT,Fusion.Mode.DENOISE,false,false,false)==12,"manual untouched");
  require(Camera2Policy.night(60_000_000L,3200,10,0,false,400,0,100000,400000000,100,3200).ns<=100000000,"motion cap explicit");
  require(Camera2Policy.completeBracket(new double[]{0,-1.5,1.5})&&!Camera2Policy.completeBracket(new double[]{0,0,1.5}),"HDR completeness");
  for(int i=0;i<scene.length;i++)scene[i]=i%3==0?0xff101010:i%3==1?0xfffcfcfc:0xff707070;
  require(ParetoPolicy.effectiveMode(Fusion.Mode.NATURAL,SmartCapturePolicy.analyze(scene))==Fusion.Mode.HDR,"auto HDR");
  System.out.println("PASS: edge matte, normalized circular aperture, adaptive preview policy, motion cap, HDR integrity");
 }
}
