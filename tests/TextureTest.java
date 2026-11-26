import it.nightstack.camera.*;
import java.util.*;
import java.io.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.util.zip.*;
public class TextureTest {
 static void check(boolean v,String m){if(!v)throw new AssertionError(m);}
 static int rgb(int a,int b,int c){return 0xff000000|clip(a)<<16|clip(b)<<8|clip(c);}static int clip(int x){return Math.max(0,Math.min(255,x));}
 static double mse(int[] p,int[] q,int w,int h,int l,int r){double s=0;int n=0;for(int y=8;y<h-8;y++)for(int x=l;x<r;x++)for(int k=0;k<24;k+=8){double d=((p[y*w+x]>>k)&255)-((q[y*w+x]>>k)&255);s+=d*d;n++;}return s/n;}
 static double retention(int[] p,int[] q,int w,int h){double a=0,b=0;for(int y=8;y<h-8;y++)for(int x=160;x<310;x++){int i=y*w+x;double t=luma(q[i])-luma(q[i-1]),u=luma(p[i])-luma(p[i-1]);a+=t*u;b+=t*t;}return a/b;}
 static int luma(int p){return (77*((p>>16)&255)+150*((p>>8)&255)+29*(p&255))>>8;}
 public static void main(String[] args)throws Exception{
  int w=320,h=240;int[] truth=new int[w*h],noisy=new int[w*h];Random r=new Random(3);for(int y=0;y<h;y++)for(int x=0;x<w;x++){int z=x<150?65:65+(int)(22*Math.sin(x*.65)*Math.cos(y*.38))+((x/9)%2)*18;truth[y*w+x]=rgb(z+25,z,z-12);int a=(int)Math.round(r.nextGaussian()*7);noisy[y*w+x]=rgb(z+25+a+(int)(r.nextGaussian()*4),z+a,z-12+a+(int)(r.nextGaussian()*4));}
  int[] old=noisy.clone(),fresh=noisy.clone();AdaptiveDevelop.denoise(old,w,h,65,()->{});TextureDevelop.denoise(fresh,w,h,65,()->{});double before=mse(noisy,truth,w,h,10,140),after=mse(fresh,truth,w,h,10,140),oldTex=mse(old,truth,w,h,160,310),newTex=mse(fresh,truth,w,h,160,310);check(after<before*.85,"flat noise reduction");double oldAmp=retention(old,truth,w,h),newAmp=retention(fresh,truth,w,h);System.out.printf(Locale.US,"Texture amplitude old %.3f / new %.3f%n",oldAmp,newAmp);check(Math.abs(1-newAmp)<Math.abs(1-oldAmp),"texture amplitude retention");check(newTex<mse(noisy,truth,w,h,160,310),"texture MSE vs noisy input");System.out.printf(Locale.US,"PASS: flat MSE %.2f -> %.2f; textured region old %.2f / new %.2f%n",before,after,oldTex,newTex);
  int[] zero=noisy.clone();TextureDevelop.denoise(zero,w,h,0,()->{});TextureDevelop.sharpen(zero,w,h,0,()->{});check(Arrays.equals(zero,noisy),"zero strength identity");
  FineTileAlignment fa=new FineTileAlignment(truth,w,h,0,0,(x,y)->{int a=(int)Math.round(x-2),b=(int)Math.round(y);return a<0||a>=w||b<0||b>=h?-1:luma(truth[b*w+a]);},()->{});check(fa.x(224,128)>0.5&&Math.abs(fa.x(64,128))<.1,"fine alignment: "+fa.x(224,128));System.out.println("PASS: texture-gated residual alignment");
  File dir=java.nio.file.Files.createTempDirectory("ns08").toFile(),raw=new File(dir,"result.argb");try(BenchmarkStages stages=new BenchmarkStages(dir)){
   DiskFusionTest.Procedural a=new DiskFusionTest.Procedural(385,321,0,1),b=new DiskFusionTest.Procedural(385,321,0,2);DiskFusion.Result result=DiskFusion.run(Arrays.asList(a,b),Arrays.asList(0.,0.),Fusion.Mode.NIGHT,new Fusion.Options(45,60,65,70,false,true,false),128,raw,()->false,p->{},stages);check(result.acceptedIndices.length==result.accepted&&result.meanWeight>=1&&result.meanWeight<=result.accepted+.01,"diagnostic weights");
   ByteArrayOutputStream out=new ByteArrayOutputStream();try(ZipOutputStream zip=new ZipOutputStream(out)){stages.export(zip,()->{});}int count=0;try(ZipInputStream zip=new ZipInputStream(new ByteArrayInputStream(out.toByteArray()))){for(ZipEntry e;(e=zip.getNextEntry())!=null;){BufferedImage im=ImageIO.read(new ByteArrayInputStream(zip.readAllBytes()));check(im!=null&&im.getWidth()==385&&im.getHeight()==321,"stage dimensions");count++;}}check(count==3,"3 NIGHT stages");System.out.printf(Locale.US,"PASS: all 3 tiled stage JPEGs, mean frame weight %.2f%n",result.meanWeight);
  }finally{for(File f:dir.listFiles())f.delete();dir.delete();}
 }
}
