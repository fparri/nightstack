package it.nightstack.camera;
/** Local structure tensor: orientation and confidence of edges, from JPEG luminance. */
final class DirectionMap {
    private final int w,h,nx,ny; private final float[] xx,xy,yy;
    private static final int CELL=16;private final int[] ix,ix1,iy,iy1;private final float[] fx,fy;
    DirectionMap(int[] a,int w,int h){this.w=w;this.h=h;nx=(w+CELL-1)/CELL;ny=(h+CELL-1)/CELL;xx=new float[nx*ny];xy=new float[nx*ny];yy=new float[nx*ny];ix=new int[w];ix1=new int[w];fx=new float[w];iy=new int[h];iy1=new int[h];fy=new float[h];for(int x=0;x<w;x++){float u=Math.max(0,Math.min(nx-1,(x+.5f)/CELL-.5f));ix[x]=(int)u;ix1[x]=Math.min(nx-1,ix[x]+1);fx[x]=u-ix[x];}for(int y=0;y<h;y++){float v=Math.max(0,Math.min(ny-1,(y+.5f)/CELL-.5f));iy[y]=(int)v;iy1[y]=Math.min(ny-1,iy[y]+1);fy[y]=v-iy[y];}
        for(int j=0;j<ny;j++)for(int i=0;i<nx;i++){double sxx=0,sxy=0,syy=0;int n=0;
            for(int y=Math.max(1,j*CELL);y<Math.min(h-1,(j+1)*CELL);y+=2)for(int x=Math.max(1,i*CELL);x<Math.min(w-1,(i+1)*CELL);x+=2){int k=y*w+x;double gx=(NoiseMap.luma(a[k+1])-NoiseMap.luma(a[k-1]))*.5,gy=(NoiseMap.luma(a[k+w])-NoiseMap.luma(a[k-w]))*.5;sxx+=gx*gx;sxy+=gx*gy;syy+=gy*gy;n++;}
            double sum=sxx+syy+Math.max(1,n)*24;int k=j*nx+i;xx[k]=(float)((sxx-syy)/sum);xy[k]=(float)(2*sxy/sum);yy[k]=(float)((sxx+syy)/sum);
        }}
    private float sample(float[] a,int x,int y){x=Math.max(0,Math.min(w-1,x));y=Math.max(0,Math.min(h-1,y));int i=ix[x],j=iy[y],i1=ix1[x],j1=iy1[y];float u=fx[x],v=fy[y];return (1-v)*((1-u)*a[j*nx+i]+u*a[j*nx+i1])+v*((1-u)*a[j1*nx+i]+u*a[j1*nx+i1]);}
    float axisX(int x,int y){return sample(xx,x,y);}
    float axisXY(int x,int y){return sample(xy,x,y);}
    int columns(){return nx;} int rows(){return ny;} float[] grid(){return xx;}
    // Smooth residuals preferentially along an edge, not across it.
    int residual(int x,int y,int center,int left,int right,int up,int down){return residualWithAxis(sample(xx,x,y),center,left,right,up,down);}
    static int residualWithAxis(float d,int center,int left,int right,int up,int down){float horizontal=1-.8f*d,vertical=1+.8f*d;return Math.round((4*center+horizontal*(left+right)+vertical*(up+down))/8);}
    // Directional penalty for interpolation across the dominant gradient.
    float coherence(int x,int y){return Math.min(1,(float)Math.hypot(sample(xx,x,y),sample(xy,x,y)));}
}
