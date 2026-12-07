import java.nio.file.*;
import java.util.zip.*;
import java.io.*;
import java.security.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class ReplayIntegrityTest {
 static final String NAME="frames/frame_01.nv21";
 static final byte[] DATA={1,2,3,4};
 static final String REPORT="{\"version\":\"1.0.0-rc3\",\"framePartsPrefix\":\"bench_part\"}";
 static String digest()throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(DATA));}
 static void entry(ZipOutputStream z,String name,byte[] data)throws IOException{z.putNextEntry(new ZipEntry(name));z.write(data);z.closeEntry();}
 static void write(Path path,boolean frame,String manifest)throws Exception{
  try(ZipOutputStream z=new ZipOutputStream(Files.newOutputStream(path))){if(frame)entry(z,NAME,DATA);if(manifest!=null)entry(z,"SHA256SUMS.txt",manifest.getBytes(StandardCharsets.UTF_8));}
 }
 static void check(Path zip,Path dir,String report,boolean good,String error)throws Exception{
  try(ZipFile z=new ZipFile(zip.toFile())){
   try{File out=ReplayBenchmark.extract(z,NAME,dir,report);if(!good)throw new AssertionError("Invalid archive accepted: "+error);if(!Arrays.equals(DATA,Files.readAllBytes(out.toPath())))throw new AssertionError("Frame changed");Files.delete(out.toPath());}
   catch(IOException e){if(good||!e.getMessage().contains(error))throw e;if(Files.exists(dir.resolve("frame_01.nv21")))throw new AssertionError("Rejected frame left on disk");}
  }
 }
 static void duplicateEntry(Path zip,String name)throws Exception{
  String alternate=name.replace('0','9');if(alternate.equals(name))throw new AssertionError();
  try(ZipOutputStream z=new ZipOutputStream(Files.newOutputStream(zip))){entry(z,name,DATA);entry(z,alternate,DATA);}
  byte[] bytes=Files.readAllBytes(zip),from=alternate.getBytes(StandardCharsets.UTF_8),to=name.getBytes(StandardCharsets.UTF_8);
  for(int i=0;i<=bytes.length-from.length;i++){boolean match=true;for(int j=0;j<from.length;j++)if(bytes[i+j]!=from[j]){match=false;break;}if(match)System.arraycopy(to,0,bytes,i,to.length);}
  Files.write(zip,bytes);
 }
 public static void main(String[] args)throws Exception{
  List<String> frames=ReplayBenchmark.arrayObjects("{\"camera2Frames\":[{\"iso\":100,\"ois\":[{\"x\":1}],\"label\":\"]}\"},{\"iso\":200}]}","camera2Frames");
  if(frames.size()!=2||ReplayBenchmark.integer(frames.get(1),"iso")!=200)throw new AssertionError("Nested frame metadata");
  Path dir=Files.createTempDirectory("replayintegrity"),summary=dir.resolve("bench.zip"),part=dir.resolve("bench_part01.zip"),part2=dir.resolve("bench_part02.zip");String sum=digest()+"  "+NAME+"\n";
  try{
   write(summary,true,sum);check(summary,dir,null,true,"");
   write(summary,true,"0".repeat(64)+"  "+NAME+"\n");check(summary,dir,null,false,"Checksum mismatch");
   write(summary,true,sum+sum);check(summary,dir,null,false,"Duplicate checksum");
   write(summary,true,null);check(summary,dir,null,true,""); // legacy inline
   check(summary,dir,REPORT,false,"Missing SHA256SUMS");
   write(summary,false,null);write(part,true,sum);check(summary,dir,REPORT,true,"");
   Path renamed=dir.resolve("renamed.zip");Files.move(summary,renamed);check(renamed,dir,REPORT,true,"");Files.move(renamed,summary);
   write(part2,true,sum);check(summary,dir,REPORT,false,"Ambiguous frame");Files.delete(part2);
   write(summary,true,sum);check(summary,dir,REPORT,false,"Ambiguous frame");write(summary,false,null);
   write(part,true,null);check(summary,dir,REPORT,false,"Missing SHA256SUMS");check(summary,dir,null,true,"");
   duplicateEntry(part,NAME);check(summary,dir,REPORT,false,"Ambiguous ZIP entry");Files.delete(part);
   check(summary,dir,REPORT,false,"Missing "+NAME);
   ReplayBenchmark.configureHdr("{\"nativeHdrRequested\":false}");if(!Boolean.getBoolean("nightstack.javaHdr"))throw new AssertionError("HDR Java policy");
   ReplayBenchmark.configureHdr("{\"nativeHdrRequested\":true}");if(Boolean.getBoolean("nightstack.javaHdr"))throw new AssertionError("HDR native policy");
   System.clearProperty("nightstack.javaHdr");
   System.out.println("PASS: replay checksums, legacy, renamed summary, missing/duplicate frames, HDR policy");
  }finally{try(var files=Files.list(dir)){for(Path f:files.toList())Files.deleteIfExists(f);}Files.delete(dir);}
 }
}
