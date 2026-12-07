package it.nightstack.camera;

/** Independent JPEG night development. Shared scene curve, bounded row buffers. */
public final class NightDevelop {
 private NightDevelop(){}
 private static int clip(int v){return Math.max(0,Math.min(255,v));}
 private static double clamp(double v,double lo,double hi){return Math.max(lo,Math.min(hi,v));}
 private static int l(int p){return NoiseMap.luma(p);}
 public static int[] curve(int median,int p95,int iso,double exposure,boolean extra){
  int m=Math.max(4,Math.min(254,median)),hi=Math.max(m+1,Math.min(255,p95));
  double dark=clamp((100-m)/85.0,0,1),target=Math.max(m,Math.min(100,76+median*.35));target=Math.min(target,m*6.0);
  // Long-exposure YUV already carries more signal: retain the night ambience.
  double longCapture=clamp((exposure-.08)/.22,0,1),moderate=clamp((m-18)/20.0,0,1);
  target=m+(target-m)*(1-.32*longCapture-.10*moderate*(1-longCapture));
  if(extra&&iso>0&&exposure>0)target*=1+.08*clamp(exposure/.10,.2,1)/(1+iso/6400.0);
  target=m+dark*(target-m);double upper=Math.max(target,Math.min(225,Math.max(hi,145+Math.min(35,hi*.45))));upper=hi+dark*(upper-hi)*(1-.31*longCapture-.08*moderate*(1-longCapture));upper=Math.max(target,Math.min(upper,target+(hi-m)*6));if(hi==255)upper=255;
  int[] lut=new int[256];for(int i=0;i<256;i++){double v=i<=m?target*i/m*(1-dark*.48*(1-i/(double)m)):i<=hi?target+(upper-target)*(i-m)/(hi-m):upper+(255-upper)*(i-hi)/Math.max(1,255-hi);lut[i]=clip((int)Math.round(v));}lut[0]=0;lut[255]=255;return lut;
 }
 /** Scene-driven lift: bright neutral midtones may be lifted even with long exposures;
  * chromatic or already bright scenes retain the conservative v1 shoulder. */
 static int[] sceneCurve(int median,int p95,int iso,double exposure,boolean extra,SceneGrid grid){
  int[] old=curve(median,p95,iso,exposure,extra);if(grid==null)return old;
  double mix=grid.lift(exposure);if(mix<=0)return old;
  int m=Math.max(4,Math.min(254,median)),hi=Math.max(m+1,Math.min(255,p95));
  double gain=Math.min(2.1,220.0/Math.max(32,grid.peak99));
  double target=Math.max(old[m],Math.min(114,m*gain)),upper=Math.max(target,Math.max(old[hi],Math.min(190,hi*gain)));
  if(hi==255)upper=255;
  for(int i=1;i<255;i++){double v=i<=m?target*i/m*(.85+.15*i/m):i<=hi?target+(upper-target)*(i-m)/(hi-m):upper+(255-upper)*(i-hi)/Math.max(1,255-hi);old[i]=clip((int)Math.round(old[i]+mix*(v-old[i])));}
  return old;
 }
 static int sceneNoise(int noise,Region region,double exposure){return region==null?noise:(int)Math.round(noise*(1-.18*region.grid.lift(exposure)));}
 static int sceneSharp(int sharp,Region region,double exposure){return region==null?sharp:Math.min(100,sharp+(int)Math.round(Math.min(8,sharp)*region.grid.lift(exposure)));}
 /** Sparse robust temporal residual fit in JPEG luma units, not a sensor calibration. */
 static final class Noise {
  private final int[][] hist=new int[8][64];private final int[] count=new int[8];
  void observe(int[] ref,int[] frame,byte[] confidence,int w,int h){for(int y=3;y<h-3;y+=7)for(int x=3;x<w-3;x+=7){int i=y*w+x,p=frame[i];if(p<0||confidence!=null&&(confidence[i]&255)<200)continue;int v=l(ref[i]);if(v<4||v>240)continue;int edge=Math.max(Math.abs(l(ref[i-2])-l(ref[i+2])),Math.abs(l(ref[i-2*w])-l(ref[i+2*w])));if(edge>12)continue;int d=Math.abs(l(p)-v);if(d>=64)continue;int bin=v/32;hist[bin][d]++;count[bin]++;}}
  double[] fit(){double sx=0,sy=0,sxx=0,sxy=0,n=0;for(int k=0;k<8;k++){if(count[k]<32)continue;int a=0,d=0;for(;d<63;d++){a+=hist[k][d];if(a*2>=count[k])break;}double x=16+32*k,y=Math.pow(d/(.67449*Math.sqrt(2)),2);n++;sx+=x;sy+=y;sxx+=x*x;sxy+=x*y;}if(n==0)return new double[]{0,0};double a=n>=2?clamp((n*sxy-sx*sy)/Math.max(1,n*sxx-sx*sx),0,4):0;return new double[]{a,clamp((sy-a*sx)/n,0,576)};}
 }
 /** Near-neutral samples support only a bounded green/magenta correction.
  * Warm/cool balance is left to the camera; no correction without sufficient support. */
 public static double tint(int[] a,int median,int p95){
  if(median>75||p95<12)return 0;int[] hist=new int[129];int n=0,eligible=0;
  for(int i=0;i<a.length;i+=7){int p=a[i],v=l(p);if(v<Math.max(8,p95*.55)||v>Math.max(32,p95*1.3))continue;eligible++;int r=(p>>16)&255,g=(p>>8)&255,b=p&255;if(Math.max(r,Math.max(g,b))-Math.min(r,Math.min(g,b))>Math.max(6,v*.45))continue;int d=(r+b+1)/2-g;hist[Math.max(0,Math.min(128,d+64))]++;n++;}
  if(n<100||n<eligible*.30)return 0;int sum=0,k=0;for(;k<128;k++){sum+=hist[k];if(sum*2>=n)break;}return clamp((k-64)*.70,-4,4)*clamp((75-median)/40.0,0,1);
 }
 private static int correctTint(int p,double tint){int y=l(p);double d=tint*clamp(y/12.0,0,1);int r=clip((int)Math.round(((p>>16)&255)-d*.586)),g=clip((int)Math.round(((p>>8)&255)+d*.414)),b=clip((int)Math.round((p&255)-d*.586));return 0xff000000|r<<16|g<<8|b;}
 private static int color(int p,int mapped,double sat){int r=(p>>16)&255,g=(p>>8)&255,b=p&255,y=l(p);if(y==0)return 0xff000000;double c=mapped/(double)y*sat;int hi=Math.max(r,Math.max(g,b))-y,lo=y-Math.min(r,Math.min(g,b));if(hi>0)c=Math.min(c,(255-mapped)/(double)hi);if(lo>0)c=Math.min(c,mapped/(double)lo);return 0xff000000|clip((int)Math.round(mapped+c*(r-y)))<<16|clip((int)Math.round(mapped+c*(g-y)))<<8|clip((int)Math.round(mapped+c*(b-y)));}
 /** Small bilateral grid estimated once from reference preview. Coordinates are global,
  * so adjacent tiles use the same local tone field. This is not a neural HDRnet model. */
 static final class SceneGrid {
  static final int X=12,Y=12,Z=8; final float[] base=new float[X*Y*Z]; final int median,p95,peak99;final double neutral;
  double lift(double exposure){return clamp((exposure-.08)/.22,0,1)*clamp((neutral-.25)/.55,0,1)*clamp((150-peak99)/25.0,0,1)*clamp((105-median)/25.0,0,1);}
  SceneGrid(int[] a,int w,int h,int m,int hi){median=m;p95=hi;int[] peaks=new int[256];int count=0,near=0;for(int p:a){int y=l(p),r=p>>16&255,g=p>>8&255,b=p&255,max=Math.max(r,Math.max(g,b)),min=Math.min(r,Math.min(g,b));peaks[max]++;if(y>8){count++;if(max-min<=Math.max(8,y*.45))near++;}}neutral=count>0?near/(double)count:0;int pk=0,pc=0;while(pk<255&&(pc+=peaks[pk])<a.length*.99)pk++;peak99=pk;double[] sums=new double[base.length],weights=new double[base.length];for(int y=0;y<h;y++)for(int x=0;x<w;x++){int v=l(a[y*w+x]);int gx=Math.min(X-1,x*X/w),gy=Math.min(Y-1,y*Y/h),gz=Math.min(Z-1,v*Z/256),i=(gy*X+gx)*Z+gz;sums[i]+=v;weights[i]++;}for(int y=0;y<Y;y++)for(int x=0;x<X;x++)for(int z=0;z<Z;z++){double s=0,n=0;for(int dy=-1;dy<=1;dy++)for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++){int xx=x+dx,yy=y+dy,zz=z+dz;if(xx<0||xx>=X||yy<0||yy>=Y||zz<0||zz>=Z)continue;int i=(yy*X+xx)*Z+zz;double k=1.0/(1+dx*dx+dy*dy+2*dz*dz);s+=k*sums[i];n+=k*weights[i];}base[(y*X+x)*Z+z]=(float)(n>0?s/n:median);}}
  double sample(double x,double y,double v){double gx=clamp(x*X-.5,0,X-1),gy=clamp(y*Y-.5,0,Y-1),gz=clamp(v*Z/256-.5,0,Z-1);int ix=(int)gx,iy=(int)gy,iz=(int)gz;double fx=gx-ix,fy=gy-iy,fz=gz-iz,sum=0;for(int j=0;j<2;j++)for(int i=0;i<2;i++)for(int k=0;k<2;k++)sum+=base[(Math.min(Y-1,iy+j)*X+Math.min(X-1,ix+i))*Z+Math.min(Z-1,iz+k)]*(i==0?1-fx:fx)*(j==0?1-fy:fy)*(k==0?1-fz:fz);return sum;}
  Region region(int x,int y,int w,int h){return new Region(this,x,y,w,h);}
 }
 static final class Region {final SceneGrid grid;final int x,y,w,h;Region(SceneGrid g,int x,int y,int w,int h){grid=g;this.x=x;this.y=y;this.w=w;this.h=h;}
  double map(double mapped,double z,int i,int tileWidth){if(mapped<=z)return mapped;double b=grid.sample((x+i%tileWidth+.5)/w,(y+i/tileWidth+.5)/h,z),d=(b-grid.median)/Math.max(18,grid.p95-grid.median);return clamp(mapped+(mapped-z)*(-.09*clamp(d,0,1)+.018*clamp(-d,0,1)),z,255);}
 }
 /** Continuous hue-preserving shoulder, applied before RGB8 clipping. Neutral white remains white. */
 public static int render(double mapped,double r,double g,double b,double sourceY){
  double top=Math.max(r,Math.max(g,b)),bottom=Math.min(r,Math.min(g,b));
  double chroma=clamp((top-bottom)/Math.max(12,sourceY),0,3);
  double sat=.82+.20*clamp(sourceY/48,0,1)-.10*clamp((chroma-.7)/1.6,0,1);
  double scale=sourceY<.0001?0:mapped/sourceY*sat;
  if(bottom<0)scale=Math.min(scale,mapped/-bottom);
  double peak=mapped+scale*top;
  double knee=255-55*clamp(chroma/.9,0,1),cap=255-7*clamp(chroma/.9,0,1);
  if(peak>knee&&cap>knee){double q=peak-knee;double compressed=knee+(cap-knee)*q/(cap-knee+q);double f=compressed/peak;mapped*=f;scale*=f;}
  return 0xff000000|clip((int)Math.round(mapped+scale*r))<<16|clip((int)Math.round(mapped+scale*g))<<8|clip((int)Math.round(mapped+scale*b));
 }
 /** Final safeguard against clipping reintroduced by sharpening or contrast. */
 static void finalGamut(int[] a,int w,Runnable check){for(int i=0;i<a.length;i++){if(i%w==0)check.run();int p=a[i],r=p>>16&255,g=p>>8&255,b=p&255,max=Math.max(r,Math.max(g,b)),min=Math.min(r,Math.min(g,b));if(max>244&&max-min>32){double f=(244+5.0*(max-244)/(5+max-244))/max;a[i]=0xff000000|clip((int)Math.round(r*f))<<16|clip((int)Math.round(g*f))<<8|clip((int)Math.round(b*f));}}}
 static void tone(int[] a,int w,int h,int[] lut,double tint,Runnable check){tone(a,w,h,lut,tint,null,check);}
 static void tone(int[] a,int w,int h,int[] lut,double tint,Region grid,Runnable check){for(int y=0;y<h;y++){check.run();for(int x=0;x<w;x++){int i=y*w+x,p=a[i],v=l(p);int q=correctTint(p,tint),z=l(q);a[i]=render(grid==null?lut[v]:grid.map(lut[v],v,i,w),((q>>16)&255)-z,((q>>8)&255)-z,(q&255)-z,z);}}}
 /** Camera2: exact weighted linear sums arrive as fractional sRGB codes. Spatial cleanup
  * and curve interpolation retain those fractions; first RGB8 quantization is after tone. */
 static void preciseTone(int[] out,float[] r,float[] g,float[] b,int w,int h,int[] lut,double tint,int strength,double[] model,double weight,Runnable check){preciseTone(out,r,g,b,w,h,lut,tint,strength,model,weight,null,check);}
 static void preciseTone(int[] out,float[] r,float[] g,float[] b,int w,int h,int[] lut,double tint,int strength,double[] model,double weight,Region grid,Runnable check){
  int n=out.length;NoiseMap map=new NoiseMap(out,w,h);double amount=strength/100.0;
  check.run();boolean nativeDone=NativeRegistration.nightFilter(r,g,b,w,h,map,amount,model,weight);check.run();
  if(!nativeDone){float[] y=new float[n],u=new float[n],v=new float[n];
  for(int i=0;i<n;i++){if(i%w==0)check.run();float z=(77*r[i]+150*g[i]+29*b[i])/256;y[i]=z;u[i]=r[i]-z;v[i]=b[i]-z;}
  // A second set of channels is unnecessary: r,g,b become filtered luma and chroma.
  for(int j=0;j<h;j++){check.run();for(int x=0;x<w;x++){int i=j*w+x;double z=y[i],s=map.at(x,j),prior=Math.sqrt(Math.max(0,model[0]*z+model[1])/Math.max(1,weight));s=Math.max(s,Math.min(s+1.5,prior*.65));double sy=0,ss=0,sw=0,cr=0,cb=0,cw=0;
    for(int dy=-1;dy<=1;dy++)for(int dx=-1;dx<=1;dx++){int q=Math.max(0,Math.min(h-1,j+dy))*w+Math.max(0,Math.min(w-1,x+dx));double d=(y[q]-z)/Math.max(2,2.5*s),a=1/(1+d*d);sy+=a*y[q];ss+=a*y[q]*y[q];sw+=a;}
    double avg=sy/sw,var=Math.max(0,ss/sw-avg*avg),retain=var/(var+s*s+1);r[i]=(float)(z+(avg-z)*amount*.65*(1-retain));
    for(int dy=-8;dy<=8;dy+=4)for(int dx=-8;dx<=8;dx+=4){int q=Math.max(0,Math.min(h-1,j+dy))*w+Math.max(0,Math.min(w-1,x+dx));double d=(y[q]-z)/Math.max(3,3+z*.06),a=1/((1+d*d)*(1+(dx*dx+dy*dy)/64.0));cr+=a*u[q];cb+=a*v[q];cw+=a;}
    double cm=Math.min(.96,amount*1.5)*(1-.4*clamp(z/90,0,1));g[i]=(float)(u[i]+cm*(cr/cw-u[i]));b[i]=(float)(v[i]+cm*(cb/cw-v[i]));
  }}}
  for(int i=0;i<n;i++){if(i%w==0)check.run();double z=clamp(r[i],0,255),d=tint*clamp(z/12,0,1),rr=g[i]-d*.586,bb=b[i]-d*.586,gg=-(77*rr+29*bb)/150;int lo=(int)z,hi=Math.min(255,lo+1);double mapped=lut[lo]+(z-lo)*(lut[hi]-lut[lo]);out[i]=render(grid==null?mapped:grid.map(mapped,z,i,w),rr,gg,bb,z);}
 }
 /** Filter before lifting shadows. Chroma and luma have distinct strengths. */
 static void denoise(int[] a,int w,int h,int strength,double[] model,double weight,Runnable check){
  if(strength<=0||w<3||h<3)return;NoiseMap map=new NoiseMap(a,w,h);int[][] rows=new int[3][w];for(int k=0;k<3;k++)System.arraycopy(a,Math.min(h-1,Math.max(0,k-1))*w,rows[k],0,w);double amount=strength/100.0;
  for(int y=0;y<h;y++){check.run();for(int x=0;x<w;x++){int p=rows[1][x],v=l(p);double s=map.at(x,y),prior=Math.sqrt(Math.max(0,model[0]*v+model[1])/Math.max(1,weight));s=Math.max(s,Math.min(s+1.5,prior*.65));double sum=0,cr=0,cb=0,ws=0,sq=0;for(int j=0;j<3;j++)for(int k=-1;k<=1;k++){int q=rows[j][Math.max(0,Math.min(w-1,x+k))],z=l(q);double d=(z-v)/Math.max(2,2.5*s),ww=1/(1+d*d);sum+=ww*z;sq+=ww*z*z;cr+=ww*(((q>>16)&255)-z);cb+=ww*((q&255)-z);ws+=ww;}double mean=sum/ws,var=Math.max(0,sq/ws-mean*mean),retain=var/(var+s*s+1),yy=v+(mean-v)*amount*.65*(1-retain);double cm=Math.min(.95,amount*1.35)*(1-.25*retain);double rr=((p>>16)&255)-v,bb=(p&255)-v;rr+=cm*(cr/ws-rr);bb+=cm*(cb/ws-bb);int r=clip((int)Math.round(yy+rr)),b=clip((int)Math.round(yy+bb)),g=clip((int)Math.round((256*yy-77*r-29*b)/150));a[y*w+x]=0xff000000|r<<16|g<<8|b;}
   if(y+1<h){int[] first=rows[0];rows[0]=rows[1];rows[1]=rows[2];rows[2]=first;System.arraycopy(y+2<h?a:rows[1],y+2<h?(y+2)*w:0,first,0,w);}}
 }
 /** Wide, edge-aware chroma cleanup for coarse JPEG color blotches, with a
  * 17-row buffer. Does not spatially average luminance. */
 static void chroma(int[] a,int w,int h,int strength,Runnable check){
  if(strength<=0||w<3||h<3)return;int rad=8;int[][] rows=new int[17][w];for(int k=-rad;k<=rad;k++)System.arraycopy(a,Math.max(0,Math.min(h-1,k))*w,rows[k+rad],0,w);double amount=Math.min(.96,strength/100.0*1.5);
  for(int y=0;y<h;y++){check.run();for(int x=0;x<w;x++){int p=rows[rad][x],v=l(p);double cr=0,cb=0,ws=0;for(int j=-rad;j<=rad;j+=4)for(int k=-rad;k<=rad;k+=4){int q=rows[rad+j][Math.max(0,Math.min(w-1,x+k))],z=l(q);double d=(z-v)/Math.max(3,3+v*.06),ww=1/((1+d*d)*(1+(j*j+k*k)/64.0));cr+=ww*(((q>>16)&255)-z);cb+=ww*((q&255)-z);ws+=ww;}double mix=amount*(1-.40*clamp(v/90.0,0,1)),rr=((p>>16)&255)-v,bb=(p&255)-v;rr+=mix*(cr/ws-rr);bb+=mix*(cb/ws-bb);int r=clip((int)Math.round(v+rr)),b=clip((int)Math.round(v+bb)),g=clip((int)Math.round((256*v-77*r-29*b)/150.0));a[y*w+x]=0xff000000|r<<16|g<<8|b;}
   if(y+1<h){int[] first=rows[0];System.arraycopy(rows,1,rows,0,16);rows[16]=first;if(y+rad+1<h)System.arraycopy(a,(y+rad+1)*w,first,0,w);else System.arraycopy(rows[15],0,first,0,w);}}
 }
 /** Local Wiener shrinkage in developed luma. Sliding 11x11 window, O(w)
  * column sums and a bounded source-row ring; chroma is not averaged here. */
 static void luma(int[] a,int w,int h,int strength,int median,Runnable check){
  if(strength<=0||median>=60||w<3||h<3)return;final int r=5,n=2*r+1;int[][] rows=new int[n][w];int[] col=new int[w],sq=new int[w];NoiseMap noise=new NoiseMap(a,w,h);double dark=clamp((60-median)/45.0,0,1),amount=clamp(strength/60.0,0,1.0)*dark;
  for(int k=-r;k<=r;k++){System.arraycopy(a,Math.max(0,Math.min(h-1,k))*w,rows[k+r],0,w);for(int x=0;x<w;x++){int v=l(rows[k+r][x]);col[x]+=v;sq[x]+=v*v;}}
  for(int y=0;y<h;y++){check.run();int sum=0,ss=0;for(int k=-r;k<=r;k++){int x=Math.max(0,Math.min(w-1,k));sum+=col[x];ss+=sq[x];}
   for(int x=0;x<w;x++){int p=rows[r][x],v=l(p);double mean=sum/(double)(n*n),var=Math.max(0,ss/(double)(n*n)-mean*mean);double sigma=Math.max(noise.at(x,y)*1.6,5.0*dark),nv=sigma*sigma;double suppress=clamp(nv/(var+1),0,1)*amount;int mapped=clip((int)Math.round(v+clamp((mean-v)*suppress,-20,20)));if(mapped!=v)a[y*w+x]=color(p,mapped,1);
    int left=Math.max(0,x-r),right=Math.min(w-1,x+r+1);sum+=col[right]-col[left];ss+=sq[right]-sq[left];}
   if(y+1<h){int[] first=rows[0];for(int x=0;x<w;x++){int v=l(first[x]);col[x]-=v;sq[x]-=v*v;}System.arraycopy(rows,1,rows,0,n-1);rows[n-1]=first;if(y+r+1<h)System.arraycopy(a,(y+r+1)*w,first,0,w);else System.arraycopy(rows[n-2],0,first,0,w);for(int x=0;x<w;x++){int v=l(first[x]);col[x]+=v;sq[x]+=v*v;}}
  }
 }
 /** Edge-aware contrast, finite support within the 64px tile halo. */
 static void contrast(int[] a,int w,int h,int strength,Runnable check){if(w<3||h<3)return;final int r=16;int[][] rows=new int[2*r+1][w];for(int k=-r;k<=r;k++)System.arraycopy(a,Math.max(0,Math.min(h-1,k))*w,rows[k+r],0,w);NoiseMap noise=new NoiseMap(a,w,h);
  for(int y=0;y<h;y++){check.run();for(int x=0;x<w;x++){int p=rows[r][x],v=l(p);double mean=0,ws=0;for(int dy=-r;dy<=r;dy+=r)for(int dx=-r;dx<=r;dx+=r){int z=l(rows[dy+r][Math.max(0,Math.min(w-1,x+dx))]);double d=(z-v)/42.0,ww=1/(1+d*d);mean+=ww*z;ws+=ww;}double d=v-mean/ws,s=noise.at(x,y),delta=Math.copySign(Math.max(0,Math.abs(d)-1.5*s),d)*(.20+.12*strength/100.0);int mapped=clip((int)Math.round(v+clamp(delta,-12,12)));a[y*w+x]=mapped==v?p:color(p,mapped,1);}
   if(y+1<h){int[] first=rows[0];System.arraycopy(rows,1,rows,0,rows.length-1);rows[rows.length-1]=first;if(y+r+1<h)System.arraycopy(a,(y+r+1)*w,first,0,w);else System.arraycopy(rows[rows.length-2],0,first,0,w);}}
 }
}
