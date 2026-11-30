package it.nightstack.camera;
import java.util.*;
public final class AdaptiveYuvDevelopTest {
 static void require(boolean v,String s){if(!v)throw new AssertionError(s);}
 static double mse(float[] a,int w,int x0,int x1,int y0,int y1,float truth){double s=0;int n=0;for(int y=y0;y<y1;y++)for(int x=x0;x<x1;x++){double d=a[y*w+x]-truth;s+=d*d;n++;}return s/n;}
 public static void main(String[] args){int w=128,h=96,n=w*h,cw=w/2,ch=h/2,nc=cw*ch,nx=(cw+15)/16,ny=(ch+15)/16;float[] y=new float[n],u=new float[nc],v=new float[nc],wt=new float[n],wt2=new float[n],cwt=new float[nc],su=new float[nx*ny],sv=su.clone();int[] ref=new int[n];Random r=new Random(19);
  Arrays.fill(wt,1);Arrays.fill(wt2,1);Arrays.fill(cwt,1);Arrays.fill(su,5);Arrays.fill(sv,5);
  for(int j=0;j<h;j++)for(int i=0;i<w;i++){int k=j*w+i,z=i<w/2?40:95;if(j>=64)z+=i%4<2?12:-12;y[k]=z+r.nextInt(13)-6;ref[k]=Math.round(y[k])*0x010101;}
  for(int j=0;j<ch;j++)for(int i=0;i<cw;i++){int k=j*cw+i;u[k]=(j<ch/2?100:160)+r.nextInt(11)-5;v[k]=130+r.nextInt(11)-5;}
  float[] before=y.clone(),bu=u.clone(),bv=v.clone();NoiseMap nm=new NoiseMap(ref,w,h);AdaptiveYuvDevelop.filter(y,u,v,wt,wt2,cwt,nm,su,sv,nx,w,h,85,()->{});
  double old=mse(before,w,8,50,8,55,40),now=mse(y,w,8,50,8,55,40);require(now<old*.9,"flat luma denoise");
  double cold=mse(bu,cw,4,25,4,20,100),cnew=mse(u,cw,4,25,4,20,100);require(cnew<cold*.9,"chroma denoise");
  for(int j=8;j<55;j++){require(y[j*w+63]<50&&y[j*w+64]>85,"luma edge preserved");}for(int i=5;i<25;i++)require(u[23*cw+i]<110&&u[24*cw+i]>150,"isoluminant color edge preserved");
  double a=0,b=0;for(int j=70;j<90;j++)for(int i=8;i<56;i++){int k=j*w+i,sign=i%4<2?1:-1;a+=sign*(before[k]-40);b+=sign*(y[k]-40);}require(b/a>.90,"fine texture contrast preserved");
  float[] zero=before.clone();AdaptiveYuvDevelop.filter(zero,bu,bv,wt,wt2,cwt,nm,su,sv,nx,w,h,0,()->{});require(Arrays.equals(zero,before),"zero strength identity");
  Arrays.fill(y,40);Arrays.fill(u,128);Arrays.fill(v,128);AdaptiveYuvDevelop.filter(y,u,v,wt,wt2,cwt,nm,su,sv,nx,w,h,100,()->{});for(float q:y)require(q==40,"constant preserved");for(float q:u)require(q==128,"neutral chroma preserved");
  boolean cancelled=false;try{AdaptiveYuvDevelop.filter(y,u,v,wt,wt2,cwt,nm,su,sv,nx,w,h,100,()->{throw new java.util.concurrent.CancellationException();});}catch(java.util.concurrent.CancellationException e){cancelled=true;}require(cancelled,"cancellation");
  System.out.printf(Locale.ROOT,"PASS: adaptive YUV spatial luma MSE %.3f -> %.3f, chroma %.3f -> %.3f, texture contrast %.2f%%; edge/neutral/zero/cancel checks%n",old,now,cold,cnew,b/a*100);
 }
}
