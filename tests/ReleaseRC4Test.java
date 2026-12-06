package it.nightstack.camera;

public class ReleaseRC4Test {
 public static void main(String[] args){
  long start=1000,deadline=start+8500,candidateDeadline=deadline-1500;
  check(FocusMetric.remainingMs(candidateDeadline,start,2800)==2800);
  check(FocusMetric.remainingMs(candidateDeadline,candidateDeadline-7,150)==7);
  check(FocusMetric.remainingMs(candidateDeadline,candidateDeadline,20)==0);
  check(FocusMetric.remainingMs(candidateDeadline,candidateDeadline+10,20)==0);
  check(FocusMetric.remainingMs(deadline,candidateDeadline,2800)==1500);
  check(FocusMetric.remainingMs(deadline,deadline-1,150)==1);
  check(FocusMetric.remainingMs(deadline,deadline,150)==0);
  // Partial scans must retain the original score and a meaningful improvement.
  check(FocusMetric.choose(new double[]{.5,.9,Double.NaN})==1);
  check(FocusMetric.choose(new double[]{Double.NaN,.9,1.0})==-1);
  check(FocusMetric.choose(new double[]{.5,.52,Double.NaN})==-1);
  System.out.println("PASS: RC4 monotonic focus wait budget and conservative partial-scan selection");
 }
 private static void check(boolean ok){if(!ok)throw new AssertionError("Focus budget/selection regression");}
}
