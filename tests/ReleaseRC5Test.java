package it.nightstack.camera;

public final class ReleaseRC5Test {
    private static void check(boolean ok){if(!ok)throw new AssertionError("RC5 capture policy");}
    public static void main(String[] args){
        Camera2Policy.Plan p=new Camera2Policy.Plan(29_000_000L,800);
        Camera2Policy.Plan q=CaptureIntelligence.antiFlicker(p,50,1000,100_000_000,100,3200);
        check(q.ns==30_000_000L&&q.iso==773);
        check(Math.abs(Math.log(q.ns*(double)q.iso/(p.ns*(double)p.iso))/Math.log(2))<.05);
        check(CaptureIntelligence.antiFlicker(p,0,1000,100_000_000,100,3200)==p);
        check(CaptureIntelligence.antiFlicker(p,50,1000,29_000_000,100,3200)==p);
        check(CaptureIntelligence.antiFlicker(p,50,1000,100_000_000,800,3200)==p);
        Camera2Policy.Plan shortP=new Camera2Policy.Plan(3_000_000L,800);
        check(CaptureIntelligence.antiFlicker(shortP,50,1000,100_000_000,100,3200)==shortP);
        Camera2Policy.Plan p60=new Camera2Policy.Plan(17_000_000L,800);
        check(CaptureIntelligence.antiFlicker(p60,60,1000,100_000_000,100,3200).ns==16_666_667L);
        check(CaptureIntelligence.reusableFocus(true,true,true,1f,1.02f,100));
        check(!CaptureIntelligence.reusableFocus(true,true,true,1f,1.2f,100));
        check(!CaptureIntelligence.reusableFocus(true,true,true,1f,1f,351));
        check(!CaptureIntelligence.reusableFocus(false,true,true,1f,1f,50));
        check(!CaptureIntelligence.reusableFocus(true,false,true,1f,1f,50));
        check(!CaptureIntelligence.reusableFocus(true,true,false,1f,1f,50));
        check(!CaptureIntelligence.reusableFocus(true,true,true,null,1f,50));
        check(!CaptureIntelligence.reusableFocus(true,true,true,Float.NaN,1f,50));
        check(CaptureIntelligence.nightCeiling(0,true,false)==400);
        check(CaptureIntelligence.nightCeiling(0,false,false)==100);
        check(CaptureIntelligence.nightCeiling(0,true,true)==80);
        check(CaptureIntelligence.nightCeiling(60,true,true)==60);
        check(CaptureIntelligence.optionalWork(-1)&&CaptureIntelligence.optionalWork(2)&&!CaptureIntelligence.optionalWork(3));
        System.out.println("PASS: RC5 conservative focus reuse, 50/60 Hz manual exposure, face and thermal gates");
    }
}
