package it.nightstack.camera;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;
import javax.imageio.stream.ImageInputStream;

/** Test file-backed preview coordinates and the regional JPEG source overload. */
public final class HighResolutionTest {
    private static void check(boolean yes){if(!yes)throw new AssertionError("regional preview or JPEG parity");}
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("nightstack-highres");File raw=dir.resolve("source.nv21").toFile(),raster=dir.resolve("source.argb").toFile(),jpeg=dir.resolve("large.jpg").toFile();
        try{
            int w=34,h=22;byte[] data=new byte[w*h*3/2];new Random(7).nextBytes(data);Files.write(raw.toPath(),data);
            for(int rotation:new int[]{0,90,180,270})for(Nv21Source.Range range:Nv21Source.Range.values()){
                Nv21Source mem=new Nv21Source(data,w,h,rotation,range),disk=new Nv21Source(raw,w,h,rotation,range);
                for(int[] size:new int[][]{{13,17},{8,5},{51,37},{1,1}}){check(Arrays.equals(mem.preview(size[0],size[1]),disk.preview(size[0],size[1])));check(Arrays.equals(mem.previewY(size[0],size[1]),disk.previewY(size[0],size[1])));}
                for(int[] roi:new int[][]{{0,0,mem.width(),mem.height()},{1,3,9,7},{mem.width()-5,mem.height()-7,5,7}}){check(Arrays.equals(mem.read(roi[0],roi[1],roi[2],roi[3]),disk.read(roi[0],roi[1],roi[2],roi[3])));check(Arrays.equals(mem.readYuv(roi[0],roi[1],roi[2],roi[3]),disk.readYuv(roi[0],roi[1],roi[2],roi[3])));}
                int[] rgb=mem.read(0,0,mem.width(),mem.height());try(DataOutputStream out=new DataOutputStream(new FileOutputStream(raster))){for(int v:rgb)out.writeInt(v);}
                ByteArrayOutputStream old=new ByteArrayOutputStream(),now=new ByteArrayOutputStream();StreamingJpeg.encode(raster,mem.width(),mem.height(),old,96,()->{});StreamingJpeg.encode(disk,now,96,()->{});check(Arrays.equals(old.toByteArray(),now.toByteArray()));
            }
            // File is larger than the JVM heap in the runner (-Xmx48m).
            try(RandomAccessFile f=new RandomAccessFile(raw,"rw")){f.setLength(72_000_000L);f.seek(0);f.write(new byte[4096]);}
            // All rotations tested at 48 MP without a full-frame allocation.
            for(int rotation:new int[]{0,90,180,270}){Nv21Source large=new Nv21Source(raw,8000,6000,rotation,Nv21Source.Range.FULL);check(large.preview(256,192).length==49152);check(large.previewY(256,192).length==49152);}
            System.out.println("PASS: regional NV21 previews bit-exact (4 rotations, 2 ranges); reference JPEG byte-exact; 48 MP sparse NV21 previews under -Xmx48m");
            if(args.length>0&&args[0].equals("night-large")){
                long start=System.nanoTime();try(OutputStream out=new FileOutputStream(jpeg)){StreamingJpeg.encode(new Nv21Source(raw,8000,6000,0),out,96,()->{});}
                try(ImageInputStream in=ImageIO.createImageInputStream(jpeg)){var reader=ImageIO.getImageReaders(in).next();try{reader.setInput(in);check(reader.getWidth(0)==8000&&reader.getHeight(0)==6000);var param=reader.getDefaultReadParam();param.setSourceRegion(new java.awt.Rectangle(100,100,16,16));check(reader.read(0,param).getWidth()==16);}finally{reader.dispose();}}
                System.out.printf(Locale.US,"PASS: 48 MP regional reference JPEG under -Xmx48m; %d bytes; %.2f s desktop%n",jpeg.length(),(System.nanoTime()-start)/1e9);
            }
        }finally{raw.delete();raster.delete();jpeg.delete();Files.deleteIfExists(dir);}
    }
}
