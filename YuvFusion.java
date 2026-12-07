package it.nightstack.camera;

/** Independent code-space YUV fusion. Y is full-resolution; U/V sums occupy the
 * native 4:2:0 grid. Local directional MAD, confidence and robust residual gates
 * limit ghosting. No claim of RAW linearity or equivalence to SABRE. */
final class YuvFusion {
    private final int w,h,cw,ch; private final int[] ref;
    private final float[] ySum,yWeight,yWeightSq,uSum,vSum,cWeight;
    private final NoiseMap noise; private final float[] sigmaU,sigmaV; private final int nx,ny;
    private final int ghost;private final double[] threshold;private final float[] weights;
    YuvFusion(int[] base,int w,int h,int ghost){this(base,w,h,ghost,false);}
    YuvFusion(int[] base,int w,int h,int ghost,boolean adaptive){this(base,w,h,ghost,adaptive,gray(base));}
    YuvFusion(int[] base,int w,int h,int ghost,boolean adaptive,int[] referenceGray){
        if(base.length!=w*h||(w&1)!=0||(h&1)!=0)throw new IllegalArgumentException("even YUV tile");
        this.ref=base;this.w=w;this.h=h;this.ghost=ghost;cw=w/2;ch=h/2;
        ySum=new float[w*h];yWeight=new float[w*h];yWeightSq=adaptive?new float[w*h]:null;uSum=new float[cw*ch];vSum=new float[cw*ch];cWeight=new float[cw*ch];
        if(referenceGray.length!=base.length)throw new IllegalArgumentException("reference luma size");noise=new NoiseMap(referenceGray,w,h);nx=(cw+15)/16;ny=(ch+15)/16;sigmaU=new float[nx*ny];sigmaV=new float[nx*ny];
        int[] u=new int[cw*ch],v=new int[cw*ch];for(int j=0;j<h;j++)for(int i=0;i<w;i++){int k=j*w+i;ySum[k]=base[k]>>16&255;yWeight[k]=1;if(yWeightSq!=null)yWeightSq[k]=1;}
        for(int j=0;j<ch;j++)for(int i=0;i<cw;i++){int k=j*cw+i,p=base[2*j*w+2*i];u[k]=p>>8&255;v[k]=p&255;uSum[k]=u[k];vSum[k]=v[k];cWeight[k]=1;}
        mad(u,sigmaU);mad(v,sigmaV);weights=new float[w*h];threshold=new double[w*h];for(int j=0;j<h;j++)for(int i=0;i<w;i++)threshold[j*w+i]=Math.max(3,2.1*noise.at(i,j)+2)*(1.3-.006*ghost);
    }
    static int[] gray(int[] packed){int[] a=new int[packed.length];for(int i=0;i<a.length;i++)a[i]=(packed[i]>>16&255)*0x010101;return a;}
    private void mad(int[] p,float[] out){int[] a=new int[511],b=new int[511];for(int j=0;j<ny;j++)for(int i=0;i<nx;i++){java.util.Arrays.fill(a,0);java.util.Arrays.fill(b,0);int n=0;for(int y=Math.max(1,j*16);y<Math.min(ch-1,(j+1)*16);y++)for(int x=Math.max(1,i*16);x<Math.min(cw-1,(i+1)*16);x++){int k=y*cw+x;a[Math.abs(p[k-1]+p[k+1]-2*p[k])]++;b[Math.abs(p[k-cw]+p[k+cw]-2*p[k])]++;n++;}out[j*nx+i]=(float)Math.max(1,Math.min(28,Math.min(median(a,n),median(b,n))/1.652));}}
    private static int median(int[] a,int n){int s=0;for(int i=0;i<a.length;i++){s+=a[i];if(s*2>=n)return i;}return 0;}
    private static double gate(double d,double t){if(d>=3*t)return 0;double z=d/(3*t);double a=1-z*z;return a*a;}
    private int y(int i){return ref[i]>>16&255;}
    private static int clip(int v,int n){return Math.max(0,Math.min(n-1,v));}
    void add(int[] p,byte[] conf,double reliability,Runnable check){
        // Residual in a 3-sample directional stencil; use the weaker reference
        // gradient as the tangent. An individual residual guard prevents bleed.
        check.run();if(NativeRegistration.accumulateYuv(ref,p,conf,w,h,reliability,threshold,sigmaU,sigmaV,ySum,yWeight,yWeightSq,uSum,vSum,cWeight,weights)){check.run();return;}java.util.Arrays.fill(weights,0);
        for(int j=0;j<h;j++){check.run();for(int i=0;i<w;i++){int k=j*w+i;if(p[k]<0)continue;int l=j*w+clip(i-1,w),r=j*w+clip(i+1,w),t=clip(j-1,h)*w+i,b=clip(j+1,h)*w+i;int z=p[k]>>16&255,refY=y(k);double d=z-refY;
            int a=Math.abs(y(l)-y(r))<=Math.abs(y(t)-y(b))?l:t, c=a==l?r:b;
            double sum=d;int n=1;if(p[a]>=0){sum+=(p[a]>>16&255)-y(a);n++;}if(p[c]>=0){sum+=(p[c]>>16&255)-y(c);n++;}
            double threshold=this.threshold[k];double quality=(conf==null?1:(conf[k]&255)/255.0)*reliability;
            double weight=quality*gate(Math.abs(d),threshold*1.6)*gate(Math.abs(sum/n),threshold);
            if(yWeight[k]>=2)weight*=gate(Math.abs(z-ySum[k]/yWeight[k]),threshold*1.8);
            weights[k]=(float)weight;ySum[k]+=weight*z;yWeight[k]+=weight;if(yWeightSq!=null)yWeightSq[k]+=weight*weight;
        }}
        for(int j=0;j<ch;j++){check.run();for(int i=0;i<cw;i++){int k=j*cw+i,q=2*j*w+2*i,g=(j/16)*nx+i/16;double ws=0,us=0,vs=0;
            for(int dy=0;dy<2;dy++)for(int dx=0;dx<2;dx++){int m=q+dy*w+dx;if(p[m]<0)continue;double a=weights[m];int u=p[m]>>8&255,v=p[m]&255;a*=gate(Math.abs(u-uSum[k]/cWeight[k]),3+2*sigmaU[g])*gate(Math.abs(v-vSum[k]/cWeight[k]),3+2*sigmaV[g]);ws+=a;us+=a*u;vs+=a*v;}
            uSum[k]+=us*.25;vSum[k]+=vs*.25;cWeight[k]+=ws*.25;
        }}
    }
    double meanWeight(int l,int t,int ww,int hh){double s=0;for(int j=t;j<t+hh;j++)for(int i=l;i<l+ww;i++)s+=yWeight[j*w+i];return s/(ww*hh);}
    private double chroma(float[] sum,int x,int y){int a=x/2,b=y/2;return sum[b*cw+a]/cWeight[b*cw+a];}
    private static float clamp(double v){return (float)Math.max(0,Math.min(255,v));}
    private static int rgb(float r,float g,float b){return 0xff000000|Math.round(r)<<16|Math.round(g)<<8|Math.round(b);}
    int[] finish(Nv21Source.Range range,Fusion.Options opt,int median,int p95,double tint,Fusion.StageSink stages,Runnable check){return finish(range,opt,median,p95,tint,null,stages,check);}
    int[] finish(Nv21Source.Range range,Fusion.Options opt,int median,int p95,double tint,NightDevelop.Region grid,Fusion.StageSink stages,Runnable check){
        int[] out=new int[w*h];float[] r=new float[out.length],g=new float[out.length],b=new float[out.length];
        float[] filteredY=null,filteredU=null,filteredV=null;
        if(opt.adaptiveSpatial&&opt.noise>0&&yWeightSq!=null){filteredY=new float[w*h];filteredU=new float[cw*ch];filteredV=new float[cw*ch];for(int k=0;k<filteredY.length;k++)filteredY[k]=ySum[k]/yWeight[k];for(int k=0;k<filteredU.length;k++){filteredU[k]=uSum[k]/cWeight[k];filteredV[k]=vSum[k]/cWeight[k];}AdaptiveYuvDevelop.filter(filteredY,filteredU,filteredV,yWeight,yWeightSq,cWeight,noise,sigmaU,sigmaV,nx,w,h,opt.noise,opt.chromaMethod,check);}
        for(int j=0;j<h;j++){check.run();for(int i=0;i<w;i++){int k=j*w+i,c=j/2*cw+i/2;double z=filteredY==null?ySum[k]/yWeight[k]:filteredY[k],u=(filteredU==null?chroma(uSum,i,j):filteredU[c])-128,v=(filteredV==null?chroma(vSum,i,j):filteredV[c])-128;if(range==Nv21Source.Range.LIMITED){z=Math.max(0,z-16)*255/219;u*=255/224.;v*=255/224.;}r[k]=clamp(z+1.402*v);g[k]=clamp(z-.344136*u-.714136*v);b[k]=clamp(z+1.772*u);out[k]=rgb(r[k],g[k],b[k]);}}
        if(grid==null)grid=new NightDevelop.SceneGrid(out,w,h,median,p95).region(0,0,w,h);int[] curve=NightDevelop.sceneCurve(median,p95,opt.nightIso,opt.nightExposure,opt.adaptiveNight,grid.grid);int finalNoise=NightDevelop.sceneNoise(opt.noise,grid,opt.nightExposure),finalSharp=NightDevelop.sceneSharp(opt.sharp,grid,opt.nightExposure);
        if(stages!=null){
            // Stage 0 must remain neutral temporal fusion, even when spatial prefilter is enabled.
            if(filteredY!=null){int[] neutral=new int[out.length];for(int j=0;j<h;j++){check.run();for(int i=0;i<w;i++){int k=j*w+i;double z=ySum[k]/yWeight[k],u=chroma(uSum,i,j)-128,v=chroma(vSum,i,j)-128;if(range==Nv21Source.Range.LIMITED){z=Math.max(0,z-16)*255/219;u*=255/224.;v*=255/224.;}neutral[k]=rgb(clamp(z+1.402*v),clamp(z-.344136*u-.714136*v),clamp(z+1.772*u));}}stages.stage(0,neutral,w,h);}else stages.stage(0,out,w,h);
            int[] preview=out.clone();NightDevelop.tone(preview,w,h,curve,tint,grid,check);stages.stage(1,preview,w,h);}
        NightDevelop.preciseTone(out,r,g,b,w,h,curve,tint,opt.noise,new double[]{0,0},meanWeight(0,0,w,h),grid,check);
        if(opt.noise>0)TextureDevelop.denoise(out,w,h,finalNoise*2/3,check);NightDevelop.luma(out,w,h,finalNoise,median,check);
        if(stages!=null)stages.stage(2,out,w,h);NightDevelop.contrast(out,w,h,finalSharp,check);int sharp=median<30?finalSharp*2/3:finalSharp;if(sharp>0)TextureDevelop.sharpen(out,w,h,sharp,check);NightDevelop.finalGamut(out,w,check);return out;
    }
}
