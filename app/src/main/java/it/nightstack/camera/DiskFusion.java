package it.nightstack.camera;

import java.io.*;
import java.util.*;
import java.util.function.*;

/** Full-resolution tiled fusion. Source regions are decoded on demand; output is a disk RGB raster. */
public final class DiskFusion {
    public interface Source {int width();int height();int[] read(int x,int y,int w,int h)throws IOException;int[] preview(int w,int h)throws IOException;}
    public static final class Timing {public long previewRegistration,regionDecode,alignment,accumulation,development,rasterWrite;public long fineAlignment,coordinateMap,resampling,hdrPyramid,hdrPyramidBlend;public double hdrDemand=Double.NaN;public long confidenceSum,confidenceCount,nativeWarpTiles,accumulatorCacheTiles;public int srPhaseMask,srPilotSelectedQuarter;public final java.util.List<Double> srPilotSupport=new java.util.ArrayList<>(),srPilotSupport15=new java.util.ArrayList<>(),srPilotSupport125=new java.util.ArrayList<>();public double meanConfidence(){return confidenceCount==0?Double.NaN:confidenceSum/(255.0*confidenceCount);}public long total(){return previewRegistration+regionDecode+alignment+accumulation+development+rasterWrite;}}
    public static final class Result {public final Timing timing;public final int width,height,accepted,bracketed;public final boolean superApplied;public final double superCoverage;public final double meanWeight;public final int tile,srPilotPasses,srPilotSamples;public final String srReason;public final int[] acceptedIndices;public final CoverageGrid coverage;Result(int w,int h,int a,int b,double weight,int[] indices,CoverageGrid coverage,Timing timing,boolean sr,double srCoverage,int tile,String srReason,int pilotPasses,int pilotSamples){this.tile=tile;this.srReason=srReason;this.srPilotPasses=pilotPasses;this.srPilotSamples=pilotSamples;this.superApplied=sr;this.superCoverage=srCoverage;this.timing=timing;width=w;height=h;accepted=a;bracketed=b;meanWeight=weight;acceptedIndices=indices;this.coverage=coverage;}}
    private static final int HALO=64;
    static int pilotPasses(List<Double> support){return (int)support.stream().filter(v->v>=.60).count();}
    static boolean pilotAdmits(List<Double> support,double mean,boolean all){return !support.isEmpty()&&pilotPasses(support)*3>=support.size()*2&&(!all||pilotPasses(support)==support.size())&&support.stream().mapToDouble(v->v).average().orElse(0)>=mean;}
    static int autoSrQuarter(List<Double> s8,List<Double> s6,List<Double> s5){return pilotAdmits(s8,.85,true)?8:pilotAdmits(s6,.70,false)?6:pilotAdmits(s5,.60,false)?5:0;}
    private static int clamp(int n,int a,int b){return Math.max(a,Math.min(b,n));}
    public static Result run(List<Source> sources,List<Double> evs,Fusion.Mode mode,Fusion.Options options,int tile,File raster,BooleanSupplier cancelled,IntConsumer progress)throws IOException{
        return run(sources,evs,mode,options,tile,raster,cancelled,progress,null);
    }
    public static Result run(List<Source> sources,List<Double> evs,Fusion.Mode mode,Fusion.Options options,int tile,File raster,BooleanSupplier cancelled,IntConsumer progress,BenchmarkStages stages)throws IOException{
        return run(sources,evs,mode,options,tile,raster,cancelled,progress,stages,null);
    }
    static Result run(List<Source> sources,List<Double> evs,Fusion.Mode mode,Fusion.Options options,int tile,File raster,BooleanSupplier cancelled,IntConsumer progress,BenchmarkStages stages,Fusion.Accelerator accelerator)throws IOException{
        if(sources.isEmpty()||sources.size()!=evs.size()||tile<128||tile%128!=0)throw new IllegalArgumentException();
        Runnable check=()->{if(cancelled.getAsBoolean())throw new java.util.concurrent.CancellationException();};
        if(options.nativeYuv&&mode==Fusion.Mode.NIGHT&&sources.stream().allMatch(a->a instanceof Nv21Source)&&evs.stream().allMatch(a->Math.abs(a)<.001)&&sources.stream().allMatch(a->((Nv21Source)a).range()==((Nv21Source)sources.get(0)).range()))return runYuv(sources,options,tile,raster,cancelled,progress,stages,check);
        Timing timing=new Timing();long phase=System.nanoTime();check.run();Source ref=sources.get(0);int w=ref.width(),h=ref.height();double scale=Math.min(1,1024.0/Math.max(w,h));int pw=Math.max(32,(int)Math.round(w*scale)),ph=Math.max(32,(int)Math.round(h*scale));
        Fusion.Options opts=new Fusion.Options(options.sharp,options.noise,options.hdr,options.ghost,options.best,options.rotation,false,options.multiBand,options.adaptiveNight,options.nightIso,options.nightExposure);
        Fusion registration=new Fusion(ref.preview(pw,ph),pw,ph,mode,opts);registration.setCancellation(cancelled);
        ArrayList<Source> accepted=new ArrayList<>();ArrayList<Integer> indices=new ArrayList<>();indices.add(0);ArrayList<Fusion.Registration> maps=new ArrayList<>();
        for(int i=1;i<sources.size();i++){check.run();Source src=sources.get(i);if(src.width()!=w||src.height()!=h)throw new IOException("Dimensioni JPEG incoerenti");if(registration.add(src.preview(pw,ph),evs.get(i))){accepted.add(src);indices.add(i);maps.add(registration.registration());}}
        int median=registration.median(),bracketed=registration.bracketed(),p95=mode==Fusion.Mode.NIGHT?registration.percentile95():-1;double nightTint=mode==Fusion.Mode.NIGHT?registration.nightTint():0;NightDevelop.SceneGrid colorGrid=mode==Fusion.Mode.NIGHT?registration.nightGrid():null;double hdrDemand=mode==Fusion.Mode.HDR&&bracketed>0?registration.hdrDemand():0;timing.hdrDemand=mode==Fusion.Mode.HDR?hdrDemand:Double.NaN;byte[] correction=registration.hdrCorrection();registration=null;timing.previewRegistration=System.nanoTime()-phase;
        // SR requires genuine fractional diversity before allocating a candidate raster.
        int phases=1;for(Fusion.Registration m:maps){double px=(pw-1)*.5,py=(ph-1)*.5;double dx=(m.x(px,py)-px)*w/pw,dy=(m.y(px,py)-py)*h/ph;phases|=1<<(Math.floorMod((int)Math.round(dx*2),2)+2*Math.floorMod((int)Math.round(dy*2),2));}
        timing.srPhaseMask=phases;
        boolean srRequested=mode==Fusion.Mode.DETAIL&&options.superResolution;
        boolean trySr=srRequested&&accepted.size()>=3&&w<=32767&&h<=32767;
        String srReason=!srRequested?"not_requested":accepted.size()<3?"insufficient_frames":w>32767||h>32767?"dimensions_exceed_jpeg_limit":"candidate";
        int pilotPasses=0,pilotSamples=0;int scaleQuarter=options.srScaleQuarter==0?8:options.srScaleQuarter;
        if(trySr){
            // Check native-pixel observations before allocating 2x raster or shrinking tiles.
            double[][] locations={{.25,.25},{.5,.5},{.75,.75},{.75,.25},{.25,.75},{.5,.15},{.5,.85}};
            for(int pi=0;pi<locations.length;pi++){// Only spend extra work on an inconclusive diagonal sample.
                if(pi==3&&(options.srScaleQuarter!=0&&(pilotPasses==0||pilotPasses==3)||options.srScaleQuarter==0&&(pilotAdmits(timing.srPilotSupport,.85,true)||timing.srPilotSupport125.stream().allMatch(v->v==0))))break;
                double[] point=locations[pi];
                check.run();int tw=Math.min(128,w),th=Math.min(128,h),l=clamp((int)(w*point[0])-tw/2,0,w-tw),t=clamp((int)(h*point[1])-th/2,0,h-th);
                phase=System.nanoTime();int[] base=ref.read(l,t,tw,th);timing.regionDecode+=System.nanoTime()-phase;
                DiskSuperResolution pilot=new DiskSuperResolution(base,tw,th,scaleQuarter);
                for(int j=0;j<accepted.size();j++)warp(accepted.get(j),maps.get(j),l,t,tw,th,pw,ph,base,check,timing,pilot);
                phase=System.nanoTime();double support=pilot.preflight(check);timing.srPilotSupport.add(support);if(options.srScaleQuarter==0){timing.srPilotSupport15.add(pilot.preflight(6,check));timing.srPilotSupport125.add(pilot.preflight(5,check));}if(support>=.60)pilotPasses++;pilotSamples++;timing.development+=System.nanoTime()-phase;
            }
            boolean passed=pilotPasses*3>=pilotSamples*2;
            if(options.srScaleQuarter==0){int selected=autoSrQuarter(timing.srPilotSupport,timing.srPilotSupport15,timing.srPilotSupport125);passed=selected!=0;if(passed){scaleQuarter=selected;pilotPasses=pilotPasses(selected==8?timing.srPilotSupport:selected==6?timing.srPilotSupport15:timing.srPilotSupport125);}}
            timing.srPilotSelectedQuarter=passed?scaleQuarter:0;
            if(!passed){trySr=false;srReason=Integer.bitCount(phases)<3?"insufficient_global_phase_diversity":"insufficient_local_pilot_support";}
        }
        // SR needs four high-resolution float planes and per-frame observations.
        // Keep the regular tile if possible; shrink only for an admitted SR job.
        if(trySr){Runtime rt=Runtime.getRuntime();long free=rt.maxMemory()-(rt.totalMemory()-rt.freeMemory())-40*1048576L;int safe=0;for(int n:new int[]{512,256,128})if(n<=tile&&free>=(long)(n+2*HALO)*(n+2*HALO)*(200+4L*sources.size())+8*1048576L){safe=n;break;}if(safe==0){trySr=false;srReason="insufficient_sr_memory";}else tile=safe;}
        File srRaster=new File(raster.getParentFile(),raster.getName()+".sr");double srArea=0;
        int total=((w+tile-1)/tile)*((h+tile-1)/tile),done=0;double sumWeight=0;CoverageGrid coverage=stages==null?null:new CoverageGrid(w,h);
        try(RandomAccessFile out=new RandomAccessFile(raster,"rw");RandomAccessFile srOut=trySr?new RandomAccessFile(srRaster,"rw"):null){out.setLength((long)w*h*4);if(srOut!=null)srOut.setLength((long)DiskSuperResolution.scaled(w,scaleQuarter)*DiskSuperResolution.scaled(h,scaleQuarter)*4);byte[] line=new byte[tile*8];
            for(int y=0;y<h;y+=tile)for(int x=0;x<w;x+=tile){check.run();int cw=Math.min(tile,w-x),ch=Math.min(tile,h-y),l=Math.max(0,x-HALO),t=Math.max(0,y-HALO),r=Math.min(w,x+cw+HALO),b=Math.min(h,y+ch+HALO),tw=r-l,th=b-t;
                phase=System.nanoTime();int[] base=ref.read(l,t,tw,th);timing.regionDecode+=System.nanoTime()-phase;phase=System.nanoTime();Fusion f=new Fusion(base,tw,th,mode,options.highPrecision?opts.preciseNight():opts);f.setAccelerator(accelerator);if((mode==Fusion.Mode.NIGHT||mode==Fusion.Mode.DETAIL)&&options.multiBand&&!Boolean.getBoolean("nightstack.disableBands"))f.enableTemporalBands(); MultiscaleExposure exposure=mode==Fusion.Mode.HDR&&bracketed>0&&options.hdr>0?new MultiscaleExposure(base,tw,th,check):null;DiskSuperResolution sr=trySr?new DiskSuperResolution(base,tw,th,scaleQuarter):null;f.setCancellation(cancelled);f.globalTone(median,bracketed,p95);f.globalHdrDemand(hdrDemand);f.globalNightTint(nightTint);if(colorGrid!=null)f.globalNightGrid(colorGrid.region(l,t,w,h));timing.accumulation+=System.nanoTime()-phase;
                WarpScratch scratch=new WarpScratch(tw*th);for(int j=0;j<accepted.size();j++){check.run();Fusion.Registration m=maps.get(j);Warp aligned=warp(accepted.get(j),m,l,t,tw,th,pw,ph,mode==Fusion.Mode.HDR?null:base,check,timing,sr,false,scratch);phase=System.nanoTime();f.addRegistered(aligned.pixels,m.ev(),aligned.confidence);if(exposure!=null){long pyramidStart=System.nanoTime();exposure.add(aligned.pixels,m.ev(),check);timing.hdrPyramid+=System.nanoTime()-pyramidStart;}timing.accumulation+=System.nanoTime()-phase;}
                if(f.accumulatorCacheUsed())timing.accumulatorCacheTiles++;sumWeight+=f.meanWeight(x-l,y-t,cw,ch)*cw*ch;if(coverage!=null)coverage.add(f,x,y,x-l,y-t,cw,ch);
                phase=System.nanoTime();final int xx0=x,yy0=y;int[] pixels=f.finish(null,stages==null?null:(stage,p,ww,hh)->stages.write(stage,p,ww,hh,xx0,yy0,xx0-l,yy0-t,cw,ch,w,h));long blendStart=System.nanoTime();boolean pyramid=exposure!=null&&exposure.blend(pixels,options.hdr,hdrDemand,check);if(exposure!=null)timing.hdrPyramidBlend+=System.nanoTime()-blendStart;
                if(sr!=null){int[] high=sr.reconstruct(f.finish(false),pixels,check);if(sr.support()>=.60)srArea+=(long)cw*ch;int stride=DiskSuperResolution.scaled(tw,scaleQuarter),outW=DiskSuperResolution.scaled(w,scaleQuarter),cwS=DiskSuperResolution.scaled(cw,scaleQuarter),chS=DiskSuperResolution.scaled(ch,scaleQuarter),xS=DiskSuperResolution.scaled(x,scaleQuarter),yS=DiskSuperResolution.scaled(y,scaleQuarter),localX=DiskSuperResolution.scaled(x-l,scaleQuarter),localY=DiskSuperResolution.scaled(y-t,scaleQuarter);for(int yy=0;yy<chS;yy++){check.run();for(int xx=0;xx<cwS;xx++){int p=high[(localY+yy)*stride+localX+xx],i=xx*4;line[i]=(byte)(p>>>24);line[i+1]=(byte)(p>>>16);line[i+2]=(byte)(p>>>8);line[i+3]=(byte)p;}srOut.seek(((long)(yS+yy)*outW+xS)*4);srOut.write(line,0,cwS*4);}}timing.development+=System.nanoTime()-phase;phase=System.nanoTime();for(int yy=0;yy<ch;yy++){check.run();for(int xx=0;xx<cw;xx++){int p=pixels[(y-t+yy)*tw+x-l+xx],i=xx*4;if(correction!=null&&!pyramid)p=correct(p,correction,pw,ph,(x+xx+.5)*pw/w-.5,(y+yy+.5)*ph/h-.5);line[i]=(byte)(p>>>24);line[i+1]=(byte)(p>>>16);line[i+2]=(byte)(p>>>8);line[i+3]=(byte)p;}out.seek(((long)(y+yy)*w+x)*4);out.write(line,0,cw*4);}timing.rasterWrite+=System.nanoTime()-phase;progress.accept(++done*100/total);
            }
        }catch(IOException|RuntimeException|Error ex){srRaster.delete();throw ex;}
        double srCoverage=srArea/((long)w*h);boolean srApplied=trySr&&srCoverage>=.70;
        if(trySr)srReason=srApplied?"applied":"insufficient_final_tile_coverage";
        if(srApplied){try{java.nio.file.Files.move(srRaster.toPath(),raster.toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING);}catch(IOException ex){srRaster.delete();throw ex;}}else srRaster.delete();
        return new Result(srApplied?DiskSuperResolution.scaled(w,scaleQuarter):w,srApplied?DiskSuperResolution.scaled(h,scaleQuarter):h,accepted.size()+1,bracketed,sumWeight/((long)w*h),indices.stream().mapToInt(Integer::intValue).toArray(),coverage,timing,srApplied,srCoverage,tile,srReason,pilotPasses,pilotSamples);
    }
    private static Result runYuv(List<Source> sources,Fusion.Options options,int tile,File raster,BooleanSupplier cancelled,IntConsumer progress,BenchmarkStages stages,Runnable check)throws IOException{
        Nv21Source ref=(Nv21Source)sources.get(0);int w=ref.width(),h=ref.height();Timing timing=new Timing();long phase=System.nanoTime();double scale=Math.min(1,1024.0/Math.max(w,h));int pw=Math.max(32,(int)Math.round(w*scale)),ph=Math.max(32,(int)Math.round(h*scale));
        // Register on Y only; global tone/tint still use the calibrated RGB preview.
        Fusion.Options regOpts=new Fusion.Options(0,0,0,options.ghost,options.best,options.rotation,false);int[] referencePreview=ref.previewY(pw,ph);Fusion reg=new Fusion(referencePreview,pw,ph,Fusion.Mode.NIGHT,regOpts);reg.setCancellation(cancelled);ArrayList<Integer> indices=new ArrayList<>();indices.add(0);ArrayList<Fusion.Registration> maps=new ArrayList<>();
        for(int i=1;i<sources.size();i++){check.run();if(i>1&&(i-1)%11==0){reg=new Fusion(referencePreview,pw,ph,Fusion.Mode.NIGHT,regOpts);reg.setCancellation(cancelled);}Nv21Source a=(Nv21Source)sources.get(i);if(a.width()!=w||a.height()!=h)throw new IOException("YUV dimensions mismatch");if(reg.add(a.previewY(pw,ph),0)){indices.add(i);maps.add(reg.registration());}}
        int[] preview=ref.preview(pw,ph);int[] hist=new int[256];for(int p:preview)hist[NoiseMap.luma(p)]++;int median=percentile(hist,preview.length,.5),p95=percentile(hist,preview.length,.95);double tint=NightDevelop.tint(preview,median,p95);NightDevelop.SceneGrid colorGrid=new NightDevelop.SceneGrid(preview,pw,ph,median,p95);timing.previewRegistration=System.nanoTime()-phase;reg=null;preview=null;referencePreview=null;
        // Bound memory independently of the UI tile preference. Chroma grid origin is even.
        tile=Math.min(tile,512);int total=((w+tile-1)/tile)*((h+tile-1)/tile),done=0;double sumWeight=0;CoverageGrid coverage=stages==null?null:new CoverageGrid(w,h);
        try(RandomAccessFile out=new RandomAccessFile(raster,"rw")){out.setLength((long)w*h*4);byte[] line=new byte[tile*4];for(int y=0;y<h;y+=tile)for(int x=0;x<w;x+=tile){check.run();int cw=Math.min(tile,w-x),ch=Math.min(tile,h-y),l=Math.max(0,x-HALO),t=Math.max(0,y-HALO),tw=Math.min(w,x+cw+HALO)-l,th=Math.min(h,y+ch+HALO)-t;
            phase=System.nanoTime();int[] base=ref.readYuv(l,t,tw,th);timing.regionDecode+=System.nanoTime()-phase;phase=System.nanoTime();int[] gray=YuvFusion.gray(base);YuvFusion f=new YuvFusion(base,tw,th,options.ghost,options.adaptiveSpatial,gray);timing.accumulation+=System.nanoTime()-phase;
            WarpScratch scratch=new WarpScratch(tw*th);for(int j=1;j<indices.size();j++){check.run();Nv21Source a=(Nv21Source)sources.get(indices.get(j));Warp warp=warp(a,maps.get(j-1),l,t,tw,th,pw,ph,gray,check,timing,null,true,scratch);phase=System.nanoTime();f.add(warp.pixels,warp.confidence,a.reliability(),check);timing.accumulation+=System.nanoTime()-phase;}
            sumWeight+=f.meanWeight(x-l,y-t,cw,ch)*cw*ch;if(coverage!=null)for(int j=0;j<ch;j+=CoverageGrid.CELL)for(int i=0;i<cw;i+=CoverageGrid.CELL)coverage.values[((y+j)/CoverageGrid.CELL)*coverage.cols+(x+i)/CoverageGrid.CELL]=f.meanWeight(x-l+i,y-t+j,Math.min(CoverageGrid.CELL,cw-i),Math.min(CoverageGrid.CELL,ch-j));
            phase=System.nanoTime();final int xx=x,yy=y;int[] pixels=f.finish(ref.range(),options,median,p95,tint,colorGrid.region(l,t,w,h),stages==null?null:(stage,p,ww,hh)->stages.write(stage,p,ww,hh,xx,yy,xx-l,yy-t,cw,ch,w,h),check);timing.development+=System.nanoTime()-phase;
            phase=System.nanoTime();for(int j=0;j<ch;j++){check.run();for(int i=0;i<cw;i++){int p=pixels[(y-t+j)*tw+x-l+i],k=i*4;line[k]=(byte)(p>>>24);line[k+1]=(byte)(p>>>16);line[k+2]=(byte)(p>>>8);line[k+3]=(byte)p;}out.seek(((long)(y+j)*w+x)*4);out.write(line,0,cw*4);}timing.rasterWrite+=System.nanoTime()-phase;progress.accept(++done*100/total);
        }}return new Result(w,h,indices.size(),0,sumWeight/((long)w*h),indices.stream().mapToInt(Integer::intValue).toArray(),coverage,timing,false,0,tile,"native_yuv_no_sr",0,0);
    }
    private static int percentile(int[] hist,int n,double fraction){int sum=0;for(int i=0;i<hist.length;i++){sum+=hist[i];if(sum>=n*fraction)return i;}return 255;}
    private static int correct(int p,byte[] map,int w,int h,double x,double y){x=Math.max(0,Math.min(w-1,x));y=Math.max(0,Math.min(h-1,y));int a=(int)x,b=(int)y,c=Math.min(w-1,a+1),d=Math.min(h-1,b+1);double u=x-a,v=y-b;int q=(int)Math.round((1-v)*((1-u)*map[b*w+a]+u*map[b*w+c])+v*((1-u)*map[d*w+a]+u*map[d*w+c]));return 0xff000000|clamp(((p>>16)&255)+q,0,255)<<16|clamp(((p>>8)&255)+q,0,255)<<8|clamp((p&255)+q,0,255);}
    private static final class WarpScratch {final int[] pixels;byte[] confidence;short[] referenceLuma;WarpScratch(int n){pixels=new int[n];}short[] reference(int[] ref,int w,int h,Runnable check){if(referenceLuma==null)referenceLuma=FineTileAlignment.referenceLuma(ref,w,h,check);return referenceLuma;}byte[] confidence(){if(confidence==null)confidence=new byte[pixels.length];return confidence;}}
    private static final class Warp {final int[] pixels;final byte[] confidence;Warp(int[] p,byte[] c){pixels=p;confidence=c;}}
    private static Warp warp(Source src,Fusion.Registration m,int l,int t,int w,int h,int pw,int ph,int[] reference,Runnable check,Timing timing,DiskSuperResolution sr)throws IOException{return warp(src,m,l,t,w,h,pw,ph,reference,check,timing,sr,false,null);}
    private static Warp warp(Source src,Fusion.Registration m,int l,int t,int w,int h,int pw,int ph,int[] reference,Runnable check,Timing timing,DiskSuperResolution sr,boolean yuv,WarpScratch scratch)throws IOException{
        long phase=System.nanoTime();
        double sx=src.width()/(double)pw,sy=src.height()/(double)ph;
        // A bounded local correction (±8 registration pixels) plus rigid corner extrema.
        double minX=Double.POSITIVE_INFINITY,minY=minX,maxX=-minX,maxY=-minX;
        for(int yy:new int[]{t,t+h-1})for(int xx:new int[]{l,l+w-1}){double a=(xx+.5)/sx-.5,b=(yy+.5)/sy-.5;double x=(m.x(a,b)+.5)*sx-.5,y=(m.y(a,b)+.5)*sy-.5;minX=Math.min(minX,x);maxX=Math.max(maxX,x);minY=Math.min(minY,y);maxY=Math.max(maxY,y);}
        int a=clamp((int)Math.floor(minX-24*sx)-2,0,src.width()),b=clamp((int)Math.floor(minY-24*sy)-2,0,src.height()),c=clamp((int)Math.ceil(maxX+24*sx)+3,0,src.width()),d=clamp((int)Math.ceil(maxY+24*sy)+3,0,src.height());
        int[] out=scratch==null?new int[w*h]:scratch.pixels;if(c<=a||d<=b){Arrays.fill(out,-1);timing.alignment+=System.nanoTime()-phase;return new Warp(out,null);}int rw=c-a,rh=d-b;timing.alignment+=System.nanoTime()-phase;phase=System.nanoTime();int[] raw=yuv?((Nv21Source)src).readYuv(a,b,rw,rh):src.read(a,b,rw,rh);timing.regionDecode+=System.nanoTime()-phase;phase=System.nanoTime();
        long fineStart=System.nanoTime();FineTileAlignment fine=null;
        if(reference!=null&&Math.max(sx,sy)>1.5){byte[] luma=new byte[raw.length];for(int i=0;i<raw.length;i++)luma[i]=(byte)(yuv?(raw[i]>>16&255):NoiseMap.luma(raw[i]));short[] coarse=NativeRegistration.coarseLuma(luma,rw,rh,w,h,l,t,a,b,sx,sy,m);check.run();ThreadLocal<double[]> position=ThreadLocal.withInitial(()->new double[2]);fine=new FineTileAlignment(reference,w,h,l,t,(xx,yy)->{double px=(l+xx+.5)/sx-.5,py=(t+yy+.5)/sy-.5;double[] pos=position.get();m.map(px,py,pos);return sampleLuma(luma,rw,rh,(pos[0]+.5)*sx-.5-a,(pos[1]+.5)*sy-.5-b);},coarse,scratch==null?null:scratch.reference(reference,w,h,check),check);}
        timing.fineAlignment+=System.nanoTime()-fineStart;long mapStart=System.nanoTime();
        final FineTileAlignment field=fine;byte[] confidence=field==null?null:scratch==null?new byte[w*h]:scratch.confidence();int[] observations=sr==null?null:new int[w*h];
        // Standard fusion: generate the warp and resample in one native call, without per-pixel Java double arrays.
        if(sr==null&&NativeRegistration.available()){check.run();long startNative=System.nanoTime();if(NativeRegistration.warp(raw,rw,rh,w,h,l,t,a,b,sx,sy,m,field,out,confidence)){check.run();timing.nativeWarpTiles++;timing.resampling+=System.nanoTime()-startNative;if(confidence!=null)for(int i=0;i<confidence.length;i+=16)if(out[i]>=0){timing.confidenceSum+=confidence[i]&255;timing.confidenceCount++;}timing.alignment+=System.nanoTime()-phase;return new Warp(out,confidence);}}
        final Runtime runtime=Runtime.getRuntime();
        final long freeHeap=runtime.maxMemory()-(runtime.totalMemory()-runtime.freeMemory());
        final boolean nativeWarp=NativeRegistration.available()&&freeHeap>(long)w*h*16+32*1048576L;
        final double[] ux=nativeWarp?new double[w*h]:null,vy=nativeWarp?new double[w*h]:null;
        ParallelBands.sum(w,h,(start,end)->{double[] pos=new double[2];for(int y=start;y<end;y++){check.run();for(int x=0;x<w;x++){double xx=l+x,yy=t+y,dx=field==null?0:field.x(xx,yy),dy=field==null?0:field.y(xx,yy),px=(xx+dx+.5)/sx-.5,py=(yy+dy+.5)/sy-.5;int i=y*w+x;m.map(px,py,pos);double u=(pos[0]+.5)*sx-.5-a,v=(pos[1]+.5)*sy-.5-b;if(nativeWarp){ux[i]=u;vy[i]=v;}else out[i]=CubicSample.sample(raw,rw,rh,u,v);float conf=field==null?1:field.confidence(xx,yy);if(confidence!=null)confidence[i]=(byte)Math.round(255*conf);
            if(!nativeWarp&&observations!=null&&out[i]>=0&&conf>=.55&&Math.abs(NoiseMap.luma(out[i])-NoiseMap.luma(reference[i]))<=22){int ix=(int)Math.round(u),iy=(int)Math.round(v);if(ix>=0&&iy>=0&&ix<rw&&iy<rh){double du=ix-u,dv=iy-v,ox=m.cos*du+m.sin*dv*sx/sy,oy=-m.sin*du*sy/sx+m.cos*dv;observations[i]=DiskSuperResolution.observation(NoiseMap.luma(raw[iy*rw+ix]),ox,oy,Math.round(conf*127));}}}}return 0;});
        timing.coordinateMap+=System.nanoTime()-mapStart;long sampleStart=System.nanoTime();
        if(nativeWarp){check.run();if(NativeRegistration.resample(raw,rw,rh,ux,vy,out))timing.nativeWarpTiles++;else ParallelBands.sum(w,h,(start,end)->{for(int y=start;y<end;y++){check.run();for(int x=0;x<w;x++){int i=y*w+x;out[i]=CubicSample.sample(raw,rw,rh,ux[i],vy[i]);}}return 0;});check.run();}
        timing.resampling+=System.nanoTime()-sampleStart;
        if(sr!=null&&nativeWarp)ParallelBands.sum(w,h,(start,end)->{for(int y=start;y<end;y++){check.run();for(int x=0;x<w;x++){int i=y*w+x;double u=ux[i],v=vy[i];float conf=field==null?1:field.confidence(l+x,t+y);if(out[i]<0||conf<.55||Math.abs(NoiseMap.luma(out[i])-NoiseMap.luma(reference[i]))>22)continue;int ix=(int)Math.round(u),iy=(int)Math.round(v);if(ix<0||iy<0||ix>=rw||iy>=rh)continue;double du=ix-u,dv=iy-v;observations[i]=DiskSuperResolution.observation(NoiseMap.luma(raw[iy*rw+ix]),m.cos*du+m.sin*dv*sx/sy,-m.sin*du*sy/sx+m.cos*dv,Math.round(conf*127));}}return 0;});
        if(sr!=null)sr.add(observations);
        if(confidence!=null)for(int i=0;i<confidence.length;i+=16)if(out[i]>=0){timing.confidenceSum+=confidence[i]&255;timing.confidenceCount++;}
        timing.alignment+=System.nanoTime()-phase;return new Warp(out,confidence);
    }
    private static int sampleLuma(byte[] raw,int rw,int rh,double u,double v){if(u<0||v<0||u>rw-1||v>rh-1)return -1;int x=(int)u,y=(int)v,x1=Math.min(rw-1,x+1),y1=Math.min(rh-1,y+1);double fx=u-x,fy=v-y;return (int)Math.round((1-fy)*((raw[y*rw+x]&255)*(1-fx)+(raw[y*rw+x1]&255)*fx)+fy*((raw[y1*rw+x]&255)*(1-fx)+(raw[y1*rw+x1]&255)*fx));}
}
