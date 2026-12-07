package it.nightstack.camera;
/** Independent two-scale noise-guided directional shrinkage on fused YUV codes. */
final class AdaptiveYuvDevelop {
    private static final int[] DX={1,0,1,1}, DY={0,1,1,-1}, HAAR_CELLS={0,2,8,10};
    private static int clip(int x,int n){return Math.max(0,Math.min(n-1,x));}
    private static float clamp(float x,float lo,float hi){return Math.max(lo,Math.min(hi,x));}
    private static float sq(float x){return x*x;}
    static void filter(float[] y,float[] u,float[] v,float[] weights,float[] weightSq,float[] chromaWeights, NoiseMap noise,float[] sigmaU,float[] sigmaV,int nx,int w,int h,int strength,Runnable check){
        filter(y,u,v,weights,weightSq,chromaWeights,noise,sigmaU,sigmaV,nx,w,h,strength,0,check);
    }
    static void filter(float[] y,float[] u,float[] v,float[] weights,float[] weightSq,float[] chromaWeights, NoiseMap noise,float[] sigmaU,float[] sigmaV,int nx,int w,int h,int strength,int chromaMethod,Runnable check){
        if(strength<=0)return;
        int n=w*h,cw=w/2,ch=h/2;float amount=strength/100f;
        int[] guideRgb=new int[n];float[] sigma=new float[n];
        for(int j=0;j<h;j++){check.run();for(int i=0;i<w;i++){int k=j*w+i;guideRgb[k]=Math.round(y[k])*0x010101;
            // Kish effective count, capped conservatively for correlated ISP noise.
            float neff=Math.max(1,weights[k]*weights[k]/Math.max(1e-6f,weightSq[k]));
            sigma[k]=Math.max(.7f,noise.at(i,j)/(float)Math.sqrt(Math.min(8,neff)));}}
        DirectionMap dir=new DirectionMap(guideRgb,w,h);float[] tmp=new float[n];
        pass(y,tmp,sigma,dir,w,h,1,amount*.72f,check);pass(tmp,y,sigma,dir,w,h,2,amount*.42f,check);
        float[] guide=new float[cw*ch];for(int j=0;j<ch;j++)for(int i=0;i<cw;i++){int k=2*j*w+2*i;guide[j*cw+i]=(y[k]+y[k+1]+y[k+w]+y[k+w+1])*.25f;}
        if(chromaMethod==1||chromaMethod==2){chroma(u,v,guide,chromaWeights,sigmaU,sigmaV,nx,cw,ch,amount,chromaMethod,check);return;}
        float[] outU=new float[u.length],outV=new float[v.length];
        for(int j=0;j<ch;j++){check.run();for(int i=0;i<cw;i++){int k=j*cw+i,g=(j/16)*nx+i/16;float z=guide[k],a=u[k],b=v[k];
            // Joint bilateral: protect even an isoluminant chromatic edge.
            float su=Math.max(1.2f,sigmaU[g]/(float)Math.sqrt(Math.max(1,chromaWeights[k]))),sv=Math.max(1.2f,sigmaV[g]/(float)Math.sqrt(Math.max(1,chromaWeights[k])));
            float sy=Math.max(3,2.4f*sigma[2*j*w+2*i]),sumU=0,sumV=0,total=2;
            for(int dy=-2;dy<=2;dy++)for(int dx=-2;dx<=2;dx++){if(dx==0&&dy==0)continue;int q=clip(j+dy,ch)*cw+clip(i+dx,cw);
                float d=sq((guide[q]-z)/sy)+sq((u[q]-a)/(3*su+2))+sq((v[q]-b)/(3*sv+2));
                float wt=1/((1+d*d)*(1+.5f*(dx*dx+dy*dy)));sumU+=wt*(u[q]-a);sumV+=wt*(v[q]-b);total+=wt;}
            float mix=.85f*amount;outU[k]=a+mix*sumU/total;outV[k]=b+mix*sumV/total;
        }}System.arraycopy(outU,0,u,0,u.length);System.arraycopy(outV,0,v,0,v.length);
    }
    /** Independent experiments: orthonormal Haar with four shifted block phases,
     * or two undecimated Gaussian-like bands. Both replace, not stack on, the
     * baseline chroma bilateral pass. Native 4:2:0 and bounded tile scratch. */
    static void chroma(float[] u,float[] v,float[] guide,float[] weights,float[] sigmaU,float[] sigmaV,int nx,int w,int h,float amount,int method,Runnable check){
        if(amount<=0)return;int n=w*h;
        float[] su=new float[n],sv=new float[n];
        for(int y=0;y<h;y++){check.run();for(int x=0;x<w;x++){int k=y*w+x,g=(y/16)*nx+x/16;float count=(float)Math.sqrt(Math.max(1,weights[k]));su[k]=Math.max(.7f,sigmaU[g]/count);sv[k]=Math.max(.7f,sigmaV[g]/count);}}
        if(method==1){haar(u,v,guide,su,sv,w,h,amount,check);return;}
        if(method!=2)throw new IllegalArgumentException("chroma method");
        float[] a=new float[n],b=new float[n],c=new float[n],d=new float[n];
        blur(u,v,a,b,guide,su,sv,w,h,1,check);blur(a,b,c,d,guide,su,sv,w,h,2,check);
        for(int y=0;y<h;y++){check.run();for(int x=0;x<w;x++){int k=y*w+x;
            u[k]=clamp(u[k]+amount*(.8f*clamp(a[k]-u[k],-1.6f*su[k],1.6f*su[k])+.5f*clamp(c[k]-a[k],-su[k],su[k])),0,255);
            v[k]=clamp(v[k]+amount*(.8f*clamp(b[k]-v[k],-1.6f*sv[k],1.6f*sv[k])+.5f*clamp(d[k]-b[k],-sv[k],sv[k])),0,255);
        }}
    }
    private static void blur(float[] u,float[] v,float[] a,float[] b,float[] guide,float[] su,float[] sv,int w,int h,int step,Runnable check){
        for(int y=0;y<h;y++){check.run();for(int x=0;x<w;x++){int k=y*w+x;float sum=0,uu=0,vv=0;for(int dy=-1;dy<=1;dy++)for(int dx=-1;dx<=1;dx++){int q=clip(y+dy*step,h)*w+clip(x+dx*step,w);
            float z=sq((guide[q]-guide[k])/8)+sq((u[q]-u[k])/(3*su[k]+2))+sq((v[q]-v[k])/(3*sv[k]+2));
            float wt=(dx==0?2:1)*(dy==0?2:1)/(1+z*z);sum+=wt;uu+=wt*u[q];vv+=wt*v[q];}
            a[k]=uu/sum;b[k]=vv/sum;
        }}
    }
    private static void haar(float[] u,float[] v,float[] guide,float[] su,float[] sv,int w,int h,float amount,Runnable check){
        float[] sumU=new float[u.length],sumV=new float[v.length],a=new float[16],b=new float[16];
        for(int oy=0;oy<2;oy++)for(int ox=0;ox<2;ox++)for(int y=-oy;y<h;y+=4){check.run();for(int x=-ox;x<w;x+=4){
            float minY=255,maxY=0,minU=255,maxU=0,minV=255,maxV=0,nu=0,nv=0;
            for(int j=0;j<4;j++)for(int i=0;i<4;i++){int k=clip(y+j,h)*w+clip(x+i,w),p=j*4+i;a[p]=u[k];b[p]=v[k];minY=Math.min(minY,guide[k]);maxY=Math.max(maxY,guide[k]);minU=Math.min(minU,u[k]);maxU=Math.max(maxU,u[k]);minV=Math.min(minV,v[k]);maxV=Math.max(maxV,v[k]);nu+=su[k];nv+=sv[k];}
            nu/=16;nv/=16;float edge=Math.max((maxY-minY)/22,Math.max((maxU-minU)/(7*nu+3),(maxV-minV)/(7*nv+3)));float mix=amount/(1+sq(sq(edge)));
            haarBlock(a,nu,mix);haarBlock(b,nv,mix);
            for(int j=0;j<4;j++)for(int i=0;i<4;i++)if(y+j>=0&&y+j<h&&x+i>=0&&x+i<w){int k=(y+j)*w+x+i;sumU[k]+=a[j*4+i];sumV[k]+=b[j*4+i];}
        }}
        for(int k=0;k<u.length;k++){u[k]=clamp(sumU[k]*.25f,0,255);v[k]=clamp(sumV[k]*.25f,0,255);}
    }
    private static void butterfly(float[] a,int i,int j,int k,int l){float p=a[i],q=a[j],r=a[k],s=a[l];a[i]=(p+q+r+s)*.5f;a[j]=(p-q+r-s)*.5f;a[k]=(p+q-r-s)*.5f;a[l]=(p-q-r+s)*.5f;}
    private static float shrink(float v,float threshold){return Math.copySign(Math.max(0,Math.abs(v)-threshold),v);}
    private static void haarBlock(float[] a,float sigma,float mix){
        for(int i:HAAR_CELLS)butterfly(a,i,i+1,i+4,i+5);
        butterfly(a,0,2,8,10);
        a[2]=shrink(a[2],sigma*1.35f*mix);a[8]=shrink(a[8],sigma*1.35f*mix);a[10]=shrink(a[10],sigma*1.35f*mix);
        butterfly(a,0,2,8,10);
        for(int i:HAAR_CELLS){a[i+1]=shrink(a[i+1],sigma*mix);a[i+4]=shrink(a[i+4],sigma*mix);a[i+5]=shrink(a[i+5],sigma*mix);butterfly(a,i,i+1,i+4,i+5);}
    }
    private static void pass(float[] src,float[] dst,float[] sigma,DirectionMap dir,int w,int h,int step,float amount,Runnable check){
        for(int j=0;j<h;j++){check.run();for(int i=0;i<w;i++){int k=j*w+i;float z=src[k],s=sigma[k],xx=dir.axisX(i,j),xy=dir.axisXY(i,j);float sum=0,ws=2,ss=0;
            for(int d=0;d<4;d++){int dx=DX[d],dy=DY[d],norm=dx*dx+dy*dy;float projection=(xx*(dx*dx-dy*dy)+2*xy*dx*dy)/norm;
                float anis=clamp(1-.88f*projection,.12f,1.88f)/(norm==2?1.4f:1f);
                for(int sign=-1;sign<=1;sign+=2){int q=clip(j+sign*dy*step,h)*w+clip(i+sign*dx*step,w);float val=src[q],d2=sq((val-z)/(2.8f*s+1));float wt=anis/(1+d2*d2);float delta=val-z;sum+=wt*delta;ss+=wt*delta*delta;ws+=wt;}}
            float mean=sum/ws,var=Math.max(0,ss/ws-mean*mean),retain=s*s/(s*s+var+1e-4f);float delta=clamp(mean,-2*s,2*s);
            dst[k]=clamp(z+amount*retain*delta,0,255);
        }}
    }
}
