import it.nightstack.camera.*;
import java.util.*;
public class Engine3Test {
    public static void main(String[] args){
        int w=800,h=640;int[] truth=new int[w*h],first=new int[w*h],second=new int[w*h];Random rnd=new Random(847);
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){int i=y*w+x,p=60+(int)(25*Math.sin(x*.09)+19*Math.cos(y*.08))+(x>400?45:0);truth[i]=rgb(p,p+25,p+50);first[i]=rgb(p+rnd.nextInt(15)-7,p+25+rnd.nextInt(15)-7,p+50+rnd.nextInt(15)-7);second[i]=rgb(p+rnd.nextInt(15)-7,p+25+rnd.nextInt(15)-7,p+50+rnd.nextInt(15)-7);}
        Fusion f=new Fusion(first,w,h,Fusion.Mode.DENOISE);if(!f.add(second))throw new AssertionError("large frame rejected");int[] a=f.finish();int[] b=f.finish((pixels,x,y,noise,sharp,check)->false);if(!Arrays.equals(a,b))throw new AssertionError("fallback altered CPU result");
        System.out.println("PASS: 512k-pixel fusion and develop fallback; hash="+Arrays.hashCode(a));
    }
    static int rgb(int r,int g,int b){return 0xff000000|r<<16|g<<8|b;}
}
