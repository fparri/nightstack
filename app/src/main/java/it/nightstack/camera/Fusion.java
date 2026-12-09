package it.nightstack.camera;

/** Dependency-free, streaming JPEG RGB fusion. Pure Java; also runs on desktop JVM. */
public final class Fusion {
    private static final int[] LINEAR = new int[256];
    static { for (int i=0;i<256;i++) { double s=i/255.0; LINEAR[i]=(int)Math.round(4095*(s<=0.04045?s/12.92:Math.pow((s+0.055)/1.055,2.4))); } }
    private final int w,h,tw,th,step;
    private final int[] ref, thumb;
    private final short[] r,g,b;
    private final byte[] n;
    private final int[] sumR,sumG,sumB;
    private static final int[] LINEAR16=new int[256];
    private static final float[] SRGB16=new float[65536];
    static {for(int i=0;i<256;i++){double x=i/255.0;LINEAR16[i]=(int)Math.round(65535*(x<=.04045?x/12.92:Math.pow((x+.055)/1.055,2.4)));}for(int i=0;i<65536;i++){double x=i/65535.0;SRGB16[i]=(float)(255*(x<=.0031308?12.92*x:1.055*Math.pow(x,1/2.4)-.055));}}
    public enum Mode { NATURAL, NIGHT, HDR, DETAIL, DENOISE, PORTRAIT }
    private final Mode mode;
    public static final class Options {
        public final int sharp,noise,hdr,ghost,srScaleQuarter,chromaMethod;
        public final boolean best,rotation,superResolution,multiBand,adaptiveNight,highPrecision,nativeYuv,adaptiveSpatial; public final int nightIso; public final double nightExposure;
        public Options(int sharp,int noise,int hdr,int ghost,boolean best,boolean rotation,boolean superResolution){this(sharp,noise,hdr,ghost,best,rotation,superResolution,true);}
        public Options(int sharp,int noise,int hdr,int ghost,boolean best,boolean rotation,boolean superResolution,boolean multiBand){
            this(sharp,noise,hdr,ghost,best,rotation,superResolution,multiBand,false,0,0);
        }
        public Options(int sharp,int noise,int hdr,int ghost,boolean best,boolean rotation,boolean superResolution,boolean multiBand,boolean adaptiveNight,int nightIso,double nightExposure){
            this(sharp,noise,hdr,ghost,best,rotation,superResolution,multiBand,adaptiveNight,nightIso,nightExposure,8);
        }
        public Options(int sharp,int noise,int hdr,int ghost,boolean best,boolean rotation,boolean superResolution,boolean multiBand,boolean adaptiveNight,int nightIso,double nightExposure,int scaleQuarter){
            this(sharp,noise,hdr,ghost,best,rotation,superResolution,multiBand,adaptiveNight,nightIso,nightExposure,scaleQuarter,false,false,false,0);
        }
        private Options(int sharp,int noise,int hdr,int ghost,boolean best,boolean rotation,boolean superResolution,boolean multiBand,boolean adaptiveNight,int nightIso,double nightExposure,int scaleQuarter,boolean highPrecision,boolean nativeYuv,boolean adaptiveSpatial,int chromaMethod){
            this.highPrecision=highPrecision;this.nativeYuv=nativeYuv;this.adaptiveSpatial=adaptiveSpatial;this.chromaMethod=adaptiveSpatial&&chromaMethod>=0&&chromaMethod<=2?chromaMethod:0;
            this.srScaleQuarter=scaleQuarter==0||scaleQuarter==5||scaleQuarter==6?scaleQuarter:8;
            this.adaptiveNight=adaptiveNight;this.nightIso=Math.max(0,nightIso);this.nightExposure=Double.isFinite(nightExposure)?Math.max(0,nightExposure):0;this.multiBand=multiBand;this.sharp=clamp(sharp,0,100);this.noise=clamp(noise,0,100);this.hdr=clamp(hdr,0,100);this.ghost=clamp(ghost,0,100);this.best=best;this.rotation=rotation;this.superResolution=superResolution;
        }
        public Options withSharp(int value){return new Options(value,noise,hdr,ghost,best,rotation,superResolution,multiBand,adaptiveNight,nightIso,nightExposure,srScaleQuarter,highPrecision,nativeYuv,adaptiveSpatial,chromaMethod);}
        public Options preciseNight(){return new Options(sharp,noise,hdr,ghost,best,rotation,superResolution,multiBand,adaptiveNight,nightIso,nightExposure,srScaleQuarter,true,false,false,0);}
        public Options nativeYuvNight(){return new Options(sharp,noise,hdr,ghost,best,rotation,false,false,adaptiveNight,nightIso,nightExposure,srScaleQuarter,true,true,false,0);}
        public Options adaptiveSpatialNight(){return adaptiveSpatialNight(0);}
        public Options adaptiveSpatialNight(int method){return new Options(sharp,noise,hdr,ghost,best,rotation,false,false,adaptiveNight,nightIso,nightExposure,srScaleQuarter,true,true,true,method);}
        public static Options defaults(){return new Options(35,50,65,70,true,true,false);}
    }
    private final Options options;
    private final double refSharp;
    private final NoiseMap noiseMap;
    private final NightDevelop.Noise nightNoise=new NightDevelop.Noise();
    private final DirectionMap directions;
    private LocalAlignment localAlignment;
    private Registration registration;
    /** Optional accelerator for a prealigned non-HDR frame. A negative return
     * requests transactional CPU fallback; arrays must remain unchanged on failure. */
    interface Accelerator {int add(int w,int h,int[] ref,int[] frame,short[] r,short[] g,short[] b,byte[] n,byte[] conf,NoiseMap noise,DirectionMap dir,int[] rad,int[] match,int[] srgb,Runnable check);}
    private Accelerator accelerator;
    private TemporalBands temporalBands;
    void enableTemporalBands(){temporalBands=new TemporalBands(ref,w,h,noiseMap,directions); }
    void setAccelerator(Accelerator a){accelerator=a;}
    private boolean prealigned;
    private float[] cachedNoise,cachedDirection;private byte[] cachedReferenceLuma;
    private boolean cacheConsidered;
    boolean accumulatorCacheUsed(){return cachedNoise!=null;}
    private void prepareAccumulatorCache(){
        if(cacheConsidered)return;cacheConsidered=true;
        if(Boolean.getBoolean("nightstack.noAccumulatorCache")||ref.length<160000||ref.length>600000)return;
        Runtime rt=Runtime.getRuntime();long free=rt.maxMemory()-(rt.totalMemory()-rt.freeMemory());
        if(free<32*1048576L+9L*ref.length)return;
        try{float[] sigma=new float[ref.length],dir=new float[ref.length];byte[] luma=new byte[ref.length];ParallelBands.sum(w,h,(start,end)->{for(int y=start;y<end;y++){checkCancelled();for(int x=0;x<w;x++){int i=y*w+x;sigma[i]=noiseMap.at(x,y);dir[i]=directions.axisX(x,y);luma[i]=(byte)lum(ref[i]);}}return 0;});cachedNoise=sigma;cachedDirection=dir;cachedReferenceLuma=luma;}catch(OutOfMemoryError ignored){cachedNoise=null;cachedDirection=null;cachedReferenceLuma=null;}
    }
    private byte[] registrationConfidence;
    private int globalMedian=-1,globalBrackets=-1,globalP95=-1;
    private double globalHdrDemand=Double.NaN;
    void globalHdrDemand(double demand){globalHdrDemand=demand;}
    /** Global reference statistics, never calculated independently per output tile. */
    double hdrDemand(){if(Double.isFinite(globalHdrDemand))return globalHdrDemand;int[] hist=new int[256];int n=0,bright=0;for(int i=0;i<ref.length;i+=7){int q=ref[i];hist[lum(q)]++;if(Math.max((q>>>16)&255,Math.max((q>>>8)&255,q&255))>=245)bright++;n++;}int lo=0,hi=0,c=0;for(int i=0;i<256;i++){c+=hist[i];if(c<.05*n)lo=i+1;if(c<.99*n)hi=i+1;}return Math.max(hdrRamp(hi,205,245)*hdrRamp(hi-lo,110,210),hdrRamp(bright/(double)n,0,.015));}
    static double hdrRamp(double x,double a,double b){double t=Math.max(0,Math.min(1,(x-a)/(b-a)));return t*t*(3-2*t);}
    /** Monotone shoulder with unit slope at knee; black and low/midtones retained. */
    static double hdrTone(double x,int strength,double demand){double k=.70-.32*Math.max(0,Math.min(1,demand)),d=Math.max(0,x-k),head=1-k;double shoulder=x<=k?x:k+head*d/(head+d);double m=strength/100.0;return (1-m)*Math.min(1,x)+m*shoulder;}
    private double globalTint=Double.NaN;private NightDevelop.Region globalGrid;
    NightDevelop.SceneGrid nightGrid(){return new NightDevelop.SceneGrid(ref,w,h,median(),percentile95());}
    void globalNightGrid(NightDevelop.Region grid){globalGrid=grid;}
    public double nightTint(){return NightDevelop.tint(ref,median(),percentile95());}
    public void globalNightTint(double tint){globalTint=tint;}
    /** Coordinate mapping in registration image pixels, reference -> source. */
    public static final class Registration {
        final double dx,dy,cos,sin,ev; final int w,h; final LocalAlignment local;
        Registration(Transform t,double ev,int w,int h,LocalAlignment local){dx=t.dx;dy=t.dy;cos=t.cos;sin=t.sin;this.ev=ev;this.w=w;this.h=h;this.local=local;}
        public double ev(){return ev;}
        public void map(double x,double y,double[] out){double cx=(w-1)*.5,cy=(h-1)*.5,ix=Math.max(0,Math.min(w-1,x)),iy=Math.max(0,Math.min(h-1,y));double a=x-cx+(local==null?0:local.x(ix,iy)),b=y-cy+(local==null?0:local.y(ix,iy));out[0]=cx+dx+cos*a-sin*b;out[1]=cy+dy+sin*a+cos*b;}
        public double x(double x,double y){double cx=(w-1)*.5,cy=(h-1)*.5;double ix=Math.max(0,Math.min(w-1,x)),iy=Math.max(0,Math.min(h-1,y));return cx+dx+cos*(x-cx+(local==null?0:local.x(ix,iy)))-sin*(y-cy+(local==null?0:local.y(ix,iy)));}
        public double y(double x,double y){double cx=(w-1)*.5,cy=(h-1)*.5;double ix=Math.max(0,Math.min(w-1,x)),iy=Math.max(0,Math.min(h-1,y));return cy+dy+sin*(x-cx+(local==null?0:local.x(ix,iy)))+cos*(y-cy+(local==null?0:local.y(ix,iy)));}
    }
    public Registration registration(){return registration;}
    public int median(){int[] hist=new int[256];int count=0;for(int i=0;i<ref.length;i+=17){hist[lum(ref[i])]++;count++;}int m=0,sum=0;while(m<255&&(sum+=hist[m])<(count+1)/2)m++;return m;}
    public int percentile95(){int[] hist=new int[256];int count=0;for(int i=0;i<ref.length;i+=17){hist[lum(ref[i])]++;count++;}int m=0,sum=0;while(m<255&&(sum+=hist[m])<Math.ceil(count*.95))m++;return m;}
    public void globalTone(int median,int brackets){globalTone(median,brackets,-1);}
    public void globalTone(int median,int brackets,int p95){globalMedian=median;globalBrackets=brackets;globalP95=p95;}
    /** Bounded experimental JPEG shadow curve, using actual reference EXIF when available. */
    public static double nightGain(int median,int p95,int iso,double exposure,boolean adaptive){double base=Math.max(1.0,Math.min(2.8,Math.pow(85.0/Math.max(12,median),0.85)));if(!adaptive||iso<=0||!Double.isFinite(exposure)||exposure<=0)return base;double dark=Math.max(0,Math.min(1,(50-median)/42.0));double quality=1/(1+Math.max(0,Math.log(iso/800.0)/Math.log(2))*.28);double shutter=Math.max(.45,Math.min(1,exposure*30));double extra=dark*quality*shutter*.40;double limit=3.6-Math.max(0,Math.min(1,(p95-180)/65.0))*1.0;return Math.max(1,Math.min(limit,base*(1+extra)));}
    /** Prewarped RGB tile; -1 is an invalid sample, valid samples are 24-bit RGB. */
    public boolean addRegistered(int[] pixels,double ev){return addRegistered(pixels,ev,null);}
    public boolean addRegistered(int[] pixels,double ev,byte[] confidence){if(pixels.length!=ref.length||(confidence!=null&&confidence.length!=ref.length))throw new IllegalArgumentException();prealigned=true;localAlignment=null;registrationConfidence=confidence;try{boolean ok=addWeighted(pixels,new Transform(0,0,0),ev,mode==Mode.HDR?normalization(ev):null,mode==Mode.HDR);if(ok&&mode==Mode.NIGHT)nightNoise.observe(ref,pixels,confidence,w,h);if(ok&&temporalBands!=null)temporalBands.add(pixels,confidence,this::checkCancelled);return ok;}finally{prealigned=false;registrationConfidence=null;}}
    public int[] finishTile(){return finish(null);}
    /** Global, low-resolution HDR correction map, shared by all output tiles. */
    public byte[] hdrCorrection(){if(exposureGuide==null||bracketed==0)return null;int[] before=finishHdr(),after=before.clone();exposureGuide.apply(after,options.hdr,this::checkCancelled);byte[] map=new byte[before.length];for(int i=0;i<map.length;i++)map[i]=(byte)(lum(after[i])-lum(before[i]));return map;}

    private final ExposureGuide exposureGuide;
    private java.util.function.BooleanSupplier cancelled=()->false;
    public void setCancellation(java.util.function.BooleanSupplier c){cancelled=c;}
    private void checkCancelled(){if(cancelled.getAsBoolean())throw new java.util.concurrent.CancellationException();}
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
        this.w=w; this.h=h; ref=first;this.mode=mode;this.options=options;refSharp=sharpness(first,w,h);noiseMap=new NoiseMap(first,w,h);directions=new DirectionMap(first,w,h);
        step=Math.max(1,(Math.max(w,h)+191)/192); tw=w/step; th=h/step;
        thumb=thumbnail(first); int size=w*h;
        r=new short[size]; g=new short[size]; b=new short[size]; n=new byte[size];
        boolean precise=mode==Mode.NIGHT&&options.highPrecision;sumR=precise?new int[size]:null;sumG=precise?new int[size]:null;sumB=precise?new int[size]:null;
        for(int i=0;i<size;i++){int p=ref[i];r[i]=(short)LINEAR[(p>>16)&255];g[i]=(short)LINEAR[(p>>8)&255];b[i]=(short)LINEAR[p&255];n[i]=15;if(precise){sumR[i]=15*LINEAR16[(p>>16)&255];sumG[i]=15*LINEAR16[(p>>8)&255];sumB[i]=15*LINEAR16[p&255];}if(mode==Mode.HDR){r[i]=(short)((r[i]&65535)/4);g[i]=(short)((g[i]&65535)/4);b[i]=(short)((b[i]&65535)/4);n[i]=(byte)hdrWeight(p);}}
        exposureGuide=mode==Mode.HDR?new ExposureGuide(w,h):null;
        if(exposureGuide!=null)exposureGuide.add((x,y)->ref[y*w+x],(x,y)->ref[y*w+x],null,this::checkCancelled);
        if(mode==Mode.DETAIL&&options.superResolution&&(long)w*h<=3000000){drizzle=new Drizzle(w,h);drizzle.add(first,new Transform(0,0,0),first,options.ghost);}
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
    private static int medianOf(int[] values){int[] hist=new int[256];for(int v:values)hist[clamp(v,0,255)]++;int n=0;for(int i=0;i<256;i++){n+=hist[i];if(n>values.length/2)return i;}return 127;}
    private int[] mtb(int[] raw,int range,int margin){int ma=medianOf(thumb),mb=medianOf(raw),bx=0,by=0;double best=Double.POSITIVE_INFINITY;for(int y=-range;y<=range;y++){checkCancelled();for(int x=-range;x<=range;x++){int valid=0,errors=0;for(int yy=margin;yy<th-margin;yy+=3)for(int xx=margin;xx<tw-margin;xx+=3){int a=thumb[yy*tw+xx]-ma,b=raw[(yy+y)*tw+xx+x]-mb;if(Math.abs(a)<=4||Math.abs(b)<=4)continue;valid++;if((a<0)!=(b<0))errors++;}if(valid<40)continue;double cost=errors/(double)valid+.0008*(Math.abs(x)+Math.abs(y));if(cost<best){best=cost;bx=x;by=y;}}}return new int[]{bx,by};}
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
        checkCancelled();localAlignment=null;registration=null;
        if(frame.length!=ref.length||accepted>=16)return false;
        double ev=mode==Mode.HDR?estimateEv(frame,0,0):0;
        int[] lut=mode==Mode.HDR?normalization(ev):null;
        int[] t=thumbnail(frame,lut); int range=Math.min(12,Math.min(tw,th)/6); int margin=range+2;
        int bx=0,by=0;double best=score(t,0,0,margin);
        for(int y=-range;y<=range;y++){checkCancelled();for(int x=-range;x<=range;x++){
            double s=score(t,x,y,margin)+0.008*(Math.abs(x)+Math.abs(y)); if(s<best){best=s;bx=x;by=y;}
        }}
        if(mode==Mode.HDR&&Math.abs(requestedEv)>=.25){int[] candidate=mtb(thumbnail(frame),range,margin);double alternate=score(t,candidate[0],candidate[1],margin)+.008*(Math.abs(candidate[0])+Math.abs(candidate[1]));if(alternate<=best+6&&fineScore(frame,candidate[0]*step,candidate[1]*step,(range+2)*step,lut)+.2<fineScore(frame,bx*step,by*step,(range+2)*step,lut)){best=alternate;bx=candidate[0];by=candidate[1];}}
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
            prepareLocal(frame,tr,lut);
            boolean ok=addWeighted(frame,tr,ev,lut,true);if(ok)registration=new Registration(tr,ev,w,h,localAlignment);
            if(ok&&Math.abs(ev)>=.25){double cx=(w-1)*.5,cy=(h-1)*.5;exposureGuide.add((x,y)->{double xx=x-cx+localAlignment.x(x,y),yy=y-cy+localAlignment.y(x,y);return sample(frame,cx+tr.dx+tr.cos*xx-tr.sin*yy,cy+tr.dy+tr.sin*xx+tr.cos*yy);},(x,y)->ref[y*w+x],lut,this::checkCancelled);}
            return ok;
        }
        if(drizzle==null)prepareLocal(frame,tr,null);
        boolean ok=addWeighted(frame,tr,0,null,false);if(ok)registration=new Registration(tr,0,w,h,localAlignment);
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
        for(int pass=0;pass<4;pass++){checkCancelled();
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
    private void prepareLocal(int[] frame,Transform t,int[] lut){
        double cx=(w-1)*.5,cy=(h-1)*.5;
        localAlignment=new LocalAlignment(ref,w,h,(x,y)->{double xx=x-cx,yy=y-cy;int p=sample(frame,cx+t.dx+t.cos*xx-t.sin*yy,cy+t.dy+t.sin*xx+t.cos*yy);return p<0?-1:normalizedLum(p,lut);},this::checkCancelled);
    }
    private void alignedRow(int[] frame,Transform t,int y,int[] row){
        if(prealigned){System.arraycopy(frame,y*w,row,0,w);return;}
        double cx=(w-1)*.5,cy=(h-1)*.5,yy=y-cy;
        double sx=cx+t.dx-t.cos*cx-t.sin*yy,sy=cy+t.dy-t.sin*cx+t.cos*yy;
        for(int x=0;x<w;x++,sx+=t.cos,sy+=t.sin){if(localAlignment==null)row[x]=sample(frame,sx,sy);else{double dx=localAlignment.x(x,y),dy=localAlignment.y(x,y);row[x]=sample(frame,sx+t.cos*dx-t.sin*dy,sy+t.sin*dx+t.cos*dy);}}
    }
    private int residual(int q,int p,int[] lut,boolean hdr){
        if(p<0)return 255;
        if(hdr)return hdrResidual(q,p,lut);
        return Math.max(Math.abs(lum(q)-lum(p)),Math.max(Math.abs(((q>>16)&255)-((p>>16)&255)),Math.max(Math.abs(((q>>8)&255)-((p>>8)&255)),Math.abs((q&255)-(p&255))))*3/4);
    }
    private void residualRow(int[] pixels,int[] lut,int y,int[] row,boolean hdr){int offset=prealigned?y*w:0,base=y*w;
        if(prealigned&&!hdr&&cachedReferenceLuma!=null){for(int x=0;x<w;x++){int p=pixels[offset+x],q=ref[base+x];row[x]=p<0?255:Math.max(Math.abs((cachedReferenceLuma[base+x]&255)-lum(p)),Math.max(Math.abs(((q>>16)&255)-((p>>16)&255)),Math.max(Math.abs(((q>>8)&255)-((p>>8)&255)),Math.abs((q&255)-(p&255))))*3/4);}return;}
        for(int x=0;x<w;x++)row[x]=residual(ref[base+x],pixels[offset+x],lut,hdr);}
    // For already warped tiles, consume the existing raster directly: no row copy or temporary pixel rows.
    private void accumulationResidual(int[] frame,Transform t,int[] lut,int y,int[] scratch,int[] row,boolean hdr){if(prealigned)residualRow(frame,lut,y,row,hdr);else{alignedRow(frame,t,y,scratch);residualRow(scratch,lut,y,row,hdr);}}
    /** Continuous per-pixel confidence for every mode. Weighted running means keep
     * storage bounded. No tile masks; locally smoothed residuals attenuate motion. */
    private boolean addWeighted(int[] frame,Transform t,double ev,int[] lut,boolean hdr){
        double scale=hdr?Math.pow(2,-ev)/4:1;
        int[] rad=new int[256],matchLut=new int[256];double strict=options.ghost/100.0;
        for(int i=0;i<256;i++){rad[i]=clamp((int)Math.round(LINEAR[i]*scale),0,4095);matchLut[i]=(int)Math.round(255*(1-ramp(i,18-10*strict,95-55*strict)));}
        int result=sumR==null&&accelerator!=null&&prealigned&&!hdr?accelerator.add(w,h,ref,frame,r,g,b,n,registrationConfidence,noiseMap,directions,rad,matchLut,SRGB,this::checkCancelled):-1;
        if(hdr&&prealigned){checkCancelled();result=NativeRegistration.accumulateHdr(w,h,ref,frame,r,g,b,n,registrationConfidence,directions,lut,rad,matchLut,HDR_LIGHT,HDR_DARK,ev);checkCancelled();}
        if(result<0&&prealigned&&!hdr)prepareAccumulatorCache();
        int added=result>=0?result:ParallelBands.sum(w,h,(start,end)->accumulateBand(frame,t,ev,lut,hdr,rad,matchLut,start,end));
        if(added==0)return false;accepted++;if(hdr&&Math.abs(ev)>=.25)bracketed++;return true;
    }
    private int accumulateBand(int[] frame,Transform t,double ev,int[] lut,boolean hdr,int[] rad,int[] matchLut,int start,int end){
        int added=0;int[] prev=new int[w],cur=new int[w],next=new int[w],pixels=prealigned?null:new int[w],ahead=prealigned?null:new int[w];
        accumulationResidual(frame,t,lut,Math.max(0,start-1),ahead,prev,hdr);
        accumulationResidual(frame,t,lut,start,pixels,cur,hdr);
        accumulationResidual(frame,t,lut,Math.min(h-1,start+1),ahead,next,hdr);
        for(int y=start;y<end;y++){
            checkCancelled();
            int[] rowPixels=prealigned?frame:pixels;int rowOffset=prealigned?y*w:0;
            for(int x=0;x<w;x++){
                int i=y*w+x,p=rowPixels[rowOffset+x],q=ref[i];if(p<0)continue;
                int quality=hdr?hdrQuality(p):255;
                int left=cur[Math.max(0,x-1)],right=cur[Math.min(w-1,x+1)];
                float sigma=hdr?0:cachedNoise!=null?cachedNoise[i]:noiseMap.at(x,y);
                int local=cachedDirection==null?directions.residual(x,y,cur[x],left,right,prev[x],next[x]):DirectionMap.residualWithAxis(cachedDirection[i],cur[x],left,right,prev[x],next[x]);
                // Adapt rejection to measured JPEG noise, while retaining a hard motion guard.
                int allowance=hdr?0:Math.min(16,Math.max(0,Math.round(sigma*1.6f-3)));
                int match=(matchLut[Math.max(0,cur[x]-allowance)]*matchLut[Math.max(0,local-allowance)]+127)/255;
                if(hdr&&ev>=-.18)quality=(quality*HDR_LIGHT[maxChannel(q)]+127)/255;
                if(hdr&&ev<=.18)quality=(quality*HDR_DARK[lum(q)]+127)/255;
                if(registrationConfidence!=null)quality=(quality*(registrationConfidence[i]&255)+127)/255;
                int weight=(15*quality*match+32512)/65025;if(weight==0)continue;
                int old=n[i]&255;
                // A bounded running-estimate gate rejects transient outliers without replacing the reference guard.
                if(!hdr&&old>=30){int estimate=(77*SRGB[r[i]&65535]+150*SRGB[g[i]&65535]+29*SRGB[b[i]&65535])>>8;int delta=Math.abs(lum(p)-estimate);double limit=Math.max(12,4*sigma+6);if(delta>limit)weight=(int)Math.round(weight*Math.max(0,1-(delta-limit)/(2*limit)));}
                if(weight==0)continue;weight=Math.min(weight,255-old);if(weight<=0)continue;int total=old+weight;
                if(sumR!=null){sumR[i]+=LINEAR16[(p>>16)&255]*weight;sumG[i]+=LINEAR16[(p>>8)&255]*weight;sumB[i]+=LINEAR16[p&255]*weight;
                    // 12-bit view for the existing robust motion gate only; exact sums are retained.
                    int d=16*total;r[i]=(short)Math.min(4095,(sumR[i]+d/2)/d);g[i]=(short)Math.min(4095,(sumG[i]+d/2)/d);b[i]=(short)Math.min(4095,(sumB[i]+d/2)/d);
                }else{r[i]=(short)(((r[i]&65535)*old+rad[(p>>16)&255]*weight+total/2)/total);
                g[i]=(short)(((g[i]&65535)*old+rad[(p>>8)&255]*weight+total/2)/total);
                b[i]=(short)(((b[i]&65535)*old+rad[p&255]*weight+total/2)/total);}
                n[i]=(byte)total;added++;
            }
            if(y+1<end){int[] tmp=prev;prev=cur;cur=next;next=tmp;tmp=pixels;pixels=ahead;ahead=tmp;accumulationResidual(frame,t,lut,Math.min(y+2,h-1),ahead,next,hdr);}
        }
        return added;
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
            for(int y=0;y<h;y++){checkCancelled();for(int x=0;x<w;x++){
                double dx=x-cx-t.dx,dy=y-cy-t.dy,rx=cx+t.cos*dx+t.sin*dy,ry=cy-t.sin*dx+t.cos*dy;
                double fx=rx*2,fy=ry*2;int xx=(int)Math.floor(fx),yy=(int)Math.floor(fy);
                int p=src[y*w+x],q=sample(reference,rx,ry);if(q<0||Math.abs(lum(p)-lum(q))>limit)continue;
                for(int j=0;j<=1;j++)for(int u=0;u<=1;u++){int sx=xx+u,sy=yy+j;if(sx<0||sy<0||sx>=sw||sy>=sh)continue;double footprint=(1-Math.abs(fx-sx))*(1-Math.abs(fy-sy));int weight=(int)Math.round(15*footprint);if(weight<2)continue;int i=sy*sw+sx,n=count[i]&255,k=n+weight;if(k>240)continue;
                rr[i]=(short)(((rr[i]&65535)*n+LINEAR[(p>>16)&255]*weight+k/2)/k);
                gg[i]=(short)(((gg[i]&65535)*n+LINEAR[(p>>8)&255]*weight+k/2)/k);
                bb[i]=(short)(((bb[i]&65535)*n+LINEAR[p&255]*weight+k/2)/k);count[i]=(byte)k;}
            }}
        }
        int[] finish(int[] base){
            if(frames<4||Integer.bitCount(phases)<3)return base;
            int covered=0;for(byte v:count)if(v!=0)covered++;if(covered<count.length*.55)return base;
            int[] out=new int[count.length];
            for(int y=0;y<sh;y++){checkCancelled();for(int x=0;x<sw;x++){
                int i=y*sw+x,p=sample(base,Math.min(w-1,x*.5),Math.min(h-1,y*.5)),n=count[i]&255;
                if(n==0){out[i]=0xff000000|p;continue;}
                // Conservative blending to limit uneven sampling and ringing.
                int weight=Math.min(3,Math.max(1,(n+4)/5));int r=(SRGB[rr[i]&65535]*weight+((p>>16)&255)*(4-weight)+2)/4;
                int g=(SRGB[gg[i]&65535]*weight+((p>>8)&255)*(4-weight)+2)/4,b=(SRGB[bb[i]&65535]*weight+(p&255)*(4-weight)+2)/4;
                out[i]=0xff000000|r<<16|g<<8|b;
            }}superApplied=true;return out;
        }
    }
    public interface Developer { boolean develop(int[] pixels,int w,int h,int noise,int sharp,Runnable check); }
    public int[] finish(){return finish(null);}
    public interface StageSink { void stage(int stage,int[] pixels,int w,int h); }
    public int[] finish(Developer developer){return finish(developer,null);}
    public double meanWeight(int left,int top,int width,int height){long sum=0;for(int y=top;y<top+height;y++)for(int x=left;x<left+width;x++)sum+=n[y*w+x]&255;return sum/(15.0*width*height);}
    public int[] finish(Developer developer,StageSink stages){
        if(mode==Mode.NIGHT&&!Boolean.getBoolean("nightstack.legacyNight"))return finishNight(stages);
        if(stages!=null&&mode==Mode.NIGHT)stages.stage(0,finish(false),w,h);
        int[] out=mode==Mode.HDR?finishHdr():finish(mode==Mode.NIGHT);
        if((mode==Mode.NIGHT||mode==Mode.DETAIL)&&drizzle==null){int[] curve=new int[256];int[] t=tone(mode==Mode.NIGHT);for(int i=0;i<256;i++)curve[i]=t[LINEAR[i]];FrequencyDevelop.apply(out,ref,w,h,curve,noiseMap,options.sharp,mode==Mode.NIGHT,this::checkCancelled);}
        if(exposureGuide!=null&&bracketed>0&&globalBrackets<0)exposureGuide.apply(out,options.hdr,this::checkCancelled);
        if(drizzle!=null){out=drizzle.finish(out);drizzle=null;}
        int ow=outputWidth(),oh=outputHeight();
        int noise=mode==Mode.NIGHT?options.noise/2:mode==Mode.DENOISE?options.noise:0;
        int sharp=mode==Mode.NATURAL?0:mode==Mode.DETAIL?Math.min(100,(options.sharp*65+17)/35):mode==Mode.DENOISE?options.sharp/3:options.sharp;
        if(stages!=null)stages.stage(1,out,ow,oh);
        if(stages!=null||developer==null||!developer.develop(out,ow,oh,noise,sharp,this::checkCancelled)){
            if(noise>0)TextureDevelop.denoise(out,ow,oh,noise,mode==Mode.DENOISE,this::checkCancelled);
            if(stages!=null&&noise>0)stages.stage(2,out,ow,oh);
            if(sharp>0)TextureDevelop.sharpen(out,ow,oh,sharp,this::checkCancelled);
            if(stages!=null&&mode==Mode.HDR&&globalBrackets>0)stages.stage(2,out,ow,oh);
        }
        return out;
    }
    private int[] finishNight(StageSink stages){
        int[] out=finish(false);
        if(stages!=null)stages.stage(0,out,w,h);
        int sceneMedian=globalMedian>=0?globalMedian:median();
        
        double tint=Double.isFinite(globalTint)?globalTint:nightTint();NightDevelop.Region grid=globalGrid!=null?globalGrid:nightGrid().region(0,0,w,h);
        int[] curve=NightDevelop.sceneCurve(sceneMedian,globalP95>=0?globalP95:percentile95(),options.nightIso,options.nightExposure,options.adaptiveNight,grid.grid);
        int finalNoise=NightDevelop.sceneNoise(options.noise,grid,options.nightExposure),finalSharp=NightDevelop.sceneSharp(options.sharp,grid,options.nightExposure);
        if(stages!=null){int[] preview=out.clone();NightDevelop.tone(preview,w,h,curve,tint,grid,this::checkCancelled);stages.stage(1,preview,w,h);}
        if(sumR!=null&&temporalBands==null){
            float[] rr=new float[out.length],gg=new float[out.length],bb=new float[out.length];
            for(int i=0;i<out.length;i++){if(i%w==0)checkCancelled();int k=n[i]&255;rr[i]=SRGB16[(sumR[i]+k/2)/k];gg[i]=SRGB16[(sumG[i]+k/2)/k];bb[i]=SRGB16[(sumB[i]+k/2)/k];}
            NightDevelop.preciseTone(out,rr,gg,bb,w,h,curve,tint,options.noise,nightNoise.fit(),meanWeight(0,0,w,h),grid,this::checkCancelled);
        }else{NightDevelop.denoise(out,w,h,options.noise,nightNoise.fit(),meanWeight(0,0,w,h),this::checkCancelled);
        NightDevelop.chroma(out,w,h,options.noise,this::checkCancelled);
        NightDevelop.tone(out,w,h,curve,tint,grid,this::checkCancelled);}
        // Moderate multiscale Wiener-like cleanup after the strong nonlinear lift.
        if(options.noise>0)TextureDevelop.denoise(out,w,h,finalNoise*2/3,this::checkCancelled);
        NightDevelop.luma(out,w,h,finalNoise,sceneMedian,this::checkCancelled);
        if(stages!=null)stages.stage(2,out,w,h);
        NightDevelop.contrast(out,w,h,finalSharp,this::checkCancelled);
        int sharp=sceneMedian<30?finalSharp*2/3:finalSharp;
        if(sharp>0)TextureDevelop.sharpen(out,w,h,sharp,this::checkCancelled);
        NightDevelop.finalGamut(out,w,this::checkCancelled);
        return out;
    }
    private int[] finishHdr(){
        int[] out=new int[ref.length],tone=new int[4096];
        // Soft shoulder: linear radiance above reference white is compressed rather than clipped.
        boolean hasBracket=(globalBrackets>=0?globalBrackets:bracketed)>0;double demand=hasBracket?hdrDemand():0;
        for(int i=0;i<4096;i++){double x=4.0*i/4095;double v=hasBracket?hdrTone(x,options.hdr,demand):Math.min(1,x);tone[i]=SRGB[clamp((int)Math.round(v*4095),0,4095)];}
        for(int i=0;i<out.length;i++){
            if(i%w==0)checkCancelled();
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
    private int[] tone(boolean night){
        // Estimate shadow lift from reference brightness; preserve highlights with a shoulder.
        int[] hist=new int[256];int samples=0;
        for(int i=0;i<ref.length;i+=17){hist[lum(ref[i])]++;samples++;}
        int median=0,sum=0;while(median<255&&(sum+=hist[median])<samples/2)median++;
        if(globalMedian>=0)median=globalMedian;
        double gain=night?nightGain(median,options.adaptiveNight?(globalP95>=0?globalP95:percentile95()):0,options.nightIso,options.nightExposure,options.adaptiveNight):1.0;
        int[] tone=new int[4096];
        for(int i=0;i<tone.length;i++){double v=i/4095.0;v=gain*v/(1+(gain-1)*v);if(night&&options.adaptiveNight&&options.nightIso>0&&options.nightExposure>0&&gain>1.01){double lift=Math.max(0,Math.min(.035,(gain-1)*.017));v=Math.max(0,Math.min(1,v+lift*4*v*(1-v)*(1-v)));}double s=v<=0.0031308?12.92*v:1.055*Math.pow(v,1/2.4)-0.055;tone[i]=Math.max(0,Math.min(255,(int)Math.round(s*255)));}
        return tone;
    }
    public int[] finish(boolean night){int[] tone=tone(night);int[] out=new int[ref.length];byte[] neutral=temporalBands==null?null:new byte[ref.length];
        for(int i=0;i<out.length;i++){if(i%w==0)checkCancelled();out[i]=0xff000000|(tone[r[i]&65535]<<16)|(tone[g[i]&65535]<<8)|tone[b[i]&65535];if(neutral!=null)neutral[i]=(byte)((77*SRGB[r[i]&65535]+150*SRGB[g[i]&65535]+29*SRGB[b[i]&65535])>>8);}
        if(temporalBands!=null){int[] curve=new int[256];for(int i=0;i<256;i++)curve[i]=tone[LINEAR[i]];temporalBands.apply(out,neutral,curve,this::checkCancelled);}
        return out;
    }
}
