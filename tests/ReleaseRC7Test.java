package it.nightstack.camera;
public final class ReleaseRC7Test {
 public static void main(String[] args){
  int w=128,h=128;int[] a=new int[w*h],b=new int[a.length];
  for(int j=0;j<h;j++)for(int i=0;i<w;i++){a[j*w+i]=64+(i/8%2)*128;b[j*w+i]=128;}
  SelfTestMetrics.Result r=SelfTestMetrics.measure(a,w,h),flat=SelfTestMetrics.measure(b,w,h);
  if(r.mean!=128||r.gradient<=0||flat.gradient!=0||r.clipped!=0||SelfTestMetrics.mae(a,b)!=64)throw new AssertionError("metrics");
  if(SelfTestMetrics.limitedToFull(16)!=0||SelfTestMetrics.limitedToFull(235)!=255||SelfTestMetrics.limitedToFull(0)!=0)throw new AssertionError("range");
  if(!SelfTestMetrics.exposureComparable(40000000L,800,40000000L,810)||SelfTestMetrics.exposureComparable(40000000L,800,80000000L,400)||SelfTestMetrics.exposureComparable(null,800,40000000L,800))throw new AssertionError("exposure");
  try{SelfTestMetrics.measure(a,64,64);throw new AssertionError("bad geometry accepted");}catch(IllegalArgumentException expected){}
  System.out.println("PASS: RC7 diagnostic metrics, range, exposure and ROI checks");
 }
}
