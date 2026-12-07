import it.nightstack.camera.*;
import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
/** Full tiled geometry parity, including local grids at native resolution. */
public class WarpParityTest {
 public static void main(String[] args)throws Exception{
  int w=1800,h=1350;File raster=File.createTempFile("warp-parity",".argb");try{
   var a=new DiskFusionTest.Procedural(w,h,0,0);var b=new DiskFusionTest.Procedural(w,h,3,1);var c=new DiskFusionTest.Procedural(w,h,-2,2);
   var opts=new Fusion.Options(0,0,65,70,false,true,false);
   var result=DiskFusion.run(Arrays.asList(a,b,c),Arrays.asList(0.,0.,0.),Fusion.Mode.NATURAL,opts,256,raster,()->false,x->{});
   if(result.accepted<2)throw new AssertionError("No warp");if(args.length>0&&(!NativeRegistration.available()||result.timing.nativeWarpTiles==0))throw new AssertionError("No native warp");
   byte[] hash=MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(raster.toPath()));System.out.println(HexFormat.of().formatHex(hash));
   System.err.printf(Locale.ROOT,"%s: %d accepted, %d native warps, %.3f s alignment%n",NativeRegistration.backend(),result.accepted,result.timing.nativeWarpTiles,result.timing.alignment/1e9);
  }finally{raster.delete();}
 }
}
