package it.nightstack.camera;

/** Dependency-free, streaming JPEG RGB fusion. Pure Java; also runs on desktop JVM. */
public final class Fusion {
    private static final int[] LINEAR = new int[256];
    static { for (int i=0;i<256;i++) { double s=i/255.0; LINEAR[i]=(int)Math.round(4095*(s<=0.04045?s/12.92:Math.pow((s+0.055)/1.055,2.4))); } }
    private final int w,h,tw,th,step;
    private final int[] ref, thumb;
    private final short[] r,g,b;
    private final byte[] n;
    public enum Mode { NATURAL, NIGHT, HDR, DETAIL, DENOISE }
    private final Mode mode;
    public static final class Options {
        public final int sharp,noise,hdr,ghost;
        public final boolean best,rotation,superResolution;
        public Options(int sharp,int noise,int hdr,int ghost,boolean best,boolean rotation,boolean superResolution){
            this.sharp=clamp(sharp,0,100);this.noise=clamp(noise,0,100);this.hdr=clamp(hdr,0,100);this.ghost=clamp(ghost,0,100);this.best=best;this.rotation=rotation;this.superResolution=superResolution;
        }
        public static Options defaults(){return new Options(35,50,65,70,true,true,false);}
    }
    private final Options options;
    private final double refSharp;
    public static int bestIndex(double[] scores,double[] ev,boolean baselineOnly){
        if(scores.length==0||scores.length!=ev.length)throw new IllegalArgumentException("Empty or incompatible scores");
        int best=0;for(int i=1;i<scores.length;i++)if((!baselineOnly||Math.abs(ev[i])<=.2)&&(baselineOnly&&Math.abs(ev[best])>.2||scores[i]>scores[best]))best=i;return best;
    }
    private int rejectedBlur;
    private Drizzle drizzle;
    private boolean superApplied;
    public boolean superApplied(){return superApplied;}
    public int rejectedBlur(){return rejectedBlur;}
    public int outputWidth(){return superApplied?w*2:w;}
    public int outputHeight(){return superApplied?h*2:h;}
    // Edge contrast at two spatial scales: suppress isolated pixel noise.
    public static double sharpness(int[] a,int w,int h){
        if(w<8||h<8)return 0;int stride=Math.max(2,Math.max(w,h)/500);double sum=0;int n=0;
        for(int y=3;y<h-3;y+=stride)for(int x=3;x<w-3;x+=stride){int i=y*w+x;
            int gx=(lum(a[i+1])-lum(a[i-1]))+(lum(a[i+w+1])-lum(a[i+w-1]));
            int gy=(lum(a[i+w])-lum(a[i-w]))+(lum(a[i+w+1])-lum(a[i-w+1]));
            double v=Math.hypot(gx,gy)/2;sum+=Math.max(0,Math.min(80,v)-6);n++;
        }return n==0?0:sum/n;
    }

    private int accepted=1, bracketed=0;
    private static final int[] SRGB=new int[4096];
    static {for(int i=0;i<4096;i++){double v=i/4095.0;SRGB[i]=(int)Math.round(255*(v<=.0031308?12.92*v:1.055*Math.pow(v,1/2.4)-.055));}}
    private static int clamp(int v,int low,int high){return Math.max(low,Math.min(high,v));}
    private static int maxChannel(int p){return Math.max((p>>16)&255,Math.max((p>>8)&255,p&255));}
    // Smooth reliability curves: avoid hard thresholds on JPEG saturation and shadows.
    private static final int HDR_MAX_WEIGHT=15;
    private static final int[] HDR_LIGHT=new int[256], HDR_DARK=new int[256], HDR_MATCH=new int[256];
    private static double ramp(double v,double lo,double hi){double t=Math.max(0,Math.min(1,(v-lo)/(hi-lo)));return t*t*(3-2*t);}
    static {for(int i=0;i<256;i++){
        HDR_LIGHT[i]=(int)Math.round(255*(1-ramp(i,212,251)));
        HDR_DARK[i]=(int)Math.round(255*ramp(i,3,24));
        HDR_MATCH[i]=(int)Math.round(255*(1-ramp(i,10,58)));
    }}
    private static int hdrQuality(int p){return (HDR_LIGHT[maxChannel(p)]*HDR_DARK[lum(p)]+127)/255;}
    private static int hdrWeight(int p){return (HDR_MAX_WEIGHT*hdrQuality(p)+127)/255;}
    // Compare all color channels after exposure normalization. A clipped reference is
    // a lower bound rather than an exact measurement of the original radiance.
    private static int hdrResidual(int q,int p,int[] lut){
        int dr=Math.abs(((q>>16)&255)-lut[(p>>16)&255]);
        int dg=Math.abs(((q>>8)&255)-lut[(p>>8)&255]);
        int db=Math.abs((q&255)-lut[p&255]);
        return Math.max(Math.abs(lum(q)-normalizedLum(p,lut)),(Math.max(dr,Math.max(dg,db))*3+2)/4);
    }
    public int bracketed(){return bracketed;}
    public Fusion(int[] first,int w,int h){this(first,w,h,Mode.NATURAL);}

    public Fusion(int[] first,int w,int h,Mode mode) {this(first,w,h,mode,Options.defaults());}
    public Fusion(int[] first,int w,int h,Mode mode,Options options) {
        if(w<32||h<32||first.length!=w*h) throw new IllegalArgumentException("Dimensioni non valide");
        this.w=w; this.h=h; ref=first;this.mode=mode;this.options=options;refSharp=sharpness(first,w,h);
        step=Math.max(1,(Math.max(w,h)+191)/192); tw=w/step; th=h/step;
        thumb=thumbnail(first); int size=w*h;
        r=new short[size]; g=new short[size]; b=new short[size]; n=new byte[size];
        for(int i=0;i<size;i++){int p=ref[i];r[i]=(short)LINEAR[(p>>16)&255];g[i]=(short)LINEAR[(p>>8)&255];b[i]=(short)LINEAR[p&255];n[i]=15;if(mode==Mode.HDR){r[i]=(short)((r[i]&65535)/4);g[i]=(short)((g[i]&65535)/4);b[i]=(short)((b[i]&65535)/4);n[i]=(byte)hdrWeight(p);}}
        if(mode==Mode.DETAIL&&options.superResolution&&(long)w*h<=1100000){drizzle=new Drizzle(w,h);drizzle.add(first,new Transform(0,0,0),first,options.ghost);}
    }
    public int width(){return w;} public int height(){return h;} public int accepted(){return accepted;}
    private static int lum(int p){return (77*((p>>16)&255)+150*((p>>8)&255)+29*(p&255))>>8;}
    private int[] thumbnail(int[] pixels){return thumbnail(pixels,null);}
    private int[] thumbnail(int[] pixels,int[] lut){
        int[] a=new int[tw*th];
        for(int y=0;y<th;y++)for(int x=0;x<tw;x++){
            int sum=0,k=0; int stride=Math.max(1,step/4);
            for(int j=0;j<step;j+=stride)for(int i=0;i<step;i+=stride){sum+=normalizedLum(pixels[(y*step+j)*w+x*step+i],lut);k++;}
            a[y*tw+x]=sum/k;
        }return a;
    }
    private double score(int[] a,int dx,int dy,int margin){
        long cost=0;int count=0;
        for(int y=margin;y<th-margin;y+=2)for(int x=margin;x<tw-margin;x+=2){
            int i=y*tw+x,j=(y+dy)*tw+x+dx;
            int d=thumb[i]-a[j]; int gx=(thumb[i+1]-thumb[i-1])-(a[j+1]-a[j-1]);
            int gy=(thumb[i+tw]-thumb[i-tw])-(a[j+tw]-a[j-tw]);
            cost+=Math.min(55,Math.abs(d))+Math.min(35,Math.abs(gx))+Math.min(35,Math.abs(gy));count++;
        }return count==0?Double.POSITIVE_INFINITY:(double)cost/count;
    }
    private double fineScore(int[] a,int dx,int dy,int margin,int[] lut){
        long cost=0;int count=0;int stride=Math.max(3,Math.max(w,h)/240);
        for(int y=margin;y<h-margin;y+=stride)for(int x=margin;x<w-margin;x+=stride){cost+=Math.min(60,Math.abs(lum(ref[y*w+x])-normalizedLum(a[(y+dy)*w+x+dx],lut)));count++;}
        return count==0?Double.POSITIVE_INFINITY:(double)cost/count;
    }
    /** Integer translation; rejects gross misalignment. Offset is reference -> new frame. */
    private static int normalizedLum(int p,int[] lut){return lut==null?lum(p):(77*lut[(p>>16)&255]+150*lut[(p>>8)&255]+29*lut[p&255])>>8;}
    private static int[] normalization(double ev){int[] lut=new int[256];double f=Math.pow(2,-ev);for(int i=0;i<256;i++)lut[i]=SRGB[clamp((int)Math.round(LINEAR[i]*f),0,4095)];return lut;}
    // JPEG tone curves are unknown: estimate effective EV from midtones, rather than blindly trusting the driver.
    private double estimateEv(int[] frame,int dx,int dy){
        int[] hist=new int[161];int count=0;
        for(int y=8;y<h-8;y+=Math.max(4,h/100))for(int x=8;x<w-8;x+=Math.max(4,w/100)){
            if(x+dx<0||x+dx>=w||y+dy<0||y+dy>=h)continue;int q=ref[y*w+x],p=frame[(y+dy)*w+x+dx];int a=lum(q),b=lum(p);if(a<28||a>225||b<28||b>225||maxChannel(q)>240||maxChannel(p)>240)continue;
            double ev=Math.log(LINEAR[b]/(double)LINEAR[a])/Math.log(2);int k=clamp((int)Math.round(ev*20)+80,0,160);hist[k]++;count++;
        }
        if(count<40)return 0; /* insufficient midtone evidence */ int sum=0,k=0;while(k<160&&(sum+=hist[k])<(count+1)/2)k++;
        double v=(k-80)/20.0;return Math.abs(v)<.18?0:Math.max(-2,Math.min(2,v));
    }
    public boolean add(int[] frame){return add(frame,0);}
    public boolean add(int[] frame,double requestedEv){
        if(frame.length!=ref.length||accepted>=16)return false;
        double ev=mode==Mode.HDR?estimateEv(frame,0,0):0;
        int[] lut=mode==Mode.HDR?normalization(ev):null;
        int[] t=thumbnail(frame,lut); int range=Math.min(12,Math.min(tw,th)/6); int margin=range+2;
        int bx=0,by=0;double best=score(t,0,0,margin);
        for(int y=-range;y<=range;y++)for(int x=-range;x<=range;x++){
            double s=score(t,x,y,margin)+0.008*(Math.abs(x)+Math.abs(y)); if(s<best){best=s;bx=x;by=y;}
        }
        if(!Double.isFinite(best)||best>48)return false;
        int dx=bx*step,dy=by*step, fx=dx,fy=dy;
        int m=(range+2)*step; double fine=fineScore(frame,dx,dy,m,lut);
        int delta=Math.max(1,step/2);
        for(int s=delta;;s=Math.max(1,s/2)){
            int cx=fx,cy=fy;
            for(int j=-2;j<=2;j++)for(int i=-2;i<=2;i++){
                int x=cx+i*s,y=cy+j*s;if(Math.abs(x)>=m||Math.abs(y)>=m)continue;
                double v=fineScore(frame,x,y,m,lut)+0.0003*(Math.abs(x)+Math.abs(y)); if(v<fine){fine=v;fx=x;fy=y;}
            }if(s==1)break;
        }
        if(!Double.isFinite(fine)||fine>35)return false;
        if(options.best&&mode!=Mode.HDR&&refSharp>.25&&sharpness(frame,w,h)<refSharp*.48){rejectedBlur++;return false;}
        Transform tr=refine(frame,fx,fy,m,lut);
        if(!Double.isFinite(tr.cost)||tr.cost>35)return false;
        if(mode==Mode.HDR){
            // Re-estimate using corresponding pixels after alignment. Reject reversed
            // exposure responses rather than mixing frames of uncertain provenance.
            ev=estimateEv(frame,(int)Math.round(tr.dx),(int)Math.round(tr.dy));
            if(Math.abs(requestedEv)>=.25&&Math.abs(ev)>=.35&&requestedEv*ev<0)return false;
            lut=normalization(ev);
            return addWeighted(frame,tr,ev,lut,true);
        }
        boolean ok=addWeighted(frame,tr,0,null,false);
        if(ok&&drizzle!=null)drizzle.add(frame,tr,ref,options.ghost);
        return ok;
    }
    private static final class Transform {
        final double dx,dy,angle,cos,sin; double cost;
        Transform(double dx,double dy,double angle){this.dx=dx;this.dy=dy;this.angle=angle;cos=Math.cos(angle);sin=Math.sin(angle);}
    }
    private int sample(int[] a,double x,double y){
        if(x<0||y<0||x>w-1||y>h-1)return -1;
        int ix=(int)x,iy=(int)y,jx=Math.min(w-1,ix+1),jy=Math.min(h-1,iy+1);
        int ax=(int)Math.round((x-ix)*256),ay=(int)Math.round((y-iy)*256);
        int p=a[iy*w+ix],q=a[iy*w+jx],r=a[jy*w+ix],s=a[jy*w+jx];
        if(ax==0&&ay==0)return p&0xffffff;
        int k0=(256-ax)*(256-ay),k1=ax*(256-ay),k2=(256-ax)*ay,k3=ax*ay,out=0;
        for(int sh=0;sh<=16;sh+=8)out|=(((((p>>sh)&255)*k0+((q>>sh)&255)*k1+((r>>sh)&255)*k2+((s>>sh)&255)*k3+32768)>>16)<<sh);
        return out;
    }
    private double transformScore(int[] a,Transform t,int margin,int[] lut){
        int stride=Math.max(3,Math.max(w,h)/160),count=0;long cost=0;double cx=(w-1)*.5,cy=(h-1)*.5;
        for(int y=margin;y<h-margin;y+=stride)for(int x=margin;x<w-margin;x+=stride){
            double xx=x-cx,yy=y-cy;int p=sample(a,cx+t.dx+t.cos*xx-t.sin*yy,cy+t.dy+t.sin*xx+t.cos*yy);
            if(p<0)continue;cost+=Math.min(60,Math.abs(lum(ref[y*w+x])-normalizedLum(p,lut)));count++;
        }return count==0?Double.POSITIVE_INFINITY:(double)cost/count;
    }
    private Transform refine(int[] a,int dx,int dy,int margin,int[] lut){
        Transform best=new Transform(dx,dy,0);best.cost=transformScore(a,best,margin,lut);
        // Angle steps correspond to about 4, 2, 1 and 0.5 pixels at the outer image edge.
        double radius=Math.max(w,h)*.5;
        for(int pass=0;pass<4;pass++){
            double d=2.0/Math.pow(2,pass),ang=Math.min(.012,4.0/radius)/Math.pow(2,pass);
            for(int round=0;round<2;round++){
                Transform center=best;
                for(int k=options.rotation?-1:0;k<=(options.rotation?1:0);k++)for(int j=-1;j<=1;j++)for(int i=-1;i<=1;i++){
                    if(i==0&&j==0&&k==0)continue;
                    Transform t=new Transform(center.dx+i*d,center.dy+j*d,center.angle+k*ang);
                    if(Math.abs(t.angle)>.035||Math.abs(t.dx)>=margin-1||Math.abs(t.dy)>=margin-1)continue;
                    t.cost=transformScore(a,t,margin,lut);
                    // Small regularization against noise-induced motion on flat images.
                    if(t.cost+.002*(Math.abs(t.dx)+Math.abs(t.dy)+radius*Math.abs(t.angle))<best.cost+.002*(Math.abs(best.dx)+Math.abs(best.dy)+radius*Math.abs(best.angle)))best=t;
                }
                if(center==best)break;
            }
        }return best;
    }
    private void alignedRow(int[] frame,Transform t,int y,int[] row){
        double cx=(w-1)*.5,cy=(h-1)*.5,yy=y-cy;
        double sx=cx+t.dx-t.cos*cx-t.sin*yy,sy=cy+t.dy-t.sin*cx+t.cos*yy;
        for(int x=0;x<w;x++,sx+=t.cos,sy+=t.sin)row[x]=sample(frame,sx,sy);
    }
    private int residual(int q,int p,int[] lut,boolean hdr){
        if(p<0)return 255;
        if(hdr)return hdrResidual(q,p,lut);
        return Math.max(Math.abs(lum(q)-lum(p)),Math.max(Math.abs(((q>>16)&255)-((p>>16)&255)),Math.max(Math.abs(((q>>8)&255)-((p>>8)&255)),Math.abs((q&255)-(p&255))))*3/4);
    }
    private void residualRow(int[] pixels,int[] lut,int y,int[] row,boolean hdr){for(int x=0;x<w;x++)row[x]=residual(ref[y*w+x],pixels[x],lut,hdr);}
    /** Continuous per-pixel confidence for every mode. Weighted running means keep
     * storage bounded. No tile masks; locally smoothed residuals attenuate motion. */
    private boolean addWeighted(int[] frame,Transform t,double ev,int[] lut,boolean hdr){
        double scale=hdr?Math.pow(2,-ev)/4:1;
        int[] rad=new int[256],matchLut=new int[256];double strict=options.ghost/100.0;
        for(int i=0;i<256;i++){rad[i]=clamp((int)Math.round(LINEAR[i]*scale),0,4095);matchLut[i]=(int)Math.round(255*(1-ramp(i,18-10*strict,95-55*strict)));}
        int added=0;int[] prev=new int[w],cur=new int[w],next=new int[w],pixels=new int[w],ahead=new int[w];
        alignedRow(frame,t,0,pixels);residualRow(pixels,lut,0,cur,hdr);System.arraycopy(cur,0,prev,0,w);
        alignedRow(frame,t,1,ahead);residualRow(ahead,lut,1,next,hdr);
        for(int y=0;y<h;y++){
            for(int x=0;x<w;x++){
                int i=y*w+x,p=pixels[x],q=ref[i];if(p<0)continue;
                int quality=hdr?hdrQuality(p):255;
                int local=(cur[x]*4+prev[x]+next[x]+cur[Math.max(0,x-1)]+cur[Math.min(w-1,x+1)]+4)/8;
                int match=(matchLut[cur[x]]*matchLut[local]+127)/255;
                if(hdr&&ev>=-.18)quality=(quality*HDR_LIGHT[maxChannel(q)]+127)/255;
                if(hdr&&ev<=.18)quality=(quality*HDR_DARK[lum(q)]+127)/255;
                int weight=(15*quality*match+32512)/65025;if(weight==0)continue;
                int old=n[i]&255,total=old+weight;
                r[i]=(short)(((r[i]&65535)*old+rad[(p>>16)&255]*weight+total/2)/total);
                g[i]=(short)(((g[i]&65535)*old+rad[(p>>8)&255]*weight+total/2)/total);
                b[i]=(short)(((b[i]&65535)*old+rad[p&255]*weight+total/2)/total);
                n[i]=(byte)total;added++;
            }
            if(y+1<h){int[] tmp=prev;prev=cur;cur=next;next=tmp;tmp=pixels;pixels=ahead;ahead=tmp;alignedRow(frame,t,Math.min(y+2,h-1),ahead);residualRow(ahead,lut,Math.min(y+2,h-1),next,hdr);}
        }
        if(added==0)return false;accepted++;if(hdr&&Math.abs(ev)>=.25)bracketed++;return true;
    }
    /** Experimental 2x shift-and-add. Each original pixel contributes to a nearby
     * high-resolution lattice point using inverse registration, not an upscaled copy.
     * Holes fall back to the ordinary fused image; require phase diversity. */
    private final class Drizzle {
        final int sw,sh;final short[] rr,gg,bb;final byte[] count;int phases=0,frames=0;
        Drizzle(int w,int h){sw=w*2;sh=h*2;int n=sw*sh;rr=new short[n];gg=new short[n];bb=new short[n];count=new byte[n];}
        void add(int[] src,Transform t,int[] reference,int ghost){
            int phaseX=Math.floorMod((int)Math.round(t.dx*2),2),phaseY=Math.floorMod((int)Math.round(t.dy*2),2);phases|=1<<(phaseX+2*phaseY);frames++;
            double cx=(w-1)*.5,cy=(h-1)*.5;int limit=35-ghost/5;
            for(int y=0;y<h;y++)for(int x=0;x<w;x++){
                double dx=x-cx-t.dx,dy=y-cy-t.dy,rx=cx+t.cos*dx+t.sin*dy,ry=cy-t.sin*dx+t.cos*dy;
                int xx=(int)Math.round(rx*2),yy=(int)Math.round(ry*2);if(xx<0||yy<0||xx>=sw||yy>=sh)continue;
                int p=src[y*w+x],q=sample(reference,rx,ry);if(q<0||Math.abs(lum(p)-lum(q))>limit)continue;
                int i=yy*sw+xx,n=count[i]&255;if(n>=16)continue;int k=n+1;
                rr[i]=(short)(((rr[i]&65535)*n+LINEAR[(p>>16)&255]+k/2)/k);
                gg[i]=(short)(((gg[i]&65535)*n+LINEAR[(p>>8)&255]+k/2)/k);
                bb[i]=(short)(((bb[i]&65535)*n+LINEAR[p&255]+k/2)/k);count[i]=(byte)k;
            }
        }
        int[] finish(int[] base){
            if(frames<4||Integer.bitCount(phases)<3)return base;
            int covered=0;for(byte v:count)if(v!=0)covered++;if(covered<count.length*.55)return base;
            int[] out=new int[count.length];
            for(int y=0;y<sh;y++)for(int x=0;x<sw;x++){
                int i=y*sw+x,p=sample(base,Math.min(w-1,x*.5),Math.min(h-1,y*.5)),n=count[i]&255;
                if(n==0){out[i]=0xff000000|p;continue;}
                // Conservative blending to limit uneven sampling and ringing.
                int weight=Math.min(3,n);int r=(SRGB[rr[i]&65535]*weight+((p>>16)&255)*(4-weight)+2)/4;
                int g=(SRGB[gg[i]&65535]*weight+((p>>8)&255)*(4-weight)+2)/4,b=(SRGB[bb[i]&65535]*weight+(p&255)*(4-weight)+2)/4;
                out[i]=0xff000000|r<<16|g<<8|b;
            }superApplied=true;return out;
        }
    }
    public int[] finish(){
        int[] out=mode==Mode.HDR?finishHdr():finish(mode==Mode.NIGHT);
        if(drizzle!=null){out=drizzle.finish(out);drizzle=null;}
        int ow=outputWidth(),oh=outputHeight();
        if(mode==Mode.DENOISE&&options.noise>0)filter(out,ow,oh,false,options.noise);
        int sharp=mode==Mode.DETAIL?Math.min(100,(options.sharp*65+17)/35):mode==Mode.DENOISE?options.sharp/3:options.sharp;
        if(sharp>0)filter(out,ow,oh,true,sharp);
        return out;
    }
    private int[] finishHdr(){
        int[] out=new int[ref.length],tone=new int[4096];
        // Soft shoulder: linear radiance above reference white is compressed rather than clipped.
        for(int i=0;i<4096;i++){double x=4.0*i/4095;double mix=options.hdr/100.0;double v=bracketed==0?Math.min(1,x):(1-mix)*Math.min(1,x)+mix*x*(1+x/16)/(1+x);tone[i]=SRGB[clamp((int)Math.round(v*4095),0,4095)];}
        for(int i=0;i<out.length;i++){
            int q=ref[i],weight=n[i]&255;
            // Feather very low-confidence recovery into the reference, instead of
            // abruptly switching from a recovered pixel to an unprocessed pixel.
            int coverage=Math.min(8,weight);
            int rr=((r[i]&65535)*coverage+LINEAR[(q>>16)&255]/4*(8-coverage)+4)/8;
            int gg=((g[i]&65535)*coverage+LINEAR[(q>>8)&255]/4*(8-coverage)+4)/8;
            int bb=((b[i]&65535)*coverage+LINEAR[q&255]/4*(8-coverage)+4)/8;
            out[i]=0xff000000|(tone[rr]<<16)|(tone[gg]<<8)|tone[bb];
        }return out;
    }
    // Three row buffers avoid a second full-size image. Sharpen only luminance, or smooth
    // nearby colors with edge-aware weights. Neither filter invents sensor resolution.
    private static void filter(int[] out,int w,int h,boolean detail,int strength){
        int[] prev=new int[w],cur=new int[w],next=new int[w];
        System.arraycopy(out,0,cur,0,w);System.arraycopy(out,w,next,0,w);
        for(int y=1;y<h-1;y++){
            int[] tmp=prev;prev=cur;cur=next;next=tmp;System.arraycopy(out,(y+1)*w,next,0,w);
            for(int x=1;x<w-1;x++){
                int p=cur[x],l=lum(p),a=cur[x-1],b=cur[x+1],c=prev[x],d=next[x];
                if(detail){int high=l-(lum(a)+lum(b)+lum(c)+lum(d)+2)/4;int amount=Math.abs(high)<3?0:clamp((int)Math.round(high*strength/100.0),-15,15);out[y*w+x]=0xff000000|(clamp(((p>>16)&255)+amount,0,255)<<16)|(clamp(((p>>8)&255)+amount,0,255)<<8)|clamp((p&255)+amount,0,255);}
                else {int rr=((p>>16)&255)*4,gg=((p>>8)&255)*4,bb=(p&255)*4,weight=4;
                    // Reuse the four neighbors without allocating a per-pixel array.
                    for(int j=0;j<4;j++){int q=j==0?a:j==1?b:j==2?c:d;int diff=Math.abs(lum(q)-l);int k=(int)Math.round((diff<=7?6:diff<=14?2:0)*strength/100.0);if(k==0)continue;rr+=((q>>16)&255)*k;gg+=((q>>8)&255)*k;bb+=(q&255)*k;weight+=k;}
                    out[y*w+x]=0xff000000|((rr+weight/2)/weight<<16)|((gg+weight/2)/weight<<8)|(bb+weight/2)/weight;
                }
            }
        }
    }
    public int[] finish(boolean night){
        // Estimate shadow lift from reference brightness; preserve highlights with a shoulder.
        int[] hist=new int[256];int samples=0;
        for(int i=0;i<ref.length;i+=17){hist[lum(ref[i])]++;samples++;}
        int median=0,sum=0;while(median<255&&(sum+=hist[median])<samples/2)median++;
        double gain=night?Math.max(1.0,Math.min(2.8,Math.pow(85.0/Math.max(12,median),0.85))):1.0;
        int[] tone=new int[4096];
        for(int i=0;i<tone.length;i++){double v=i/4095.0;v=gain*v/(1+(gain-1)*v);double s=v<=0.0031308?12.92*v:1.055*Math.pow(v,1/2.4)-0.055;tone[i]=Math.max(0,Math.min(255,(int)Math.round(s*255)));}
        int[] out=new int[ref.length];
        for(int i=0;i<out.length;i++){out[i]=0xff000000|(tone[r[i]&65535]<<16)|(tone[g[i]&65535]<<8)|tone[b[i]&65535];}
        return out;
    }
}
