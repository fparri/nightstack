package it.nightstack.camera;
import java.util.*;
/** Tile-local 2x luma reconstruction from measured source samples. Forward model:
 * bilinear sampling on a center-aligned 2x lattice. Two bounded back-projection
 * iterations with a native-resolution prior; chroma remains the fused prior.
 * No full-frame high-resolution allocations. */
public final class DiskSuperResolution {
 private final int w,h,sw,sh,scaleQuarter;private final double scale;private final ArrayList<int[]> observations=new ArrayList<>();
 private double supported;private int phases;
 public static int scaled(int n,int q){return (int)(((long)n*q+2)/4);}
 public DiskSuperResolution(int[] reference,int w,int h){this(reference,w,h,8);}
 public DiskSuperResolution(int[] reference,int w,int h,int q){if(q!=5&&q!=6&&q!=8)throw new IllegalArgumentException("SR scale");this.w=w;this.h=h;scaleQuarter=q;scale=q/4.;sw=scaled(w,q);sh=scaled(h,q);if(reference.length!=w*h)throw new IllegalArgumentException();int[] a=new int[reference.length];for(int i=0;i<a.length;i++)a[i]=observation(NoiseMap.luma(reference[i]),0,0,127);add(a);}
 /** Encodes a measured luma, reference-relative displacement and reliability. */
 public static int observation(int luma,double dx,double dy,int weight){if(weight<=0||Math.abs(dx)>.85||Math.abs(dy)>.85)return 0;int x=(int)Math.round(dx*64),y=(int)Math.round(dy*64);return 0x80000000|(Math.min(127,weight)<<24)|((y&255)<<16)|((x&255)<<8)|(luma&255);}
 public void add(int[] a){if(a.length!=w*h)throw new IllegalArgumentException();observations.add(a);int[] bins=new int[4];int count=0;for(int i=0;i<a.length;i+=37)if(a[i]<0){int px=Math.floorMod(Math.round(((byte)(a[i]>>>8))/32f),2),py=Math.floorMod(Math.round(((byte)(a[i]>>>16))/32f),2);bins[px+2*py]++;count++;}if(count>0)for(int b=0;b<4;b++)if(bins[b]>=Math.max(2,count/8))phases|=1<<b;}
 public double support(){return supported;}
 /** Coverage-only check without reconstruction. */
 public double preflight(Runnable check){return preflight(scaleQuarter,check);}
 /** Evaluate a different output lattice on the same captured observations, without another warp. */
 double preflight(int quarter,Runnable check){
    if(quarter!=5&&quarter!=6&&quarter!=8)throw new IllegalArgumentException("SR scale");
    if(observations.size()<4||Integer.bitCount(phases)<3)return 0;
    int targetW=scaled(w,quarter),targetH=scaled(h,quarter),n=targetW*targetH;float[] sums=new float[n],weights=new float[n];
    for(int[] a:observations)project(a,null,sums,weights,quarter,targetW,targetH,check);
    int covered=0;for(float weight:weights)if(weight>=.18f)covered++;
    return covered/(double)n;
 }
 public int[] reconstruct(int[] neutral,int[] developed,Runnable check){if(neutral.length!=w*h||developed.length!=w*h)throw new IllegalArgumentException();int n=sw*sh;float[] prior=new float[n],estimate=new float[n],sums=new float[n],weights=new float[n];
  for(int y=0;y<sh;y++){check.run();for(int x=0;x<sw;x++){double rx=Math.max(0,Math.min(w-1,(x+.5)/scale-.5)),ry=Math.max(0,Math.min(h-1,(y+.5)/scale-.5));prior[y*sw+x]=NoiseMap.luma(CubicSample.sample(neutral,w,h,rx,ry));}}
  boolean diverse=observations.size()>=4&&Integer.bitCount(phases)>=3;
  if(diverse){for(int[] a:observations)project(a,null,sums,weights,check);int covered=0;for(int i=0;i<n;i++){if(weights[i]>=.18f)covered++;float z=Math.min(.8f,weights[i]/(weights[i]+.65f));estimate[i]=weights[i]>0?prior[i]+z*(sums[i]/weights[i]-prior[i]):prior[i];}supported=covered/(double)n;if(supported<.60)diverse=false;
   if(diverse)for(int iteration=0;iteration<2;iteration++){Arrays.fill(sums,0);Arrays.fill(weights,0);for(int[] a:observations)project(a,estimate,sums,weights,check);for(int i=0;i<n;i++)if(weights[i]>.12f){float correction=.55f*sums[i]/(weights[i]+.35f),v=estimate[i]+Math.max(-10,Math.min(10,correction));estimate[i]=Math.max(0,Math.min(255,Math.max(prior[i]-26,Math.min(prior[i]+26,v))));}}
  }
  if(!diverse)supported=0;int[] out=new int[n];for(int y=0;y<sh;y++){check.run();for(int x=0;x<sw;x++){int i=y*sw+x,p=CubicSample.sample(developed,w,h,Math.max(0,Math.min(w-1,(x+.5)/scale-.5)),Math.max(0,Math.min(h-1,(y+.5)/scale-.5)));int d=diverse?Math.round(Math.max(-24,Math.min(24,estimate[i]-prior[i]))*.8f):0;out[i]=0xff000000|clip(((p>>>16)&255)+d)<<16|clip(((p>>>8)&255)+d)<<8|clip((p&255)+d);}}return out;
 }
 private static int clip(int v){return Math.max(0,Math.min(255,v));}
 private void project(int[] a,float[] estimate,float[] sums,float[] weights,Runnable check){project(a,estimate,sums,weights,scaleQuarter,sw,sh,check);}
 private void project(int[] a,float[] estimate,float[] sums,float[] weights,int quarter,int sw,int sh,Runnable check){double scale=quarter/4.;check.run();if(quarter==8&&NativeRegistration.project(a,w,h,estimate,sums,weights)){check.run();return;}for(int y=0;y<h;y++){check.run();for(int x=0;x<w;x++){int o=a[y*w+x];if(o>=0)continue;float sx=(float)(scale*(x+.5+(byte)(o>>>8)/64.)-.5),sy=(float)(scale*(y+.5+(byte)(o>>>16)/64.)-.5);int ix=(int)Math.floor(sx),iy=(int)Math.floor(sy);if(ix<0||iy<0||ix+1>=sw||iy+1>=sh)continue;float u=sx-ix,v=sy-iy,k0=(1-u)*(1-v),k1=u*(1-v),k2=(1-u)*v,k3=u*v;int j=iy*sw+ix;float value=o&255;if(estimate!=null)value-=k0*estimate[j]+k1*estimate[j+1]+k2*estimate[j+sw]+k3*estimate[j+sw+1];float conf=((o>>>24)&127)/127f;add(j,k0,conf,value,sums,weights);add(j+1,k1,conf,value,sums,weights);add(j+sw,k2,conf,value,sums,weights);add(j+sw+1,k3,conf,value,sums,weights);}}}
 private static void add(int i,float k,float confidence,float v,float[] sum,float[] weight){float z=k*confidence;sum[i]+=z*v;weight[i]+=z;}
}
