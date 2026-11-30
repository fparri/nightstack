package it.nightstack.camera;
/** Local structure tensor: orientation and confidence of edges, from JPEG luminance. */
final class DirectionMap {
    private final int w,h,nx,ny; private final float[] xx,xy,yy;
    private static final int CELL=16;
    DirectionMap(int[] a,int w,int h){this.w=w;this.h=h;nx=(w+CELL-1)/CELL;ny=(h+CELL-1)/CELL;xx=new float[nx*ny];xy=new float[nx*ny];yy=new float[nx*ny];
        for(int j=0;j<ny;j++)for(int i=0;i<nx;i++){double sxx=0,sxy=0,syy=0;int n=0;
            for(int y=Math.max(1,j*CELL);y<Math.min(h-1,(j+1)*CELL);y+=2)for(int x=Math.max(1,i*CELL);x<Math.min(w-1,(i+1)*CELL);x+=2){int k=y*w+x;double gx=(NoiseMap.luma(a[k+1])-NoiseMap.luma(a[k-1]))*.5,gy=(NoiseMap.luma(a[k+w])-NoiseMap.luma(a[k-w]))*.5;sxx+=gx*gx;sxy+=gx*gy;syy+=gy*gy;n++;}
            double sum=sxx+syy+Math.max(1,n)*24;int k=j*nx+i;xx[k]=(float)((sxx-syy)/sum);xy[k]=(float)(2*sxy/sum);yy[k]=(float)((sxx+syy)/sum);
        }}
    private float sample(float[] a,int x,int y){float u=Math.max(0,Math.min(nx-1,(x+.5f)/CELL-.5f)),v=Math.max(0,Math.min(ny-1,(y+.5f)/CELL-.5f));int i=(int)u,j=(int)v,i1=Math.min(nx-1,i+1),j1=Math.min(ny-1,j+1);u-=i;v-=j;return (1-v)*((1-u)*a[j*nx+i]+u*a[j*nx+i1])+v*((1-u)*a[j1*nx+i]+u*a[j1*nx+i1]);}
    float axisX(int x,int y){return sample(xx,x,y);}
    float axisXY(int x,int y){return sample(xy,x,y);}
    int columns(){return nx;} int rows(){return ny;} float[] grid(){return xx;}
    // Smooth residuals preferentially along an edge, not across it.
    int residual(int x,int y,int center,int left,int right,int up,int down){float d=sample(xx,x,y);float horizontal=1-.8f*d,vertical=1+.8f*d;return Math.round((4*center+horizontal*(left+right)+vertical*(up+down))/8);}
    // Directional penalty for interpolation across the dominant gradient.
    float coherence(int x,int y){return Math.min(1,(float)Math.hypot(sample(xx,x,y),sample(xy,x,y)));}
}
