import ctypes as c, os, re, pathlib
os.environ['EGL_PLATFORM']='surfaceless';os.environ['LIBGL_ALWAYS_SOFTWARE']='1'
e=c.CDLL('libEGL.so.1'); P=c.c_void_p; I=c.c_int; U=c.c_uint; C=c.c_char_p
for name,rest,args in [('eglGetDisplay',P,[P]),('eglInitialize',U,[P,c.POINTER(I),c.POINTER(I)]),('eglBindAPI',U,[U]),('eglChooseConfig',U,[P,c.POINTER(I),c.POINTER(P),I,c.POINTER(I)]),('eglCreateContext',P,[P,P,P,c.POINTER(I)]),('eglCreatePbufferSurface',P,[P,P,c.POINTER(I)]),('eglMakeCurrent',U,[P,P,P,P]),('eglGetProcAddress',P,[C])]:
 f=getattr(e,name);f.restype=rest;f.argtypes=args
d=e.eglGetDisplay(None);a=I();b=I(); assert e.eglInitialize(d,c.byref(a),c.byref(b)), 'egl init';assert e.eglBindAPI(0x30A0)
cfg=P();n=I();attrs=(I*5)(0x3033,1,0x3040,0x40,0x3038);assert e.eglChooseConfig(d,attrs,c.byref(cfg),1,c.byref(n)) and n.value
ctx=e.eglCreateContext(d,cfg,None,(I*3)(0x3098,3,0x3038));s=e.eglCreatePbufferSurface(d,cfg,(I*5)(0x3057,1,0x3056,1,0x3038));assert ctx and s and e.eglMakeCurrent(d,s,s,ctx)
def gl(name,rest,*args):
 p=e.eglGetProcAddress(name.encode());assert p,name;return c.CFUNCTYPE(rest,*args)(p)
get=gl('glGetString',C,U); print('GLES version:',get(0x1f02).decode()); print('renderer:',get(0x1f01).decode())
create=gl('glCreateShader',U,U);src=gl('glShaderSource',None,U,I,c.POINTER(C),c.POINTER(I));compile=gl('glCompileShader',None,U);status=gl('glGetShaderiv',None,U,U,c.POINTER(I));log=gl('glGetShaderInfoLog',None,U,I,c.POINTER(I),P)
p=pathlib.Path(__file__).resolve().parents[1]/'app/src/main/java/it/nightstack/camera/GpuTemporal.java';text=p.read_text().split('COMPUTE="""',1)[1].split('""";',1)[0].strip().encode();sh=create(0x91b9);t=C(text);src(sh,1,c.byref(t),None);compile(sh);ok=I();status(sh,0x8b81,c.byref(ok));buf=c.create_string_buffer(16384);log(sh,len(buf),None,buf);print('shader:',ok.value,buf.value.decode());assert ok.value
prog=gl('glCreateProgram',U)();gl('glAttachShader',None,U,U)(prog,sh);gl('glLinkProgram',None,U)(prog);gl('glGetProgramiv',None,U,U,c.POINTER(I))(prog,0x8b82,c.byref(ok));print('link:',ok.value);assert ok.value
# Dispatch the exact shader against a CPU reference on a flat noisy patch.
import math,struct
w,h=40,36;size=w*h;N=size
ref=[0xff35557d]*N; frame=[0x0035557d if i%7 else 0x003a5279 for i in range(N)]
for i in range(0,N,17):frame[i]=0xffffffff
conf=[128 if i%5==0 else 255 for i in range(N)]
lin=[round(4095*(v/255/12.92 if v/255<=.04045 else ((v/255+.055)/1.055)**2.4)) for v in range(256)]
srgb=[round(255*(v/4095*12.92 if v/4095<=.0031308 else 1.055*(v/4095)**(1/2.4)-.055)) for v in range(4096)]
def ramp(v,a,b):
 t=max(0,min(1,(v-a)/(b-a)));return t*t*(3-2*t)
match=[round(255*(1-ramp(v,18-10*.7,95-55*.7))) for v in range(256)]
rr,gg,bb=map(lambda x:lin[x],(53,85,125));state=[(rr|(gg<<16),bb|(15<<16)) for i in range(N)]
noise=[.7]*4;direction=[0.]*9
raw=[struct.pack('<%dI'%(2*N),*(ref+frame)),struct.pack('<%dI'%(2*N),*(v for p in state for v in p)),struct.pack('<%dI'%(N+512+4096),*(conf+lin+match+srgb))+struct.pack('<13f',*(noise+direction))]
use=gl('glUseProgram',None,U);use(prog);gen=gl('glGenBuffers',None,I,c.POINTER(U));ids=(U*3)();gen(3,ids);bind=gl('glBindBuffer',None,U,U);upload=gl('glBufferData',None,U,c.c_ssize_t,P,U);base=gl('glBindBufferBase',None,U,U,U);SSBO=0x90d2
for i,data in enumerate(raw):
 bind(SSBO,ids[i]);buf=c.create_string_buffer(data);upload(SSBO,len(data),buf,0x88e8);base(SSBO,i,ids[i])
loc=gl('glGetUniformLocation',I,U,C);uni=gl('glUniform1i',None,I,I)
for name,val in {'width':w,'height':h,'npx':N,'nnx':2,'nny':2,'dnx':3,'dny':3}.items():uni(loc(prog,name.encode()),val)
gl('glDispatchCompute',None,U,U,U)((w+7)//8,(h+7)//8,1);gl('glMemoryBarrier',None,U)(0x2000|0x0200);bind(SSBO,ids[1]);ptr=gl('glMapBufferRange',P,U,c.c_ssize_t,c.c_ssize_t,U)(SSBO,0,N*8,1);assert ptr
result=struct.unpack('<%dI'%(2*N),c.string_at(ptr,N*8));assert gl('glUnmapBuffer',U,U)(SSBO)
def rgb(p):return [(p>>16)&255,(p>>8)&255,p&255]
def lum(p):r,g,b=rgb(p);return (77*r+150*g+29*b)>>8
def res(i):
 if frame[i]==0xffffffff:return 255
 return max(abs(lum(frame[i])-lum(ref[i])),max(abs(a-b) for a,b in zip(rgb(frame[i]),rgb(ref[i])))*3//4)
expected=[]
for i,p in enumerate(frame):
 y,x=divmod(i,w);v=15;r,g,b=rr,gg,bb
 if p!=0xffffffff:
  cen=res(i);neigh=[res(y*w+max(0,x-1)),res(y*w+min(w-1,x+1)),res(max(0,y-1)*w+x),res(min(h-1,y+1)*w+x)]
  local=math.floor((4*cen+sum(neigh))/8+.5);m=(match[cen]*match[local]+127)//255;weight=(15*conf[i]*m+32512)//65025
  if weight:
   v+=weight;r,g,b=[(a*15+lin[q]*weight+v//2)//v for a,q in zip([rr,gg,bb],rgb(p))]
 expected.extend([r|(g<<16),b|(v<<16)])
assert tuple(expected)==result, sum(a!=b for a,b in zip(expected,result))
print('PASS: shader dispatch equals CPU reference on',N,'pixels; confidence and invalid samples included')
