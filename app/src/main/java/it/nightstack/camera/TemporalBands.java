package it.nightstack.camera;
/** Separate robust temporal estimates of two detail bands. Base radiance fusion
 * supplies low frequencies; only corroborated, coherent detail is restored.
 * Inspired by directional burst fusion, not a full implementation of SABRE. */
final class TemporalBands {
 private final int w,h;private final byte[] ref;private final NoiseMap noise;private final DirectionMap direction;
 private final float[] fine,mid,wFine,wMid;private final byte[] scratch;private int frames;
 TemporalBands(int[] pixels,int w,int h,NoiseMap noise,DirectionMap direction){this.w=w;this.h=h;this.noise=noise;this.direction=direction;ref=lumas(pixels);int n=w*h;fine=new float[n];mid=new float[n];wFine=new float[n];wMid=new float[n];scratch=new byte[n];}
 private static byte[] lumas(int[] p){byte[] a=new byte[p.length];for(int i=0;i<a.length;i++)a[i]=(byte)NoiseMap.luma(p[i]);return a;}
 private static float clamp(float a,float lo,float hi){return Math.max(lo,Math.min(hi,a));}
 private float cross(byte[] a,int i,int r){return ((a[i-r]&255)+(a[i+r]&255)+(a[i-r*w]&255)+(a[i+r*w]&255))*.25f;}
 private boolean valid(int[] a,int i){return a[i]>=0&&a[i-1]>=0&&a[i+1]>=0&&a[i-w]>=0&&a[i+w]>=0&&a[i-3]>=0&&a[i+3]>=0&&a[i-3*w]>=0&&a[i+3*w]>=0;}
 void add(int[] frame,byte[] confidence,Runnable check){byte[] l=scratch;for(int y=0;y<h;y++){check.run();for(int i=y*w;i<(y+1)*w;i++)l[i]=(byte)NoiseMap.luma(frame[i]);}ParallelBands.sum(w,h,(start,end)->{for(int y=Math.max(3,start);y<Math.min(h-3,end);y++){check.run();for(int x=3;x<w-3;x++){int i=y*w+x;if(!valid(frame,i))continue;float q=confidence==null?1:(confidence[i]&255)/255f;if(q<.45f)continue;float sigma=noise.at(x,y);float structure=direction.coherence(x,y);float rc=ref[i]&255,pc=l[i]&255,r1=cross(ref,i,1),p1=cross(l,i,1),r3=cross(ref,i,3),p3=cross(l,i,3);float match=clamp(1-Math.abs(p3-r3)/Math.max(12,3*sigma+8),0,1);if(match<=0)continue;/* Isotropic texture needs more corroboration than a strong edge. */structure=Math.max(structure,q>.8f&&match>.85f?.32f:0);if(structure<.1f)continue;float rf=rc-r1,pf=pc-p1,rm=r1-r3,pm=p1-p3;
    addBand(i,rf,pf,q*match*structure,sigma,fine,wFine);addBand(i,rm,pm,q*match*structure,sigma*.65f,mid,wMid);
 } }return 0;});frames++;}
 private static void addBand(int i,float r,float p,float reliability,float sigma,float[] sum,float[] weights){float noiseFloor=Math.max(1.5f,1.4f*sigma);if(r*p<=0||Math.abs(r)<noiseFloor||Math.abs(p)<noiseFloor*.65f)return;float agreement=clamp(1-Math.abs(r-p)/Math.max(6,Math.abs(r)*.85f+2*sigma),0,1);float weight=reliability*agreement;if(weight<.06f)return;sum[i]+=p*weight;weights[i]+=weight;}
 void apply(int[] output,byte[] neutral,int[] tone,Runnable check){if(frames<2)return;ParallelBands.sum(w,h,(start,end)->{for(int y=Math.max(3,start);y<Math.min(h-3,end);y++){check.run();for(int x=3;x<w-3;x++){int i=y*w+x;if(wFine[i]<.75f&&wMid[i]<.75f)continue;float v=neutral[i]&255,c1=cross(neutral,i,1),c3=cross(neutral,i,3),a=v-c1,b=c1-c3,sigma=noise.at(x,y);float df=restore(fine[i],wFine[i],a,sigma),dm=restore(mid[i],wMid[i],b,sigma*.65f);int lv=(int)v,lo=Math.max(0,lv-4),hi=Math.min(255,lv+4);float gain=(tone[hi]-tone[lo])/(float)Math.max(1,hi-lo);int delta=Math.round(clamp((df+dm)*gain,-7,7));if(delta==0)continue;int p=output[i];output[i]=0xff000000|clip(((p>>>16)&255)+delta)<<16|clip(((p>>>8)&255)+delta)<<8|clip((p&255)+delta);}}return 0;});}
 private static int clip(int v){return Math.max(0,Math.min(255,v));}
 private static float restore(float s,float w,float base,float sigma){if(w<.75f)return 0;float target=s/w;if(target*base<=0)return 0;if(Math.abs(base)<Math.max(.8f,.5f*sigma)){if(w<1.8f||Math.abs(target)<Math.max(2,1.8f*sigma))return 0;return Math.copySign(Math.min(3,Math.max(0,Math.abs(target)-Math.abs(base)))*.35f,target);}float excess=Math.max(0,Math.abs(target)-Math.abs(base));return Math.copySign(Math.min(8,excess)*Math.min(.55f,w/(w+2)),target);}
}
