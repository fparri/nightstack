package it.nightstack.camera;

/** Streaming edge-aware luma/chroma denoise and bounded adaptive unsharp masking. */
public final class AdaptiveDevelop {
    private static int clamp(int v){return Math.max(0,Math.min(255,v));}
    private static int rgb(int r,int g,int b){return 0xff000000|clamp(r)<<16|clamp(g)<<8|clamp(b);}
    public static void denoise(int[] a,int w,int h,int strength,Runnable check){
        if(strength<=0||w<5||h<5)return;NoiseMap noise=new NoiseMap(a,w,h);int[][] rows=new int[5][w];for(int j=0;j<5;j++)System.arraycopy(a,j*w,rows[j],0,w);
        for(int y=2;y<h-2;y++){check.run();for(int x=2;x<w-2;x++){
            int p=rows[2][x],l=NoiseMap.luma(p),pr=(p>>16)&255,pb=p&255;double sigma=noise.at(x,y),threshold=Math.max(11,4.0*sigma),sum=0,sl=0,sc=0,sr=0,sb=0;
            for(int j=-2;j<=2;j++)for(int i=-2;i<=2;i++){int q=rows[j+2][x+i],ql=NoiseMap.luma(q),diff=Math.abs(ql-l);double spatial=1.0/(1+i*i+j*j);double k=spatial*Math.max(0,1-diff/(threshold+1));sum+=k;sl+=k*ql;
                double kr=spatial*Math.max(0,1-diff/(threshold*1.7+5));sc+=kr;sr+=kr*(((q>>16)&255)-ql);sb+=kr*((q&255)-ql);}
            double mix=Math.min(1,strength/65.0),yl=l+mix*(sl/sum-l),cr=pr-l+mix*(sr/sc-(pr-l)),cb=pb-l+mix*(sb/sc-(pb-l));int r=(int)Math.round(yl+cr),b=(int)Math.round(yl+cb),g=(int)Math.round((256*yl-77*r-29*b)/150);a[y*w+x]=rgb(r,g,b);
        }if(y+3<h){int[] t=rows[0];System.arraycopy(rows,1,rows,0,4);rows[4]=t;System.arraycopy(a,(y+3)*w,t,0,w);}}
    }
    public static void sharpen(int[] a,int w,int h,int strength,Runnable check){if(strength<=0)return;NoiseMap noise=new NoiseMap(a,w,h);int[] prev=new int[w],cur=new int[w],next=new int[w];System.arraycopy(a,0,cur,0,w);System.arraycopy(a,w,next,0,w);for(int y=1;y<h-1;y++){check.run();int[] t=prev;prev=cur;cur=next;next=t;System.arraycopy(a,(y+1)*w,next,0,w);for(int x=1;x<w-1;x++){int p=cur[x],l=NoiseMap.luma(p);int blur=(4*l+2*(NoiseMap.luma(cur[x-1])+NoiseMap.luma(cur[x+1])+NoiseMap.luma(prev[x])+NoiseMap.luma(next[x]))+NoiseMap.luma(prev[x-1])+NoiseMap.luma(prev[x+1])+NoiseMap.luma(next[x-1])+NoiseMap.luma(next[x+1])+8)/16;double high=l-blur,threshold=Math.max(2,noise.at(x,y)*1.2);int delta=(int)Math.round(Math.copySign(Math.max(0,Math.abs(high)-threshold),high)*strength/100.0);delta=Math.max(-15,Math.min(15,delta));a[y*w+x]=rgb(((p>>16)&255)+delta,((p>>8)&255)+delta,(p&255)+delta);}}}
}
