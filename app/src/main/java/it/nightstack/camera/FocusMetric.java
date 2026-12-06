package it.nightstack.camera;

/** Noise-resistant focus comparison on equal-exposure luma samples. No Android dependency. */
public final class FocusMetric {
    private FocusMetric(){}
    /** Remaining monotonic wait budget, capped per poll. */
    static long remainingMs(long deadline,long now,long cap){return Math.max(0,Math.min(cap,deadline-now));}
    public interface Luma { int at(int x,int y); }
    public static double score(Luma l,int w,int h,double cx,double cy){
        if(w<32||h<32)return 0;
        int rw=Math.max(16,(int)(w*.28)),rh=Math.max(16,(int)(h*.28));
        int x0=Math.max(4,Math.min(w-rw-4,(int)(cx*w)-rw/2)),y0=Math.max(4,Math.min(h-rh-4,(int)(cy*h)-rh/2));
        int step=Math.max(7,Math.min(rw,rh)/60),n=0;double sum=0,light=0;
        for(int y=Math.max(10,y0);y<Math.min(h-10,y0+rh);y+=step)for(int x=Math.max(10,x0);x<Math.min(w-10,x0+rw);x+=step){
            double c=avg(l,x,y),dx=avg(l,x+4,y)-avg(l,x-4,y),dy=avg(l,x,y+4)-avg(l,x,y-4);
            if(c<4||c>245)continue;
            double dx2=avg(l,x+6,y)-avg(l,x-6,y),dy2=avg(l,x,y+6)-avg(l,x,y-6);
            double coherence=Math.max(0,dx*dx2+dy*dy2)/(1+Math.hypot(dx,dy)*Math.hypot(dx2,dy2));
            double noise=0;for(int j=-1;j<=1;j++)for(int i=-1;i<=1;i++)noise+=Math.abs(2*l.at(x+i,y+j)-l.at(x+i-1,y+j)-l.at(x+i+1,y+j));noise/=9.;
            sum+=Math.min(48,Math.max(0,Math.hypot(dx,dy)-.35*noise))*coherence;light+=c;n++;
        }
        return n<100?0:(sum/n)/Math.sqrt(Math.max(8,light/n));
    }
    private static double avg(Luma a,int x,int y){double sum=0;for(int j=-2;j<=2;j+=2)for(int i=-2;i<=2;i+=2)sum+=a.at(x+i,y+j);return sum/9;}
    public static float[] candidates(float baseline,float max){
        if(!Float.isFinite(max)||max<=0)return new float[0];
        baseline=Math.max(0,Math.min(max,baseline));float[] proposed={baseline,0,Math.min(max,1),Math.min(max,2.5f),Math.min(max,4.5f),max};float[] out=new float[proposed.length];int n=0;
        for(float p:proposed){boolean dup=false;for(int i=0;i<n;i++)if(Math.abs(out[i]-p)<.15f)dup=true;if(!dup)out[n++]=p;}
        return java.util.Arrays.copyOf(out,n);
    }
    /** Require a meaningful, not just numerical, advantage over the original position. */
    public static int choose(double[] scores){if(scores.length==0||!Double.isFinite(scores[0])||scores[0]<0)return -1;int best=0;for(int i=1;i<scores.length;i++)if(Double.isFinite(scores[i])&&scores[i]>scores[best])best=i;return best!=0&&scores[best]>=.20&&scores[best]>scores[0]*1.12+.015?best:-1;}
}
