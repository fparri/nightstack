package it.nightstack.camera;

import android.opengl.EGL14;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLSurface;
import android.opengl.GLES30;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.concurrent.CancellationException;

/** Optional tiled GLES 3 development. No external dependencies; caller retains CPU fallback.
 * The input array is never changed unless all tiles and the driver self-test succeed. */
final class GpuDevelop {
    private static final int TILE=384, HALO=3, SIDE=TILE+2*HALO;
    private static final String VERT="#version 300 es\nvoid main(){vec2 p=vec2(float((gl_VertexID<<1)&2),float(gl_VertexID&2));gl_Position=vec4(p*2.0-1.0,0,1);}";
    private static final String FRAG="""
        #version 300 es
        precision highp float;
        uniform sampler2D source;
        uniform int noiseStrength;
        uniform int sharpStrength;
        out vec4 color;
        float lum(vec3 p){return dot(p,vec3(.30078125,.5859375,.11328125));}
        vec3 at(ivec2 p){return texelFetch(source,clamp(p,ivec2(0),textureSize(source,0)-1),0).rgb;}
        vec3 den(ivec2 p){vec3 c=at(p);if(noiseStrength==0)return c;float l=lum(c),s=0.0,sl=0.0,sc=0.0;vec3 chroma=vec3(0);float local=0.0;
          for(int y=-1;y<=1;y++)for(int x=-1;x<=1;x++){float d=lum(at(p+ivec2(x,y)))-l;local+=abs(d);}
          float threshold=clamp(local/9.0*2.0,.044,.16);
          for(int y=-2;y<=2;y++)for(int x=-2;x<=2;x++){vec3 q=at(p+ivec2(x,y));float ql=lum(q);float spatial=1.0/float(1+x*x+y*y);float d=abs(ql-l);float k=spatial*max(0.0,1.0-d/(threshold+.004));float kc=spatial*max(0.0,1.0-d/(threshold*1.7+.02));s+=k;sl+=k*ql;sc+=kc;chroma+=kc*(q-ql);}
          float mixValue=min(1.0,float(noiseStrength)/65.0);return clamp(mix(c,vec3(sl/s)+chroma/sc,mixValue),0.0,1.0);}
        void main(){ivec2 p=ivec2(gl_FragCoord.xy);vec3 c=den(p);float l=lum(c);if(sharpStrength>0){float blur=(4.0*l+2.0*(lum(den(p+ivec2(-1,0)))+lum(den(p+ivec2(1,0)))+lum(den(p+ivec2(0,-1)))+lum(den(p+ivec2(0,1))))+lum(den(p+ivec2(-1,-1)))+lum(den(p+ivec2(1,-1)))+lum(den(p+ivec2(-1,1)))+lum(den(p+ivec2(1,1))))/16.0;float hi=l-blur;float d=clamp(sign(hi)*max(0.0,abs(hi)-.009)*float(sharpStrength)/100.0,-.0588,.0588);c+=d;}color=vec4(clamp(c,0.0,1.0),1.0);}
        """;
    static boolean develop(int[] a,int w,int h,int noise,int sharp,Runnable check){
        if(noise==0&&sharp==0)return false;
        // A second output array makes the fallback transactional; avoid allocation pressure.
        Runtime rt=Runtime.getRuntime();if(rt.maxMemory()-(rt.totalMemory()-rt.freeMemory())<4L*a.length+24L*1024*1024)return false;
        EGLDisplay display=EGL14.EGL_NO_DISPLAY;EGLContext context=EGL14.EGL_NO_CONTEXT;EGLSurface surface=EGL14.EGL_NO_SURFACE;
        int program=0,vs=0,fs=0;int[] texture={0};
        try{
            display=EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);int[] ver=new int[2];require(display!=EGL14.EGL_NO_DISPLAY&&EGL14.eglInitialize(display,ver,0,ver,1),"EGL init");
            EGLConfig[] configs=new EGLConfig[1];int[] count=new int[1];int[] attrs={EGL14.EGL_SURFACE_TYPE,EGL14.EGL_PBUFFER_BIT,EGL14.EGL_RENDERABLE_TYPE,0x40,EGL14.EGL_RED_SIZE,8,EGL14.EGL_GREEN_SIZE,8,EGL14.EGL_BLUE_SIZE,8,EGL14.EGL_ALPHA_SIZE,8,EGL14.EGL_NONE};
            require(EGL14.eglChooseConfig(display,attrs,0,configs,0,1,count,0)&&count[0]>0,"EGL config");
            context=EGL14.eglCreateContext(display,configs[0],EGL14.EGL_NO_CONTEXT,new int[]{EGL14.EGL_CONTEXT_CLIENT_VERSION,3,EGL14.EGL_NONE},0);require(context!=EGL14.EGL_NO_CONTEXT,"GLES3 context");
            surface=EGL14.eglCreatePbufferSurface(display,configs[0],new int[]{EGL14.EGL_WIDTH,SIDE,EGL14.EGL_HEIGHT,SIDE,EGL14.EGL_NONE},0);require(surface!=EGL14.EGL_NO_SURFACE&&EGL14.eglMakeCurrent(display,surface,surface,context),"EGL surface");
            vs=shader(GLES30.GL_VERTEX_SHADER,VERT);fs=shader(GLES30.GL_FRAGMENT_SHADER,FRAG);program=GLES30.glCreateProgram();GLES30.glAttachShader(program,vs);GLES30.glAttachShader(program,fs);GLES30.glLinkProgram(program);int[] ok=new int[1];GLES30.glGetProgramiv(program,GLES30.GL_LINK_STATUS,ok,0);require(ok[0]==1,GLES30.glGetProgramInfoLog(program));GLES30.glUseProgram(program);
            GLES30.glGenTextures(1,texture,0);GLES30.glActiveTexture(GLES30.GL_TEXTURE0);GLES30.glBindTexture(GLES30.GL_TEXTURE_2D,texture[0]);GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D,GLES30.GL_TEXTURE_MIN_FILTER,GLES30.GL_NEAREST);GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D,GLES30.GL_TEXTURE_MAG_FILTER,GLES30.GL_NEAREST);GLES30.glUniform1i(GLES30.glGetUniformLocation(program,"source"),0);GLES30.glUniform1i(GLES30.glGetUniformLocation(program,"noiseStrength"),noise);GLES30.glUniform1i(GLES30.glGetUniformLocation(program,"sharpStrength"),sharp);GLES30.glDisable(GLES30.GL_DITHER);
            ByteBuffer in=ByteBuffer.allocateDirect(SIDE*SIDE*4).order(ByteOrder.nativeOrder()),out=ByteBuffer.allocateDirect(TILE*TILE*4).order(ByteOrder.nativeOrder());
            // Driver smoke test: a uniform image must remain unchanged, including channel order.
            for(int i=0;i<SIDE*SIDE;i++)in.put((byte)53).put((byte)127).put((byte)209).put((byte)255);in.flip();render(in,out,SIDE,SIDE,1,1);require(Math.abs((out.get(0)&255)-53)<=2&&Math.abs((out.get(1)&255)-127)<=2&&Math.abs((out.get(2)&255)-209)<=2,"GLES self-test");
            int[] result=new int[a.length];for(int y=0;y<h;y+=TILE)for(int x=0;x<w;x+=TILE){check.run();int tw=Math.min(TILE,w-x),th=Math.min(TILE,h-y),iw=tw+2*HALO,ih=th+2*HALO;in.clear();for(int j=-HALO;j<th+HALO;j++)for(int i=-HALO;i<tw+HALO;i++){int p=a[Math.max(0,Math.min(h-1,y+j))*w+Math.max(0,Math.min(w-1,x+i))];in.put((byte)(p>>16)).put((byte)(p>>8)).put((byte)p).put((byte)255);}in.flip();render(in,out,iw,ih,tw,th);for(int j=0;j<th;j++)for(int i=0;i<tw;i++){int p=out.get()&255,q=out.get()&255,r=out.get()&255;out.get();result[(y+j)*w+x+i]=0xff000000|p<<16|q<<8|r;}}
            check.run();System.arraycopy(result,0,a,0,a.length);return true;
        }catch(CancellationException e){throw e;}catch(RuntimeException|LinkageError|OutOfMemoryError e){android.util.Log.w("NightStack","GPU development fallback",e);return false;}finally{
            if(display!=EGL14.EGL_NO_DISPLAY){if(context!=EGL14.EGL_NO_CONTEXT&&surface!=EGL14.EGL_NO_SURFACE){if(program!=0)GLES30.glDeleteProgram(program);if(vs!=0)GLES30.glDeleteShader(vs);if(fs!=0)GLES30.glDeleteShader(fs);GLES30.glDeleteTextures(1,texture,0);}EGL14.eglMakeCurrent(display,EGL14.EGL_NO_SURFACE,EGL14.EGL_NO_SURFACE,EGL14.EGL_NO_CONTEXT);if(surface!=EGL14.EGL_NO_SURFACE)EGL14.eglDestroySurface(display,surface);if(context!=EGL14.EGL_NO_CONTEXT)EGL14.eglDestroyContext(display,context);EGL14.eglTerminate(display);EGL14.eglReleaseThread();}
        }
    }
    private static void render(ByteBuffer in,ByteBuffer out,int iw,int ih,int w,int h){GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D,0,GLES30.GL_RGBA8,iw,ih,0,GLES30.GL_RGBA,GLES30.GL_UNSIGNED_BYTE,in);GLES30.glViewport(0,0,iw,ih);GLES30.glDrawArrays(GLES30.GL_TRIANGLES,0,3);out.clear();GLES30.glReadPixels(HALO,HALO,w,h,GLES30.GL_RGBA,GLES30.GL_UNSIGNED_BYTE,out);require(GLES30.glGetError()==GLES30.GL_NO_ERROR,"GLES render");out.position(0);}
    private static int shader(int type,String source){int id=GLES30.glCreateShader(type);GLES30.glShaderSource(id,source);GLES30.glCompileShader(id);int[] ok=new int[1];GLES30.glGetShaderiv(id,GLES30.GL_COMPILE_STATUS,ok,0);if(ok[0]!=1){String log=GLES30.glGetShaderInfoLog(id);GLES30.glDeleteShader(id);throw new IllegalStateException(log);}return id;}
    private static void require(boolean ok,String msg){if(!ok)throw new IllegalStateException(msg);}
}
