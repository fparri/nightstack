package it.nightstack.camera;
import java.util.*;
public final class ReleaseRC2Test {
 static void req(boolean v,String m){if(!v)throw new AssertionError(m);}
 public static void main(String[] args){
  int[] fit=PreviewGeometry.fit(960,720,674,964,270,0,true);req(fit[0]==674&&fit[1]==899,"portrait fit 4:3");
  fit=PreviewGeometry.fit(1280,720,674,964,90,0,false);req(fit[0]==542&&fit[1]==964,"portrait fit 16:9");
  float[] crop=PreviewGeometry.crop(.3f,.6f,4128,3096,1280,720),back=PreviewGeometry.fromCrop(crop[0],crop[1],4128,3096,1280,720);req(Math.abs(back[0]-.3)<.0001&&Math.abs(back[1]-.6)<.0001,"crop inverse");
  int[] scene=new int[160*120];Arrays.fill(scene,0xffa0a0a0);var bright=SmartCapturePolicy.analyze(scene,160,120);
  req(ParetoPolicy.fastAuto(bright,Fusion.Mode.NATURAL,Fusion.Mode.DENOISE,ParetoPolicy.BALANCED,true),"fast auto");
  req(!ParetoPolicy.fastAuto(bright,Fusion.Mode.NATURAL,Fusion.Mode.DENOISE,ParetoPolicy.MANUAL,true),"manual bypass");
  Arrays.fill(scene,0,scene.length/16,0xffffffff);req(ParetoPolicy.effectiveMode(Fusion.Mode.NATURAL,SmartCapturePolicy.analyze(scene))==Fusion.Mode.HDR,"localized clipping");
  double sharp=FocusMetric.score((x,y)->(x/18%2)*50+30,512,512,.5,.5),noisy=FocusMetric.score((x,y)->30+Math.floorMod(x*101+y*97+x*y*23,31)-15,512,512,.5,.5);req(sharp>noisy*2,"focus structure vs noise "+sharp+" / "+noisy);
  int w=193,h=137,n=w*h;int[] r=new int[n];Random rnd=new Random(91);for(int i=0;i<n;i++){int v=rnd.nextInt(256);r[i]=0xff000000|v<<16|Math.min(255,v+14)<<8|Math.max(0,v-20);}
  Fusion f=new Fusion(r,w,h,Fusion.Mode.HDR,new Fusion.Options(0,0,65,70,true,true,false));
  for(double ev:new double[]{-1.5,1.5,0,-1.5,1.5}){int[] p=new int[n];byte[] confidence=new byte[n];for(int i=0;i<n;i++){int q=r[i],a=scale(q>>16&255,ev),b=scale(q>>8&255,ev),c=scale(q&255,ev);p[i]=i%29==0?-1:a<<16|b<<8|c;confidence[i]=(byte)(150+rnd.nextInt(106));}req(f.addRegistered(p,ev,confidence),"HDR add");}
  int[] stages={0};int hash=Arrays.hashCode(f.finish(null,(stage,pixels,ww,hh)->stages[0]|=1<<stage));req(stages[0]==2,"no duplicate denoise stage");req(f.accepted()==6&&f.bracketed()==4,"HDR count");
  System.out.printf(Locale.ROOT,"PASS: RC2 preview geometry, fast auto, HDR detection, focus discrimination; HDR hash=%d weight=%.12f%n",hash,f.meanWeight(0,0,w,h));
 }
 static int scale(int v,double ev){double s=v/255.,l=s<=.04045?s/12.92:Math.pow((s+.055)/1.055,2.4);l=Math.min(1,l*Math.pow(2,ev));return (int)Math.round(255*(l<=.0031308?12.92*l:1.055*Math.pow(l,1/2.4)-.055));}
}
