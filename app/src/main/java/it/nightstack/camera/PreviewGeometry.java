package it.nightstack.camera;
final class PreviewGeometry {
 static int[] fit(int bw,int bh,int vw,int vh,int sensor,int display,boolean front){
  if(bw<=0||bh<=0||vw<=0||vh<=0)return new int[]{0,0};
  if(Math.floorMod(sensor+(front?display:-display),180)!=0){int t=bw;bw=bh;bh=t;}
  double scale=Math.min(vw/(double)bw,vh/(double)bh);return new int[]{Math.max(1,(int)Math.round(bw*scale)),Math.max(1,(int)Math.round(bh*scale))};
 }
 /** Upper bound only: a short controls list remains wrap_content. */
 static int controlScrollBudget(int height,int shutter,int margins,int previewTarget){
  int usable=Math.max(0,height-Math.max(0,shutter)-Math.max(0,margins));
  int preview=Math.min(usable/2,Math.max(0,previewTarget));
  return usable-preview;
 }
 private static double clamp(double x){return Math.max(0,Math.min(1,x));}
 static float[] sensorPoint(float u,float v,int sensor,int display){double x=2*clamp(u)-1,y=2*clamp(v)-1,a=Math.toRadians(-((sensor-display+360)%360));return new float[]{(float)clamp(.5+.5*(x*Math.cos(a)-y*Math.sin(a))),(float)clamp(.5+.5*(x*Math.sin(a)+y*Math.cos(a)))};}
 static float[] crop(float u,float v,int w,int h,int bw,int bh){double ar=w/(double)h,br=bw/(double)bh;return ar>br?new float[]{(float)(.5+(clamp(u)-.5)*br/ar),(float)clamp(v)}:new float[]{(float)clamp(u),(float)(.5+(clamp(v)-.5)*ar/br)};}
 static float[] fromCrop(float u,float v,int w,int h,int bw,int bh){double ar=w/(double)h,br=bw/(double)bh;return ar>br?new float[]{(float)clamp(.5+(u-.5)*ar/br),(float)clamp(v)}:new float[]{(float)clamp(u),(float)clamp(.5+(v-.5)*br/ar)};}
 static float[] outputPoint(float u,float v,int rotation){return switch(Math.floorMod(rotation,360)){case 90->new float[]{1-v,u};case 180->new float[]{1-u,1-v};case 270->new float[]{v,1-u};default->new float[]{u,v};};}
}
