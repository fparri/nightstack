package it.nightstack.camera;
import java.util.*;
/** Independent invariants for the new HDR path; legacy pyramid hash remains in RC3. */
public final class ReleaseRC12BTest {
 static void req(boolean b,String m){if(!b)throw new AssertionError(m);}
 static int rgb(int x){return 0xff000000|x*0x010101;}
 public static void main(String[] args){
  for(double demand:new double[]{0,.5,1})for(int strength:new int[]{0,35,65,100}){
   double last=-1;for(int i=0;i<=4096;i++){double x=i/1024.;double y=Fusion.hdrTone(x,strength,demand);req(Double.isFinite(y)&&y>=last-1e-12&&y>=0&&y<=1,"monotone bounded");if(x<=.37)req(Math.abs(y-x)<1e-12,"midtone identity");if(strength==0)req(y==Math.min(1,x),"zero strength");last=y;}
   if(strength>0)req(Fusion.hdrTone(2,strength,demand)>Fusion.hdrTone(1.25,strength,demand),"highlight separation");
  }
  int w=128,h=128;int[] a=new int[w*h],b=new int[w*h];for(int i=0;i<a.length;i++){a[i]=rgb(90+i%70);b[i]=i%8==0?rgb(255):rgb(i%110+10);}
  Fusion f=new Fusion(a,w,h,Fusion.Mode.HDR),g=new Fusion(b,w,h,Fusion.Mode.HDR);req(f.hdrDemand()<.01&&g.hdrDemand()>.99,"scene demand");req(Fusion.hdrTone(.8,65,f.hdrDemand())>Fusion.hdrTone(.8,65,g.hdrDemand()),"adaptive shoulder");
  MultiscaleExposure m=new MultiscaleExposure(a,w,h,()->{});int[] dark=new int[a.length];for(int i=0;i<a.length;i++)dark[i]=rgb(ReleaseRC2Test.scale(a[i]&255,-1.5))&0xffffff;m.add(dark,-1.5,()->{});int[] old=a.clone(),now=a.clone();req(m.blend(old,65,()->{})&&m.blend(now,65,0,()->{}),"blend");long e1=0,e2=0;for(int i=0;i<a.length;i++){e1+=Math.abs((old[i]&255)-(a[i]&255));e2+=Math.abs((now[i]&255)-(a[i]&255));}req(e2<e1,"midtone protection");int[] zero=a.clone();req(!m.blend(zero,0,0,()->{})&&Arrays.equals(zero,a),"zero blend");
  System.out.println("PASS: RC12-B monotonic adaptive shoulder, highlight separation, scene demand, selective pyramid blend, zero intensity; legacy hash retained");
 }
}
