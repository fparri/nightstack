#!/usr/bin/env python3
"""Compare NightStack report metadata, never infer image quality or device parity."""
import argparse
import hashlib
import json
import math
import statistics
import zipfile
from pathlib import Path

TIMES=('captureAndProcessingSeconds','acquisitionSeconds','processingSeconds','encodeAndSaveSeconds','warmupSeconds','camera2BurstSeconds','yuvPackWriteSeconds','fineAlignmentSeconds','resamplingPassSeconds')
FIELDS=('version','cameraId','requestedMode','mode','sourceWidth','sourceHeight','width','height','requestedFrames','plannedFrames','acceptedFrames','meanFrameWeightUnits','sharp','noise','ispEdgeRequested','ispNoiseRequested','nv21Range','superResolution','srActualScale','thermalStart','thermalEnd','afConfirmedFrames','afUnknownFrames','oisRequested','oisTelemetryEnabled','stopReason','camera2FallbackReason')

def finite(v):
    return isinstance(v,(int,float)) and not isinstance(v,bool) and math.isfinite(v)

def summarize(path):
    with zipfile.ZipFile(path) as z:
        names=z.namelist()
        if names.count('report.json')!=1: raise ValueError(f'{path}: expected one report.json (use main ZIP, not burst part)')
        if z.getinfo('report.json').file_size>16*1024*1024: raise ValueError('report exceeds 16 MiB')
        r=json.loads(z.read('report.json'))
        if not isinstance(r,dict): raise ValueError('report must be object')
        result={k:r.get(k) for k in FIELDS}
        result['file']=Path(path).name
        result['times']={k:r[k] for k in TIMES if finite(r.get(k)) and r[k]>=0}
        frames=r.get('camera2Frames',[])
        if not isinstance(frames,list): frames=[]
        for k in ('iso','exposureNs','edgeMode','noiseMode','oisMode','oisSampleCount'):
            vals=[f[k] for f in frames if isinstance(f,dict) and finite(f.get(k))]
            result[k]={'median':statistics.median(vals),'min':min(vals),'max':max(vals),'count':len(vals)} if vals else None
        result['imageHashes']={}
        for name in ('reference.jpg','04_finale.jpg','04_finale.png'):
            if names.count(name)==1:
                with z.open(name) as f: result['imageHashes'][name]=hashlib.file_digest(f,'sha256').hexdigest()
        return result

def compare(paths):
    rows=[summarize(p) for p in paths]
    keys=('cameraId','mode','sourceWidth','sourceHeight','plannedFrames','sharp','noise','ispEdgeRequested','ispNoiseRequested','nv21Range','superResolution','thermalStart')
    mismatches={k:[r[k] for r in rows] for k in keys if any(r[k]!=rows[0][k] for r in rows[1:])}
    return {'reports':rows,'differentSettings':mismatches,'warning':'Metadata only. Verify same physical device, scene, light, temperature and repeated runs. Timings may overlap; do not sum. SHA equality is not a quality score.'}

def main():
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('zip',nargs='+');p.add_argument('--out',type=Path);a=p.parse_args();s=json.dumps(compare(a.zip),indent=2,ensure_ascii=False,allow_nan=False)+'\n'
    if a.out: a.out.write_text(s,encoding='utf-8')
    else: print(s,end='')
if __name__=='__main__':main()
