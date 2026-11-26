import it.nightstack.camera.*;
import java.util.Random;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.io.File;
public class Engine2Test {
    static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
    static int rgb(int r,int g,int b){return 0xff000000|clip(r)<<16|clip(g)<<8|clip(b);}static int clip(int x){return Math.max(0,Math.min(255,x));}
    static int channel(int p,int s){return (p>>s)&255;}
    static double mse(int[] a,int[] b){double e=0;for(int i=0;i<a.length;i++)for(int s=0;s<=16;s+=8){int d=channel(a[i],s)-channel(b[i],s);e+=d*d;}return e/(3*a.length);}
    static int[] noisy(int[] a,long seed,int sd){Random r=new Random(seed);int[] b=new int[a.length];for(int i=0;i<a.length;i++)b[i]=rgb(channel(a[i],16)+(int)(r.nextGaussian()*sd),channel(a[i],8)+(int)(r.nextGaussian()*sd),channel(a[i],0)+(int)(r.nextGaussian()*sd));return b;}
    static int[] jpeg(int[] a,int w,int h)throws Exception{BufferedImage image=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);image.setRGB(0,0,w,h,a,0,w);java.io.ByteArrayOutputStream stream=new java.io.ByteArrayOutputStream();ImageIO.write(image,"jpeg",stream);return ImageIO.read(new java.io.ByteArrayInputStream(stream.toByteArray())).getRGB(0,0,w,h,null,0,w);}
    static void color(int[] truth,int w,int h,String label)throws Exception{int[] first=jpeg(noisy(truth,10,10),w,h);Fusion f=new Fusion(first,w,h,Fusion.Mode.NATURAL,new Fusion.Options(0,0,65,70,false,true,false));for(int i=0;i<7;i++)check(f.add(jpeg(noisy(truth,i+11,10),w,h)),"color frame rejected");double before=mse(first,truth),after=mse(f.finish(),truth);check(after<before*.85,"color fusion failed");System.out.printf("PASS: %s RGB JPEG MSE %.2f -> %.2f%n",label,before,after);}
    public static void main(String[] args)throws Exception{int w=320,h=240;int[] truth=new int[w*h];for(int y=0;y<h;y++)for(int x=0;x<w;x++)truth[y*w+x]=rgb(60+(x>160?80:0)+(int)(20*Math.sin(y*.1)),75+(int)(30*Math.cos(x*.09)),100+(y>120?60:0)+(int)(15*Math.sin((x+y)*.1)));color(truth,w,h,"synthetic color");
        int[] flat=new int[w*h];java.util.Arrays.fill(flat,rgb(110,110,110));int[] noisy=noisy(flat,5,12);NoiseMap n=new NoiseMap(noisy,w,h);check(n.at(100,100)>new NoiseMap(flat,w,h).at(100,100),"noise estimate");AdaptiveDevelop.denoise(noisy,w,h,65,()->{});check(mse(noisy,flat)<mse(noisy(flat,5,12),flat)*.65,"chroma denoise");System.out.println("PASS: noise estimation and RGB denoise");
        int[] textured=new int[w*h];for(int y=0;y<h;y++)for(int x=0;x<w;x++){int v=110+(int)(45*Math.sin(x*.31)+30*Math.cos(y*.23)+25*Math.sin((x+y)*.17));textured[y*w+x]=rgb(v,v,v);}LocalAlignment align=new LocalAlignment(textured,w,h,(x,y)->{int xx=(int)Math.round(x-(x>160?4:0)),yy=(int)Math.round(y);return xx<0||yy<0||xx>=w||yy>=h?-1:channel(textured[yy*w+xx],0);},()->{});check(align.x(240,120)>2&&Math.abs(align.x(80,120))<1,"local shift");System.out.println("PASS: regional displacement recovery");
        Fusion cancelled=new Fusion(truth,w,h);cancelled.setCancellation(()->true);try{cancelled.add(truth);throw new AssertionError("cancellation ignored");}catch(java.util.concurrent.CancellationException expected){}check(MemoryBudget.pixels(256L<<20,32L<<20,10000000,false)<10000000,"memory cap");check(MemoryBudget.pixels(64L<<20,63L<<20,6000000,false)==0,"low memory cap");System.out.println("PASS: cancellation and memory budget");
        for(String file:args){BufferedImage original=ImageIO.read(new File(file));if(original==null)throw new IllegalArgumentException(file);BufferedImage resized=new BufferedImage(480,Math.max(32,480*original.getHeight()/original.getWidth()),BufferedImage.TYPE_INT_RGB);java.awt.Graphics2D g=resized.createGraphics();g.drawImage(original,0,0,resized.getWidth(),resized.getHeight(),null);g.dispose();color(resized.getRGB(0,0,resized.getWidth(),resized.getHeight(),null,0,resized.getWidth()),resized.getWidth(),resized.getHeight(),"real JPEG with simulated noise");}
    }
}
