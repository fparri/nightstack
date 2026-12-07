package it.nightstack.camera;
public final class ReleaseRC11Test {
    private static void require(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    private static void close(double a,double b){require(Math.abs(a-b)<1e-6,a+" != "+b);}
    public static void main(String[] args){
        require(ResolutionPolicy.fits(4080,3072,ResolutionPolicy.NOMINAL_12MP_LIMIT),"G14 12.53 MP");
        require(!ResolutionPolicy.fits(8000,6000,ResolutionPolicy.NOMINAL_12MP_LIMIT),"no forced high res");
        require(!ResolutionPolicy.fits(4080,3072,12_000_000),"strict explicit budget unchanged");
        GyroWindow g=new GyroWindow();long t=1_000_000_000L;
        g.add(t,1,-2,0);g.add(t+20_000_000L,3,2,4);g.add(t+40_000_000L,1,-2,0);
        GyroWindow.Result r=g.integrate(t+10_000_000L,20_000_000L);
        close(r.coverage,1);close(r.vectorCoverage,1);close(r.angleX,.05);close(r.angleY,.02);close(r.angleZ,.06);
        g.add(t+250_000_000L,1,1,1);r=g.integrate(t,250_000_000L);close(r.vectorCoverage,.16);
        g.clear();g.add(t,2);g.add(t+20_000_000L,2);r=g.integrate(t,20_000_000L);close(r.vectorCoverage,0);close(r.degrees,Math.toDegrees(.04));
        g.add(t+40_000_000L,1,0,0);r=g.integrate(t,40_000_000L);close(r.vectorCoverage,0);
        g.clear();g.add(t,Float.NaN,0,0);g.add(t+20_000_000L,1,0,0);r=g.integrate(t,20_000_000L);close(r.coverage,0);
        for(int i=0;i<9000;i++)g.add(t+100_000_000L+i*1_000_000L,0,0,1);
        r=g.integrate(t+100_000_000L+8990*1_000_000L,9_000_000L);close(r.vectorCoverage,1);close(r.angleZ,.009);
        chroma();
        System.out.println("PASS RC11: nominal size tolerance, strict budget, gyro XYZ clipped integration, gaps, legacy samples and ring wrap");
    }
    private static double mse(float[] a,float[] b,int w,int h,boolean flat){double s=0;int n=0;for(int y=0;y<h;y++)for(int x=0;x<w;x++){if(flat&&Math.abs(x-w/2)<6)continue;double d=a[y*w+x]-b[y*w+x];s+=d*d;n++;}return s/n;}
    private static void chroma(){
        int w=128,h=96,n=w*h,nx=(w+15)/16;float[] clean=new float[n],u=new float[n],v=new float[n],guide=new float[n],weights=new float[n],sigma=new float[nx*((h+15)/16)];
        java.util.Random random=new java.util.Random(9921);
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){int k=y*w+x;clean[k]=x<w/2?90:170;u[k]=clean[k]+(float)random.nextGaussian()*5;v[k]=128+(float)random.nextGaussian()*5;guide[k]=100;weights[k]=1;}
        java.util.Arrays.fill(sigma,5);
        for(int method=1;method<=2;method++){
            float[] a=u.clone(),b=v.clone();
            AdaptiveYuvDevelop.chroma(a,b,guide,weights,sigma,sigma,nx,w,h,0,method,()->{});require(java.util.Arrays.equals(a,u)&&java.util.Arrays.equals(b,v),"zero strength");
            AdaptiveYuvDevelop.chroma(a,b,guide,weights,sigma,sigma,nx,w,h,1,method,()->{});
            double before=mse(u,clean,w,h,true),after=mse(a,clean,w,h,true),edge=0;
            for(int y=0;y<h;y++)edge+=a[y*w+w/2]-a[y*w+w/2-1];edge/=h;
            require(after<before*.80,"flat chroma improvement "+method+" "+after);require(edge>=72,"isoluminant edge retention "+method+" "+edge);
            float[] c=new float[n],d=new float[n];java.util.Arrays.fill(c,113);java.util.Arrays.fill(d,140);AdaptiveYuvDevelop.chroma(c,d,guide,weights,sigma,sigma,nx,w,h,1,method,()->{});
            for(int k=0;k<n;k++){require(Math.abs(c[k]-113)<.001&&Math.abs(d[k]-140)<.001,"constant preservation");}
            // Aligned tile core: local 16-grid noise and four-phase Haar origin align with HALO=64.
            int tw=64,th=64,left=32,top=16;float[] tu=new float[tw*th],tv=new float[tw*th],tg=new float[tw*th],twt=new float[tw*th],ts=new float[(tw/16)*(th/16)];
            java.util.Arrays.fill(ts,5);
            for(int j=0;j<th;j++)for(int i=0;i<tw;i++){int p=j*tw+i,q=(j+top)*w+i+left;tu[p]=u[q];tv[p]=v[q];tg[p]=guide[q];twt[p]=weights[q];}
            AdaptiveYuvDevelop.chroma(tu,tv,tg,twt,ts,ts,tw/16,tw,th,1,method,()->{});
            for(int j=8;j<th-8;j++)for(int i=8;i<tw-8;i++){int p=j*tw+i,q=(j+top)*w+i+left;require(Math.abs(tu[p]-a[q])<.001&&Math.abs(tv[p]-b[q])<.001,"tile core parity");}
            boolean stopped=false;try{AdaptiveYuvDevelop.chroma(c,d,guide,weights,sigma,sigma,nx,w,h,1,method,()->{throw new java.util.concurrent.CancellationException();});}catch(java.util.concurrent.CancellationException e){stopped=true;}require(stopped,"cancellation");
            System.out.printf(java.util.Locale.ROOT,"Chroma candidate %d flat MSE %.3f -> %.3f, edge %.2f / 80%n",method,before,after,edge);
        }
        int[] packed=new int[n];for(int k=0;k<n;k++)packed[k]=100<<16|Math.round(u[k])<<8|Math.round(v[k]);
        YuvFusion f=new YuvFusion(packed,w,h,70,true);f.add(packed,null,1,()->{});
        int[] baseline=f.finish(Nv21Source.Range.FULL,Fusion.Options.defaults().adaptiveSpatialNight(0),100,100,0,null,()->{});
        for(int method=1;method<=2;method++){int[] developed=f.finish(Nv21Source.Range.FULL,Fusion.Options.defaults().adaptiveSpatialNight(method),100,100,0,null,()->{});require(developed.length==n&&!java.util.Arrays.equals(developed,baseline),"candidate actual finish branch");}
        require(Fusion.Options.defaults().adaptiveSpatialNight(2).withSharp(1).chromaMethod==2,"option copy");
        require(Fusion.Options.defaults().adaptiveSpatialNight().chromaMethod==0,"legacy unchanged");
    }
}
