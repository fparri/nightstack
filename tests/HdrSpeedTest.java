package it.nightstack.camera;
import java.util.*;
/** Controlled desktop microbenchmark; not Android capture time. */
public class HdrSpeedTest {
 public static void main(String[] args){if(!NativeRegistration.available())throw new AssertionError("JNI required");int w=512,h=512,n=w*h;int[] ref=new int[n];int[][] frames=new int[5][n];byte[] confidence=new byte[n];double[] ev={-1.5,1.5,0,-1.5,1.5};Random rng=new Random(8);for(int i=0;i<n;i++){int v=(i/w+i%w)%220+10;ref[i]=0xff000000|v*0x10101;confidence[i]=(byte)(200+rng.nextInt(56));for(int j=0;j<5;j++){int t=ReleaseRC2Test.scale(v,ev[j]);frames[j][i]=i%43==0?-1:t*0x10101;}}
 double[][] elapsed=new double[2][5];int[] expected=null;double weight=-1;for(int run=0;run<6;run++)for(int k=0;k<2;k++){int mode=(run+k)%2;System.setProperty("nightstack.javaHdr",mode==0?"true":"false");Fusion f=new Fusion(ref,w,h,Fusion.Mode.HDR,new Fusion.Options(0,0,65,70,true,true,false));long start=System.nanoTime();for(int j=0;j<5;j++)if(!f.addRegistered(frames[j],ev[j],confidence))throw new AssertionError("frame rejected");double sec=(System.nanoTime()-start)/1e9;if(run>0)elapsed[mode][run-1]=sec;int[] out=f.finish();double mw=f.meanWeight(0,0,w,h);if(expected==null){expected=out;weight=mw;}else if(!Arrays.equals(out,expected)||weight!=mw)throw new AssertionError("different HDR output");}
 for(double[] a:elapsed)Arrays.sort(a);System.out.printf(Locale.ROOT,"HDR synthetic 512x512 x 6, 5 measured repetitions per path, Java median %.6f s, native median %.6f s, speedup %.2fx, exact output and weight%n",elapsed[0][2],elapsed[1][2],elapsed[0][2]/elapsed[1][2]);
 }
}
