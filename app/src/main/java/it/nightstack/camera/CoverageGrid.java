package it.nightstack.camera;
/** Coarse coverage map: mean accumulated temporal weight per 128-pixel cell.
 * It is a measure of support, not a probability or independently measured SNR. */
public final class CoverageGrid {
    public static final int CELL=128;
    public final int cols,rows;public final double[] values;
    public CoverageGrid(int w,int h){cols=(w+CELL-1)/CELL;rows=(h+CELL-1)/CELL;values=new double[cols*rows];}
    public void add(Fusion f,int x,int y,int left,int top,int w,int h){
        // Tile origins are multiples of CELL, except for the right/bottom extent.
        for(int j=0;j<h;j+=CELL)for(int i=0;i<w;i+=CELL)values[((y+j)/CELL)*cols+(x+i)/CELL]=f.meanWeight(left+i,top+j,Math.min(CELL,w-i),Math.min(CELL,h-j));
    }
}
