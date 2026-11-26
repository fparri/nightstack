package it.nightstack.camera;

/** Robust spatial noise estimate in JPEG luma units; interpolated 32px grid.
 * Original implementation: directional second differences, MAD and texture guard. */
public final class NoiseMap {
    private final int nx,ny,cell; private final float[] sigma;
    public NoiseMap(int[] rgb,int w,int h){
        cell=32; nx=(w+cell-1)/cell;ny=(h+cell-1)/cell;sigma=new float[nx*ny];
        int[] horizontal=new int[511],vertical=new int[511];
        for(int j=0;j<ny;j++)for(int i=0;i<nx;i++){
            java.util.Arrays.fill(horizontal,0);java.util.Arrays.fill(vertical,0);int n=0;
            for(int y=Math.max(1,j*cell);y<Math.min(h-1,(j+1)*cell);y+=2)for(int x=Math.max(1,i*cell);x<Math.min(w-1,(i+1)*cell);x+=2){int k=y*w+x,l=luma(rgb[k]);horizontal[Math.abs(luma(rgb[k-1])+luma(rgb[k+1])-2*l)]++;vertical[Math.abs(luma(rgb[k-w])+luma(rgb[k+w])-2*l)]++;n++;}
            sigma[j*nx+i]=(float)Math.max(0.7,Math.min(24,Math.min(median(horizontal,n),median(vertical,n))/(.67449*Math.sqrt(6))));
        }
    }
    private static int median(int[] h,int n){int sum=0;for(int i=0;i<h.length;i++){sum+=h[i];if(sum>=(n+1)/2)return i;}return 0;}
    public float at(int x,int y){double u=Math.max(0,Math.min(nx-1,(x+.5)/cell-.5)),v=Math.max(0,Math.min(ny-1,(y+.5)/cell-.5));int i=(int)u,j=(int)v,i1=Math.min(nx-1,i+1),j1=Math.min(ny-1,j+1);float a=(float)(u-i),b=(float)(v-j);return (1-b)*((1-a)*sigma[j*nx+i]+a*sigma[j*nx+i1])+b*((1-a)*sigma[j1*nx+i]+a*sigma[j1*nx+i1]);}
    int columns(){return nx;} int rows(){return ny;} float[] grid(){return sigma;}
    static int luma(int p){return (77*((p>>16)&255)+150*((p>>8)&255)+29*(p&255))>>8;}
}
