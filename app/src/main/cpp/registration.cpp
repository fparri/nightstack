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
double cost(const int16_t* a,const int16_t* b,int w,int x,int y,double dx,double dy){
    // All queried coordinates are interior (margin R+8, correction <=7).
    int ix=static_cast<int>(std::floor(dx)),iy=static_cast<int>(std::floor(dy));double u=dx-ix,v=dy-iy;double sum=0;int n=0;
    for(int yy=y-R;yy<=y+R;yy+=4){const int16_t* ar=a+yy*w;const int16_t* br=b+(yy+iy)*w+ix;
        for(int xx=x-R;xx<=x+R;xx+=4){int p=br[xx],q=br[xx+1],r=br[xx+w],s=br[xx+w+1];if(std::min(std::min(p,q),std::min(r,s))<0)continue;
            double val=(1-v)*(p+(q-p)*u)+v*(r+(s-r)*u);sum+=std::min(30.,std::abs(ar[xx]-val));++n;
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
            for(double step:{4.,2.,1.,.5,.25}){double cx=bx,cy=by;for(int v=-1;v<=1;++v)for(int u=-1;u<=1;++u){double tx=cx+u*step,ty=cy+v*step;if(std::abs(tx)>7||std::abs(ty)>7)continue;double c=cost(a.data(),b.data(),w,x,y,tx,ty)+.12*std::hypot(tx,ty);if(c<best){best=c;bx=tx;by=ty;}}}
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
 auto band=[&](int begin,int end){for(int k=begin,x=begin%w,y=begin/w;k<end;++k){double xx=l+x,yy=t+y;if(++x==w){x=0;++y;}float dx=0,dy=0,cf=1;
 if(jf){double u=xx/32.-f[2],v=yy/32.-f[3];int i=std::max(0,std::min(f[0]-2,int(std::floor(u)))),j=std::max(0,std::min(f[1]-2,int(std::floor(v))));float p=float(std::max(0.,std::min(1.,u-i))),q=float(std::max(0.,std::min(1.,v-j)));dx=blend(fx,f[0],i,j,p,q);dy=blend(fy,f[0],i,j,p,q);cf=blend(fc,f[0],i,j,p,q);conf[k]=static_cast<jbyte>(int(std::floor(cf*255.f+.5f)));}
 double px=(xx+dx+.5)/sx-.5,py=(yy+dy+.5)/sy-.5,mx=(m[4]-1)*.5,my=(m[5]-1)*.5;float ox=0,oy=0;
 if(jc){double ix=std::max(0.,std::min(m[4]-1,px)),iy=std::max(0.,std::min(m[5]-1,py));int i=std::min(c[0]-2,int(ix/c[2])),j=std::min(c[1]-2,int(iy/c[2]));float u=float((ix-i*c[2])/c[2]),v=float((iy-j*c[2])/c[2]);ox=blend(cx,c[0],i,j,u,v);oy=blend(cy,c[0],i,j,u,v);}
 double p=px-mx+ox,q=py-my+oy;double u=(mx+m[0]+m[2]*p-m[3]*q+.5)*sx-.5-a,v=(my+m[1]+m[3]*p+m[2]*q+.5)*sy-.5-b;out[k]=cubicPixel(raw.data(),rw,rh,u,v);}};
 unsigned workers=n>=160000?std::max(1u,std::min(4u,std::thread::hardware_concurrency())):1u;std::vector<std::thread> pool;try{for(unsigned k=1;k<workers;k++)pool.emplace_back(band,int(int64_t(n)*k/workers),int(int64_t(n)*(k+1)/workers));band(0,n/workers);}catch(...){for(auto& x:pool)if(x.joinable())x.join();return JNI_FALSE;}for(auto& x:pool)x.join();e->SetIntArrayRegion(jo,0,n,out.data());if(jb&&jf)e->SetByteArrayRegion(jb,0,n,conf.data());return e->ExceptionCheck()?JNI_FALSE:JNI_TRUE;
 }catch(...){return JNI_FALSE;}
}
