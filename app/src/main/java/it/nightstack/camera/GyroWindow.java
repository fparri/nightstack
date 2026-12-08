package it.nightstack.camera;

/** Bounded timestamped angular speed history. Integrates only intervals with
 * actual coverage; camera and gyro must share the elapsedRealtime timebase. */
public final class GyroWindow {
    private final long[] times=new long[8192];private final float[] speeds=new float[times.length];private final float[] xs=new float[times.length],ys=new float[times.length],zs=new float[times.length];private final boolean[] vector=new boolean[times.length];private int head,size;
    public synchronized void clear(){head=size=0;}
    public synchronized void add(long t,float speed){addSample(t,speed,0,0,0,false);}
    public synchronized void add(long t,float x,float y,float z){if(!Float.isFinite(x)||!Float.isFinite(y)||!Float.isFinite(z))return;addSample(t,(float)Math.sqrt(x*x+y*y+z*z),x,y,z,true);}
    private void addSample(long t,float speed,float x,float y,float z,boolean xyz){if(!Float.isFinite(speed)||speed<0||t<=0||size>0&&t<=times[(head+size-1)%times.length])return;if(size==times.length){head=(head+1)%times.length;size--;}int i=(head+size)%times.length;times[i]=t;speeds[i]=speed;xs[i]=x;ys[i]=y;zs[i]=z;vector[i]=xyz;size++;}
    /** Require recent continuous evidence, not a single quiet sample. Conservative for long shutters. */
    public synchronized boolean stableAt(long now){
        if(size<2||now<500_000_000L)return false;
        long latest=times[(head+size-1)%times.length];
        if(latest>now||now-latest>100_000_000L)return false;
        Result r=integrate(now-500_000_000L,500_000_000L);
        return r.coverage>=.8&&r.intervals>=5&&r.peak<.12&&r.degrees<=.6;
    }
    public static final class Result {
        public final double coverage,degrees,peak,energy;public final int intervals;
        public final double vectorCoverage,angleX,angleY,angleZ;
        Result(double c,double d,double p,double e,int n){this(c,d,p,e,n,0,0,0,0);}
        Result(double c,double d,double p,double e,int n,double vc,double x,double y,double z){coverage=c;degrees=d;peak=p;energy=e;intervals=n;vectorCoverage=vc;angleX=x;angleY=y;angleZ=z;}
        public double reliability(){return coverage<.8||intervals<2?1:Math.max(.25,1/(1+Math.pow(degrees/.8,2)));}
    }
    public synchronized Result integrate(long start,long duration){if(duration<=0||start<=0||start>Long.MAX_VALUE-duration)return new Result(0,0,0,0,0);long end=start+duration,covered=0,vectorCovered=0;double angle=0,peak=0,energy=0,ax=0,ay=0,az=0;int n=0;
        for(int k=1;k<size;k++){int i=(head+k-1)%times.length,j=(head+k)%times.length;long a=times[i],b=times[j],gap=b-a;if(gap<=0||gap>100_000_000L||b<=start||a>=end)continue;long l=Math.max(a,start),r=Math.min(b,end);if(r<=l)continue;double s=speeds[i]+(speeds[j]-speeds[i])*(l-a)/(double)gap,t=speeds[i]+(speeds[j]-speeds[i])*(r-a)/(double)gap,dt=(r-l)*1e-9;angle+=(s+t)*.5*dt;energy+=(s*s+s*t+t*t)/3*dt;peak=Math.max(peak,Math.max(s,t));covered+=r-l;n++;if(vector[i]&&vector[j]){double mid=((l-a)+(r-a))/(2.0*gap);ax+=(xs[i]+(xs[j]-xs[i])*mid)*dt;ay+=(ys[i]+(ys[j]-ys[i])*mid)*dt;az+=(zs[i]+(zs[j]-zs[i])*mid)*dt;vectorCovered+=r-l;}}
        return new Result(Math.min(1,covered/(double)duration),Math.toDegrees(angle),peak,energy,n,Math.min(1,vectorCovered/(double)duration),ax,ay,az);
    }
}
