package it.nightstack.camera;

/** Low-resolution Laplacian exposure fusion guide, inspired by Mertens.
 * Full-resolution radiance fusion remains authoritative; the guide only adjusts
 * the local tone gently, avoiding full-resolution pyramid memory overhead. */
final class ExposureGuide {
    interface PixelSampler {int get(int x,int y);}
    private final int w,h,step;private final int[] widths,heights;
    private final float[][] sum,weights;
    ExposureGuide(int w,int h){this.w=w;this.h=h;step=Math.max(1,(Math.max(w,h)+767)/768);int a=(w+step-1)/step,b=(h+step-1)/step;int levels=1;while(levels<6&&Math.min(a,b)>8){a=(a+1)/2;b=(b+1)/2;levels++;}widths=new int[levels];heights=new int[levels];sum=new float[levels][];weights=new float[levels][];a=(w+step-1)/step;b=(h+step-1)/step;for(int k=0;k<levels;k++){widths[k]=a;heights[k]=b;sum[k]=new float[a*b];weights[k]=new float[a*b];a=(a+1)/2;b=(b+1)/2;}}
    void add(PixelSampler sampler,PixelSampler reference,int[] norm,Runnable check){int a=widths[0],b=heights[0];float[] l=new float[a*b],weight=new float[a*b];for(int y=0;y<b;y++){check.run();for(int x=0;x<a;x++){int sx=Math.min(w-1,x*step+step/2),sy=Math.min(h-1,y*step+step/2),p=sampler.get(sx,sy),q=reference.get(sx,sy),i=y*a+x;if(p<0){l[i]=NoiseMap.luma(q)/255f;continue;}int lum=NoiseMap.luma(p);l[i]=lum/255f;int r=(p>>16)&255,g=(p>>8)&255,bl=p&255;float sat=(Math.max(r,Math.max(g,bl))-Math.min(r,Math.min(g,bl)))/255f;double e=(l[i]-.5)/.24;double confidence=1;if(norm!=null){int nl=(77*norm[r]+150*norm[g]+29*norm[bl])>>8;int ql=NoiseMap.luma(q);confidence=Math.max(0,1-Math.max(0,Math.abs(ql-nl)-12)/35.0);}weight[i]=(float)((.15+sat)*Math.exp(-.5*e*e)*confidence+.00001);}}
        // Contrast multiplies exposure and saturation preference; Gaussian weights at each scale.
        for(int y=1;y<b-1;y++)for(int x=1;x<a-1;x++){int i=y*a+x;weight[i]*=.025f+Math.abs(4*l[i]-l[i-1]-l[i+1]-l[i-a]-l[i+a]);}
        for(int k=0;k<sum.length;k++){float[] lower=k+1<sum.length?down(l,widths[k],heights[k],widths[k+1],heights[k+1]):null;for(int y=0;y<heights[k];y++)for(int x=0;x<widths[k];x++){int i=y*widths[k]+x;float band=l[i]-(lower==null?0:sample(lower,widths[k+1],heights[k+1],x*.5,y*.5));sum[k][i]+=band*weight[i];weights[k][i]+=weight[i];}if(lower!=null){weight=down(weight,widths[k],heights[k],widths[k+1],heights[k+1]);l=lower;}}
    }
    private static float[] down(float[] a,int w,int h,int dw,int dh){float[] out=new float[dw*dh];int[] k={1,2,1};for(int y=0;y<dh;y++)for(int x=0;x<dw;x++){float s=0;for(int j=-1;j<=1;j++)for(int i=-1;i<=1;i++)s+=k[i+1]*k[j+1]*a[Math.max(0,Math.min(h-1,2*y+j))*w+Math.max(0,Math.min(w-1,2*x+i))];out[y*dw+x]=s/16;}return out;}
    private static float sample(float[] a,int w,int h,double x,double y){x=Math.max(0,Math.min(w-1,x));y=Math.max(0,Math.min(h-1,y));int i=(int)x,j=(int)y,i1=Math.min(w-1,i+1),j1=Math.min(h-1,j+1);float u=(float)(x-i),v=(float)(y-j);return (1-v)*((1-u)*a[j*w+i]+u*a[j*w+i1])+v*((1-u)*a[j1*w+i]+u*a[j1*w+i1]);}
    void apply(int[] out,int intensity,Runnable check){float[] g=null;for(int k=sum.length-1;k>=0;k--){float[] a=new float[sum[k].length];for(int y=0;y<heights[k];y++)for(int x=0;x<widths[k];x++){int i=y*widths[k]+x;a[i]=sum[k][i]/Math.max(.000001f,weights[k][i])+(g==null?0:sample(g,widths[k+1],heights[k+1],x*.5,y*.5));}g=a;}
        int gw=widths[0],gh=heights[0];float[] base=new float[gw*gh];for(int y=0;y<gh;y++)for(int x=0;x<gw;x++)base[y*gw+x]=NoiseMap.luma(out[Math.min(h-1,y*step+step/2)*w+Math.min(w-1,x*step+step/2)])/255f;
        for(int i=0;i<g.length;i++)g[i]=(float)Math.max(-5,Math.min(5,255*(g[i]-base[i])*.12*intensity/100.0));
        for(int y=0;y<h;y++){check.run();for(int x=0;x<w;x++){int i=y*w+x,p=out[i],d=Math.round(sample(g,gw,gh,(x-step/2.0)/step,(y-step/2.0)/step));out[i]=0xff000000|clip(((p>>16)&255)+d)<<16|clip(((p>>8)&255)+d)<<8|clip((p&255)+d);}}
    }
    private static int clip(int v){return Math.max(0,Math.min(255,v));}
}
