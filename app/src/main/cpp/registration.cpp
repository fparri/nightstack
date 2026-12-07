#include <thread>
#include <jni.h>
#include <algorithm>
#include <cmath>
#include <cstdint>
#include <limits>
#include <vector>
#if defined(__aarch64__)
#include <arm_neon.h>
#endif
namespace {
constexpr int CELL=32,R=12;
// Independent row passes; no JNI access from workers. Keep bounded thread count.
template<class Work> void rowsParallel(int w,int h,Work work){
    if(int64_t(w)*h<160000||h<2||std::thread::hardware_concurrency()<2){work(0,h);return;}
    std::thread worker;try{worker=std::thread(work,0,h/2);}catch(...){work(0,h);return;}
    work(h/2,h);worker.join();
}

std::vector<int16_t> smooth(const int16_t* p,int w,int h){
    std::vector<int16_t> out(p,p+static_cast<size_t>(w)*h);
    for(int y=1;y<h-1;++y){int x=1;
#if defined(__aarch64__)
        for(;x+7<w-1;x+=8){int i=y*w+x;
            auto c=vld1q_s16(p+i),l=vld1q_s16(p+i-1),r=vld1q_s16(p+i+1),u=vld1q_s16(p+i-w),d=vld1q_s16(p+i+w);
            auto low=vminq_s16(vminq_s16(c,l),vminq_s16(r,vminq_s16(u,d)));
            auto s=vaddq_s16(vshlq_n_s16(c,2),vaddq_s16(vaddq_s16(l,r),vaddq_s16(u,d)));
            s=vshrq_n_s16(vaddq_s16(s,vdupq_n_s16(4)),3);
            vst1q_s16(out.data()+i,vbslq_s16(vcgeq_s16(low,vdupq_n_s16(0)),s,vdupq_n_s16(-1)));
        }
#endif
        for(;x<w-1;++x){int i=y*w+x;out[i]=(p[i]<0||p[i-1]<0||p[i+1]<0||p[i-w]<0||p[i+w]<0)?-1:(4*p[i]+p[i-1]+p[i+1]+p[i-w]+p[i+w]+4)/8;}
    }return out;
}
double cost(const int16_t* a,const int16_t* b,int w,int x,int y,double dx,double dy,double limit=std::numeric_limits<double>::infinity()){
    // All queried coordinates are interior (margin R+8, correction <=7).
    int ix=static_cast<int>(std::floor(dx)),iy=static_cast<int>(std::floor(dy));double u=dx-ix,v=dy-iy;double sum=0;int n=0;
    for(int yy=y-R;yy<=y+R;yy+=4){const int16_t* ar=a+yy*w;const int16_t* br=b+(yy+iy)*w+ix;
        for(int xx=x-R;xx<=x+R;xx+=4){int p=br[xx],q=br[xx+1],r=br[xx+w],s=br[xx+w+1];if(std::min(std::min(p,q),std::min(r,s))<0)continue;
            double val=(1-v)*(p+(q-p)*u)+v*(r+(s-r)*u);sum+=std::min(30.,std::abs(ar[xx]-val));++n;if(sum>49*limit+1e-9)return std::numeric_limits<double>::infinity();
        }
    }return n<25?std::numeric_limits<double>::infinity():sum/n;
}
}
extern "C" JNIEXPORT jint JNICALL Java_it_nightstack_camera_NativeRegistration_version(JNIEnv*,jclass){return 4;}
extern "C" JNIEXPORT jboolean JNICALL Java_it_nightstack_camera_NativeRegistration_refine(JNIEnv* env,jclass,jshortArray ja,jshortArray jb,jint w,jint h,jint left,jint top,jint gx,jint gy,jint nx,jint ny,jfloatArray jdx,jfloatArray jdy,jfloatArray jc){
    const int64_t pixels=int64_t(w)*h,cells=int64_t(nx)*ny;
    if(w<1||h<1||nx<1||ny<1||pixels>2000000||cells>100000||env->GetArrayLength(ja)!=pixels||env->GetArrayLength(jb)!=pixels||env->GetArrayLength(jdx)!=cells||env->GetArrayLength(jdy)!=cells||env->GetArrayLength(jc)!=cells)return JNI_FALSE;
    try{
        std::vector<int16_t> a0(pixels),b0(pixels);env->GetShortArrayRegion(ja,0,pixels,a0.data());env->GetShortArrayRegion(jb,0,pixels,b0.data());if(env->ExceptionCheck())return JNI_FALSE;
        auto a=smooth(a0.data(),w,h),b=smooth(b0.data(),w,h);std::vector<float> dx(cells,0),dy(cells,0),conf(cells,1);
        for(int j=0;j<ny;++j)for(int i=0;i<nx;++i){int x=(gx+i)*CELL-left,y=(gy+j)*CELL-top,k=j*nx+i;if(x<R+8||y<R+8||x>=w-R-8||y>=h-R-8)continue;
            double energy=0;int n=0;for(int yy=y-R;yy<=y+R;yy+=3)for(int xx=x-R;xx<=x+R;xx+=3){int p=yy*w+xx;energy+=std::abs(a[p-2]-a[p+2])+std::abs(a[p-2*w]-a[p+2*w]);++n;}energy/=n;if(energy<4)continue;
            double base=cost(a.data(),b.data(),w,x,y,0,0),best=base,bx=0,by=0;if(!std::isfinite(base))continue;
            for(double step:{4.,2.,1.,.5,.25}){double cx=bx,cy=by;for(int v=-1;v<=1;++v)for(int u=-1;u<=1;++u){double tx=cx+u*step,ty=cy+v*step;if(std::abs(tx)>7||std::abs(ty)>7)continue;if(u==0&&v==0)continue;double penalty=.12*std::hypot(tx,ty);if(penalty>=best)continue;double c=cost(a.data(),b.data(),w,x,y,tx,ty,best-penalty)+penalty;if(c<best){best=c;bx=tx;by=ty;}}}
            double evidence=base-best;if(evidence>.25&&evidence>base*.045){dx[k]=static_cast<float>(bx);dy[k]=static_cast<float>(by);}conf[k]=static_cast<float>(std::max(.18,std::min(1.,1-(best-std::max(2.5,energy*.09))/std::max(5.,energy*.48))));
        }
        env->SetFloatArrayRegion(jdx,0,cells,dx.data());env->SetFloatArrayRegion(jdy,0,cells,dy.data());env->SetFloatArrayRegion(jc,0,cells,conf.data());return env->ExceptionCheck()?JNI_FALSE:JNI_TRUE;
    }catch(...){return JNI_FALSE;}
}

// Catmull-Rom table matches Java's fixed-point weights exactly.
namespace {
struct CubicWeights {
 int v[256][4];
 CubicWeights(){for(int i=0;i<256;++i){double t=i/256.,t2=t*t,t3=t2*t;auto& a=v[i];a[0]=int(std::floor(256*(-.5*t+t2-.5*t3)+.5));a[1]=int(std::floor(256*(1-2.5*t2+1.5*t3)+.5));a[2]=int(std::floor(256*(.5*t+2*t2-1.5*t3)+.5));a[3]=256-a[0]-a[1]-a[2];}}
};
int cubicPixel(const jint* p,int w,int h,double x,double y){
 if(!std::isfinite(x)||!std::isfinite(y)||x<0||y<0||x>w-1||y>h-1)return -1;
 int a=int(x),b=int(y),fx=std::min(255,int((x-a)*256)),fy=std::min(255,int((y-b)*256));
 if(fx==0&&fy==0)return p[b*w+a]&0xffffff;
 static const CubicWeights table;const int* wx=table.v[fx];const int* wy=table.v[fy];
 int xs[4]={std::max(0,a-1),a,std::min(w-1,a+1),std::min(w-1,a+2)};
 int ys[4]={std::max(0,b-1)*w,b*w,std::min(h-1,b+1)*w,std::min(h-1,b+2)*w};int rgb=0;
 // A zero fractional axis has weights {0,256,0,0}: exact 1-D shortcut, same 2-D central clamp.
 if(fx==0||fy==0){const int* weights=fx==0?wy:wx;int q[4];for(int i=0;i<4;i++)q[i]=fx==0?p[ys[i]+a]:p[b*w+xs[i]];
 for(int s=0;s<24;s+=8){auto chan=[&](int v){return int((uint32_t(v)>>s)&255);};int total=0;for(int i=0;i<4;i++)total+=weights[i]*chan(q[i]);int p0=chan(p[ys[1]+xs[1]]),p1=chan(p[ys[1]+xs[2]]),p2=chan(p[ys[2]+xs[1]]),p3=chan(p[ys[2]+xs[2]]);rgb|=std::clamp((total+128)>>8,std::min({p0,p1,p2,p3}),std::max({p0,p1,p2,p3}))<<s;}return rgb;}

#if defined(__aarch64__)
 // SIMD across the RGB channels; exact fixed-point arithmetic and central-sample clamp.
 auto channels=[](jint p){uint32x4_t v=vdupq_n_u32(static_cast<uint32_t>(p));const int32_t shifts[4]={0,-8,-16,-24};return vreinterpretq_s32_u32(vandq_u32(vshlq_u32(v,vld1q_s32(shifts)),vdupq_n_u32(255)));};
 int32x4_t total=vdupq_n_s32(0);
 for(int j=0;j<4;++j){int32x4_t row=vdupq_n_s32(0);for(int i=0;i<4;++i)row=vmlaq_n_s32(row,channels(p[ys[j]+xs[i]]),wx[i]);total=vmlaq_n_s32(total,row,wy[j]);}
 auto p0=channels(p[ys[1]+xs[1]]),p1=channels(p[ys[1]+xs[2]]),p2=channels(p[ys[2]+xs[1]]),p3=channels(p[ys[2]+xs[2]]);
 auto lo=vminq_s32(vminq_s32(p0,p1),vminq_s32(p2,p3)),hi=vmaxq_s32(vmaxq_s32(p0,p1),vmaxq_s32(p2,p3));
 auto result=vmaxq_s32(lo,vminq_s32(hi,vshrq_n_s32(vaddq_s32(total,vdupq_n_s32(32768)),16)));
 rgb=vgetq_lane_s32(result,0)|(vgetq_lane_s32(result,1)<<8)|(vgetq_lane_s32(result,2)<<16);
#else
 for(int s=0;s<24;s+=8){int total=0;for(int j=0;j<4;++j){int row=0;for(int i=0;i<4;++i)row+=wx[i]*int((uint32_t(p[ys[j]+xs[i]])>>s)&255);total+=wy[j]*row;}
 int p0=(uint32_t(p[ys[1]+xs[1]])>>s)&255,p1=(uint32_t(p[ys[1]+xs[2]])>>s)&255,p2=(uint32_t(p[ys[2]+xs[1]])>>s)&255,p3=(uint32_t(p[ys[2]+xs[2]])>>s)&255;
 int lo=std::min({p0,p1,p2,p3}),hi=std::max({p0,p1,p2,p3});rgb|=std::max(lo,std::min(hi,(total+32768)>>16))<<s;
 }
#endif
return rgb;
}
}
extern "C" JNIEXPORT jboolean JNICALL Java_it_nightstack_camera_NativeRegistration_cubic(JNIEnv* env,jclass,jintArray jp,jint w,jint h,jdoubleArray jx,jdoubleArray jy,jintArray jo){
 int n=env->GetArrayLength(jo);if(w<=0||h<=0||int64_t(w)*h!=env->GetArrayLength(jp)||n!=env->GetArrayLength(jx)||n!=env->GetArrayLength(jy)||n>2000000)return JNI_FALSE;
 try{std::vector<jint> raw(size_t(w)*h),out(n);std::vector<jdouble> x(n),y(n);env->GetIntArrayRegion(jp,0,raw.size(),raw.data());env->GetDoubleArrayRegion(jx,0,n,x.data());env->GetDoubleArrayRegion(jy,0,n,y.data());if(env->ExceptionCheck())return JNI_FALSE;
 const unsigned workers=n>=160000?std::max(1u,std::min(4u,std::thread::hardware_concurrency())):1u;
 auto band=[&](int a,int b){for(int i=a;i<b;++i)out[i]=cubicPixel(raw.data(),w,h,x[i],y[i]);};
 std::vector<std::thread> pool;try{for(unsigned k=1;k<workers;++k)pool.emplace_back(band,int(int64_t(n)*k/workers),int(int64_t(n)*(k+1)/workers));band(0,n/workers);}catch(...){for(auto &t:pool)if(t.joinable())t.join();return JNI_FALSE;}for(auto &t:pool)t.join();env->SetIntArrayRegion(jo,0,n,out.data());return env->ExceptionCheck()?JNI_FALSE:JNI_TRUE;}catch(...){return JNI_FALSE;}
}

extern "C" JNIEXPORT jboolean JNICALL Java_it_nightstack_camera_NativeRegistration_projection(JNIEnv* e,jclass,jintArray ja,jint w,jint h,jfloatArray je,jfloatArray js,jfloatArray jw){
 const int64_t p=int64_t(w)*h,n=p*4;if(w<1||h<1||p>2000000||e->GetArrayLength(ja)!=p||e->GetArrayLength(js)!=n||e->GetArrayLength(jw)!=n||(je&&e->GetArrayLength(je)!=n))return JNI_FALSE;
 jint* a=e->GetIntArrayElements(ja,nullptr);if(!a)return JNI_FALSE;
 jfloat* est=je?e->GetFloatArrayElements(je,nullptr):nullptr;if(je&&!est){e->ReleaseIntArrayElements(ja,a,JNI_ABORT);return JNI_FALSE;}
 jfloat* sum=e->GetFloatArrayElements(js,nullptr);jfloat* weight=sum?e->GetFloatArrayElements(jw,nullptr):nullptr;
 if(!sum||!weight){if(sum)e->ReleaseFloatArrayElements(js,sum,JNI_ABORT);if(est)e->ReleaseFloatArrayElements(je,est,JNI_ABORT);e->ReleaseIntArrayElements(ja,a,JNI_ABORT);return JNI_FALSE;}
 const int sw=2*w,sh=2*h;auto add=[&](int i,float k,float c,float v){float z=k*c;sum[i]+=z*v;weight[i]+=z;};
 for(int y=0;y<h;y++)for(int x=0;x<w;x++){jint o=a[y*w+x];if(o>=0)continue;float sx=2*x+.5f+static_cast<int8_t>(uint32_t(o)>>8)/32.f,sy=2*y+.5f+static_cast<int8_t>(uint32_t(o)>>16)/32.f;int ix=int(std::floor(sx)),iy=int(std::floor(sy));if(ix<0||iy<0||ix+1>=sw||iy+1>=sh)continue;float u=sx-ix,v=sy-iy,k0=(1-u)*(1-v),k1=u*(1-v),k2=(1-u)*v,k3=u*v;int j=iy*sw+ix;float value=o&255;if(est)value-=k0*est[j]+k1*est[j+1]+k2*est[j+sw]+k3*est[j+sw+1];float c=((uint32_t(o)>>24)&127)/127.f;add(j,k0,c,value);add(j+1,k1,c,value);add(j+sw,k2,c,value);add(j+sw+1,k3,c,value);}
 e->ReleaseFloatArrayElements(jw,weight,0);e->ReleaseFloatArrayElements(js,sum,0);if(est)e->ReleaseFloatArrayElements(je,est,JNI_ABORT);e->ReleaseIntArrayElements(ja,a,JNI_ABORT);return JNI_TRUE;
}

// Full geometry + bicubic warp for the ordinary fusion path. Local grids are small; no per-pixel JNI coordinate transfer.
extern "C" JNIEXPORT jboolean JNICALL Java_it_nightstack_camera_NativeRegistration_warpTile(JNIEnv* e,jclass,jintArray jp,jint rw,jint rh,jint w,jint h,jint l,jint t,jint a,jint b,jdouble sx,jdouble sy,jdoubleArray jt,jintArray jf,jfloatArray jfx,jfloatArray jfy,jfloatArray jfc,jintArray jc,jfloatArray jcx,jfloatArray jcy,jintArray jo,jbyteArray jb){
 const int64_t n64=int64_t(w)*h;if(w<1||h<1||rw<1||rh<1||n64>2000000||int64_t(rw)*rh!=e->GetArrayLength(jp)||n64!=e->GetArrayLength(jo)||e->GetArrayLength(jt)!=6||!(sx>0&&sy>0))return JNI_FALSE;int n=int(n64);
 try{std::vector<jint> raw(size_t(rw)*rh),out(n);std::vector<jbyte> conf(jb?n:0);double m[6];e->GetIntArrayRegion(jp,0,raw.size(),raw.data());e->GetDoubleArrayRegion(jt,0,6,m);int f[4]={},c[3]={};std::vector<float> fx,fy,fc,cx,cy;
 auto read=[&](jfloatArray src,std::vector<float>& dst,int count){if(!src||e->GetArrayLength(src)!=count)return false;dst.resize(count);e->GetFloatArrayRegion(src,0,count,dst.data());return !e->ExceptionCheck();};
 if(jf){if(e->GetArrayLength(jf)!=4||!jb||e->GetArrayLength(jb)!=n)return JNI_FALSE;e->GetIntArrayRegion(jf,0,4,f);int count=f[0]*f[1];if(f[0]<2||f[1]<2||count>100000||!read(jfx,fx,count)||!read(jfy,fy,count)||!read(jfc,fc,count))return JNI_FALSE;}
 if(jc){if(e->GetArrayLength(jc)!=3)return JNI_FALSE;e->GetIntArrayRegion(jc,0,3,c);int count=c[0]*c[1];if(c[0]<2||c[1]<2||c[2]<1||count>100000||!read(jcx,cx,count)||!read(jcy,cy,count))return JNI_FALSE;}
 if(e->ExceptionCheck())return JNI_FALSE;
 auto blend=[](const std::vector<float>& g,int stride,int i,int j,float u,float v){int k=j*stride+i;return (1-v)*((1-u)*g[k]+u*g[k+1])+v*((1-u)*g[k+stride]+u*g[k+stride+1]);};
 struct FineAxis{int i;float f;};std::vector<FineAxis> ax(jf?w:0),ay(jf?h:0);
 auto axis=[](int x,int origin,int count){double u=x/32.-origin;int i=std::max(0,std::min(count-2,int(std::floor(u))));return FineAxis{i,float(std::max(0.,std::min(1.,u-i)))};};
 if(jf){for(int x=0;x<w;++x)ax[x]=axis(l+x,f[2],f[0]);for(int y=0;y<h;++y)ay[y]=axis(t+y,f[3],f[1]);}
 auto band=[&](int begin,int end){for(int k=begin,x=begin%w,y=begin/w;k<end;++k){double xx=l+x,yy=t+y;float dx=0,dy=0,cf=1;
 if(jf){const auto& a=ax[x];const auto& b=ay[y];dx=blend(fx,f[0],a.i,b.i,a.f,b.f);dy=blend(fy,f[0],a.i,b.i,a.f,b.f);cf=blend(fc,f[0],a.i,b.i,a.f,b.f);conf[k]=static_cast<jbyte>(int(std::floor(cf*255.f+.5f)));}if(++x==w){x=0;++y;}
 double px=(xx+dx+.5)/sx-.5,py=(yy+dy+.5)/sy-.5,mx=(m[4]-1)*.5,my=(m[5]-1)*.5;float ox=0,oy=0;
 if(jc){double ix=std::max(0.,std::min(m[4]-1,px)),iy=std::max(0.,std::min(m[5]-1,py));int i=std::min(c[0]-2,int(ix/c[2])),j=std::min(c[1]-2,int(iy/c[2]));float u=float((ix-i*c[2])/c[2]),v=float((iy-j*c[2])/c[2]);ox=blend(cx,c[0],i,j,u,v);oy=blend(cy,c[0],i,j,u,v);}
 double p=px-mx+ox,q=py-my+oy;double u=(mx+m[0]+m[2]*p-m[3]*q+.5)*sx-.5-a,v=(my+m[1]+m[3]*p+m[2]*q+.5)*sy-.5-b;out[k]=cubicPixel(raw.data(),rw,rh,u,v);}};
 unsigned workers=n>=160000?std::max(1u,std::min(4u,std::thread::hardware_concurrency())):1u;std::vector<std::thread> pool;try{for(unsigned k=1;k<workers;k++)pool.emplace_back(band,int(int64_t(n)*k/workers),int(int64_t(n)*(k+1)/workers));band(0,n/workers);}catch(...){for(auto& x:pool)if(x.joinable())x.join();return JNI_FALSE;}for(auto& x:pool)x.join();e->SetIntArrayRegion(jo,0,n,out.data());if(jb&&jf)e->SetByteArrayRegion(jb,0,n,conf.data());return e->ExceptionCheck()?JNI_FALSE:JNI_TRUE;
 }catch(...){return JNI_FALSE;}
}

// Port of the fractional pre-tone filter. No change to numerical policy; tile bounded.
extern "C" JNIEXPORT jboolean JNICALL Java_it_nightstack_camera_NativeRegistration_nightFilterTile(JNIEnv* e,jclass,jfloatArray jr,jfloatArray jg,jfloatArray jb,jint w,jint h,jfloatArray js,jint nx,jint ny,jdouble amount,jdouble a,jdouble b0,jdouble weight){
 const int64_t n=int64_t(w)*h;if(w<=0||h<=0||n>2000000||nx!=(w+31)/32||ny!=(h+31)/32||e->GetArrayLength(js)!=nx*ny)return JNI_FALSE;
 jfloatArray arrays[]={jr,jg,jb,js};for(int k=0;k<3;k++)if(e->GetArrayLength(arrays[k])!=n)return JNI_FALSE;
 std::vector<float> vy,vu,vv;try{vy.resize(n);vu.resize(n);vv.resize(n);}catch(...){return JNI_FALSE;}
 jfloat* p[4]={};for(int k=0;k<4;k++){p[k]=e->GetFloatArrayElements(arrays[k],nullptr);if(!p[k]){for(int j=0;j<k;j++)e->ReleaseFloatArrayElements(arrays[j],p[j],JNI_ABORT);return JNI_FALSE;}}
 const float *sig=p[3];float *r=p[0],*g=p[1],*b=p[2],*y=vy.data(),*u=vu.data(),*v=vv.data();
 int i0=0;
#if defined(__aarch64__)
 for(;i0+3<n;i0+=4){auto rr=vld1q_f32(r+i0),gg=vld1q_f32(g+i0),bb=vld1q_f32(b+i0);auto z=vmulq_n_f32(vaddq_f32(vaddq_f32(vmulq_n_f32(rr,77.f),vmulq_n_f32(gg,150.f)),vmulq_n_f32(bb,29.f)),1.f/256.f);vst1q_f32(y+i0,z);vst1q_f32(u+i0,vsubq_f32(rr,z));vst1q_f32(v+i0,vsubq_f32(bb,z));}
#endif
 for(;i0<n;i0++){float z=(77*r[i0]+150*g[i0]+29*b[i0])/256;y[i0]=z;u[i0]=r[i0]-z;v[i0]=b[i0]-z;}

 auto clamp=[](double v,double lo,double hi){return std::max(lo,std::min(hi,v));};
 auto band=[&](int from,int to){for(int j=from;j<to;j++)for(int x=0;x<w;x++){
  const int i=j*w+x;const double z=y[i];double sx=clamp((x+.5)/32.-.5,0,nx-1),sy0=clamp((j+.5)/32.-.5,0,ny-1);int ix=int(sx),iy=int(sy0),ix1=std::min(nx-1,ix+1),iy1=std::min(ny-1,iy+1);float fx=float(sx-ix),fy=float(sy0-iy);
  double s=(1-fy)*((1-fx)*sig[iy*nx+ix]+fx*sig[iy*nx+ix1])+fy*((1-fx)*sig[iy1*nx+ix]+fx*sig[iy1*nx+ix1]);
  const double prior=std::sqrt(std::max(0.,a*z+b0)/std::max(1.,weight));s=std::max(s,std::min(s+1.5,prior*.65));double sy=0,ss=0,sw=0,cr=0,cb=0,cw=0;const double den=std::max(2.,2.5*s),den2=std::max(3.,3+z*.06);
  for(int dy=-1;dy<=1;dy++)for(int dx=-1;dx<=1;dx++){int q=std::clamp(j+dy,0,h-1)*w+std::clamp(x+dx,0,w-1);double d=(y[q]-z)/den,k=1/(1+d*d);sy+=k*y[q];ss+=k*y[q]*y[q];sw+=k;}
  double avg=sy/sw,var=std::max(0.,ss/sw-avg*avg),retain=var/(var+s*s+1);r[i]=float(z+(avg-z)*amount*.65*(1-retain));
  for(int dy=-8;dy<=8;dy+=4)for(int dx=-8;dx<=8;dx+=4){int q=std::clamp(j+dy,0,h-1)*w+std::clamp(x+dx,0,w-1);double d=(y[q]-z)/den2,k=1/((1+d*d)*(1+(dx*dx+dy*dy)/64.));cr+=k*u[q];cb+=k*v[q];cw+=k;}
  double cm=std::min(.96,amount*1.5)*(1-.4*clamp(z/90,0,1));g[i]=float(u[i]+cm*(cr/cw-u[i]));b[i]=float(v[i]+cm*(cb/cw-v[i]));
 }};
 if(n>=160000&&std::thread::hardware_concurrency()>1){try{std::thread worker(band,0,h/2);band(h/2,h);worker.join();}catch(...){band(0,h);}}else band(0,h);
 for(int k=0;k<4;k++)e->ReleaseFloatArrayElements(arrays[k],p[k],k<3?0:JNI_ABORT);return JNI_TRUE;
}

// One call per tile/frame, reuse Java scratch. Exact scalar arithmetic (no fast-math).
extern "C" JNIEXPORT jboolean JNICALL Java_it_nightstack_camera_NativeRegistration_yuvAccumulate(JNIEnv* e,jclass,jintArray jr,jintArray jp,jbyteArray jc,jint w,jint h,jdouble rel,jdoubleArray jt,jfloatArray jsu,jfloatArray jsv,jfloatArray jys,jfloatArray jyw,jfloatArray jsq,jfloatArray jus,jfloatArray jvs,jfloatArray jcw,jfloatArray jtmp){
    const int64_t n64=int64_t(w)*h;if(w<2||h<2||(w&1)||(h&1)||n64>2000000)return JNI_FALSE;int n=int(n64),cw=w/2,ch=h/2,nc=cw*ch,nx=(cw+15)/16,ng=nx*((ch+15)/16);
    if(!jr||!jp||!jt||e->GetArrayLength(jr)!=n||e->GetArrayLength(jp)!=n||e->GetArrayLength(jt)!=n||(jc&&e->GetArrayLength(jc)!=n))return JNI_FALSE;
    jfloatArray a[]={jsu,jsv,jys,jyw,jsq,jus,jvs,jcw,jtmp};int sizes[]={ng,ng,n,n,n,nc,nc,nc,n};for(int i=0;i<9;i++)if((i!=4||a[i])&&(!a[i]||e->GetArrayLength(a[i])!=sizes[i]))return JNI_FALSE;
    jint* ref=e->GetIntArrayElements(jr,nullptr);jint* p=ref?e->GetIntArrayElements(jp,nullptr):nullptr;jdouble* th=p?e->GetDoubleArrayElements(jt,nullptr):nullptr;jbyte* conf=th&&jc?e->GetByteArrayElements(jc,nullptr):nullptr;jfloat* f[9]={};bool ok=ref&&p&&th&&(!jc||conf);
    if(ok)for(int i=0;i<9;i++){if(!a[i])continue;f[i]=e->GetFloatArrayElements(a[i],nullptr);if(!f[i]){ok=false;break;}}
    if(ok){float *su=f[0],*sv=f[1],*ys=f[2],*yw=f[3],*sq=f[4],*us=f[5],*vs=f[6],*cweight=f[7],*weights=f[8];
        auto gate=[](double d,double t){if(d>=3*t)return 0.;double z=d/(3*t),a=1-z*z;return a*a;};auto y=[&](int i){return (ref[i]>>16)&255;};
        // Clear invalid samples in bulk, including ARM NEON.
#if defined(__aarch64__)
        int k0=0;for(;k0+3<n;k0+=4)vst1q_f32(weights+k0,vdupq_n_f32(0));for(;k0<n;k0++)weights[k0]=0;
#else
        std::fill(weights,weights+n,0.f);
#endif
        rowsParallel(w,h,[&](int start,int end){for(int j=start;j<end;j++)for(int i=0;i<w;i++){int k=j*w+i;if(p[k]<0)continue;int l=j*w+std::max(0,i-1),r=j*w+std::min(w-1,i+1),t=std::max(0,j-1)*w+i,b=std::min(h-1,j+1)*w+i;int z=(p[k]>>16)&255;double d=z-y(k);int a=std::abs(y(l)-y(r))<=std::abs(y(t)-y(b))?l:t,c=a==l?r:b;double sum=d;int count=1;if(p[a]>=0){sum+=((p[a]>>16)&255)-y(a);count++;}if(p[c]>=0){sum+=((p[c]>>16)&255)-y(c);count++;}double threshold=th[k],quality=(conf?uint8_t(conf[k])/255.:1.)*rel;double weight=quality*gate(std::abs(d),threshold*1.6)*gate(std::abs(sum/count),threshold);if(yw[k]>=2)weight*=gate(double(std::abs(float(z)-ys[k]/yw[k])),threshold*1.8);weights[k]=float(weight);ys[k]=float(ys[k]+weight*z);yw[k]=float(yw[k]+weight);if(sq)sq[k]=float(sq[k]+weight*weight);}});
        rowsParallel(w,ch,[&](int start,int end){for(int j=start;j<end;j++)for(int i=0;i<cw;i++){int k=j*cw+i,q=2*j*w+2*i,g=j/16*nx+i/16;double ws=0,uu=0,vv=0;for(int dy=0;dy<2;dy++)for(int dx=0;dx<2;dx++){int m=q+dy*w+dx;if(p[m]<0)continue;double a=weights[m];int u=(p[m]>>8)&255,v=p[m]&255;a*=gate(double(std::abs(float(u)-us[k]/cweight[k])),double(3.f+2.f*su[g]))*gate(double(std::abs(float(v)-vs[k]/cweight[k])),double(3.f+2.f*sv[g]));ws+=a;uu+=a*u;vv+=a*v;}us[k]=float(us[k]+uu*.25);vs[k]=float(vs[k]+vv*.25);cweight[k]=float(cweight[k]+ws*.25);}});
    }
    for(int i=0;i<9;i++)if(f[i])e->ReleaseFloatArrayElements(a[i],f[i],ok&&i>=2?0:JNI_ABORT);if(conf)e->ReleaseByteArrayElements(jc,conf,JNI_ABORT);if(th)e->ReleaseDoubleArrayElements(jt,th,JNI_ABORT);if(p)e->ReleaseIntArrayElements(jp,p,JNI_ABORT);if(ref)e->ReleaseIntArrayElements(jr,ref,JNI_ABORT);return ok?JNI_TRUE:JNI_FALSE;
}

// Exact prealigned HDR running mean. JNI copies are tile bounded; prepare all
// data before modifying arrays, so an unavailable backend leaves Java intact.
extern "C" JNIEXPORT jint JNICALL Java_it_nightstack_camera_NativeRegistration_hdrAccumulate(JNIEnv* e,jclass,jint w,jint h,jintArray jref,jintArray jframe,jshortArray jr,jshortArray jg,jshortArray jb,jbyteArray jn,jbyteArray jc,jfloatArray jdir,jintArray jlut,jintArray jrad,jintArray jmatch,jintArray jlight,jintArray jdark,jdouble ev){
 int64_t size=int64_t(w)*h; if(w<1||h<1||size>2000000)return -1;int n=int(size),nx=(w+15)/16,ny=(h+15)/16;
 if(!jref||!jframe||!jr||!jg||!jb||!jn||!jdir||!jlut||!jrad||!jmatch||!jlight||!jdark)return -1;
 if(e->GetArrayLength(jref)!=n||e->GetArrayLength(jframe)!=n||e->GetArrayLength(jr)!=n||e->GetArrayLength(jg)!=n||e->GetArrayLength(jb)!=n||e->GetArrayLength(jn)!=n||(jc&&e->GetArrayLength(jc)!=n)||e->GetArrayLength(jdir)!=nx*ny)return -1;
 for(auto a:{jlut,jrad,jmatch,jlight,jdark})if(e->GetArrayLength(a)!=256)return -1;
 try{
  std::vector<jint> ref(n),p(n);std::vector<jshort> r(n),g(n),b(n);std::vector<jbyte> count(n),conf(jc?n:0);std::vector<jfloat> dir(nx*ny);std::vector<uint8_t> res(n);
  jint lut[256],rad[256],match[256],light[256],dark[256];
  e->GetIntArrayRegion(jref,0,n,ref.data());e->GetIntArrayRegion(jframe,0,n,p.data());e->GetShortArrayRegion(jr,0,n,r.data());e->GetShortArrayRegion(jg,0,n,g.data());e->GetShortArrayRegion(jb,0,n,b.data());e->GetByteArrayRegion(jn,0,n,count.data());if(jc)e->GetByteArrayRegion(jc,0,n,conf.data());e->GetFloatArrayRegion(jdir,0,nx*ny,dir.data());e->GetIntArrayRegion(jlut,0,256,lut);e->GetIntArrayRegion(jrad,0,256,rad);e->GetIntArrayRegion(jmatch,0,256,match);e->GetIntArrayRegion(jlight,0,256,light);e->GetIntArrayRegion(jdark,0,256,dark);if(e->ExceptionCheck())return -1;
  auto lum=[](int v){return (77*((v>>16)&255)+150*((v>>8)&255)+29*(v&255))>>8;};auto maxc=[](int v){return std::max((v>>16)&255,std::max((v>>8)&255,v&255));};
  for(int i=0;i<n;++i){int v=p[i],q=ref[i];if(v<0){res[i]=255;continue;}int a=lut[(v>>16)&255],c=lut[(v>>8)&255],d=lut[v&255];int m=std::max(std::abs(((q>>16)&255)-a),std::max(std::abs(((q>>8)&255)-c),std::abs((q&255)-d)));res[i]=uint8_t(std::max(std::abs(lum(q)-((77*a+150*c+29*d)>>8)),(3*m+2)/4));}
  std::vector<int> ix(w),ix1(w);std::vector<float> fx(w);for(int x=0;x<w;++x){float u=std::max(0.f,std::min(float(nx-1),(x+.5f)/16-.5f));ix[x]=int(u);ix1[x]=std::min(nx-1,ix[x]+1);fx[x]=u-ix[x];}
  int added=0;for(int y=0;y<h;++y){float v=std::max(0.f,std::min(float(ny-1),(y+.5f)/16-.5f));int j=int(v),j1=std::min(ny-1,j+1);v-=j;int up=std::max(0,y-1)*w,down=std::min(h-1,y+1)*w;
   for(int x=0;x<w;++x){int i=y*w+x,pix=p[i],q=ref[i];if(pix<0)continue;int k=ix[x],k1=ix1[x];float u=fx[x],d=(1-v)*((1-u)*dir[j*nx+k]+u*dir[j*nx+k1])+v*((1-u)*dir[j1*nx+k]+u*dir[j1*nx+k1]);float horizontal=1-.8f*d,vertical=1+.8f*d;int local=int(std::floor((4*res[i]+horizontal*(res[y*w+std::max(0,x-1)]+res[y*w+std::min(w-1,x+1)])+vertical*(res[up+x]+res[down+x]))/8+.5f));local=std::clamp(local,0,255);
    int quality=(light[maxc(pix)]*dark[lum(pix)]+127)/255,mt=(match[res[i]]*match[local]+127)/255;if(ev>=-.18)quality=(quality*light[maxc(q)]+127)/255;if(ev<=.18)quality=(quality*dark[lum(q)]+127)/255;if(jc)quality=(quality*uint8_t(conf[i])+127)/255;int weight=(15*quality*mt+32512)/65025,old=uint8_t(count[i]);weight=std::min(weight,255-old);if(weight<=0)continue;int total=old+weight;
    r[i]=jshort((uint16_t(r[i])*old+rad[(pix>>16)&255]*weight+total/2)/total);g[i]=jshort((uint16_t(g[i])*old+rad[(pix>>8)&255]*weight+total/2)/total);b[i]=jshort((uint16_t(b[i])*old+rad[pix&255]*weight+total/2)/total);count[i]=jbyte(total);++added;
   }
  }
  e->SetShortArrayRegion(jr,0,n,r.data());e->SetShortArrayRegion(jg,0,n,g.data());e->SetShortArrayRegion(jb,0,n,b.data());e->SetByteArrayRegion(jn,0,n,count.data());return added;
 }catch(...){return -1;}
}

// Coarse bilinear luminance warp used by fine registration, avoiding one
// Java callback and a double-coordinate array lookup for every source pixel.
extern "C" JNIEXPORT jboolean JNICALL Java_it_nightstack_camera_NativeRegistration_coarseLuma(JNIEnv* e,jclass,jbyteArray jp,jint rw,jint rh,jint w,jint h,jint l,jint t,jint a,jint b,jdouble sx,jdouble sy,jdoubleArray jt,jintArray jc,jfloatArray jcx,jfloatArray jcy,jshortArray jo){
 int64_t n64=int64_t(w)*h,rawSize=int64_t(rw)*rh;if(w<=0||h<=0||rw<=0||rh<=0||n64>2000000||rawSize>16000000||!jp||!jt||!jo||e->GetArrayLength(jp)!=rawSize||e->GetArrayLength(jt)!=6||e->GetArrayLength(jo)!=n64||!(sx>0&&sy>0))return JNI_FALSE;
 try{int n=int(n64);std::vector<jbyte> raw(rawSize);std::vector<jshort> out(n);double m[6];int c[3]={};std::vector<float> cx,cy;e->GetByteArrayRegion(jp,0,rawSize,raw.data());e->GetDoubleArrayRegion(jt,0,6,m);
  if(jc){if(e->GetArrayLength(jc)!=3||!jcx||!jcy)return JNI_FALSE;e->GetIntArrayRegion(jc,0,3,c);int count=c[0]*c[1];if(c[0]<2||c[1]<2||c[2]<1||count>100000||e->GetArrayLength(jcx)!=count||e->GetArrayLength(jcy)!=count)return JNI_FALSE;cx.resize(count);cy.resize(count);e->GetFloatArrayRegion(jcx,0,count,cx.data());e->GetFloatArrayRegion(jcy,0,count,cy.data());}if(e->ExceptionCheck())return JNI_FALSE;
  auto blend=[](const std::vector<float>& g,int stride,int i,int j,float u,float v){int k=j*stride+i;return (1-v)*((1-u)*g[k]+u*g[k+1])+v*((1-u)*g[k+stride]+u*g[k+stride+1]);};
  auto band=[&](int begin,int end){for(int y=begin;y<end;y++)for(int x=0;x<w;x++){double px=(l+x+.5)/sx-.5,py=(t+y+.5)/sy-.5,mx=(m[4]-1)*.5,my=(m[5]-1)*.5;float ox=0,oy=0;
   if(jc){double ix=std::max(0.,std::min(m[4]-1,px)),iy=std::max(0.,std::min(m[5]-1,py));int i=std::min(c[0]-2,int(ix/c[2])),j=std::min(c[1]-2,int(iy/c[2]));float u=float((ix-i*c[2])/c[2]),v=float((iy-j*c[2])/c[2]);ox=blend(cx,c[0],i,j,u,v);oy=blend(cy,c[0],i,j,u,v);}
   double p=px-mx+ox,q=py-my+oy,u=(mx+m[0]+m[2]*p-m[3]*q+.5)*sx-.5-a,v=(my+m[1]+m[3]*p+m[2]*q+.5)*sy-.5-b;int i=y*w+x;
   if(u<0||v<0||u>rw-1||v>rh-1){out[i]=-1;continue;}int ix=int(u),iy=int(v),ix1=std::min(rw-1,ix+1),iy1=std::min(rh-1,iy+1);double fx=u-ix,fy=v-iy;out[i]=jshort(std::floor((1-fy)*(uint8_t(raw[iy*rw+ix])*(1-fx)+uint8_t(raw[iy*rw+ix1])*fx)+fy*(uint8_t(raw[iy1*rw+ix])*(1-fx)+uint8_t(raw[iy1*rw+ix1])*fx)+.5));
  }};
  if(n>=160000&&std::thread::hardware_concurrency()>1){std::thread worker(band,h/2,h);band(0,h/2);worker.join();}else band(0,h);
  e->SetShortArrayRegion(jo,0,n,out.data());return e->ExceptionCheck()?JNI_FALSE:JNI_TRUE;
 }catch(...){return JNI_FALSE;}
}
