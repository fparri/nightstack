package it.nightstack.camera;
import java.io.*;import java.util.*;
public class NightColorTest {
 static void require(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
 public static void main(String[] args)throws Exception{
  int[] a=NightDevelop.curve(27,65,3160,.4,false),b=NightDevelop.curve(27,65,6583,.06,false);require(a[27]<b[27]&&a[65]<b[65],"long exposure shoulder");require(NightDevelop.render(255,0,0,0,255)==0xffffffff,"neutral white");
  int prior=-1,distinct=0;for(int z=40;z<=120;z++){int p=NightDevelop.render(z,65,-20,-35,32);int red=p>>16&255;require(red<250&&red>=prior,"chroma shoulder");if(red!=prior)distinct++;prior=red;}require(distinct>=12,"shoulder preserves gradation");
  int[] preview=new int[128*96];for(int i=0;i<preview.length;i++){int v=20+(i%128)/3;preview[i]=0xff000000|v*0x010101;}NightDevelop.SceneGrid grid=new NightDevelop.SceneGrid(preview,128,96,40,60);NightDevelop.Region one=grid.region(0,0,128,96),two=grid.region(48,24,128,96);require(one.map(110,55,50+30*128,128)==two.map(110,55,2+6*64,64),"global grid coordinates");
  float[] p=PreviewGeometry.sensorPoint(.5f,0,90,0);require(Math.abs(p[0])<1e-5&&Math.abs(p[1]-.5)<1e-5,"90 deg tap");p=PreviewGeometry.crop(0,.5f,4000,3000,1920,1080);require(Math.abs(p[0])<1e-5&&Math.abs(p[1]-.5)<1e-5,"crop center");p=PreviewGeometry.crop(0,0,4000,3000,1920,1080);require(Math.abs(p[1]-.125)<1e-5,"vertical crop");
  File dir=java.nio.file.Files.createTempDirectory("ns-parts-test").toFile();try{Map<String,File> files=new LinkedHashMap<>();for(int i=0;i<24;i++){File f=new File(dir,"frame"+i);try(RandomAccessFile out=new RandomAccessFile(f,"rw")){out.setLength(18_000_000L);}files.put(f.getName(),f);}List<List<String>> groups=BenchmarkParts.group(files);require(groups.size()==5,"24 YUV split");int n=0;for(List<String> group:groups){long bytes=0;for(String k:group){bytes+=files.get(k).length()+4096;n++;}require(bytes<=BenchmarkParts.LIMIT,"ZIP cap");}require(n==24,"all frames");}finally{for(File f:dir.listFiles())f.delete();dir.delete();}
  System.out.println("PASS: long exposure curve, saturated gradation, neutral white, global grid, preview tap/crop and 24-frame ZIP grouping");
 }
}
