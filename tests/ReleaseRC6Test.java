package it.nightstack.camera;
import java.util.*;
/** Compare the optional tile interpolation cache against the uncached path. */
public final class ReleaseRC6Test {
 public static void main(String[] args){
  int w=513,h=387;Random rng=new Random(8236);int[] ref=new int[w*h];
  for(int i=0;i<ref.length;i++){int v=30+(i*19+i/w*31)%190;ref[i]=0xff000000|v*0x010101;}
  int[][] frames=new int[5][ref.length];byte[][] conf=new byte[5][ref.length];
  for(int j=0;j<frames.length;j++)for(int i=0;i<ref.length;i++){int v=(ref[i]&255)+rng.nextInt(35)-17;v=Math.max(0,Math.min(255,v));frames[j][i]=rng.nextInt(70)==0?-1:v<<16|Math.max(0,v-5)<<8|Math.min(255,v+3);conf[j][i]=(byte)(rng.nextInt(6)==0?rng.nextInt(256):255);}
  for(Fusion.Mode mode:new Fusion.Mode[]{Fusion.Mode.DETAIL,Fusion.Mode.DENOISE,Fusion.Mode.NIGHT,Fusion.Mode.HDR}){
   System.setProperty("nightstack.noAccumulatorCache","true");Fusion a=new Fusion(ref,w,h,mode,Fusion.Options.defaults());for(int j=0;j<frames.length;j++)a.addRegistered(frames[j],0,conf[j]);
   System.setProperty("nightstack.noAccumulatorCache","false");Fusion b=new Fusion(ref,w,h,mode,Fusion.Options.defaults());for(int j=0;j<frames.length;j++)b.addRegistered(frames[j],0,conf[j]);
   if(mode!=Fusion.Mode.HDR&&!b.accumulatorCacheUsed())throw new AssertionError("cache not exercised "+mode);
   if(!Arrays.equals(a.finish(false),b.finish(false))||a.meanWeight(0,0,w,h)!=b.meanWeight(0,0,w,h))throw new AssertionError("cache parity "+mode);
  }
  System.clearProperty("nightstack.noAccumulatorCache");System.out.println("PASS: RC6 tile accumulator cache parity, invalid samples, confidence and temporal outliers");
 }
}
