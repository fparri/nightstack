package it.nightstack.camera;

/** Residual subpixel translation grid anchored in global image coordinates.
 * Matches sparse, smoothed luma patches only where texture supports registration.
 * Used after thumbnail registration; samples the original source only once in final warp. */
public final class FineTileAlignment {
    private static final int CELL=32,R=12;
    private final int nx,ny,gx,gy;private final float[] dx,dy;
    public interface Sampler {int luma(double x,double y);}
    public FineTileAlignment(int[] ref,int w,int h,int left,int top,Sampler src,Runnable check){
        gx=left/CELL;gy=top/CELL;nx=(left+w-1)/CELL-gx+2;ny=(top+h-1)/CELL-gy+2;dx=new float[nx*ny];dy=new float[nx*ny];
        for(int j=0;j<ny;j++){check.run();for(int i=0;i<nx;i++){int x=(gx+i)*CELL-left,y=(gy+j)*CELL-top;if(x<R+1||y<R+1||x>=w-R-1||y>=h-R-1)continue;
            double energy=0;int n=0;for(int yy=y-R;yy<=y+R;yy+=3)for(int xx=x-R;xx<=x+R;xx+=3){int k=yy*w+xx;energy+=Math.abs(NoiseMap.luma(ref[k-1])-NoiseMap.luma(ref[k+1]))+Math.abs(NoiseMap.luma(ref[k-w])-NoiseMap.luma(ref[k+w]));n++;}if(energy/n<9)continue;
            double base=cost(ref,w,x,y,0,0,src),best=base,bx=0,by=0;if(!Double.isFinite(base)||base<1.5)continue;
            for(double step:new double[]{2,1,.5}){double cx=bx,cy=by;for(int v=-1;v<=1;v++)for(int u=-1;u<=1;u++){double a=cx+u*step,b=cy+v*step;if(Math.abs(a)>3||Math.abs(b)>3)continue;double c=cost(ref,w,x,y,a,b,src)+.18*Math.hypot(a,b);if(c<best){best=c;bx=a;by=b;}}}
            double confidence=Math.max(0,Math.min(1,(base-best-.55)/2.5))*Math.max(0,Math.min(1,(base-best)/Math.max(1,base)*3));dx[j*nx+i]=(float)(bx*confidence);dy[j*nx+i]=(float)(by*confidence);
        }}
    }
    private static double cost(int[] ref,int w,int x,int y,double dx,double dy,Sampler s){double cost=0;int n=0;for(int yy=y-R;yy<=y+R;yy+=4)for(int xx=x-R;xx<=x+R;xx+=4){int k=yy*w+xx;int a=s.luma(xx+dx,yy+dy),b=s.luma(xx+dx+1,yy+dy),c=s.luma(xx+dx-1,yy+dy),d=s.luma(xx+dx,yy+dy+1),e=s.luma(xx+dx,yy+dy-1);if(Math.min(a,Math.min(b,Math.min(c,Math.min(d,e))))<0)continue;int p=(4*NoiseMap.luma(ref[k])+NoiseMap.luma(ref[k+1])+NoiseMap.luma(ref[k-1])+NoiseMap.luma(ref[k+w])+NoiseMap.luma(ref[k-w]))/8;cost+=Math.min(30,Math.abs(p-(4*a+b+c+d+e)/8));n++;}return n<25?Double.POSITIVE_INFINITY:cost/n;}
    private float value(float[] a,double x,double y){double u=x/CELL-gx,v=y/CELL-gy;int i=Math.max(0,Math.min(nx-2,(int)Math.floor(u))),j=Math.max(0,Math.min(ny-2,(int)Math.floor(v)));float f=(float)Math.max(0,Math.min(1,u-i)),g=(float)Math.max(0,Math.min(1,v-j));return (1-g)*((1-f)*a[j*nx+i]+f*a[j*nx+i+1])+g*((1-f)*a[(j+1)*nx+i]+f*a[(j+1)*nx+i+1]);}
    public float x(double x,double y){return value(dx,x,y);}public float y(double x,double y){return value(dy,x,y);}
}
