package it.nightstack.camera;
import java.io.*;
import java.nio.file.*;
import java.util.*;
public final class YuvFusionTest {
 static void require(boolean b,String m){if(!b)throw new AssertionError(m);}
 static int yuv(int y,int u,int v){return y<<16|u<<8|v;}
 public static void main(String[] args)throws Exception{
  int w=128,h=96,n=w*h;int[] ref=new int[n],alt=new int[n];Random r=new Random(42);
  for(int j=0;j<h;j++)for(int i=0;i<w;i++){int k=j*w+i,y=i<w/2?38:80;ref[k]=yuv(y+r.nextInt(9)-4,120,139);alt[k]=yuv(y+r.nextInt(9)-4,120,139);if(i>20&&i<36&&j>20&&j<36)alt[k]=yuv(170,170,70);}
  YuvFusion f=new YuvFusion(ref,w,h,70);f.add(alt,null,1,()->{});
  require(f.meanWeight(21,21,14,14)<1.02,"local ghost rejection");require(f.meanWeight(40,20,16,16)>1.65,"static region support");
  int[] flat=new int[n];Arrays.fill(flat,yuv(40,128,128));YuvFusion many=new YuvFusion(flat,w,h,70);for(int i=0;i<31;i++)many.add(flat,null,1,()->{});require(Math.abs(many.meanWeight(0,0,w,h)-32)<1e-5,"no byte saturation");
  YuvFusion weak=new YuvFusion(flat,w,h,70);weak.add(flat,null,.25,()->{});require(Math.abs(weak.meanWeight(0,0,w,h)-1.25)<1e-5,"gyro weight");
  byte[] raw=new byte[n*3/2];for(int j=0;j<h;j++)for(int i=0;i<w;i++)raw[j*w+i]=(byte)(20+i/4+j/8);for(int k=n;k<raw.length;k+=2){raw[k]=(byte)137;raw[k+1]=(byte)118;}
  Path dir=Files.createTempDirectory("yuv-fusion-test");try{File src=dir.resolve("frame.nv21").toFile();Files.write(src.toPath(),raw);for(int rot:new int[]{0,90,180,270}){Nv21Source mem=new Nv21Source(raw,w,h,rot),disk=new Nv21Source(src,w,h,rot);require(Arrays.equals(mem.readYuv(3,5,21,29),disk.readYuv(3,5,21,29)),"rotated region parity "+rot);int p=mem.readYuv(0,0,1,1)[0];require((p>>8&255)==118&&(p&255)==137,"VU packing");}
   Nv21Source a=new Nv21Source(src,w,h,0);File raster=dir.resolve("result.argb").toFile();Fusion.Options opt=new Fusion.Options(0,0,0,70,false,true,false,false).nativeYuvNight();DiskFusion.Result result=DiskFusion.run(List.of(a,a,a),List.of(0.,0.,0.),Fusion.Mode.NIGHT,opt,128,raster,()->false,x->{});require(result.accepted==3&&result.width==w&&result.height==h&&raster.length()==4L*n,"tiled YUV result");require(result.meanWeight>2.8,"identical support");
   File spatial=dir.resolve("spatial.argb").toFile();Fusion.Options ao=new Fusion.Options(0,60,0,70,false,true,false,false).adaptiveSpatialNight();DiskFusion.Result ar=DiskFusion.run(List.of(a,a,a),List.of(0.,0.,0.),Fusion.Mode.NIGHT,ao,128,spatial,()->false,x->{});require(ar.accepted==3&&spatial.length()==4L*n,"adaptive spatial tiled result");
   Fusion.Options off=new Fusion.Options(0,0,0,70,false,true,false,false).adaptiveSpatialNight();File offFile=dir.resolve("spatial-off.argb").toFile();DiskFusion.run(List.of(a,a,a),List.of(0.,0.,0.),Fusion.Mode.NIGHT,off,128,offFile,()->false,x->{});require(Files.mismatch(raster.toPath(),offFile.toPath())==-1,"adaptive zero strength matches old YUV");
   File extended=dir.resolve("extended.argb").toFile();DiskFusion.Result ext=DiskFusion.run(Collections.nCopies(24,a),Collections.nCopies(24,0.),Fusion.Mode.NIGHT,opt,128,extended,()->false,x->{});require(ext.accepted==24,"registration must accept all 24 identical frames");require(ext.meanWeight>22,"24-frame fusion weight");System.out.println("PASS: 24-frame end-to-end regional YUV, accepted="+ext.accepted+", weight="+ext.meanWeight);
   System.out.println("PASS: direct YUV local motion, static support, VU/rotation/file regions, 32-frame accumulator, gyro weights and tiled fusion");
  }finally{try(var files=Files.list(dir)){for(Path p:files.toList())Files.deleteIfExists(p);}Files.delete(dir);}
  GyroWindow gyro=new GyroWindow();long start=1_000_000_000L;for(int i=0;i<=40;i++)gyro.add(start+i*10_000_000L,1f);GyroWindow.Result g=gyro.integrate(start+5_000_000L,390_000_000L);require(g.coverage>.999&&Math.abs(g.degrees-Math.toDegrees(.39))<1e-7&&g.reliability()==.25,"covered integration");require(gyro.integrate(start-1_000_000_000L,1_100_000_000L).reliability()==1,"insufficient coverage neutral");gyro.clear();gyro.add(start,1);gyro.add(start+400_000_000,1);require(gyro.integrate(start,400_000_000).coverage==0,"missing samples not interpolated");System.out.println("PASS: gyro exposure clipping, integration, coverage guard, gap rejection");
 }
}
