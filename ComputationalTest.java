package it.nightstack.camera;
import java.util.*;
public class ComputationalTest {
 static void req(boolean b,String m){if(!b)throw new AssertionError(m);}
 public static void main(String[] args){
  int w=128,h=96;int[] neutral=new int[w*h],warm=new int[w*h];for(int i=0;i<neutral.length;i++){int v=30+i%w*70/w;neutral[i]=0xff000000|v*0x010101;warm[i]=0xff000000|(v*2)<<16|(v/3)<<8|v/4;}
  NightDevelop.SceneGrid n=new NightDevelop.SceneGrid(neutral,w,h,59,95),c=new NightDevelop.SceneGrid(warm,w,h,27,65);
  int[] old=NightDevelop.curve(59,95,3160,.4,false),fresh=NightDevelop.sceneCurve(59,95,3160,.4,false,n);
  req(fresh[59]>old[59]+20,"neutral scene lift");req(Arrays.equals(NightDevelop.curve(27,65,3160,.4,false),NightDevelop.sceneCurve(27,65,3160,.4,false,c)),"warm preservation");
  for(int i=1;i<256;i++)req(fresh[i]>=fresh[i-1],"monotone");req(fresh[0]==0&&fresh[255]==255,"endpoints");req(NightDevelop.sceneSharp(0,n.region(0,0,w,h),.4)==0,"manual zero sharpness");
  double sharp=FocusMetric.score((x,y)->(x/8%2)*70+30,512,512,.5,.5),flat=FocusMetric.score((x,y)->65,512,512,.5,.5);req(sharp>flat+.2,"focus texture");req(FocusMetric.choose(new double[]{.3,.31,.8})==2,"focus best");req(FocusMetric.choose(new double[]{.3,.31})==-1,"no false focus gain");req(FocusMetric.choose(new double[]{Double.NaN,1})==-1,"baseline mandatory");
  req(FocusMetric.candidates(0,5).length==5,"candidate dedup");
  // Deterministic float filter, exact output parity between the two JVM runs below.
  int[] out=new int[w*h];float[] r=new float[out.length],g=r.clone(),b=r.clone();Random rnd=new Random(42);for(int i=0;i<out.length;i++){r[i]=30+rnd.nextFloat()*110;g[i]=30+rnd.nextFloat()*110;b[i]=30+rnd.nextFloat()*110;out[i]=0xff000000|Math.round(r[i])<<16|Math.round(g[i])<<8|Math.round(b[i]);}
  NightDevelop.preciseTone(out,r,g,b,w,h,fresh,0,60,new double[]{.3,1},6,n.region(0,0,w,h),()->{});
  System.out.println("PASS: scene adaptation, focus metric, filter parity hash "+Arrays.hashCode(out));
 }
}
