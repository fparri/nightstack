package it.nightstack.camera;
final class PreviewGeometry {
 private static double clamp(double x){return Math.max(0,Math.min(1,x));}
 static float[] sensorPoint(float u,float v,int sensor,int display){double x=2*clamp(u)-1,y=2*clamp(v)-1,a=Math.toRadians(-((sensor-display+360)%360));return new float[]{(float)clamp(.5+.5*(x*Math.cos(a)-y*Math.sin(a))),(float)clamp(.5+.5*(x*Math.sin(a)+y*Math.cos(a)))};}
 static float[] crop(float u,float v,int w,int h,int bw,int bh){double ar=w/(double)h,br=bw/(double)bh;return ar>br?new float[]{(float)(.5+(clamp(u)-.5)*br/ar),(float)clamp(v)}:new float[]{(float)clamp(u),(float)(.5+(clamp(v)-.5)*ar/br)};}
}
