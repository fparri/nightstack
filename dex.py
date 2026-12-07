"""Read-only standard DEX parser. Offsets in instructions are 16-bit code units."""
import struct, re, hashlib, zlib
from dataclasses import dataclass

def signed(v,n): return (v ^ (1<<(n-1))) - (1<<(n-1))
def uleb(d,o,signed_result=False):
    v=0
    for k in range(5):
        b=d[o];o+=1;v|=(b&127)<<(7*k)
        if b<128:
            if signed_result and b&64: v-=1<<(7*(k+1))
            return v,o
    raise ValueError('invalid LEB128')

# Opcode / format tables based on public AOSP Dalvik bytecode documentation.
OPS={}
def add(start,fmt,names):
    for i,n in enumerate(names.split()): OPS[start+i]=(n,fmt)
add(0,'10x','nop')
for base,n in [(1,'move'),(4,'move-wide'),(7,'move-object')]:
    add(base,'12x',n);add(base+1,'22x',n+'/from16');add(base+2,'32x',n+'/16')
add(10,'11x','move-result move-result-wide move-result-object move-exception');add(14,'10x','return-void');add(15,'11x','return return-wide return-object')
for op,fmt,n in [(18,'11n','const/4'),(19,'21s','const/16'),(20,'31i','const'),(21,'21h','const/high16'),(22,'21s','const-wide/16'),(23,'31i','const-wide/32'),(24,'51l','const-wide'),(25,'21h','const-wide/high16'),(26,'21c','const-string'),(27,'31c','const-string/jumbo'),(28,'21c','const-class'),(31,'21c','check-cast'),(32,'22c','instance-of'),(33,'12x','array-length'),(34,'21c','new-instance'),(35,'22c','new-array'),(36,'35c','filled-new-array'),(37,'3rc','filled-new-array/range'),(38,'31t','fill-array-data'),(39,'11x','throw'),(40,'10t','goto'),(41,'20t','goto/16'),(42,'30t','goto/32'),(43,'31t','packed-switch'),(44,'31t','sparse-switch')]:add(op,fmt,n)
add(29,'11x','monitor-enter monitor-exit');add(45,'23x','cmpl-float cmpg-float cmpl-double cmpg-double cmp-long');add(50,'22t','if-eq if-ne if-lt if-ge if-gt if-le');add(56,'21t','if-eqz if-nez if-ltz if-gez if-gtz if-lez')
for base,fmt,p in [(68,'23x','a'),(82,'22c','i'),(96,'21c','s')]:
    add(base,fmt,' '.join(p+x+y for x in ('get','put') for y in ('','-wide','-object','-boolean','-byte','-char','-short')))
add(110,'35c','invoke-virtual invoke-super invoke-direct invoke-static invoke-interface');add(116,'3rc','invoke-virtual/range invoke-super/range invoke-direct/range invoke-static/range invoke-interface/range')
add(123,'12x','neg-int not-int neg-long not-long neg-float neg-double int-to-long int-to-float int-to-double long-to-int long-to-float long-to-double float-to-int float-to-long float-to-double double-to-int double-to-long double-to-float int-to-byte int-to-char int-to-short')
mathops=' '.join(x+'-'+t for t,seq in [('int','add sub mul div rem and or xor shl shr ushr'),('long','add sub mul div rem and or xor shl shr ushr'),('float','add sub mul div rem'),('double','add sub mul div rem')] for x in seq.split())
add(144,'23x',mathops);add(176,'12x',' '.join(n+'/2addr' for n in mathops.split()));add(208,'22s','add-int/lit16 rsub-int mul-int/lit16 div-int/lit16 rem-int/lit16 and-int/lit16 or-int/lit16 xor-int/lit16');add(216,'22b','add-int/lit8 rsub-int/lit8 mul-int/lit8 div-int/lit8 rem-int/lit8 and-int/lit8 or-int/lit8 xor-int/lit8 shl-int/lit8 shr-int/lit8 ushr-int/lit8');add(250,'45cc','invoke-polymorphic');add(251,'4rcc','invoke-polymorphic/range');add(252,'35c','invoke-custom');add(253,'3rc','invoke-custom/range');add(254,'21c','const-method-handle const-method-type')
@dataclass
class Ins:
    pc:int; op:int; name:str; size:int; regs:tuple=(); ref:str=''; kind:str=''; literal:int|None=None; target:int|None=None; raw:tuple=()
    def text(self):
        return self.name+' '+', '.join([*(f'v{r}' for r in self.regs),*([repr(self.ref) if self.kind=='string' else self.ref] if self.kind else []),*([str(self.literal)] if self.literal is not None else []),*([f'L{self.target:04x}'] if self.target is not None else [])])

def decode(v,i,strings,types,fields,methods,protos):
    x=v[i];op=x&255;A=x>>8;a=A&15;b=A>>4
    if op==0 and x:
        n=v[i+1]
        if x==0x100:k=4+2*n;name='packed-switch-payload'
        elif x==0x200:k=2+4*n;name='sparse-switch-payload'
        elif x==0x300:k=4+(n*(v[i+2]+(v[i+3]<<16))+1)//2;name='fill-array-data-payload'
        else:raise ValueError(f'unknown payload {x:x}')
        if i+k>len(v):raise ValueError('truncated payload')
        return Ins(i,op,name,k,raw=tuple(v[i:i+k]))
    name,fmt=OPS[op];k=int(fmt[0]);w=v[i:i+k]
    if len(w)!=k:raise ValueError('truncated instruction')
    r=();lit=None;target=None;ref='';kind=''
    if fmt in ('12x','22c','22s','22t'):r=(a,b)
    elif fmt=='11n':r=(a,);lit=signed(b,4)
    elif fmt in ('11x','21c','21s','21h','21t','31c','31i','31t','51l'):r=(A,)
    elif fmt=='22x':r=(A,w[1])
    elif fmt=='32x':r=(w[1],w[2])
    elif fmt=='23x':r=(A,w[1]&255,w[1]>>8)
    elif fmt=='22b':r=(A,w[1]&255);lit=signed(w[1]>>8,8)
    elif fmt in ('35c','45cc'):
        if b>5:raise ValueError('bad invoke count')
        r=tuple([(w[2]>>j)&15 for j in (0,4,8,12)]+[a])[:b]
    elif fmt in ('3rc','4rcc'):r=tuple(range(w[2],w[2]+A))
    if fmt in ('21s','22s'):lit=signed(w[1],16)
    if fmt=='21h':lit=signed(w[1],16)<<(48 if op==25 else 16)
    if fmt=='31i':lit=signed(w[1]|w[2]<<16,32)
    if fmt=='51l':lit=signed(sum(w[j]<<(16*(j-1)) for j in range(1,5)),64)
    if fmt=='10t':target=i+signed(A,8)
    if fmt in ('20t','21t','22t'):target=i+signed(w[1],16)
    if fmt in ('30t','31t'):target=i+signed(w[1]|w[2]<<16,32)
    if fmt in ('21c','22c','31c','35c','3rc','45cc','4rcc'):
        j=w[1] if fmt!='31c' else w[1]|w[2]<<16
        if op in (26,27):kind='string';ref=strings[j]
        elif op in (28,31,32,34,35,36,37):kind='type';ref=types[j]
        elif 82<=op<=109:kind='field';ref=fields[j]
        elif 110<=op<=120 or op in (250,251):kind='call';ref=methods[j]
        elif op==255:kind='proto';ref=protos[j]
        elif op==254:kind='handle';ref=f'handle@{j}'
        else:kind='callsite';ref=f'callsite@{j}'
        if fmt in ('45cc','4rcc'):ref+=' '+protos[w[3]]
    return Ins(i,op,name,k,r,ref,kind,lit,target,tuple(w))

class Dex:
    def __init__(self,d):
        self.d=d;u=self.u;h=self.h
        if d[:4]!=b'dex\n' or d[4:7] not in (b'035',b'037',b'038',b'039',b'040'):raise ValueError('unsupported DEX version')
        if u(32)!=len(d) or u(36)!=112 or u(40)!=0x12345678:raise ValueError('invalid DEX header')
        if d[12:32]!=hashlib.sha1(d[32:]).digest() or u(8)!=zlib.adler32(d[12:]):raise ValueError('DEX checksum mismatch')
        self.strings=[]
        for i in range(u(56)):
            o=u(u(60)+4*i);_,o=uleb(d,o);s=d[o:d.index(0,o)].replace(b'\xc0\x80',b'\0');self.strings.append(s.decode('utf-8','surrogatepass').encode('utf-16','surrogatepass').decode('utf-16','replace'))
        self.types=[self.strings[u(u(68)+4*i)] for i in range(u(64))]
        self.protos=[]
        for i in range(u(72)):
            o=u(76)+12*i;a=u(o+8);self.protos.append('('+(''.join(self.types[h(a+4+2*j)] for j in range(u(a))) if a else '')+')'+self.types[u(o+4)])
        self.fields=[];self.methods=[]
        for i in range(u(80)):
            o=u(84)+8*i;self.fields.append(self.types[h(o)]+'->'+self.strings[u(o+4)]+':'+self.types[h(o+2)])
        for i in range(u(88)):
            o=u(92)+8*i;self.methods.append(self.types[h(o)]+'->'+self.strings[u(o+4)]+self.protos[h(o+2)])
        self.classes=[];self.code={}
        for i in range(u(96)):
            o=u(100)+32*i;self.classes.append(self.types[u(o)]);a=u(o+24)
            if not a:continue
            counts=[]
            for _ in range(4):v,a=uleb(d,a);counts.append(v)
            for _ in range(sum(counts[:2])*2):_,a=uleb(d,a)
            for n in counts[2:]:
                j=0
                for _ in range(n):
                    v,a=uleb(d,a);j+=v;flags,a=uleb(d,a);code,a=uleb(d,a)
                    if code:self.code[j]=(code,flags)
    def u(self,o):return struct.unpack_from('<I',self.d,o)[0]
    def h(self,o):return struct.unpack_from('<H',self.d,o)[0]
    def instructions(self,j):
        a=self.code[j][0];n=self.u(a+12);v=struct.unpack_from(f'<{n}H',self.d,a+16);i=0
        while i<n:
            ins=decode(v,i,self.strings,self.types,self.fields,self.methods,self.protos);yield ins;i+=ins.size
    def catches(self,j):
        d=self.d;a=self.code[j][0];n=self.u(a+12);count=self.h(a+6)
        if not count:return []
        t=a+16+2*n+(2 if n%2 else 0);base=t+8*count;num,p=uleb(d,base);handlers={}
        for _ in range(num):
            off=p-base;k,p=uleb(d,p,True);ls=[]
            for _ in range(abs(k)):
                ty,p=uleb(d,p);dest,p=uleb(d,p);ls.append((self.types[ty],dest))
            if k<=0:dest,p=uleb(d,p);ls.append(('*',dest))
            handlers[off]=ls
        return [(self.u(t+i*8),self.u(t+i*8)+self.h(t+i*8+4),handlers[self.h(t+i*8+6)]) for i in range(count)]

def cfg(rows,catches=()):
    by={i.pc:i for i in rows};execs={i.pc:i for i in rows if not i.name.endswith('-payload')};edges=[];leaders={0}
    for pc,i in execs.items():
        nxt=pc+i.size;out=[]
        if i.name.startswith('goto'):out=[(i.target,'goto')]
        elif i.name.startswith('if-'):out=[(i.target,'true'),(nxt,'false')]
        elif i.op in (43,44):
            p=by[i.target].raw;n=p[1]
            if i.op==43:keys=[signed(p[2]|p[3]<<16,32)+k for k in range(n)];start=4
            else:keys=[signed(p[2+2*k]|p[3+2*k]<<16,32) for k in range(n)];start=2+2*n
            out=[(pc+signed(p[start+2*k]|p[start+2*k+1]<<16,32),str(keys[k])) for k in range(n)]+[(nxt,'default')]
        elif i.name.startswith('return') or i.name=='throw':pass
        else:
            if nxt in execs:edges.append((pc,nxt,'next'))
            continue
        for dest,label in out:
            if dest not in execs:raise ValueError(f'invalid branch {pc:x}->{dest:x}')
            leaders.add(dest);edges.append((pc,dest,label))
        if nxt in execs:leaders.add(nxt)
    for lo,hi,hs in catches:
        if lo in execs:leaders.add(lo)
        if hi in execs:leaders.add(hi)
        for typ,dest in hs:
            if dest not in execs:raise ValueError('invalid handler')
            leaders.add(dest)
    blocks={};owner={};head=None;prev=None
    for pc,i in execs.items():
        if head is None or pc in leaders or (prev is not None and prev.pc+prev.size!=pc):head=pc;blocks[head]=[]
        blocks[head].append(i);owner[pc]=head;prev=i
    be={(owner[a],owner[b],label) for a,b,label in edges if owner[a]!=owner[b] or label!='next'}
    for lo,hi,hs in catches:
        for head,rr in blocks.items():
            if any(lo<=r.pc<hi for r in rr):
                for typ,dest in hs:be.add((head,owner[dest],'catch '+typ))
    return blocks,sorted(be)
