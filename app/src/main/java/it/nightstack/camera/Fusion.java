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

    public Fusion(int[] first,int w,int h,Mode mode) {
        if(w<32||h<32||first.length!=w*h) throw new IllegalArgumentException("Dimensioni non valide");
        this.w=w; this.h=h; ref=first;this.mode=mode;
        step=Math.max(1,(Math.max(w,h)+191)/192); tw=w/step; th=h/step;
        thumb=thumbnail(first); int size=w*h;
        r=new short[size]; g=new short[size]; b=new short[size]; n=new byte[size];
        for(int i=0;i<size;i++){int p=ref[i];r[i]=(short)LINEAR[(p>>16)&255];g[i]=(short)LINEAR[(p>>8)&255];b[i]=(short)LINEAR[p&255];n[i]=1;if(mode==Mode.HDR){r[i]=(short)((r[i]&65535)/4);g[i]=(short)((g[i]&65535)/4);b[i]=(short)((b[i]&65535)/4);n[i]=(byte)hdrWeight(p);}}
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
        if(mode==Mode.HDR){
            // Re-estimate using corresponding pixels after alignment. Reject reversed
            // exposure responses rather than mixing frames of uncertain provenance.
            ev=estimateEv(frame,fx,fy);
            if(Math.abs(requestedEv)>=.25&&Math.abs(ev)>=.35&&requestedEv*ev<0)return false;
            lut=normalization(ev);
            return addHdr(frame,fx,fy,ev,lut);
        }
        // Reject moving blocks; then reject individual extreme differences to suppress ghosts.
        int block=32, added=0;
        for(int y0=0;y0<h;y0+=block)for(int x0=0;x0<w;x0+=block){
            int ys=Math.max(y0,-fy),ye=Math.min(Math.min(y0+block,h),h-fy);
            int xs=Math.max(x0,-fx),xe=Math.min(Math.min(x0+block,w),w-fx);
            if(xs>=xe||ys>=ye)continue;
            int diff=0,count=0;
            for(int y=ys;y<ye;y+=4)for(int x=xs;x<xe;x+=4){int q=ref[y*w+x],p=frame[(y+fy)*w+x+fx];
                diff+=Math.abs(lum(q)-normalizedLum(p,lut));count++;}
            if(count==0||diff>count*25)continue;
            for(int y=ys;y<ye;y++)for(int x=xs;x<xe;x++){
                int i=y*w+x,p=frame[(y+fy)*w+x+fx],q=ref[i];
                int pr=(p>>16)&255,pg=(p>>8)&255,pb=p&255;
                if(Math.abs(lum(p)-lum(q))>42||Math.abs(pr-((q>>16)&255))>65||Math.abs(pg-((q>>8)&255))>65||Math.abs(pb-(q&255))>65)continue;
                r[i]=(short)((r[i]&65535)+LINEAR[pr]);g[i]=(short)((g[i]&65535)+LINEAR[pg]);b[i]=(short)((b[i]&65535)+LINEAR[pb]);n[i]++;added++;
            }
        }
        // Even partial coverage is useful; count a frame only if it contributed pixels.
        if(added==0)return false;accepted++;return true;
    }
    /** HDR uses no block rejection. Pixel confidence is spatially smoothed with a
     * small cross stencil, then multiplied by a per-pixel photometric confidence.
     * This avoids discontinuous 32x32 tile decisions and keeps motion conservative.
     * All weights are <=15; at most 16 accepted frames => byte sum <=240. */
    private boolean addHdr(int[] frame,int dx,int dy,double ev,int[] lut){
        final double scale=Math.pow(2,-ev)/4.0;
        int[] radiance=new int[256];for(int i=0;i<256;i++)radiance[i]=clamp((int)Math.round(LINEAR[i]*scale),0,4095);
        int xs=Math.max(0,-dx),xe=Math.min(w,w-dx),ys=Math.max(0,-dy),ye=Math.min(h,h-dy);
        if(xs>=xe||ys>=ye)return false;
        int added=0,off=dy*w+dx;
        // Three rolling rows hold residuals; no extra full-resolution buffer.
        int[] prev=new int[w],cur=new int[w],next=new int[w];
        residualRow(frame,lut,off,ys,xs,xe,cur);
        System.arraycopy(cur,0,prev,0,w);
        residualRow(frame,lut,off,Math.min(ys+1,ye-1),xs,xe,next);
        for(int y=ys;y<ye;y++){
            for(int x=xs;x<xe;x++){
                int i=y*w+x,p=frame[i+off],q=ref[i];
                int quality=hdrQuality(p);if(quality==0)continue;
                // A clipped reference provides limited motion evidence. Never use a
                // brighter exposure to recover highlights or a darker one for blacks.
                // The transition is continuous, not a thresholded mask.
                int local=(cur[x]*4+prev[x]+next[x]+cur[Math.max(xs,x-1)]+cur[Math.min(xe-1,x+1)]+4)/8;
                int match=(HDR_MATCH[cur[x]]*HDR_MATCH[local]+127)/255;
                if(ev>=-.18)quality=(quality*HDR_LIGHT[maxChannel(q)]+127)/255;
                if(ev<=.18)quality=(quality*HDR_DARK[lum(q)]+127)/255;
                int weight=(HDR_MAX_WEIGHT*quality*match+32512)/65025;
                if(weight==0)continue;
                int old=n[i]&255,total=old+weight;
                r[i]=(short)(((r[i]&65535)*old+radiance[(p>>16)&255]*weight+total/2)/total);
                g[i]=(short)(((g[i]&65535)*old+radiance[(p>>8)&255]*weight+total/2)/total);
                b[i]=(short)(((b[i]&65535)*old+radiance[p&255]*weight+total/2)/total);
                n[i]=(byte)total;added++;
            }
            if(y+1<ye){int[] tmp=prev;prev=cur;cur=next;next=tmp;residualRow(frame,lut,off,Math.min(y+2,ye-1),xs,xe,next);}
        }
        if(added==0)return false;accepted++;if(Math.abs(ev)>=.25)bracketed++;return true;
    }
    private void residualRow(int[] frame,int[] lut,int off,int y,int xs,int xe,int[] row){
        for(int x=xs;x<xe;x++){int i=y*w+x;row[x]=hdrResidual(ref[i],frame[i+off],lut);}
    }
    public int[] finish(){
        if(mode==Mode.HDR)return finishHdr();
        int[] out=finish(mode==Mode.NIGHT);
        if(mode==Mode.DETAIL||mode==Mode.DENOISE)filter(out,w,h,mode==Mode.DETAIL);
        return out;
    }
    private int[] finishHdr(){
        int[] out=new int[ref.length],tone=new int[4096];
        // Soft shoulder: linear radiance above reference white is compressed rather than clipped.
        for(int i=0;i<4096;i++){double x=4.0*i/4095;double v=bracketed==0?Math.min(1,x): x*(1+x/16)/(1+x);tone[i]=SRGB[clamp((int)Math.round(v*4095),0,4095)];}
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
    private static void filter(int[] out,int w,int h,boolean detail){
        int[] prev=new int[w],cur=new int[w],next=new int[w];
        System.arraycopy(out,0,cur,0,w);System.arraycopy(out,w,next,0,w);
        for(int y=1;y<h-1;y++){
            int[] tmp=prev;prev=cur;cur=next;next=tmp;System.arraycopy(out,(y+1)*w,next,0,w);
            for(int x=1;x<w-1;x++){
                int p=cur[x],l=lum(p),a=cur[x-1],b=cur[x+1],c=prev[x],d=next[x];
                if(detail){int high=l-(lum(a)+lum(b)+lum(c)+lum(d)+2)/4;int amount=Math.abs(high)<3?0:clamp((int)Math.round(high*.65),-15,15);out[y*w+x]=0xff000000|(clamp(((p>>16)&255)+amount,0,255)<<16)|(clamp(((p>>8)&255)+amount,0,255)<<8)|clamp((p&255)+amount,0,255);}
                else {int rr=((p>>16)&255)*4,gg=((p>>8)&255)*4,bb=(p&255)*4,weight=4;
                    // Reuse the four neighbors without allocating a per-pixel array.
                    for(int j=0;j<4;j++){int q=j==0?a:j==1?b:j==2?c:d;int diff=Math.abs(lum(q)-l);int k=diff<=7?3:diff<=14?1:0;if(k==0)continue;rr+=((q>>16)&255)*k;gg+=((q>>8)&255)*k;bb+=(q&255)*k;weight+=k;}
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
        for(int i=0;i<out.length;i++){int c=n[i]&255;out[i]=0xff000000|(tone[(r[i]&65535)/c]<<16)|(tone[(g[i]&65535)/c]<<8)|tone[(b[i]&65535)/c];}
        return out;
    }
}
