import it.nightstack.camera.Fusion;
import java.util.Random;

public class FusionTest {
    static final int W=320,H=240;
    static final int[] truth=new int[W*H];
    static int rgb(int v){v=Math.max(0,Math.min(255,v));return 0xff000000|v<<16|v<<8|v;}
    static int val(int v){return v&255;}
    static int[] frame(int dx,int dy,long seed,int noise,boolean moving){
        Random r=new Random(seed);int[] a=new int[W*H];
        for(int y=0;y<H;y++)for(int x=0;x<W;x++){
            int sx=Math.max(0,Math.min(W-1,x-dx)),sy=Math.max(0,Math.min(H-1,y-dy));int v=val(truth[sy*W+sx]);
            if(moving&&x>100&&x<145&&y>80&&y<130)v=230;
            a[y*W+x]=rgb(v+(int)Math.round(r.nextGaussian()*noise));
        }return a;
    }
    static double mse(int[] a){double e=0;int n=0;for(int y=30;y<H-30;y++)for(int x=30;x<W-30;x++){int d=val(a[y*W+x])-val(truth[y*W+x]);e+=d*d;n++;}return e/n;}
    static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    static int[] exposed(double ev){int[] a=new int[W*H];for(int y=0;y<H;y++)for(int x=0;x<W;x++){double v=x>260?2.0:x>210?1.25:0.18+0.07*Math.sin(x*.1)+0.045*Math.cos(y*.13);v=Math.min(1,v*Math.pow(2,ev));a[y*W+x]=rgb((int)Math.round(255*(v<=.0031308?12.92*v:1.055*Math.pow(v,1/2.4)-.055)));}return a;}
    // Simulate JPEG local tone changes on a smooth patch. A hard block mask
    // introduces artificial seams at multiples of 32, although the inputs are smooth.
    static void hdrSeamRegression(){
        int[] a=new int[W*H],b=new int[W*H];
        for(int y=0;y<H;y++)for(int x=0;x<W;x++){
            boolean patch=x>=64&&x<224&&y>=64&&y<160;
            int v=patch?100:95+(int)(24*Math.sin(x*.14)+21*Math.cos(y*.11)+12*Math.sin((x+y)*.17));
            a[y*W+x]=rgb(v);b[y*W+x]=rgb(v+(patch?10+(x-64)/4:0));
        }
        Fusion f=new Fusion(a,W,H,Fusion.Mode.HDR);check(f.add(b,0),"HDR seam frame rejected");
        int[] out=f.finish();int seam=0;
        for(int x=96;x<=192;x+=32)for(int y=80;y<144;y++)seam=Math.max(seam,Math.abs(val(out[y*W+x])-val(out[y*W+x-1])));
        System.out.println("HDR maximum artificial tile-boundary jump: "+seam);
        check(seam<=4,"HDR artificial block boundary: "+seam);
    }
    public static void main(String[] args){
        for(int y=0;y<H;y++)for(int x=0;x<W;x++)truth[y*W+x]=rgb(42+(int)(18*Math.sin(x*.12)+13*Math.cos(y*.13))+(x>155?35:0)+(y>140?18:0));
        int[] first=frame(0,0,1,9,false); Fusion f=new Fusion(first,W,H);
        int[][] offsets={{3,-2},{-4,5},{8,6},{-5,-4},{2,3},{0,0},{-3,1}};
        for(int i=0;i<offsets.length;i++)check(f.add(frame(offsets[i][0],offsets[i][1],i+2,9,false)),"frame rejected: "+i);
        int[] natural=f.finish(false), night=f.finish(true);
        double before=mse(first),after=mse(natural);check(after<before*.65,"insufficient noise reduction");
        check(val(night[100*W+75])>val(natural[100*W+75]),"night lift absent");
        check(!f.add(new int[42]),"invalid size accepted");
        Fusion ghost=new Fusion(frame(0,0,23,0,false),W,H);check(ghost.add(frame(0,0,24,0,true)),"partial frame rejected");int[] clean=ghost.finish(false);check(Math.abs(val(clean[105*W+120])-val(truth[105*W+120]))<=2,"moving object leaked into output");
        Fusion single=new Fusion(truth.clone(),W,H);check(mse(single.finish(false))<1,"single-frame colors corrupted");

        // Noise and detail are separate processing modes, with bounded spatial filters.
        Fusion denoise=new Fusion(first,W,H,Fusion.Mode.DENOISE);
        Fusion detail=new Fusion(first,W,H,Fusion.Mode.DETAIL);
        for(int i=0;i<offsets.length;i++){int[] a=frame(offsets[i][0],offsets[i][1],i+2,9,false);check(denoise.add(a),"denoise rejected");check(detail.add(a),"detail rejected");}
        double noiseMse=mse(denoise.finish());check(noiseMse<after,"spatial denoise did not improve synthetic MSE");
        int[] edge=new int[W*H];for(int y=0;y<H;y++)for(int x=0;x<W;x++)edge[y*W+x]=rgb(x<W/2?65:135);
        Fusion sharp=new Fusion(edge,W,H,Fusion.Mode.DETAIL);int[] enhanced=sharp.finish();check(val(enhanced[W*100+W/2])-val(enhanced[W*100+W/2-1])>70,"detail did not enhance edge");
        // Synthetic linear-light scene with two distinct highlights clipped at baseline.
        int[] base=exposed(0),low=exposed(-1.5),high=exposed(1.5);
        Fusion hdr=new Fusion(base,W,H,Fusion.Mode.HDR);check(hdr.add(low,-1.5),"HDR low frame rejected");check(hdr.add(high,1.5),"HDR high frame rejected");int[] hdrOut=hdr.finish();
        int hi1=100*W+230,hi2=100*W+280;
        check(val(base[hi1])==255&&val(base[hi2])==255,"synthetic highlights not clipped");check(val(hdrOut[hi2])-val(hdrOut[hi1])>5,"HDR did not separate clipped highlights");check(hdr.bracketed()==2,"HDR bracketing count incorrect");
        Fusion ignored=new Fusion(base,W,H,Fusion.Mode.HDR);ignored.add(base.clone(),-1.5);check(ignored.bracketed()==0,"ignored compensation counted as distinct exposure");
        hdrSeamRegression();
        System.out.printf("PASS: anti-rumore MSE %.2f -> %.2f; detail edge enhanced; HDR clipped highlights %d/%d -> %d/%d; ignored EV detected.%n",after,noiseMse,val(base[hi1]),val(base[hi2]),val(hdrOut[hi1]),val(hdrOut[hi2]));
        System.out.printf("PASS: MSE %.2f -> %.2f; %d frames; night lift, moving object and invalid size checks passed.%n",before,after,f.accepted());
    }
}
