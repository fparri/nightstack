package it.nightstack.camera;
public final class ReleaseRC12ATest {
 private static void req(boolean b,String m){if(!b)throw new AssertionError(m);}
 public static void main(String[] args){
  long t=2_000_000_000L; GyroWindow g=new GyroWindow();
  req(!g.stableAt(t),"empty");g.add(t-20_000_000L,.01f);req(!g.stableAt(t),"single quiet sample");g.clear();
  for(int i=25;i>=0;i--)g.add(t-i*20_000_000L,.01f);
  req(g.stableAt(t),"sustained quiet");req(!g.stableAt(t+150_000_000L),"stale");g.clear();
  for(int i=25;i>=0;i--)g.add(t-i*20_000_000L,i==15?.25f:.01f);req(!g.stableAt(t),"motion spike");g.clear();
  for(int i=25;i>=0;i--)g.add(t-i*20_000_000L,.05f);req(!g.stableAt(t),"integrated movement");g.clear();
  for(int i=25;i>=0;i--)if(i<4||i>21)g.add(t-i*20_000_000L,.01f);req(!g.stableAt(t),"gap");
  req(Camera2Policy.manualGate(true,true,true,true).equals("request_keys_available"),"public manual gate");
  req(Camera2Policy.manualGate(false,true,true,true).equals("exposure_key_unavailable"),"no exposure key");
  req(Camera2Policy.manualGate(true,false,true,true).equals("sensitivity_key_unavailable"),"no ISO key");
  req(Camera2Policy.manualGate(true,true,false,true).equals("ae_mode_key_unavailable"),"no AE key");
  req(Camera2Policy.manualGate(true,true,true,false).equals("manual_ae_unavailable"),"no AE OFF");
  req(Camera2Policy.retryNightFocus(true,true,0f),"night zero retry");
  req(!Camera2Policy.retryNightFocus(false,true,0f)&&!Camera2Policy.retryNightFocus(true,true,2f)&&!Camera2Policy.retryNightFocus(true,true,null)&&!Camera2Policy.retryNightFocus(true,false,0f),"bounded retry");
  System.out.println("PASS RC12-A: gyro coverage/freshness/motion, shared manual gate, night AF retry");
 }
}
