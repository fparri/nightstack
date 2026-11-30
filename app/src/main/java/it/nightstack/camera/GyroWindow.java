package it.nightstack.camera;

/** Bounded timestamped angular speed history. Integrates only intervals with
 * actual coverage; camera and gyro must share the elapsedRealtime timebase. */
public final class GyroWindow {
    private final long[] times=new long[8192];private final float[] speeds=new float[times.length];private int head,size;
    public synchronized void clear(){head=size=0;}
    public synchronized void add(long t,float speed){if(!Float.isFinite(speed)||speed<0||t<=0||size>0&&t<=times[(head+size-1)%times.length])return;if(size==times.length){head=(head+1)%times.length;size--;}int i=(head+size)%times.length;times[i]=t;speeds[i]=speed;size++;}
    public static final class Result {
        public final double coverage,degrees,peak,energy;public final int intervals;
        Result(double c,double d,double p,double e,int n){coverage=c;degrees=d;peak=p;energy=e;intervals=n;}
        public double reliability(){return coverage<.8||intervals<2?1:Math.max(.25,1/(1+Math.pow(degrees/.8,2)));}
    }
    public synchronized Result integrate(long start,long duration){if(duration<=0||start<=0||start>Long.MAX_VALUE-duration)return new Result(0,0,0,0,0);long end=start+duration,covered=0;double angle=0,peak=0,energy=0;int n=0;
        for(int k=1;k<size;k++){int i=(head+k-1)%times.length,j=(head+k)%times.length;long a=times[i],b=times[j],gap=b-a;if(gap<=0||gap>100_000_000L||b<=start||a>=end)continue;long l=Math.max(a,start),r=Math.min(b,end);if(r<=l)continue;double s=speeds[i]+(speeds[j]-speeds[i])*(l-a)/(double)gap,t=speeds[i]+(speeds[j]-speeds[i])*(r-a)/(double)gap,dt=(r-l)*1e-9;angle+=(s+t)*.5*dt;energy+=(s*s+s*t+t*t)/3*dt;peak=Math.max(peak,Math.max(s,t));covered+=r-l;n++;}
        return new Result(Math.min(1,covered/(double)duration),Math.toDegrees(angle),peak,energy,n);
    }
}
