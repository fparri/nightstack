package it.nightstack.camera;

import java.io.*;
import java.util.Arrays;

/** Classical, bounded-memory portrait matting. No semantic/depth inference.
 * A soft geometry prior is refined by seeded edge distances; uncertain regions
 * retain the subject. Background-only normalized aperture avoids color halos. */
public final class PortraitDevelop {
    private PortraitDevelop(){}
    public static int[] preview(File f,int w,int h,int pw,int ph)throws IOException{
        int[] out=new int[pw*ph];byte[] row=new byte[w*4];
        try(RandomAccessFile r=new RandomAccessFile(f,"r")){
            for(int y=0;y<ph;y++){r.seek((long)(y*h/ph)*w*4);r.readFully(row);
                for(int x=0;x<pw;x++){int k=x*w/pw*4;out[y*pw+x]=0xff000000|(row[k+1]&255)<<16|(row[k+2]&255)<<8|(row[k+3]&255);}}
        }return out;
    }
    private static double unit(double v){return Math.max(0,Math.min(1,v));}
    static double mask(double x,double y,double cx,double cy,double rx,double ry){
        double dx=(x-cx)/Math.max(.01,rx*(y>cy?1.18: .85)),dy=(y-cy)/Math.max(.01,ry);
        double v=unit((Math.sqrt(dx*dx+dy*dy)-.8)/.8);return v*v*(3-2*v);
    }
    static int blend(int a,int b,double t){
        int r=(int)Math.round((a>>16&255)*(1-t)+(b>>16&255)*t),g=(int)Math.round((a>>8&255)*(1-t)+(b>>8&255)*t),v=(int)Math.round((a&255)*(1-t)+(b&255)*t);
        return 0xff000000|r<<16|g<<8|v;
    }
    private static int distance(int a,int b){
        return Math.abs((a>>16&255)-(b>>16&255))+Math.abs((a>>8&255)-(b>>8&255))+Math.abs((a&255)-(b&255));
    }
    // Chamfer geodesic distance; a bounded number of directional sweeps avoids
    // per-pixel priority queue allocations. Edge costs include chroma.
    private static void sweep(float[] d,int[] g,int w,int h,boolean reverse,Runnable check){
        int step=reverse?-1:1;
        for(int yi=0;yi<h;yi++){check.run();int y=reverse?h-1-yi:yi;
            for(int xi=0;xi<w;xi++){int x=reverse?w-1-xi:xi,k=y*w+x;
                if(x-step>=0&&x-step<w)d[k]=Math.min(d[k],d[k-step]+1+distance(g[k],g[k-step])*.16f);
                if(y-step>=0&&y-step<h)d[k]=Math.min(d[k],d[k-step*w]+1+distance(g[k],g[k-step*w])*.16f);
            }
        }
    }
    // Face detector estimates eyes and a torso-centred geometry. The head and
    // lower body use separate seed regions; background beside the head must not
    // inherit the much wider shoulder prior. A tap without a face keeps the generic prior.
    private static double distancePrior(double x,double y,double cx,double cy,double rx,double ry,boolean face,boolean refined){
        if(!face)return Math.hypot((x-cx)/Math.max(.01,rx*(y>cy?1.18:.85)),(y-cy)/Math.max(.01,ry));
        double head=Math.hypot((x-cx)/Math.max(.01,(refined?.62:.76)*rx),(y-(cy-.32*ry))/Math.max(.01,.48*ry));
        double torso=Math.hypot((x-cx)/Math.max(.01,rx*(1.1+.65*Math.max(0,(y-cy)/ry))),(y-(cy+.65*ry))/Math.max(.01,.82*ry));
        // Prevent a broad torso prior from leaking into the background beside the head.
        double gate=unit((y-(cy-.20*ry))/(.12*ry));
        return Math.min(head,torso+(refined?1.5*(1-gate):0));
    }
    static float[] matte(int[] g,int w,int h,double cx,double cy,double rx,double ry,Runnable check){return matte(g,w,h,cx,cy,rx,ry,false,check);}
    static float[] matte(int[] g,int w,int h,double cx,double cy,double rx,double ry,boolean face,Runnable check){
        float[] old=matteInternal(g,w,h,cx,cy,rx,ry,face,false,check);
        if(!face)return old;
        float[] candidate=matteInternal(g,w,h,cx,cy,rx,ry,true,true,check);
        // New segmentation above the shoulder line only. Below it preserve the
        // previous torso mask, rather than let head-background seeds spread into clothing.
        for(int y=0;y<h;y++){check.run();double a=1-unit((y/(double)h-(cy-.23*ry))/(.13*ry));a=a*a*(3-2*a);if(a<=0)continue;for(int x=0;x<w;x++){int k=y*w+x;old[k]=(float)(old[k]*(1-a)+candidate[k]*a);}}
        return old;
    }
    private static float[] matteInternal(int[] g,int w,int h,double cx,double cy,double rx,double ry,boolean face,boolean newPrior,Runnable check){
        int n=w*h;float[] prior=new float[n],fg=new float[n],bg=new float[n];
        Arrays.fill(fg,1e9f);Arrays.fill(bg,1e9f);
        int nf=0,nb=0;
        for(int y=0;y<h;y++){check.run();for(int x=0;x<w;x++){
            int k=y*w+x;double yy=y/(double)h,d=distancePrior(x/(double)w,yy,cx,cy,rx,ry,face,newPrior);
            double z=unit((d-.8)/(face?.53:.8));prior[k]=(float)(z*z*(3-2*z));
            if(d<=.58){fg[k]=0;nf++;}if(d>=(face?1.40:1.65)){bg[k]=0;nb++;}
        }}
        if(nf==0||nb==0)return prior;
        for(int i=0;i<3;i++){sweep(fg,g,w,h,false,check);sweep(fg,g,w,h,true,check);sweep(bg,g,w,h,false,check);sweep(bg,g,w,h,true,check);}
        float[] out=new float[n];
        for(int k=0;k<n;k++){
            if(fg[k]==0){out[k]=0;continue;}if(bg[k]==0){out[k]=1;continue;}
            double q=fg[k]/(fg[k]+bg[k]+1e-6);
            // Strongly uncertain edges err on the side of keeping foreground.
            double evidence=unit((q-.36)/.24);evidence=evidence*evidence*(3-2*evidence);
            out[k]=(float)Math.min(1,Math.max(0,.15*prior[k]+.85*evidence));
        }
        // Joint edge-aware refinement at the low-resolution guide.
        float[] refined=out.clone();
        for(int y=1;y<h-1;y++){check.run();for(int x=1;x<w-1;x++){int k=y*w+x;
            if(fg[k]==0||bg[k]==0)continue;
            double s=0,z=0;for(int dy=-1;dy<=1;dy++)for(int dx=-1;dx<=1;dx++){
                int q=k+dy*w+dx;double v=distance(g[k],g[q])/48.0,weight=1/(1+v*v);
                s+=weight*out[q];z+=weight;}
            refined[k]=(float)(s/z);
        }}
        return refined;
    }
    /** Normalized circular aperture at reduced resolution. Prefix sums make
     * each horizontal disk span O(1), instead of O(radius^2) per pixel. */
    static int[] aperture(int[] g,float[] m,int w,int h,int radius,Runnable check){
        int stride=w+1;float[][] sums=new float[4][stride*h];int[] out=new int[g.length];
        for(int y=0;y<h;y++){check.run();for(int x=0;x<w;x++){
            int k=y*w+x,z=y*stride+x+1,p=g[k];float a=m[k]*m[k]*m[k];
            sums[0][z]=sums[0][z-1]+a;
            sums[1][z]=sums[1][z-1]+a*(p>>16&255);
            sums[2][z]=sums[2][z-1]+a*(p>>8&255);
            sums[3][z]=sums[3][z-1]+a*(p&255);
        }}
        int[] spans=new int[2*radius+1];for(int i=-radius;i<=radius;i++)spans[i+radius]=(int)Math.sqrt(radius*radius-i*i);
        for(int y=0;y<h;y++){check.run();for(int x=0;x<w;x++){
            double a=0,r=0,gr=0,b=0;
            for(int dy=Math.max(-radius,-y);dy<=Math.min(radius,h-1-y);dy++){
                int s=spans[dy+radius],lo=(y+dy)*stride+Math.max(0,x-s),hi=(y+dy)*stride+Math.min(w,x+s+1);
                a+=sums[0][hi]-sums[0][lo];r+=sums[1][hi]-sums[1][lo];gr+=sums[2][hi]-sums[2][lo];b+=sums[3][hi]-sums[3][lo];
            }
            int k=y*w+x;out[k]=a<.01?g[k]:0xff000000|clip(r/a)<<16|clip(gr/a)<<8|clip(b/a);
        }}return out;
    }
    private static int clip(double v){return (int)Math.round(Math.max(0,Math.min(255,v)));}
    static int[] blur(int[] p,int w,int h,int radius){float[] all=new float[p.length];Arrays.fill(all,1);return aperture(p,all,w,h,radius,()->{});}
    public static void apply(File f,int w,int h,int[] guide,int pw,int ph,double cx,double cy,double rx,double ry,int strength,Runnable check)throws IOException{
        apply(f,w,h,guide,pw,ph,cx,cy,rx,ry,strength,false,check);
    }
    public static void apply(File f,int w,int h,int[] guide,int pw,int ph,double cx,double cy,double rx,double ry,int strength,boolean face,Runnable check)throws IOException{
        if(strength<=0)return;
        float[] matte=matte(guide,pw,ph,cx,cy,rx,ry,face,check);
        int radius=Math.max(2,(int)(Math.min(pw,ph)*.065*strength/55.0));
        int[] bg=aperture(guide,matte,pw,ph,radius,check);
        byte[] row=new byte[w*4];int[] idx=new int[4];double[] weights=new double[4];
        try(RandomAccessFile r=new RandomAccessFile(f,"rw")){
            for(int y=0;y<h;y++){check.run();long pos=(long)y*w*4;r.seek(pos);r.readFully(row);
                double sy=y*(ph-1.0)/Math.max(1,h-1);int iy=(int)sy,ny=Math.min(ph-1,iy+1);
                for(int x=0;x<w;x++){
                    double sx=x*(pw-1.0)/Math.max(1,w-1);int ix=(int)sx,nx=Math.min(pw-1,ix+1),q=x*4;
                    int a=0xff000000|(row[q+1]&255)<<16|(row[q+2]&255)<<8|(row[q+3]&255);
                    idx[0]=iy*pw+ix;idx[1]=iy*pw+nx;idx[2]=ny*pw+ix;idx[3]=ny*pw+nx;
                    double u=sx-ix,v=sy-iy;weights[0]=(1-u)*(1-v);weights[1]=u*(1-v);weights[2]=(1-u)*v;weights[3]=u*v;
                    double sum=0,t=0;for(int i=0;i<4;i++){double d=distance(a,guide[idx[i]])/64.0,k=weights[i]/(1+d*d);sum+=k;t+=k*matte[idx[i]];}
                    t=t/Math.max(1e-9,sum);t=unit((t-.05)/.90)*Math.min(1,strength/20.0);if(t<=0)continue;
                    int b=blend(blend(bg[idx[0]],bg[idx[1]],u),blend(bg[idx[2]],bg[idx[3]],u),v),z=blend(a,b,t);
                    row[q+1]=(byte)(z>>16);row[q+2]=(byte)(z>>8);row[q+3]=(byte)z;
                }r.seek(pos);r.write(row);
            }
        }
    }
}
