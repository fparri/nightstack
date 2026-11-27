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
extern "C" JNIEXPORT jint JNICALL Java_it_nightstack_camera_NativeRegistration_version(JNIEnv*,jclass){return 2;}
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
 for(int s=0;s<24;s+=8){int total=0;for(int j=0;j<4;++j){int row=0;for(int i=0;i<4;++i)row+=wx[i]*int((uint32_t(p[ys[j]+xs[i]])>>s)&255);total+=wy[j]*row;}
 int p0=(uint32_t(p[ys[1]+xs[1]])>>s)&255,p1=(uint32_t(p[ys[1]+xs[2]])>>s)&255,p2=(uint32_t(p[ys[2]+xs[1]])>>s)&255,p3=(uint32_t(p[ys[2]+xs[2]])>>s)&255;
 int lo=std::min({p0,p1,p2,p3}),hi=std::max({p0,p1,p2,p3});rgb|=std::max(lo,std::min(hi,(total+32768)>>16))<<s;
 }return rgb;
}
}
extern "C" JNIEXPORT jboolean JNICALL Java_it_nightstack_camera_NativeRegistration_cubic(JNIEnv* env,jclass,jintArray jp,jint w,jint h,jdoubleArray jx,jdoubleArray jy,jintArray jo){
 int n=env->GetArrayLength(jo);if(w<=0||h<=0||int64_t(w)*h!=env->GetArrayLength(jp)||n!=env->GetArrayLength(jx)||n!=env->GetArrayLength(jy)||n>2000000)return JNI_FALSE;
 try{std::vector<jint> raw(size_t(w)*h),out(n);std::vector<jdouble> x(n),y(n);env->GetIntArrayRegion(jp,0,raw.size(),raw.data());env->GetDoubleArrayRegion(jx,0,n,x.data());env->GetDoubleArrayRegion(jy,0,n,y.data());if(env->ExceptionCheck())return JNI_FALSE;
 for(int i=0;i<n;++i)out[i]=cubicPixel(raw.data(),w,h,x[i],y[i]);env->SetIntArrayRegion(jo,0,n,out.data());return env->ExceptionCheck()?JNI_FALSE:JNI_TRUE;}catch(...){return JNI_FALSE;}
}
