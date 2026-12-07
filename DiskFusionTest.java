import it.nightstack.camera.*;
import java.io.*;
import java.util.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.util.concurrent.CancellationException;

public class DiskFusionTest {
 static void require(boolean b,String msg){if(!b)throw new AssertionError(msg);}
 static class Procedural implements DiskFusion.Source {
  final int w,h,shift,noise;int largest;
  Procedural(int w,int h,int shift,int noise){this.w=w;this.h=h;this.shift=shift;this.noise=noise;}
  public int width(){return w;}public int height(){return h;}
  int pixel(int x,int y){x+=shift;int v=30+Math.floorMod(x/12*19+y/9*11,170),n=noise==0?0:Math.floorMod(x*17+y*31+noise*13,17)-8;return 0xff000000|Math.max(0,Math.min(255,v+n))<<16|Math.max(0,Math.min(255,v/2+50+n))<<8|Math.max(0,Math.min(255,200-v/2+n));}
  public int[] read(int x,int y,int ww,int hh){require(x>=0&&y>=0&&x+ww<=w&&y+hh<=h,"region bounds");largest=Math.max(largest,ww*hh);int[] out=new int[ww*hh];for(int j=0;j<hh;j++)for(int i=0;i<ww;i++)out[j*ww+i]=pixel(x+i,y+j);return out;}
  public int[] preview(int ww,int hh){int[] out=new int[ww*hh];for(int j=0;j<hh;j++)for(int i=0;i<ww;i++)out[j*ww+i]=pixel((int)((i+.5)*w/ww),(int)((j+.5)*h/hh));return out;}
 }
 public static void main(String[] args)throws Exception{
  long m=CachePolicy.MIB;require(CachePolicy.fits(4000,3000,12,192*m,30*m,2*1024*m,1024*m),"12 MP should fit cache");require(!CachePolicy.fits(4000,3000,12,192*m,30*m,100*m,1024*m),"disk cap");require(CachePolicy.tile(40*m,20*m)==0,"heap floor");
  File raw=File.createTempFile("ns-tile",".argb"),jpg=File.createTempFile("ns-tile",".jpg");try{
   int w=513,h=387;Procedural a=new Procedural(w,h,0,0),b=new Procedural(w,h,2,1),c=new Procedural(w,h,-2,2);Fusion.Options o=new Fusion.Options(0,0,65,70,false,true,false);
   DiskFusion.Result r=DiskFusion.run(Arrays.asList(a,b,c),Arrays.asList(0.,0.,0.),Fusion.Mode.NATURAL,o,128,raw,()->false,p->{});require(r.width==w&&r.height==h&&r.accepted>=2,"result and accepted");require(raw.length()==4L*w*h,"raster length");require(a.largest<w*h&&b.largest<w*h,"regional source");
   try(OutputStream out=new FileOutputStream(jpg)){StreamingJpeg.encode(raw,w,h,out,()->{});}BufferedImage image=ImageIO.read(jpg);require(image!=null&&image.getWidth()==w&&image.getHeight()==h,"valid odd-dimension JPEG");double mse=0;try(RandomAccessFile f=new RandomAccessFile(raw,"r")){for(int y=0;y<h;y++)for(int x=0;x<w;x++){int p=f.readInt(),q=image.getRGB(x,y);for(int s=0;s<24;s+=8){int d=((p>>s)&255)-((q>>s)&255);mse+=d*d;}}}mse/=3.0*w*h;require(mse<25,"JPEG fidelity: "+mse);System.out.printf(Locale.US,"PASS: tiled fusion %dx%d, %d frames, JPEG decoded, MSE %.3f%n",w,h,r.accepted,mse);
   // HDR with deliberately different exposures and coherent global tone.
   Procedural dark=new Procedural(w,h,0,0){@Override int pixel(int x,int y){int p=super.pixel(x,y);return 0xff000000|(((p>>16)&255)*3/4)<<16|(((p>>8)&255)*3/4)<<8|(p&255)*3/4;}};
   DiskFusion.Result hdr=DiskFusion.run(Arrays.asList(a,dark),Arrays.asList(0.,-1.),Fusion.Mode.HDR,o,128,raw,()->false,z->{});require(hdr.bracketed>0,"HDR bracket recognized");System.out.println("PASS: tiled HDR recognizes exposure variation and writes full raster");
   try{DiskFusion.run(Arrays.asList(a,b),Arrays.asList(0.,0.),Fusion.Mode.NATURAL,o,128,raw,()->true,p->{});throw new AssertionError("cancellation");}catch(CancellationException expected){}System.out.println("PASS: cache budget and cancellation");
   if(args.length>0&&(args[0].equals("large")||args[0].equals("night-large"))){w=4000;h=3000;Procedural p=new Procedural(w,h,0,0),q=new Procedural(w,h,0,1);long t=System.nanoTime();List<DiskFusion.Source> burst=new ArrayList<>();List<Double> exposure=new ArrayList<>();burst.add(p);exposure.add(0.);for(int i=1;i<8;i++){burst.add(new Procedural(w,h,0,i));exposure.add(0.);}r=DiskFusion.run(burst,exposure,args[0].equals("night-large")?Fusion.Mode.NIGHT:Fusion.Mode.NATURAL,args[0].equals("night-large")?new Fusion.Options(45,60,65,70,false,true,false):o,256,raw,()->false,z->{});require(r.accepted==8,"large accepted: "+r.accepted);try(OutputStream out=new FileOutputStream(jpg)){StreamingJpeg.encode(raw,w,h,out,()->{});}try(javax.imageio.stream.ImageInputStream in=ImageIO.createImageInputStream(jpg)){javax.imageio.ImageReader reader=ImageIO.getImageReaders(in).next();try{reader.setInput(in);require(reader.getWidth(0)==w&&reader.getHeight(0)==h,"large JPEG dimensions");}finally{reader.dispose();}}System.out.printf(Locale.US,"PASS: 12 MP, 8 frames under -Xmx128m; raster %d bytes, JPEG %d bytes, largest reference region %d px, %.1f s%n",raw.length(),jpg.length(),p.largest,(System.nanoTime()-t)/1e9);}
  }finally{raw.delete();jpg.delete();}
 }
}
