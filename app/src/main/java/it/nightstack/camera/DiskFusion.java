package it.nightstack.camera;

import java.io.*;
import java.util.*;
import java.util.function.*;

/** Full-resolution tiled fusion. Source regions are decoded on demand; output is a disk RGB raster. */
public final class DiskFusion {
    public interface Source {int width();int height();int[] read(int x,int y,int w,int h)throws IOException;int[] preview(int w,int h)throws IOException;}
    public static final class Result {public final int width,height,accepted,bracketed;public final double meanWeight;public final int[] acceptedIndices;public final CoverageGrid coverage;Result(int w,int h,int a,int b,double weight,int[] indices,CoverageGrid coverage){width=w;height=h;accepted=a;bracketed=b;meanWeight=weight;acceptedIndices=indices;this.coverage=coverage;}}
    private static final int HALO=64;
    private static int clamp(int n,int a,int b){return Math.max(a,Math.min(b,n));}
    public static Result run(List<Source> sources,List<Double> evs,Fusion.Mode mode,Fusion.Options options,int tile,File raster,BooleanSupplier cancelled,IntConsumer progress)throws IOException{
        return run(sources,evs,mode,options,tile,raster,cancelled,progress,null);
    }
    public static Result run(List<Source> sources,List<Double> evs,Fusion.Mode mode,Fusion.Options options,int tile,File raster,BooleanSupplier cancelled,IntConsumer progress,BenchmarkStages stages)throws IOException{
        if(sources.isEmpty()||sources.size()!=evs.size()||tile<128||tile%128!=0)throw new IllegalArgumentException();
        Runnable check=()->{if(cancelled.getAsBoolean())throw new java.util.concurrent.CancellationException();};
        check.run();Source ref=sources.get(0);int w=ref.width(),h=ref.height();double scale=Math.min(1,768.0/Math.max(w,h));int pw=Math.max(32,(int)Math.round(w*scale)),ph=Math.max(32,(int)Math.round(h*scale));
        Fusion.Options opts=new Fusion.Options(options.sharp,options.noise,options.hdr,options.ghost,options.best,options.rotation,false);
        Fusion registration=new Fusion(ref.preview(pw,ph),pw,ph,mode,opts);registration.setCancellation(cancelled);
        ArrayList<Source> accepted=new ArrayList<>();ArrayList<Integer> indices=new ArrayList<>();indices.add(0);ArrayList<Fusion.Registration> maps=new ArrayList<>();
        for(int i=1;i<sources.size();i++){check.run();Source src=sources.get(i);if(src.width()!=w||src.height()!=h)throw new IOException("Dimensioni JPEG incoerenti");if(registration.add(src.preview(pw,ph),evs.get(i))){accepted.add(src);indices.add(i);maps.add(registration.registration());}}
        int median=registration.median(),bracketed=registration.bracketed();byte[] correction=registration.hdrCorrection();registration=null;
        int total=((w+tile-1)/tile)*((h+tile-1)/tile),done=0;double sumWeight=0;CoverageGrid coverage=stages==null?null:new CoverageGrid(w,h);
        try(RandomAccessFile out=new RandomAccessFile(raster,"rw")){out.setLength((long)w*h*4);byte[] line=new byte[tile*4];
            for(int y=0;y<h;y+=tile)for(int x=0;x<w;x+=tile){check.run();int cw=Math.min(tile,w-x),ch=Math.min(tile,h-y),l=Math.max(0,x-HALO),t=Math.max(0,y-HALO),r=Math.min(w,x+cw+HALO),b=Math.min(h,y+ch+HALO),tw=r-l,th=b-t;
                int[] base=ref.read(l,t,tw,th);Fusion f=new Fusion(base,tw,th,mode,opts);f.setCancellation(cancelled);f.globalTone(median,bracketed);
                for(int j=0;j<accepted.size();j++){check.run();Fusion.Registration m=maps.get(j);int[] aligned=warp(accepted.get(j),m,l,t,tw,th,pw,ph,mode==Fusion.Mode.HDR?null:base,check);f.addRegistered(aligned,m.ev());}
                sumWeight+=f.meanWeight(x-l,y-t,cw,ch)*cw*ch;if(coverage!=null)coverage.add(f,x,y,x-l,y-t,cw,ch);
                final int xx0=x,yy0=y;int[] pixels=f.finish(null,stages==null?null:(stage,p,ww,hh)->stages.write(stage,p,ww,hh,xx0,yy0,xx0-l,yy0-t,cw,ch,w,h));for(int yy=0;yy<ch;yy++){check.run();for(int xx=0;xx<cw;xx++){int p=pixels[(y-t+yy)*tw+x-l+xx],i=xx*4;if(correction!=null)p=correct(p,correction,pw,ph,(x+xx+.5)*pw/w-.5,(y+yy+.5)*ph/h-.5);line[i]=(byte)(p>>>24);line[i+1]=(byte)(p>>>16);line[i+2]=(byte)(p>>>8);line[i+3]=(byte)p;}out.seek(((long)(y+yy)*w+x)*4);out.write(line,0,cw*4);}progress.accept(++done*100/total);
            }
        }return new Result(w,h,accepted.size()+1,bracketed,sumWeight/((long)w*h),indices.stream().mapToInt(Integer::intValue).toArray(),coverage);
    }
    private static int correct(int p,byte[] map,int w,int h,double x,double y){x=Math.max(0,Math.min(w-1,x));y=Math.max(0,Math.min(h-1,y));int a=(int)x,b=(int)y,c=Math.min(w-1,a+1),d=Math.min(h-1,b+1);double u=x-a,v=y-b;int q=(int)Math.round((1-v)*((1-u)*map[b*w+a]+u*map[b*w+c])+v*((1-u)*map[d*w+a]+u*map[d*w+c]));return 0xff000000|clamp(((p>>16)&255)+q,0,255)<<16|clamp(((p>>8)&255)+q,0,255)<<8|clamp((p&255)+q,0,255);}
    private static int[] warp(Source src,Fusion.Registration m,int l,int t,int w,int h,int pw,int ph,int[] reference,Runnable check)throws IOException{
        double sx=src.width()/(double)pw,sy=src.height()/(double)ph;
        // A bounded local correction (±8 registration pixels) plus rigid corner extrema.
        double minX=Double.POSITIVE_INFINITY,minY=minX,maxX=-minX,maxY=-minX;
        for(int yy:new int[]{t,t+h-1})for(int xx:new int[]{l,l+w-1}){double a=(xx+.5)/sx-.5,b=(yy+.5)/sy-.5;double x=(m.x(a,b)+.5)*sx-.5,y=(m.y(a,b)+.5)*sy-.5;minX=Math.min(minX,x);maxX=Math.max(maxX,x);minY=Math.min(minY,y);maxY=Math.max(maxY,y);}
        int a=clamp((int)Math.floor(minX-24*sx)-2,0,src.width()),b=clamp((int)Math.floor(minY-24*sy)-2,0,src.height()),c=clamp((int)Math.ceil(maxX+24*sx)+3,0,src.width()),d=clamp((int)Math.ceil(maxY+24*sy)+3,0,src.height());
        int[] out=new int[w*h];Arrays.fill(out,-1);if(c<=a||d<=b)return out;int rw=c-a,rh=d-b;int[] raw=src.read(a,b,rw,rh);
        FineTileAlignment fine=null;
        if(reference!=null&&Math.max(sx,sy)>1.5){fine=new FineTileAlignment(reference,w,h,l,t,(xx,yy)->{double px=(l+xx+.5)/sx-.5,py=(t+yy+.5)/sy-.5;int p=sample(raw,rw,rh,(m.x(px,py)+.5)*sx-.5-a,(m.y(px,py)+.5)*sy-.5-b);return p<0?-1:NoiseMap.luma(p);},check);}
        for(int y=0;y<h;y++){check.run();for(int x=0;x<w;x++){double xx=l+x,yy=t+y,dx=fine==null?0:fine.x(xx,yy),dy=fine==null?0:fine.y(xx,yy),px=(xx+dx+.5)/sx-.5,py=(yy+dy+.5)/sy-.5;out[y*w+x]=sample(raw,rw,rh,(m.x(px,py)+.5)*sx-.5-a,(m.y(px,py)+.5)*sy-.5-b);}}
        return out;
    }
    private static int sample(int[] raw,int rw,int rh,double u,double v){if(u<0||v<0||u>rw-1||v>rh-1)return -1;int ix=(int)u,iy=(int)v,jx=Math.min(rw-1,ix+1),jy=Math.min(rh-1,iy+1),fx=(int)Math.round((u-ix)*256),fy=(int)Math.round((v-iy)*256);int p=raw[iy*rw+ix],q=raw[iy*rw+jx],r=raw[jy*rw+ix],s=raw[jy*rw+jx],rgb=0;for(int z=0;z<=16;z+=8)rgb|=(((((p>>z)&255)*(256-fx)*(256-fy)+((q>>z)&255)*fx*(256-fy)+((r>>z)&255)*(256-fx)*fy+((s>>z)&255)*fx*fy+32768)>>16)<<z);return rgb;}
}
