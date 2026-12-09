package it.nightstack.camera;
/** Streaming RGB Laplacian exposure fusion (four levels, full-resolution tile).
 * Weights combine exposure, saturation, contrast and motion confidence. */
public final class MultiscaleExposure {
 private final int w,h; private final int[] ref,ws,hs; private final float[][] sum,weight; private final byte[] support; private int exposures;
 private static final double[] WELL=new double[256];static{for(int i=0;i<256;i++){double a=(i/255.-.5)/.24;WELL[i]=Math.exp(-.5*a*a);}}
 private static final double[] LINEAR=new double[256]; static{for(int i=0;i<256;i++){double v=i/255.;LINEAR[i]=v<=.04045?v/12.92:Math.pow((v+.055)/1.055,2.4);}}
 public MultiscaleExposure(int[] reference,int w,int h,Runnable check){if(w<1||h<1||(long)w*h!=reference.length)throw new IllegalArgumentException();this.w=w;this.h=h;ref=reference;int a=w,b=h,n=1;while(n<4&&Math.min(a,b)>8){a=(a+1)/2;b=(b+1)/2;n++;}ws=new int[n];hs=new int[n];sum=new float[n][];weight=new float[n][];support=new byte[w*h];a=w;b=h;for(int i=0;i<n;i++){ws[i]=a;hs[i]=b;sum[i]=new float[a*b*3];weight[i]=new float[a*b];a=(a+1)/2;b=(b+1)/2;}accumulate(reference,0,true,check);}
 private static int clip(float v){return Math.max(0,Math.min(255,Math.round(v)));}
 private static double ramp(double v,double a,double b){double t=Math.max(0,Math.min(1,(v-a)/(b-a)));return t*t*(3-2*t);}
 private static int normalized(int v,double scale){double l=Math.max(0,Math.min(1,LINEAR[v]*scale));return (int)Math.round(255*(l<=.0031308?12.92*l:1.055*Math.pow(l,1/2.4)-.055));}
 public void add(int[] aligned,double ev,Runnable check){if(aligned.length!=ref.length)throw new IllegalArgumentException();if(Math.abs(ev)>=.25){accumulate(aligned,ev,false,check);exposures++;}}
 
 private void accumulate(int[] input,double ev,boolean first,Runnable check){int n=w*h;final float[] initialColors=new float[3*n],initialWt=new float[n];int[] lut=new int[256];double scale=Math.pow(2,-ev);for(int i=0;i<256;i++)lut[i]=normalized(i,scale);
  int[] lum=new int[n];for(int i=0;i<n;i++)lum[i]=NoiseMap.luma(first||input[i]>=0?input[i]:ref[i]);
  ParallelBands.sum(w,h,(start,end)->{for(int y=start;y<end;y++){check.run();for(int x=0;x<w;x++){int i=y*w+x,p=input[i],q=ref[i];boolean valid=first||p>=0;if(!valid)p=q;int r=(p>>>16)&255,g=(p>>>8)&255,b=p&255;initialColors[3*i]=r;initialColors[3*i+1]=g;initialColors[3*i+2]=b;if(!valid)continue;int l=lum[i],ql=NoiseMap.luma(q);double confidence=1;
   if(!first){int nl=(77*lut[r]+150*lut[g]+29*lut[b])>>8;double error=Math.abs(nl-ql);if(ev<0&&ql>225)error=Math.max(0,ql-nl-18);if(ev>0&&ql<24)error=Math.max(0,nl-ql-12);confidence=1-ramp(error,10,42);if(confidence<.001)continue;support[i]=(byte)Math.max(support[i]&255,Math.round(255*confidence));}
   int lap=Math.abs(4*l-lum[y*w+Math.max(0,x-1)]-lum[y*w+Math.min(w-1,x+1)]-lum[Math.max(0,y-1)*w+x]-lum[Math.min(h-1,y+1)*w+x]);double mean=(r+g+b)/3.,sat=Math.sqrt(((r-mean)*(r-mean)+(g-mean)*(g-mean)+(b-mean)*(b-mean))/3.)/255.;initialWt[i]=(float)((.035+lap/255.)*(.08+sat)*(.001+WELL[r]*WELL[g]*WELL[b])*confidence+(first?1e-7:0));}}return 0;});
  float[] colors=initialColors,wt=initialWt;
  for(int k=0;k<sum.length;k++){int cw=ws[k],ch=hs[k];float[] lower=k+1<sum.length?down(colors,cw,ch,3,check):null,next=k+1<sum.length?down(wt,cw,ch,1,check):null;final int level=k;final float[] cc=colors,ww=wt;ParallelBands.sum(cw,ch,(start,end)->{for(int y=start;y<end;y++){check.run();for(int x=0;x<cw;x++){int i=y*cw+x;float z=ww[i];weight[level][i]+=z;for(int c=0;c<3;c++)sum[level][3*i+c]+=z*(cc[3*i+c]-(lower==null?0:up(lower,ws[level+1],hs[level+1],x,y,c)));}}return 0;});colors=lower;wt=next;}
 }
 private static final int[] K={1,4,6,4,1};
 private static float[] down(float[] a,int w,int h,int ch,Runnable check){
  int dw=(w+1)/2,dh=(h+1)/2;float[] tmp=new float[dw*h*ch],out=new float[dw*dh*ch];
  int[][] cols=new int[5][dw];for(int k=0;k<5;k++)for(int x=0;x<dw;x++)cols[k][x]=Math.max(0,Math.min(w-1,2*x+k-2))*ch;
  ParallelBands.sum(w,h,(start,end)->{for(int y=start;y<end;y++){check.run();int row=y*w*ch;for(int x=0;x<dw;x++)for(int c=0;c<ch;c++){float s=0;for(int i=0;i<5;i++)s+=K[i]*a[row+cols[i][x]+c];tmp[(y*dw+x)*ch+c]=s/16;}}return 0;});
  ParallelBands.sum(w,dh,(start,end)->{for(int y=start;y<end;y++){check.run();int[] rows=new int[5];for(int k=0;k<5;k++)rows[k]=Math.max(0,Math.min(h-1,2*y+k-2))*dw*ch;for(int x=0;x<dw*ch;x++){float s=0;for(int k=0;k<5;k++)s+=K[k]*tmp[rows[k]+x];out[y*dw*ch+x]=s/16;}}return 0;});return out;
 }
 private static float up(float[] a,int w,int h,int x,int y,int c){int i=Math.min(w-1,x/2),j=Math.min(h-1,y/2),i1=Math.min(w-1,i+1),j1=Math.min(h-1,j+1);float u=(x&1)*.5f,v=(y&1)*.5f;return (1-v)*((1-u)*a[(j*w+i)*3+c]+u*a[(j*w+i1)*3+c])+v*((1-u)*a[(j1*w+i)*3+c]+u*a[(j1*w+i1)*3+c]);}
 public int[] finish(Runnable check){float[] lower=null;for(int k=sum.length-1;k>=0;k--){int cw=ws[k],ch=hs[k];float[] a=new float[sum[k].length];for(int y=0;y<ch;y++){check.run();for(int x=0;x<cw;x++){int i=y*cw+x;for(int c=0;c<3;c++)a[3*i+c]=sum[k][3*i+c]/Math.max(1e-9f,weight[k][i])+(lower==null?0:up(lower,ws[k+1],hs[k+1],x,y,c));}}lower=a;}int[] out=new int[w*h];for(int i=0;i<out.length;i++)out[i]=0xff000000|clip(lower[3*i])<<16|clip(lower[3*i+1])<<8|clip(lower[3*i+2]);return out;}
 public boolean blend(int[] radiance,int strength,Runnable check){return blend(radiance,strength,-1,check);}
 public boolean blend(int[] radiance,int strength,double demand,Runnable check){if(exposures==0||strength==0)return false;int[] m=finish(check);float[] blendByLuma=new float[256];if(demand>=0)for(int l=0;l<256;l++){double extremes=Math.max(1-ramp(l,16,85),ramp(l,170,245));blendByLuma[l]=(float)(strength/100.0*(.10+.55*extremes)*(.55+.45*demand));}for(int y=0;y<h;y++){check.run();for(int x=0;x<w;x++){int i=y*w+x,p=radiance[i],q=m[i];float z=demand<0?(support[i]&255)/255f*strength/100f*.65f:(support[i]&255)/255f*blendByLuma[NoiseMap.luma(ref[i])];if(z<=0)continue;int r=clip(((p>>>16)&255)*(1-z)+((q>>>16)&255)*z),g=clip(((p>>>8)&255)*(1-z)+((q>>>8)&255)*z),b=clip((p&255)*(1-z)+(q&255)*z);radiance[i]=0xff000000|r<<16|g<<8|b;}}return true;}
}
