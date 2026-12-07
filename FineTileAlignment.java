package it.nightstack.camera;
/** Global-coordinate residual grid. Cache a coarse-warped luminance plane and smooth
 * once; robust matching then requires only cheap scalar interpolation. */
public final class FineTileAlignment {
    private static final int CELL=32,R=12;
    final int nx,ny,gx,gy;final float[] dx,dy,confidence;
    public interface Sampler {int luma(double x,double y);}
    public FineTileAlignment(int[] ref,int w,int h,int left,int top,Sampler src,Runnable check){this(ref,w,h,left,top,src,null,check);}
    FineTileAlignment(int[] ref,int w,int h,int left,int top,Sampler src,short[] coarse,Runnable check){this(ref,w,h,left,top,src,coarse,null,check);}
    FineTileAlignment(int[] ref,int w,int h,int left,int top,Sampler src,short[] coarse,short[] cachedReference,Runnable check){
        gx=left/CELL;gy=top/CELL;nx=(left+w-1)/CELL-gx+2;ny=(top+h-1)/CELL-gy+2;dx=new float[nx*ny];dy=new float[nx*ny];confidence=new float[nx*ny];java.util.Arrays.fill(confidence,1);
        short[] source=coarse==null?new short[w*h]:coarse,reference=cachedReference==null?referenceLuma(ref,w,h,check):cachedReference;
        if(coarse==null)ParallelBands.sum(w,h,(start,end)->{for(int y=start;y<end;y++){check.run();for(int x=0;x<w;x++)source[y*w+x]=(short)src.luma(x,y);}return 0;});
        if(NativeRegistration.run(reference,source,w,h,left,top,gx,gy,nx,ny,dx,dy,confidence)){check.run();return;}
        java.util.Arrays.fill(dx,0);java.util.Arrays.fill(dy,0);java.util.Arrays.fill(confidence,1);
        short[] a=smooth(reference,w,h),b=smooth(source,w,h);
        for(int j=0;j<ny;j++){check.run();for(int i=0;i<nx;i++){int x=(gx+i)*CELL-left,y=(gy+j)*CELL-top,k=j*nx+i;if(x<R+8||y<R+8||x>=w-R-8||y>=h-R-8)continue;
            double energy=0;int n=0;for(int yy=y-R;yy<=y+R;yy+=3)for(int xx=x-R;xx<=x+R;xx+=3){int p=yy*w+xx;energy+=Math.abs(a[p-2]-a[p+2])+Math.abs(a[p-2*w]-a[p+2*w]);n++;}energy/=n;if(energy<4)continue;
            double base=cost(a,b,w,h,x,y,0,0),best=base,bx=0,by=0;if(!Double.isFinite(base))continue;
            for(double step:new double[]{4,2,1,.5,.25}){double cx=bx,cy=by;for(int v=-1;v<=1;v++)for(int u=-1;u<=1;u++){double tx=cx+u*step,ty=cy+v*step;if(Math.abs(tx)>7||Math.abs(ty)>7)continue;double c=cost(a,b,w,h,x,y,tx,ty)+.12*Math.hypot(tx,ty);if(c<best){best=c;bx=tx;by=ty;}}}
            // Do not shrink a well-supported displacement to zero; reject uncertain matches instead.
            double evidence=base-best;if(evidence>.25&&evidence>base*.045){dx[k]=(float)bx;dy[k]=(float)by;}
            // Structured residual, normalized by local contrast. Flat patches keep temporal averaging.
            confidence[k]=(float)Math.max(.18,Math.min(1,1-(best-Math.max(2.5,energy*.09))/Math.max(5,energy*.48)));
        }}
    }
    static short[] referenceLuma(int[] ref,int w,int h,Runnable check){short[] result=new short[w*h];ParallelBands.sum(w,h,(start,end)->{for(int y=start;y<end;y++){check.run();for(int i=y*w;i<(y+1)*w;i++)result[i]=(short)NoiseMap.luma(ref[i]);}return 0;});return result;}
    private static short[] smooth(short[] p,int w,int h){short[] out=p.clone();for(int y=1;y<h-1;y++)for(int x=1;x<w-1;x++){int i=y*w+x;if(p[i]<0||p[i-1]<0||p[i+1]<0||p[i-w]<0||p[i+w]<0){out[i]=-1;continue;}out[i]=(short)((4*p[i]+p[i-1]+p[i+1]+p[i-w]+p[i+w]+4)/8);}return out;}
    private static double sample(short[] b,int w,int h,double x,double y){if(x<0||y<0||x>=w-1||y>=h-1)return -1;int i=(int)x,j=(int)y,k=j*w+i;int a=b[k],c=b[k+1],d=b[k+w],e=b[k+w+1];if(Math.min(Math.min(a,c),Math.min(d,e))<0)return -1;double u=x-i,v=y-j;return (1-v)*(a+(c-a)*u)+v*(d+(e-d)*u);}
    private static double cost(short[] a,short[] b,int w,int h,int x,int y,double dx,double dy){double sum=0;int n=0;for(int yy=y-R;yy<=y+R;yy+=4)for(int xx=x-R;xx<=x+R;xx+=4){double p=sample(b,w,h,xx+dx,yy+dy);if(p<0)continue;sum+=Math.min(30,Math.abs(a[yy*w+xx]-p));n++;}return n<25?Double.POSITIVE_INFINITY:sum/n;}
    private float value(float[] a,double x,double y){double u=x/CELL-gx,v=y/CELL-gy;int i=Math.max(0,Math.min(nx-2,(int)Math.floor(u))),j=Math.max(0,Math.min(ny-2,(int)Math.floor(v)));float f=(float)Math.max(0,Math.min(1,u-i)),g=(float)Math.max(0,Math.min(1,v-j));return (1-g)*((1-f)*a[j*nx+i]+f*a[j*nx+i+1])+g*((1-f)*a[(j+1)*nx+i]+f*a[(j+1)*nx+i+1]);}
    public float x(double x,double y){return value(dx,x,y);}public float y(double x,double y){return value(dy,x,y);}public float confidence(double x,double y){return value(confidence,x,y);}
}
