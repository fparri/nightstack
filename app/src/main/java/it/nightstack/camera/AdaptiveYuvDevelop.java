package it.nightstack.camera;
/** Independent two-scale noise-guided directional shrinkage on fused YUV codes. */
final class AdaptiveYuvDevelop {
    private static final int[] DX={1,0,1,1}, DY={0,1,1,-1};
    private static int clip(int x,int n){return Math.max(0,Math.min(n-1,x));}
    private static float clamp(float x,float lo,float hi){return Math.max(lo,Math.min(hi,x));}
    private static float sq(float x){return x*x;}
    static void filter(float[] y,float[] u,float[] v,float[] weights,float[] weightSq,float[] chromaWeights, NoiseMap noise,float[] sigmaU,float[] sigmaV,int nx,int w,int h,int strength,Runnable check){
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
