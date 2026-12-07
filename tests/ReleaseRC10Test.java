package it.nightstack.camera;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.Random;
public final class ReleaseRC10Test {
    private static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
    public static void main(String[] args){
        int[] modes={0,1};
        check(StabilizationPolicy.requested(0,modes,true,true,0)==-1,"template default");
        check(StabilizationPolicy.requested(1,modes,true,true,1)==1,"disable EIS then OIS");
        check(StabilizationPolicy.requested(1,modes,true,false,0)==1,"EIS off");
        check(StabilizationPolicy.requested(1,modes,true,false,null)==-1,"EIS unknown");
        check(StabilizationPolicy.requested(1,modes,true,false,2)==-1,"EIS preview");
        check(StabilizationPolicy.requested(1,new int[]{0},true,true,0)==-1,"unsupported");
        check(StabilizationPolicy.requested(2,modes,true,false,1)==0,"OIS off");
        check(StabilizationPolicy.requested(1,modes,false,true,0)==-1,"key missing");
        check(!StabilizationPolicy.telemetry(true,null,true)&&!StabilizationPolicy.telemetry(false,modes,true)&&!StabilizationPolicy.telemetry(true,modes,false)&&StabilizationPolicy.telemetry(true,modes,true),"telemetry gate");
        check(CaptureIntelligence.minimumNightFrames(9)==5,"half rounded up");
        check(CaptureIntelligence.canFinishNight(8,4,true,true,true),"early group");
        check(!CaptureIntelligence.canFinishNight(8,3,true,true,true)&&!CaptureIntelligence.canFinishNight(8,4,false,true,true)&&!CaptureIntelligence.canFinishNight(8,4,true,false,true)&&!CaptureIntelligence.canFinishNight(8,4,true,true,false)&&!CaptureIntelligence.canFinishNight(8,8,true,true,true),"early gates");
        Random r=new Random(10);
        for(int n:new int[]{1,17,100,2000})for(int up:new int[]{1,2,3})for(int vp:new int[]{1,2,3}){
            int x=2,y=2,ur=(n+x)*up+5,vr=(n+x)*vp+9;byte[] ub=new byte[3*ur+5],vb=new byte[3*vr+9];r.nextBytes(ub);r.nextBytes(vb);
            for(boolean direct:new boolean[]{false,true}){
                ByteBuffer u=direct?ByteBuffer.allocateDirect(ub.length).put(ub):ByteBuffer.wrap(ub),v=direct?ByteBuffer.allocateDirect(vb.length).put(vb):ByteBuffer.wrap(vb);u.position(5);v.position(9);
                u.limit(5+y*ur+(x+n-1)*up+1);v.limit(9+y*vr+(x+n-1)*vp+1);
                byte[] a=new byte[n],b=new byte[n],expected=new byte[n*2],out=new byte[n*2];
                YuvPacking.row(u,ur,up,x,y,n,a);YuvPacking.row(v,vr,vp,x,y,n,b);YuvPacking.interleaveVu(a,b,expected);YuvPacking.chromaRow(u,ur,up,v,vr,vp,x,y,out);
                check(Arrays.equals(expected,out)&&u.position()==5&&v.position()==9,"chroma parity / positions");
                v.limit(v.limit()-1);try{YuvPacking.chromaRow(u,ur,up,v,vr,vp,x,y,out);throw new AssertionError("truncated chroma");}catch(IllegalArgumentException ok){}
            }
        }
        int[] flat=new int[64*64],edge=flat.clone(),blur=flat.clone();Arrays.fill(flat,128);for(int y=0;y<64;y++)for(int x=0;x<64;x++){edge[y*64+x]=x<32?32:224;blur[y*64+x]=Math.min(224,Math.max(32,128+(x-32)*16));}
        check(SelfTestMetrics.laplacianVariance(flat,64,64)==0,"flat");
        check(SelfTestMetrics.laplacianVariance(edge,64,64)>SelfTestMetrics.laplacianVariance(blur,64,64),"edge vs blurred edge");
        System.out.println("PASS RC10: OIS capability/EIS/telemetry policy, 72 chroma layouts heap/direct, bounds, Laplacian diagnostic, early stop guards");
    }
}
