package it.nightstack.camera;

/** Robust spatial noise estimate in JPEG luma units; interpolated 32px grid.
 * Original implementation: directional second differences, MAD and texture guard. */
public final class NoiseMap {
    private final int nx,ny,cell; private final float[] sigma;private final int[] ix,ix1,iy,iy1;private final float[] fx,fy;
    public NoiseMap(int[] rgb,int w,int h){
        cell=32; nx=(w+cell-1)/cell;ny=(h+cell-1)/cell;sigma=new float[nx*ny];
        ix=new int[w];ix1=new int[w];fx=new float[w];iy=new int[h];iy1=new int[h];fy=new float[h];
        for(int x=0;x<w;x++){double u=Math.max(0,Math.min(nx-1,(x+.5)/cell-.5));ix[x]=(int)u;ix1[x]=Math.min(nx-1,ix[x]+1);fx[x]=(float)(u-ix[x]);}
        for(int y=0;y<h;y++){double v=Math.max(0,Math.min(ny-1,(y+.5)/cell-.5));iy[y]=(int)v;iy1[y]=Math.min(ny-1,iy[y]+1);fy[y]=(float)(v-iy[y]);}
        int[] horizontal=new int[511],vertical=new int[511];
        for(int j=0;j<ny;j++)for(int i=0;i<nx;i++){
            java.util.Arrays.fill(horizontal,0);java.util.Arrays.fill(vertical,0);int n=0;
            for(int y=Math.max(1,j*cell);y<Math.min(h-1,(j+1)*cell);y+=2)for(int x=Math.max(1,i*cell);x<Math.min(w-1,(i+1)*cell);x+=2){int k=y*w+x,l=luma(rgb[k]);horizontal[Math.abs(luma(rgb[k-1])+luma(rgb[k+1])-2*l)]++;vertical[Math.abs(luma(rgb[k-w])+luma(rgb[k+w])-2*l)]++;n++;}
            sigma[j*nx+i]=(float)Math.max(0.7,Math.min(24,Math.min(median(horizontal,n),median(vertical,n))/(.67449*Math.sqrt(6))));
        }
    }
    private static int median(int[] h,int n){int sum=0;for(int i=0;i<h.length;i++){sum+=h[i];if(sum>=(n+1)/2)return i;}return 0;}
    public float at(int x,int y){x=Math.max(0,Math.min(ix.length-1,x));y=Math.max(0,Math.min(iy.length-1,y));int i=ix[x],i1=ix1[x],j=iy[y],j1=iy1[y];float a=fx[x],b=fy[y];return (1-b)*((1-a)*sigma[j*nx+i]+a*sigma[j*nx+i1])+b*((1-a)*sigma[j1*nx+i]+a*sigma[j1*nx+i1]);}
    int columns(){return nx;} int rows(){return ny;} float[] grid(){return sigma;}
    static int luma(int p){return (77*((p>>16)&255)+150*((p>>8)&255)+29*(p&255))>>8;}
}
