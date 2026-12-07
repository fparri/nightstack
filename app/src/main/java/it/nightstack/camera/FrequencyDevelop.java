package it.nightstack.camera;
/** Corroborated reference detail recovery and bounded local tone mapping.
 * The reference contributes only a band-pass residual supported by the fused image.
 * Row buffering avoids full-frame temporaries. */
final class FrequencyDevelop {
    private static int clip(int v){return Math.max(0,Math.min(255,v));}
    private static int lum(int p){return NoiseMap.luma(p);}
    private static int shift(int p,int d){return 0xff000000|clip(((p>>16)&255)+d)<<16|clip(((p>>8)&255)+d)<<8|clip((p&255)+d);}
    static void apply(int[] fused,int[] ref,int w,int h,int[] tone,NoiseMap noise,int sharp,boolean night,Runnable check){
        if(w<17||h<17)return;byte[] refLuma=new byte[ref.length];for(int i=0;i<ref.length;i++){if(i%w==0)check.run();refLuma[i]=(byte)lum(ref[i]);}int radius=8;int[][] rows=new int[2*radius+1][w];for(int k=-radius;k<=radius;k++)System.arraycopy(fused,Math.max(0,Math.min(h-1,k))*w,rows[k+radius],0,w);
        for(int y=0;y<h;y++){check.run();for(int x=0;x<w;x++){int p=rows[radius][x],v=lum(p);int x1=Math.max(0,x-2),x2=Math.min(w-1,x+2),y1=Math.max(0,y-2),y2=Math.min(h-1,y+2);int rr=refLuma[y*w+x]&255;int rp=((refLuma[y*w+x1]&255)+(refLuma[y*w+x2]&255)+(refLuma[y1*w+x]&255)+(refLuma[y2*w+x]&255)+2)/4;int fp=(lum(rows[radius][x1])+lum(rows[radius][x2])+lum(rows[radius-2][x])+lum(rows[radius+2][x])+2)/4;
            // Tone-mapped reference luma is an approximation; require same-sign evidence at both scales.
            double r=tone[rr]-tone[rp],f=v-fp,sigma=noise.at(x,y)*Math.max(1,(tone[Math.min(255,rr+4)]-tone[Math.max(0,rr-4)])/8.0);double delta=0;
            if(r*f>0&&Math.abs(r)>Math.max(3,2.4*sigma)&&Math.abs(f)>Math.max(2,.8*sigma)){double excess=Math.max(0,Math.abs(r)-Math.abs(f));delta=Math.copySign(Math.min(night?7:10,excess)*(night?(.12+.28*sharp/100.0):(.20+.40*sharp/100.0)),r);}
            if(night){int a=Math.max(0,x-radius),b=Math.min(w-1,x+radius);double base=(4*v+lum(rows[0][x])+lum(rows[2*radius][x])+lum(rows[radius][a])+lum(rows[radius][b]))/8.0;double contrast=v-base;double t=Math.max(0,Math.min(1,(Math.abs(contrast)-Math.max(1,sigma))/(5+sigma)));delta+=.12*t*contrast*(1-v/255.0);}
            fused[y*w+x]=shift(p,(int)Math.round(Math.max(-8,Math.min(8,delta))));
        }if(y+1<h){int[] first=rows[0];System.arraycopy(rows,1,rows,0,rows.length-1);rows[rows.length-1]=first;if(y+radius+1<h)System.arraycopy(fused,(y+radius+1)*w,first,0,w);else System.arraycopy(rows[rows.length-2],0,first,0,w);}}
    }
}
