#!/usr/bin/env python3
"""Compare static DEX index target presence by regex. Not a runtime call graph."""
import argparse,json,re,sqlite3
from pathlib import Path

def targets(path,pattern):
    regex=re.compile(pattern,re.I)
    with sqlite3.connect(Path(path).resolve().as_uri()+'?mode=ro',uri=True) as db:
        db.create_function('match_pattern',1,lambda s: bool(regex.search(s)))
        return {f'{kind}: {target}':count for kind,target,count in db.execute('SELECT kind,target,count(*) FROM refs WHERE match_pattern(target) GROUP BY kind,target')}

def compare(a,b,pattern):
    old,new=targets(a,pattern),targets(b,pattern)
    return {'onlyA':sorted(old.keys()-new.keys()),'onlyB':sorted(new.keys()-old.keys()),'common':{k:[old[k],new[k]] for k in sorted(old.keys()&new.keys())},'warning':'Symbolic targets only; obfuscation and unused code limit interpretation.'}
if __name__=='__main__':
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('a');p.add_argument('b');p.add_argument('pattern');a=p.parse_args();print(json.dumps(compare(a.a,a.b,a.pattern),indent=2))
