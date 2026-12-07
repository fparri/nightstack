package it.nightstack.camera;
import java.util.Arrays;
import java.util.Random;
/** Cache reuse and cancellation, and a synthetic texture/noise separation check. */
public final class ReleaseRC9Test {
 public static void main(String[] args){
  int w=128,h=128;int[] ref=new int[w*h];Random random=new Random(9);
  for(int y=0;y<h;y++)for(int x=0;x<w;x++){int v=x<w/2?120:120+((x/2)%2==0?30:-30);ref[y*w+x]=0xff000000|v*0x010101;}
  short[] cached=FineTileAlignment.referenceLuma(ref,w,h,()->{});FineTileAlignment.Sampler sampler=(x,y)->{int a=(int)x,b=(int)y;return a<0||b<0||a>=w||b>=h?-1:NoiseMap.luma(ref[b*w+a]);};
  FineTileAlignment a=new FineTileAlignment(ref,w,h,0,0,sampler,null,()->{}),b=new FineTileAlignment(ref,w,h,0,0,sampler,null,cached,()->{});
  if(!Arrays.equals(a.dx,b.dx)||!Arrays.equals(a.dy,b.dy)||!Arrays.equals(a.confidence,b.confidence))throw new AssertionError("cached registration parity");
  TemporalBands bands=new TemporalBands(ref,w,h,new NoiseMap(ref,w,h),new DirectionMap(ref,w,h));
  int[] out=new int[ref.length];byte[] neutral=new byte[ref.length];int[] tone=new int[256];for(int i=0;i<256;i++)tone[i]=i;
  for(int y=0;y<h;y++)for(int x=0;x<w;x++){int v=x<w/2?120:120+((x/2)%2==0?12:-12);neutral[y*w+x]=(byte)v;out[y*w+x]=0xff000000|v*0x010101;}
  for(int k=0;k<4;k++){int[] frame=ref.clone();for(int i=0;i<frame.length;i++){int v=(frame[i]&255)+random.nextInt(7)-3;frame[i]=v*0x010101;}bands.add(frame,null,()->{});}
  bands.apply(out,neutral,tone,()->{});long gain=0,flat=0;for(int y=8;y<h-8;y++)for(int x=8;x<w-8;x++){int i=y*w+x,d=Math.abs((out[i]&255)-120);if(x<w/2-8)flat+=d;else if(x>w/2+8)gain+=d-12;}
  if(flat!=0||gain<=0)throw new AssertionError("texture selectivity flat="+flat+" gain="+gain);
  try{FineTileAlignment.referenceLuma(ref,w,h,()->{throw new java.util.concurrent.CancellationException();});throw new AssertionError("cancellation ignored");}catch(java.util.concurrent.CancellationException expected){}
  int[] m1=new int[160*120],m2=new int[m1.length];Arrays.fill(m1,0x646464);Arrays.fill(m2,0x646464);
  for(int y=0;y<30;y++)for(int x=0;x<30;x++)m2[y*160+x]=0xa0a0a0;
  CaptureIntelligence.MotionReading mr=CaptureIntelligence.previewMotion(m1,m2,160,120);
  if(mr.global>=.18||mr.local<.35||CaptureIntelligence.motionCeiling(400,true,mr.global,mr.local)!=60)throw new AssertionError("localized motion");
  Arrays.fill(m2,0x777777);if(Double.isFinite(CaptureIntelligence.previewMotion(m1,m2,160,120).global))throw new AssertionError("exposure jump");
  Arrays.fill(m2,0x696969);mr=CaptureIntelligence.previewMotion(m1,m2,160,120);if(mr.global!=0||mr.local!=0||CaptureIntelligence.motionCeiling(400,true,mr.global,mr.local)!=400)throw new AssertionError("brightness offset");
  java.util.List<Double> weak=java.util.List.of(.4,.4,.4),mid=java.util.List.of(.72,.74,.71),strong=java.util.List.of(.9,.91,.92);
  if(DiskFusion.autoSrQuarter(strong,mid,mid)!=8||DiskFusion.autoSrQuarter(weak,mid,mid)!=6||DiskFusion.autoSrQuarter(weak,weak,mid)!=5||DiskFusion.autoSrQuarter(weak,weak,weak)!=0)throw new AssertionError("SR selection");
  DiskSuperResolution pilot=new DiskSuperResolution(ref,w,h);for(double[] shift:new double[][]{{.5,0},{0,.5},{.5,.5}}){int[] obs=new int[ref.length];for(int i=0;i<obs.length;i++)obs[i]=DiskSuperResolution.observation(ref[i]&255,shift[0],shift[1],127);pilot.add(obs);}
  for(int q:new int[]{5,6,8})if(pilot.preflight(q,()->{})<.60)throw new AssertionError("SR lattice support "+q);
  if(new DiskSuperResolution(ref,w,h).preflight(5,()->{})!=0)throw new AssertionError("SR diversity guard");
  System.out.println("PASS: RC9 tile reference cache parity, cancellation, coherent multiband synthetic detail without flat-region restoration, localized motion, exposure guards and per-scale SR coverage");
 }
}
