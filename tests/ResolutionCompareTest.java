import it.nightstack.camera.*;
public class ResolutionCompareTest {
    private static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    private static void near(double a,double b){check(Math.abs(a-b)<1e-5,"geometry mismatch: "+a+" / "+b);}
    public static void main(String[] args){
        int[][] sizes={{4000,3000},{3264,2448},{2560,1920},{1920,1080},{640,480}};
        check(ResolutionPolicy.automatic(sizes,6000000)==2,"automatic must prefer a native size within budget");
        check(ResolutionPolicy.automatic(sizes,100000)==4,"fallback chooses smallest native size");
        check(!ResolutionPolicy.fits(4000,3000,11999999),"explicit resolution must not silently shrink");
        check(ResolutionPolicy.fits(4000,3000,12000000),"exact fit");
        check(ResolutionPolicy.pixels(100000,100000)==10000000000L,"overflow");
        int[] inverse={0,1,2,3,4,5,8,7,6};
        for(int o=1;o<=8;o++){double[] p=CompareGeometry.toRaw(o,.21,.73);double[] q=CompareGeometry.toRaw(inverse[o],p[0],p[1]);near(q[0],.21);near(q[1],.73);double[] b=CompareGeometry.rawBounds(o,.1,.2,.5,.8);check(b[0]>=0&&b[1]>=0&&b[2]<=1&&b[3]<=1,"raw region out of range");near(b[2]-b[0],CompareGeometry.swapped(o)?.6:.4);near(b[3]-b[1],CompareGeometry.swapped(o)?.4:.6);}
        near(CompareGeometry.clampOffset(100,1200,400),0);near(CompareGeometry.clampOffset(-1000,1200,400),-800);near(CompareGeometry.clampOffset(0,300,400),50);
        float offset=-120,focus=180,ratio=2;float next=CompareGeometry.zoomOffset(offset,focus,ratio);near((focus-next)/ratio,focus-offset);
        System.out.println("PASS: native resolution policy, 8 EXIF orientations, region geometry, pan bounds, anchored zoom");
    }
}
