#!/usr/bin/env python3
"""Collect only public system camera files. No root, no device writes."""
import argparse, hashlib, json, pathlib, re, subprocess, tempfile, zipfile, urllib.request
PARTITIONS=('vendor','odm','system','system_ext','product')
ROOTS=tuple('/'+p+'/'+d for p in PARTITIONS for d in ('lib','lib64','etc','bin/hw','firmware','cameradata'))
NAMES=re.compile(r'camera|cameradata|camalgo|mtkcam|exynoscam|sprd.*(?:cam|isp|sensor)|lib(?:cam[._]|cameracustom|camdrv|mfll|msnr|mfnr|3dnr|ynr|isp|sensor|remosaic|supernight|superresolution|multiframeprocessing|localtm|hybridhdr|high_dynamic_range|low_light_hdr|high_res|aebhdr|aiclearzoom|facerestoration|portraitsolution|swldc|same_source_hdr|dtsr)|setfile|ois',re.I)
SAFE=re.compile(r'^/[a-zA-Z0-9_./+@=-]+$')
SUFFIX={'.so','.xml','.conf','.cfg','.json','.txt','.bin','.dat','.ini','.rc','.pb','.fw'}
A32='https://raw.githubusercontent.com/Yenping0001/vendor_samsung_a32x/master/'
A32_FILES=['bin/hw/vendor.samsung.hardware.camera.provider@4.0-service_64']+['lib64/'+x+'.so' for x in ('libcamalgo.mfnr','libcamalgo.3dnr','libcamalgo.nr','libcamalgo.warp','libcamalgo.lmv','libcamalgo.gyro','libmtkcam_mfb','libmfllcore','libmsnr','libmtkcam_featurepolicy','libmtkcam_metadata','libmtkcam_pipelinemodel_isp','libmtkcam_pipelinemodel_capture','libcam.isptuning','libcamera.customaf','libcamera.customae','libcamera.customawb','libcam.hal3a.v3.dng','libremosaic_wrapper','libremosaiclib','libmtkcam_devicesessionpolicy','libmtkcam.featurepipe.capture','libmtkcam_pipelinemodel_zsl')]
def eligible(p):
    if not SAFE.fullmatch(p) or '..' in p.split('/') or not any(p.startswith(r+'/') for r in ROOTS): return False
    q=pathlib.PurePosixPath(p)
    if not NAMES.search(str(q)): return False
    return q.suffix.lower() in SUFFIX or '/bin/hw/' in p

def adb(*args):
    return subprocess.run(['adb',*args],capture_output=True,encoding='utf-8',errors='replace',timeout=120)

def collect(mode,out):
    if out.exists(): raise SystemExit('Output already exists; choose a different name.')
    report={'source':mode,'files':[],'errors':[]}
    if mode=='adb':
        d=adb('devices'); devices=[x for x in d.stdout.splitlines()[1:] if x.endswith('\tdevice')]
        if len(devices)!=1: raise SystemExit('Connect exactly one authorized device; run adb devices.')
        for k in ('ro.product.model','ro.product.device','ro.build.fingerprint','ro.vendor.build.fingerprint'):
            report[k]=adb('shell','getprop',k).stdout.strip()
        paths=set()
        for root in ROOTS:
            r=adb('shell','find',root,'-type','f')
            if r.returncode: report['errors'].append({'root':root,'reason':'find incomplete or unavailable'})
            paths.update(p for p in r.stdout.splitlines() if eligible(p))
    else: paths={'/vendor/'+p for p in A32_FILES}
    with tempfile.TemporaryDirectory() as t,zipfile.ZipFile(out,'x',zipfile.ZIP_DEFLATED) as z:
        f=pathlib.Path(t)/'blob'
        for p in sorted(paths):
            try:
                if f.exists(): f.unlink()
                if mode=='adb':
                    r=adb('pull',p,str(f))
                    if r.returncode: raise RuntimeError('adb pull failed')
                else:
                    with urllib.request.urlopen(A32+p.removeprefix('/vendor/'),timeout=30) as r:
                        data=r.read(128*1024*1024+1)
                    if len(data)>128*1024*1024: raise ValueError('file too large')
                    f.write_bytes(data)
                data=f.read_bytes()
                if (p.endswith('.so') or '/bin/hw/' in p) and not data.startswith(b'\x7fELF'): raise ValueError('not ELF (possibly LFS pointer)')
                z.write(f,p.lstrip('/')); report['files'].append({'path':p,'bytes':len(data),'sha256':hashlib.sha256(data).hexdigest()}); print('OK',p,flush=True)
            except Exception as e:
                report['errors'].append({'path':p,'reason':str(e)}); print('SKIP',p,flush=True)
        z.writestr('manifest.json',json.dumps(report,indent=2,ensure_ascii=False))
    print(len(report['files']),'files;',len(report['errors']),'errors;',out)
    return bool(report['files'])
if __name__=='__main__':
    p=argparse.ArgumentParser(description=__doc__); p.add_argument('mode',choices=['adb','a32-public']); p.add_argument('output',type=pathlib.Path); a=p.parse_args(); raise SystemExit(0 if collect(a.mode,a.output) else 1)
