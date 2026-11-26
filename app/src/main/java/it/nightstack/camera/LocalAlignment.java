package it.nightstack.camera;

/** Bounded coarse-to-fine local block matching around a global rigid transform.
 * Smooth confidence-weighted grid; ambiguous/flat patches keep global alignment. */
public final class LocalAlignment {
    public interface Sampler { int sample(double x,double y); }
    private final int nx,ny,cell;private final float[] dx,dy;
    public LocalAlignment(int[] ref,int w,int h,Sampler sampler,Runnable check){
        cell=Math.max(48,Math.max(w,h)/32);nx=(w+cell-1)/cell+1;ny=(h+cell-1)/cell+1;dx=new float[nx*ny];dy=new float[nx*ny];
        int radius=Math.min(24,cell/3),stride=Math.max(3,cell/14);
        for(int j=0;j<ny;j++){check.run();for(int i=0;i<nx;i++){
            int x=Math.min(w-1,i*cell),y=Math.min(h-1,j*cell);if(x<radius||y<radius||x>=w-radius||y>=h-radius)continue;
            double base=cost(ref,w,h,sampler,x,y,0,0,radius,stride);if(base<2.5||!Double.isFinite(base))continue;
            // Search progressively smaller displacements. A penalty avoids overfitting noise.
            double bx=0,by=0,best=base;for(double step:new double[]{4,2,1,.5}){double cx=bx,cy=by;for(int v=-1;v<=1;v++)for(int u=-1;u<=1;u++){
                double a=cx+u*step,b=cy+v*step;if(Math.abs(a)>8||Math.abs(b)>8)continue;double c=cost(ref,w,h,sampler,x,y,a,b,radius,stride)+.12*Math.hypot(a,b);if(c<best){best=c;bx=a;by=b;}
            }}
            // Refine the block-match seed with robust Lucas-Kanade iterations.
            for(int iter=0;iter<3;iter++){double a=0,b=0,c=0,d=0,e=0;int n=0;
                for(int yy=y-radius;yy<=y+radius;yy+=stride)for(int xx=x-radius;xx<=x+radius;xx+=stride){double sx=xx+bx,sy=yy+by;int p=sampler.sample(sx,sy),l=sampler.sample(sx-1,sy),r=sampler.sample(sx+1,sy),u=sampler.sample(sx,sy-1),v=sampler.sample(sx,sy+1);if(Math.min(p,Math.min(Math.min(l,r),Math.min(u,v)))<0)continue;double gx=(r-l)*.5,gy=(v-u)*.5,err=NoiseMap.luma(ref[yy*w+xx])-p,weight=Math.min(1,12/Math.max(1,Math.abs(err)));a+=weight*gx*gx;b+=weight*gx*gy;c+=weight*gy*gy;d+=weight*gx*err;e+=weight*gy*err;n++;}
                double det=a*c-b*b;if(n<20||det<.001*(a+c)*(a+c)||det<1)break;double ux=Math.max(-1,Math.min(1,(c*d-b*e)/det)),uy=Math.max(-1,Math.min(1,(a*e-b*d)/det));double tx=bx+ux,ty=by+uy;if(Math.abs(tx)>8||Math.abs(ty)>8)break;double score=cost(ref,w,h,sampler,x,y,tx,ty,radius,stride)+.12*Math.hypot(tx,ty);if(score>=best)break;bx=tx;by=ty;best=score;if(Math.hypot(ux,uy)<.05)break;
            }
            double improvement=base-best;double confidence=Math.max(0,Math.min(1,(improvement-1.5)/5))*Math.max(0,Math.min(1,(base-best)/Math.max(1,base)*2));
            if(best>14)confidence=0;dx[j*nx+i]=(float)(bx*confidence);dy[j*nx+i]=(float)(by*confidence);
        }}
    }
    private static double cost(int[] ref,int w,int h,Sampler sampler,int x,int y,double dx,double dy,int radius,int stride){double sum=0;int n=0;for(int j=y-radius;j<=y+radius;j+=stride)for(int i=x-radius;i<=x+radius;i+=stride){if(i<0||i>=w||j<0||j>=h)continue;int p=sampler.sample(i+dx,j+dy);if(p<0)continue;sum+=Math.min(45,Math.abs(NoiseMap.luma(ref[j*w+i])-p));n++;}return n<20?Double.POSITIVE_INFINITY:sum/n;}
    private float value(float[] a,double x,double y){int i=Math.min(nx-2,(int)(x/cell)),j=Math.min(ny-2,(int)(y/cell));float u=(float)((x-i*cell)/cell),v=(float)((y-j*cell)/cell);return (1-v)*((1-u)*a[j*nx+i]+u*a[j*nx+i+1])+v*((1-u)*a[(j+1)*nx+i]+u*a[(j+1)*nx+i+1]);}
    public float x(double x,double y){return value(dx,x,y);}public float y(double x,double y){return value(dy,x,y);}
}
