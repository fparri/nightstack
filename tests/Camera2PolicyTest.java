import it.nightstack.camera.Camera2Policy;
public final class Camera2PolicyTest {
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args){
  Camera2Policy.Plan p=Camera2Policy.night(60001000L,6583,11,.0,true,0,0,100000,400000000,100,3200);
  check(p.ns==400000000&&p.iso>=3100&&p.iso<=3200);check(Camera2Policy.matches(p,p.ns,p.iso,0));check(!Camera2Policy.matches(p,60000000L,p.iso,0));check(!Camera2Policy.matches(p,p.ns,p.iso,1));check(!Camera2Policy.matches(p,null,p.iso,0));
  Camera2Policy.Plan hand=Camera2Policy.night(60001000L,6583,11,0,false,0,0,100000,400000000,100,3200);check(hand.ns<=100000000);
  Camera2Policy.Plan bright=Camera2Policy.night(10000000L,200,120,.1,true,0,0,100000,400000000,100,3200);check(bright.ns<10000000);
  check(Camera2Policy.focusConsistent(0f,0f));check(!Camera2Policy.focusConsistent(0f,3.63f));check(Camera2Policy.focusConsistent(4f,4.2f));
  check(Camera2Policy.requiredBytes(4000,3000,8,true)>144000000);check(Camera2Policy.night(0,0,0,0,true,0,0,1,4,100,3200)==null);
  long budget=Camera2Policy.requiredBytes(4000,3000,24,true);
  check(Camera2Policy.extendedCount(12,24,true,true,true,4000,3000,true,budget)==24);
  check(Camera2Policy.extendedCount(12,24,true,true,true,4000,3000,true,Camera2Policy.requiredBytes(4000,3000,16,true))==16);
  check(Camera2Policy.extendedCount(12,24,false,true,true,4000,3000,true,budget)==12);
  check(Camera2Policy.extendedCount(12,24,true,false,true,4000,3000,true,budget)==12);
  check(Camera2Policy.extendedCount(12,24,true,true,false,4000,3000,true,budget)==12);
  Camera2Policy.Plan shortP=Camera2Policy.shortAnchor(p,100000);check(shortP.ns==100000000&&shortP.iso==p.iso);check(Camera2Policy.shortAnchor(p,300000000)==null);check(Camera2Policy.shortAnchor(null,1)==null);
  check(Camera2Policy.coherentFrames(new Long[]{400000000L,399000000L},new Integer[]{3200,3200},new Integer[]{100,null}));check(!Camera2Policy.coherentFrames(new Long[]{400000000L,100000000L},new Integer[]{3200,3200},new Integer[]{100,100}));check(!Camera2Policy.coherentFrames(new Long[]{null},new Integer[]{3200},new Integer[]{100}));
  System.out.println("PASS: adaptive 24-frame budget, short anchors and exposure coherence");
  System.out.println("PASS: Camera2 exposure caps, actual metadata, focus drift and cache preflight");
 }
}
