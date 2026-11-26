import it.nightstack.camera.*;
import java.util.*;
public class NativeParityTest {
 public static void main(String[] args){int w=384,h=368;int[] ref=new int[w*h];Random r=new Random(18);for(int y=0;y<h;y++)for(int x=0;x<w;x++){int v=30+(x*7+y*13+x*y/15)%190;ref[y*w+x]=0xff000000|v*0x010101;}long hash=0;long start=System.nanoTime();for(int k=0;k<12;k++){final int shift=k%5-2;FineTileAlignment f=new FineTileAlignment(ref,w,h,16,32,(x,y)->{int a=(int)x+shift,b=(int)y+1;if(a<0||a>=w||b>=h)return -1;return ref[b*w+a]&255;},()->{});for(int y=32;y<h;y+=7)for(int x=16;x<w;x+=5){hash=31*hash+Float.floatToIntBits(f.x(x,y));hash=31*hash+Float.floatToIntBits(f.y(x,y));hash=31*hash+Float.floatToIntBits(f.confidence(x,y));}}if(args.length>0&&!NativeRegistration.available())throw new AssertionError("native not loaded");System.out.println(hash);System.err.printf(Locale.ROOT,"%s %.3f s%n",NativeRegistration.backend(),(System.nanoTime()-start)/1e9);}
}
