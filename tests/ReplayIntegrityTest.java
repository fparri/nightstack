import java.nio.file.*;import java.util.zip.*;import java.io.*;import java.security.*;
public class ReplayIntegrityTest {
 public static void main(String[] args)throws Exception{
  Path dir=Files.createTempDirectory("replayintegrity"),zip=dir.resolve("part.zip");String name="frames/frame_01.nv21";byte[] data={1,2,3,4};
  String digest=java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
  try{
   for(boolean good:new boolean[]{true,false}){
    try(ZipOutputStream z=new ZipOutputStream(Files.newOutputStream(zip))){z.putNextEntry(new ZipEntry(name));z.write(data);z.closeEntry();z.putNextEntry(new ZipEntry("SHA256SUMS.txt"));z.write(((good?digest:"0".repeat(64))+"  "+name+"\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));z.closeEntry();}
    try(ZipFile z=new ZipFile(zip.toFile())){try{File out=ReplayBenchmark.extract(z,name,dir);if(!good)throw new AssertionError("Corruption accepted");Files.delete(out.toPath());}catch(IOException e){if(good)throw e;}}
   }
   System.out.println("PASS: replay verifies SHA-256 and rejects mismatched parts");
  }finally{try(var files=Files.list(dir)){for(Path f:files.toList())Files.deleteIfExists(f);}Files.delete(dir);}
 }
}
