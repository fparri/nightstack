#!/usr/bin/env python3
"""Read-only APK research: DEX control flow, searchable references, ELF disassembly."""
import argparse, hashlib, json, pathlib, re, sqlite3, subprocess, tempfile, zipfile, shutil
from dex import Dex,cfg

def dexes(path):
    with zipfile.ZipFile(path) as z:
        for name in z.namelist():
            if re.fullmatch(r'classes(?:[0-9]+)?\.dex',name):yield name,Dex(z.read(name))

def sha(path):
    with open(path,'rb') as f:return hashlib.file_digest(f,'sha256').hexdigest()

def build(apk,db):
    if pathlib.Path(db).exists():raise SystemExit('Choose a new DB path (no overwrite).')
    with sqlite3.connect(db) as c:
        c.executescript('CREATE TABLE metadata(key TEXT,value TEXT);CREATE TABLE methods(dex TEXT,id INTEGER,name TEXT,offset INTEGER,insns INTEGER,blocks INTEGER,edges INTEGER,PRIMARY KEY(dex,id));CREATE TABLE refs(dex TEXT,id INTEGER,pc INTEGER,kind TEXT,target TEXT);CREATE TABLE errors(dex TEXT,id INTEGER,reason TEXT);')
        c.execute('INSERT INTO metadata VALUES (?,?)',('sha256',sha(apk)))
        for name,d in dexes(apk):
            count=total=blocks=edges=bad=0;rr=[];mm=[]
            for j,(off,flags) in d.code.items():
                try:
                    rows=list(d.instructions(j));bs,es=cfg(rows,d.catches(j));count+=1;total+=len(rows);blocks+=len(bs);edges+=len(es)
                    mm.append((name,j,d.methods[j],off,len(rows),len(bs),len(es)))
                    rr.extend((name,j,i.pc,i.kind,i.ref) for i in rows if i.kind)
                except Exception as e:
                    bad+=1;c.execute('INSERT INTO errors VALUES (?,?,?)',(name,j,repr(e)))
                if len(rr)>10000:c.executemany('INSERT INTO refs VALUES (?,?,?,?,?)',rr);rr=[]
            c.executemany('INSERT INTO refs VALUES (?,?,?,?,?)',rr);c.executemany('INSERT INTO methods VALUES (?,?,?,?,?,?,?)',mm)
            print(json.dumps(dict(dex=name,classes=len(d.classes),methods=count,instructions=total,blocks=blocks,edges=edges,errors=bad)),flush=True)
        c.executescript('CREATE INDEX refs_target ON refs(target);CREATE INDEX refs_method ON refs(dex,id);CREATE INDEX methods_name ON methods(name);')

def query(db,pattern,kind,limit):
    with sqlite3.connect(db) as c:
        c.create_function('REGEXP',2,lambda p,s:bool(re.search(p,s,re.I)))
        for dex,id,name,pc,k,t in c.execute('SELECT m.dex,m.id,m.name,r.pc,r.kind,r.target FROM refs r JOIN methods m ON m.dex=r.dex AND m.id=r.id WHERE r.target REGEXP ? AND (?="all" OR r.kind=?) LIMIT ?', (pattern,kind,kind,limit)):
            print(f'{dex}:{id} +{pc:04x} {name} [{k}] {t}')

def trace(db,pattern,depth,limit,direction):
    """Bounded graph of symbolic method references, not runtime dispatch."""
    if not 0<=depth<=8 or not 1<=limit<=5000:raise SystemExit('depth 0..8, limit 1..5000')
    with sqlite3.connect(db) as c:
        c.create_function('REGEXP',2,lambda p,s:bool(re.search(p,s,re.I)))
        seeds=[x[0] for x in c.execute('SELECT DISTINCT name FROM methods WHERE name REGEXP ? LIMIT ?',(pattern,limit))]
        visited=set(seeds);front=seeds;links=set()
        for _ in range(depth):
            following=[]
            for name in front:
                sql=('SELECT DISTINCT r.target FROM refs r JOIN methods m ON m.dex=r.dex AND m.id=r.id WHERE m.name=? AND r.kind="call"' if direction=='out' else 'SELECT DISTINCT m.name FROM refs r JOIN methods m ON m.dex=r.dex AND m.id=r.id WHERE r.target=? AND r.kind="call"')
                for (other,) in c.execute(sql,(name,)):
                    if other not in visited:
                        if len(visited)>=limit:continue
                        visited.add(other);following.append(other)
                    links.add((name,other) if direction=='out' else (other,name))
            front=following
            if not front:break
        print(json.dumps(dict(seeds=seeds,nodes=sorted(visited),edges=sorted(links),depth=depth,direction=direction,limit=limit),indent=2))

def render(apk,pattern,out,limit):
    out=pathlib.Path(out);out.mkdir(parents=True,exist_ok=True);n=0
    for name,d in dexes(apk):
        for j,(off,flags) in d.code.items():
            if not re.search(pattern,d.methods[j],re.I):continue
            if n>=limit:return
            rows=list(d.instructions(j));blocks,edges=cfg(rows,d.catches(j));base=out/f'{name}-{j}'
            a=[f'{d.methods[j]} | {name} | code_item=0x{off:x} | registers={d.h(off)} | incoming={d.h(off+2)}', 'Register-level IR, not reconstructed Java.']
            for head,rr in blocks.items():
                a.append(f'\nL{head:04x}:')
                for i in rr:a.append(f'  {i.pc:04x}  {i.text()}')
                a.append('  => '+', '.join(f'{k}:L{b:04x}' for x,b,k in edges if x==head))
            for i in rows:
                if i.name.endswith('-payload'):a.append(f'payload {i.pc:04x}: {i.name} '+ ' '.join(f'{x:04x}' for x in i.raw))
            pathlib.Path(str(base)+'.ir.txt').write_text('\n'.join(a)+'\n',encoding='utf-8')
            dot=['digraph cfg {','node [shape=box,fontname="monospace"];']
            for head,rr in blocks.items():dot.append(f'L{head:04x} [label='+json.dumps(f'L{head:04x}\n'+'\n'.join(f'{i.pc:04x} {i.text()}' for i in rr),ensure_ascii=True)+'];')
            for a,b,k in edges:dot.append(f'L{a:04x} -> L{b:04x} [label={json.dumps(k)}];')
            dot.append('}');pathlib.Path(str(base)+'.dot').write_text('\n'.join(dot),encoding='utf-8');n+=1
            print(f'{name}:{j} {d.methods[j]} blocks={len(blocks)} edges={len(edges)}')

def native(apk,lib,pattern,out):
    exe=shutil.which('llvm-objdump');readelf=shutil.which('readelf');filt=shutil.which('c++filt')
    if not all((exe,readelf,filt)):raise SystemExit('Requires llvm-objdump, readelf and c++filt on PATH.')
    out=pathlib.Path(out);out.mkdir(parents=True,exist_ok=True)
    with zipfile.ZipFile(apk) as z,tempfile.TemporaryDirectory() as tmp:
        matches=[n for n in z.namelist() if n.startswith('lib/') and n.endswith('/'+lib)]
        if len(matches)!=1:raise SystemExit('Expected exactly one matching library; '+str(matches))
        p=pathlib.Path(tmp)/lib;p.write_bytes(z.read(matches[0]));syms=subprocess.check_output([readelf,'-Ws',str(p)],text=True)
        found={}
        for l in syms.splitlines():
            m=re.match(r'\s*\d+:\s+([0-9a-f]+)\s+(\d+)\s+FUNC\s+\S+\s+\S+\s+(\S+)\s+(\S+)',l)
            if m and m[3]!='UND' and int(m[2]):found[m[4]]=(int(m[1],16),int(m[2]))
        names=list(found);dem=subprocess.check_output([filt],input='\n'.join(names)+'\n',text=True).splitlines()
        for mangled,display in zip(names,dem):
            if not re.search(pattern,display,re.I):continue
            addr,size=found[mangled];text=subprocess.check_output([exe,'-d','--demangle',f'--start-address={addr}',f'--stop-address={addr+size}',str(p)],text=True)
            (out/f'{lib}-{addr:x}.asm.txt').write_text(display+'\n'+text.replace(str(p),matches[0]),encoding='utf-8')
            print(f'{addr:#x} {size} {display}')

def main():
    p=argparse.ArgumentParser(description=__doc__);sub=p.add_subparsers(dest='cmd',required=True)
    a=sub.add_parser('index');a.add_argument('apk');a.add_argument('db')
    a=sub.add_parser('query');a.add_argument('db');a.add_argument('pattern');a.add_argument('--kind',default='all');a.add_argument('--limit',type=int,default=100)
    a=sub.add_parser('trace');a.add_argument('db');a.add_argument('pattern');a.add_argument('--depth',type=int,default=2);a.add_argument('--limit',type=int,default=100);a.add_argument('--direction',choices=('in','out'),default='out')
    a=sub.add_parser('flow');a.add_argument('apk');a.add_argument('pattern');a.add_argument('out');a.add_argument('--limit',type=int,default=25)
    a=sub.add_parser('native');a.add_argument('apk');a.add_argument('library');a.add_argument('pattern');a.add_argument('out')
    a=p.parse_args()
    if a.cmd=='index':build(a.apk,a.db)
    elif a.cmd=='query':query(a.db,a.pattern,a.kind,a.limit)
    elif a.cmd=='trace':trace(a.db,a.pattern,a.depth,a.limit,a.direction)
    elif a.cmd=='flow':render(a.apk,a.pattern,a.out,a.limit)
    else:native(a.apk,a.library,a.pattern,a.out)
if __name__=='__main__':main()
