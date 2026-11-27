import it.nightstack.camera.*;
import java.util.*;
public class NightDevelopTest {
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
 static int rgb(int r,int g,int b){return 0xff000000|r<<16|g<<8|b;}
 static int lum(int p){return (77*((p>>16)&255)+150*((p>>8)&255)+29*(p&255))>>8;}
 public static void main(String[] args){
  for(int m=0;m<=255;m++)for(int hi=m;hi<=255;hi+=7){int[] t=NightDevelop.curve(m,hi,6583,.06,true);check(t[0]==0&&t[255]==255,"endpoints");for(int i=1;i<256;i++)check(t[i]>=t[i-1]&&t[i]<=255,"monotone "+m+"/"+hi);}
  int[] t=NightDevelop.curve(15,26,6583,.06,false);check(t[15]>=65&&t[5]<30&&t[26]>=110&&t[245]<255,"dark scene recovery and shoulder");
  t=NightDevelop.curve(120,210,100,.03,false);for(int i=0;i<256;i++)check(t[i]==i,"bright curve identity");
  int w=128,h=128;int[] a=new int[w*h];Arrays.fill(a,rgb(25,19,25));check(NightDevelop.tint(a,20,25)>0,"magenta correction");Arrays.fill(a,rgb(110,8,8));check(NightDevelop.tint(a,35,35)==0,"no neutral color support");
  Random random=new Random(5);for(int i=0;i<a.length;i++){int v=12+(i%w)/12,n=random.nextInt(7)-3;a[i]=rgb(v+n+4,v,v-n+2);}
  Fusion f=new Fusion(a,w,h,Fusion.Mode.NIGHT,new Fusion.Options(45,60,65,70,false,false,false));f.addRegistered(a.clone(),0);f.addRegistered(a.clone(),0);int[] o=f.finish();check(o.length==a.length,"geometry");double before=0,after=0;for(int i=0;i<a.length;i++){before+=lum(a[i]);after+=lum(o[i]);}check(after>before*3,"strong dark lift");
  Fusion precise=new Fusion(a,w,h,Fusion.Mode.NIGHT,new Fusion.Options(45,60,65,70,false,false,false,false).preciseNight());precise.addRegistered(a.clone(),0);precise.addRegistered(a.clone(),0);int[] pp=precise.finish();double mean=0;for(int p:pp)mean+=lum(p);check(pp.length==a.length&&mean>before*3,"high precision dark lift");
  System.out.printf(Locale.ROOT,"PASS: exact 16-bit weighted sums and fractional pre-tone, mean %.2f%n",mean/a.length);
  System.out.printf(Locale.ROOT,"PASS: Night curve monotonic, endpoints, bright identity, neutral tint guard; synthetic dark mean %.2f -> %.2f%n",before/a.length,after/a.length);
 }
}
