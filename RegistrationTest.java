import it.nightstack.camera.*;
import java.io.*;
import java.util.*;
import javax.imageio.ImageIO;
public class RegistrationTest {
 static void require(boolean b,String m){if(!b)throw new AssertionError(m);}
 public static void main(String[] args)throws Exception{
  int[] a=new int[64];for(int y=0;y<8;y++)for(int x=0;x<8;x++){int v=x*20+y*3;a[y*8+x]=0xff000000|v*0x010101;}
  require(CubicSample.sample(a,8,8,4,5)==(a[44]&0xffffff),"integer interpolation");require(CubicSample.sample(a,8,8,-.1,2)==-1,"invalid sample");int p=CubicSample.sample(a,8,8,3.5,3.5)&255;require(Math.abs(p-80)<=1,"linear ramp: "+p);
  int[] constant=new int[64];Arrays.fill(constant,0xffd2aa77);require(CubicSample.sample(constant,8,8,2.17,4.82)==0xd2aa77,"constant interpolation");
  int w=320,h=240;DiskFusionTest.Procedural source=new DiskFusionTest.Procedural(w,h,2,1);File file=File.createTempFile("ns-raster",".argb");try(DecodedRasterSource raw=new DecodedRasterSource(source,file,16000,()->false)){require(Arrays.equals(source.read(37,41,91,89),raw.read(37,41,91,89)),"decoded cache pixel equality");require(Arrays.equals(source.preview(100,80),raw.preview(100,80)),"preview equality");}require(!file.exists(),"decoded cache cleanup");
  int[] ref=source.read(0,0,w,h),frame=source.read(0,0,w,h);for(int i=0;i<frame.length;i++)frame[i]&=0xffffff;byte[] conf=new byte[w*h];Fusion f=new Fusion(ref,w,h,Fusion.Mode.NATURAL);require(!f.addRegistered(frame,0,conf),"zero-confidence rejected");Arrays.fill(conf,(byte)255);require(f.addRegistered(frame,0,conf),"full-confidence accepted");
  File rgb=File.createTempFile("ns-q",".argb");try{try(DataOutputStream out=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(rgb)))){for(int v:ref)out.writeInt(v);}ByteArrayOutputStream png=new ByteArrayOutputStream();StreamingPng.encode(rgb,w,h,png,()->{});java.awt.image.BufferedImage lossless=ImageIO.read(new ByteArrayInputStream(png.toByteArray()));require(Arrays.equals(ref,lossless.getRGB(0,0,w,h,null,0,w)),"lossless PNG RGB round-trip");int size=0;for(int q:new int[]{90,96,99}){ByteArrayOutputStream out=new ByteArrayOutputStream();StreamingJpeg.encode(rgb,w,h,out,q,()->{});require(ImageIO.read(new ByteArrayInputStream(out.toByteArray())).getWidth()==w,"quality JPEG decode");require(out.size()>=size,"quality size monotonic on test image");size=out.size();}}finally{rgb.delete();}
  System.out.println("PASS: bicubic invariants, confidence weighting, raw cache exactness/cleanup, JPEG quality levels, lossless PNG");
 }
}
