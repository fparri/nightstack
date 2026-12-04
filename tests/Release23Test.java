package it.nightstack.camera;
import java.io.*;import java.nio.file.*;import java.util.*;
public final class Release23Test {
 static void require(boolean x,String m){if(!x)throw new AssertionError(m);}
 public static void main(String[] args)throws Exception{
  require(ParetoPolicy.effectiveMode(Fusion.Mode.PORTRAIT,SmartCapturePolicy.analyze(null))==Fusion.Mode.DENOISE,"portrait mapping");
  require(Fusion.Mode.PORTRAIT.ordinal()==5,"legacy ordinals");
  Camera2Policy.Plan[] p=Camera2Policy.hdr(40_000_000,400,100_000,400_000_000,100,3200,true,1.5,1.5);require(p!=null&&p[1].ns<p[0].ns&&p[2].ns>p[0].ns,"HDR bracket");require(Camera2Policy.hdr(400_000_000,3200,100_000,400_000_000,100,3200,true,1.5,1.5)==null,"clamped HDR fallback");
  require(PortraitDevelop.mask(.5,.4,.5,.4,.2,.3)==0&&PortraitDevelop.mask(0,0,.5,.4,.2,.3)==1,"subject mask");int[] solid=new int[32*24];Arrays.fill(solid,0xff123456);require(Arrays.equals(solid,PortraitDevelop.blur(solid,32,24,4)),"constant blur");
  File file=File.createTempFile("portrait",".argb");try{int w=32,h=24;try(DataOutputStream out=new DataOutputStream(new FileOutputStream(file))){for(int i=0;i<w*h;i++)out.writeInt(i%2==0?0xff000000:0xffffffff);}byte[] old=Files.readAllBytes(file.toPath());int[] guide=PortraitDevelop.preview(file,w,h,w,h);PortraitDevelop.apply(file,w,h,guide,w,h,.5,.5,.2,.2,0,()->{});require(Arrays.equals(old,Files.readAllBytes(file.toPath())),"portrait zero identity");PortraitDevelop.apply(file,w,h,guide,w,h,.5,.5,.2,.2,65,()->{});byte[] now=Files.readAllBytes(file.toPath());int center=(h/2*w+w/2)*4;require(Arrays.equals(Arrays.copyOfRange(old,center,center+4),Arrays.copyOfRange(now,center,center+4)),"center preserved");require(!Arrays.equals(Arrays.copyOf(old,4),Arrays.copyOf(now,4)),"background blurred");}finally{file.delete();}
  int w=128,h=96,n=w*h;Random r=new Random(81);int[] base=new int[n];for(int i=0;i<n;i++)base[i]=(30+r.nextInt(90))<<16|(100+r.nextInt(45))<<8|(100+r.nextInt(45));YuvFusion f=new YuvFusion(base,w,h,70,true);for(int j=0;j<8;j++){int[] a=base.clone();byte[] conf=new byte[n];for(int i=0;i<n;i++){a[i]+=r.nextInt(9)-4;a[i]+=(r.nextInt(7)-3)<<16;if(i%31==j)a[i]=-1;conf[i]=(byte)(128+r.nextInt(128));}f.add(a,conf,.87,()->{});}int[] result=f.finish(Nv21Source.Range.FULL,new Fusion.Options(45,60,65,70,true,true,false).adaptiveSpatialNight(),45,100,0,null,()->{});System.out.println("PASS: portrait, HDR, YUV parity hash="+Arrays.hashCode(result)+", weight="+f.meanWeight(0,0,w,h));
 }
}
