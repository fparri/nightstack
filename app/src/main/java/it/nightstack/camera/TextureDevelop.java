package it.nightstack.camera;

/** Original bounded-memory multiscale Wiener-like shrinkage in JPEG luma/chroma.
 * Non-decimated detail bands at radii 1,2,4; local variance controls retention.
 * Uses nine source rows per worker plus an immutable tile snapshot. */
public final class TextureDevelop {
    private static int clamp(int x,int lo,int hi){return Math.max(lo,Math.min(hi,x));}
    private static double unit(double x){return Math.max(0,Math.min(1,x));}
    private static int rgb(double y,double cr,double cb){int r=clamp((int)Math.round(y+cr),0,255),b=clamp((int)Math.round(y+cb),0,255);int g=clamp((int)Math.round((256*y-77*r-29*b)/150),0,255);return 0xff000000|r<<16|g<<8|b;}
    private static int l(int p){return NoiseMap.luma(p);}
    private static final class Window {
        final int[][] rows,lumas;final int w,h;final int[] a;int y;
        Window(int[] a,int w,int h,int start){this.a=a;this.w=w;this.h=h;y=start;rows=new int[9][w];lumas=new int[9][w];for(int k=-4;k<=4;k++){System.arraycopy(a,clamp(start+k,0,h-1)*w,rows[k+4],0,w);for(int x=0;x<w;x++)lumas[k+4][x]=l(rows[k+4][x]);}}
        int p(int x,int dx,int dy){return rows[dy+4][clamp(x+dx,0,w-1)];}
        int luminance(int x,int dx,int dy){return lumas[dy+4][clamp(x+dx,0,w-1)];}
        void next(){if(++y>=h)return;int[] first=rows[0],lum=lumas[0];System.arraycopy(rows,1,rows,0,8);System.arraycopy(lumas,1,lumas,0,8);rows[8]=first;lumas[8]=lum;System.arraycopy(a,Math.min(h-1,y+4)*w,first,0,w);for(int x=0;x<w;x++)lum[x]=l(first[x]);}
    }
    private static double mean(Window v,int x,int radius){return (4*v.luminance(x,0,0)+2*(v.luminance(x,-radius,0)+v.luminance(x,radius,0)+v.luminance(x,0,-radius)+v.luminance(x,0,radius))+v.luminance(x,-radius,-radius)+v.luminance(x,-radius,radius)+v.luminance(x,radius,-radius)+v.luminance(x,radius,radius))/16.0;}
    public static void denoise(int[] a,int w,int h,int strength,Runnable check){denoise(a,w,h,strength,false,check);}
    static void denoise(int[] a,int w,int h,int strength,boolean residualAdaptive,Runnable check){
        if(strength<=0||w<9||h<9)return;NoiseMap noise=new NoiseMap(a,w,h);int[] source=a.clone();double amount=strength/100.0;
        ParallelBands.sum(w,h,(start,end)->{Window v=new Window(source,w,h,start);for(int y=start;y<end;y++,v.next()){check.run();for(int x=0;x<w;x++){
            int p=v.p(x,0,0),l=l(p);double m1=mean(v,x,1),m2=mean(v,x,2),m4=mean(v,x,4),sigma=noise.at(x,y),nv=sigma*sigma;
            double sum=0,sq=0,cr=0,cb=0,cw=0,denom=Math.max(5,3*sigma);for(int j=-2;j<=2;j++)for(int i=-2;i<=2;i++){int q=v.p(x,i,j),z=v.luminance(x,i,j);sum+=z;sq+=z*z;double d=(z-l)/denom;double k=SPATIAL[(j+2)*5+i+2]/(1+d*d);cw+=k;cr+=k*(((q>>16)&255)-z);cb+=k*((q&255)-z);}
            double variance=Math.max(0,sq/25-sum*sum/625),signal=Math.max(0,variance-nv);double retain=signal/(signal+nv+1);double edge=unit(Math.abs(m1-m4)/(3*sigma+4));double protect=Math.max(retain,edge*.85);
            double localAmount=residualAdaptive?amount*(.70+.30*unit((sigma-1)/3))*(1-.18*protect):amount;
            double k1=1-localAmount*(1-protect)*.94,k2=1-localAmount*(1-protect)*.65,k4=1-localAmount*(1-protect)*.32;
            double yy=m4+k4*(m2-m4)+k2*(m1-m2)+k1*(l-m1);
            double cMix=unit((residualAdaptive?localAmount:amount)*1.55)*(1-.45*protect);double r0=((p>>16)&255)-l,b0=(p&255)-l;
            a[y*w+x]=rgb(yy,r0+cMix*(cr/cw-r0),b0+cMix*(cb/cw-b0));
        }}return 0;});
    }
    public static void sharpen(int[] a,int w,int h,int strength,Runnable check){
        if(strength<=0||w<9||h<9)return;NoiseMap noise=new NoiseMap(a,w,h);int[] source=a.clone();double amount=strength/100.0;
        ParallelBands.sum(w,h,(start,end)->{Window v=new Window(source,w,h,start);for(int y=start;y<end;y++,v.next()){check.run();for(int x=0;x<w;x++){
            int p=v.p(x,0,0),l=l(p);double m1=mean(v,x,1),m4=mean(v,x,4),s=noise.at(x,y);double fine=l-m1,coarse=m1-m4;
            double d=amount*(1.15*soft(fine,Math.max(1,s*1.25))+.65*soft(coarse,Math.max(1,s*.65)));
            int lo=l,hi=l;for(int j=-1;j<=1;j++)for(int i=-1;i<=1;i++){int z=v.luminance(x,i,j);lo=Math.min(lo,z);hi=Math.max(hi,z);}
            double yy=Math.max(Math.max(0,lo-2),Math.min(Math.min(255,hi+2),l+Math.max(-14,Math.min(14,d))));a[y*w+x]=rgb(yy,((p>>16)&255)-l,(p&255)-l);
        }}return 0;});
    }
    private static final double[] SPATIAL=new double[25];static{for(int j=-2;j<=2;j++)for(int i=-2;i<=2;i++)SPATIAL[(j+2)*5+i+2]=1.0/(1+i*i+j*j);}
    private static double soft(double v,double t){return Math.copySign(Math.max(0,Math.abs(v)-t),v);}
}
