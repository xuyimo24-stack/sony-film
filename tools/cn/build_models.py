"""Create and verify per-model builds of this project's universal APK."""
from concurrent.futures import ThreadPoolExecutor
from hashlib import sha256
import os
from pathlib import Path
import re
import shutil
import subprocess as sp
import tempfile
from xml.etree import ElementTree as ET
from zipfile import ZipFile, ZIP_DEFLATED, ZIP_STORED
from test_models import ROOT, model_ids, test

VERSION = ET.parse(ROOT / 'app' / 'AndroidManifest.xml').getroot().attrib[
    '{http://schemas.android.com/apk/res/android}versionName'
]
NAME = 'FilmSim-CN-' + VERSION
BASE = ROOT / 'app' / (NAME + '.apk')
OUT = ROOT / 'build' / ('release-' + VERSION.rsplit('-', 1)[-1].replace('.', ''))
KEYS = Path(os.getenv('FILMSIM_KEYS', Path.home()/'.local/share/filmsim-cn/signing'))
SDK = Path(os.getenv('ANDROID_SDK_ROOT', Path.home()/'Android/Sdk'))
BT = Path(os.getenv('BT', SDK/'build-tools/36.0.0'))
TARGET = 'assets/target-body.txt'

def verify(apk, model):
    sp.run([BT/'zipalign','-c','4',apk],check=True)
    result=sp.check_output([BT/'apksigner','verify','--min-sdk-version','10','--max-sdk-version','10',
                            '--print-certs','--verbose',apk],text=True)
    assert 'Verified using v1 scheme (JAR signing): true' in result and 'Number of signers: 1' in result
    identity=re.search(r'certificate SHA-256 digest: ([a-f0-9]+)',result).group(1)
    with ZipFile(apk) as z:
        assert len(set(z.namelist()))==len(z.namelist())
        assert z.read(TARGET)==(model+'\n').encode()
        assert z.read('classes.dex').startswith(b'dex\n035\0')
        assert len(z.read('assets/films.txt').splitlines())==376
        assert len([p for p in z.namelist() if p.startswith('assets/films/')])==376
        assert z.read('assets/COPYING.txt')==(ROOT/'LICENSE').read_bytes()
        common={p:sha256(z.read(p)).digest() for p in z.namelist() if not p.startswith('META-INF/') and p!=TARGET}
    return identity,common

def variant(model, baseline):
    out=OUT/(NAME+'-'+model+'.apk')
    with tempfile.TemporaryDirectory(dir=OUT) as tmp:
        d=Path(tmp)
        with ZipFile(BASE) as source, ZipFile(d/'model.apk','w') as target:
            for member in source.infolist():
                if member.filename.startswith('META-INF/'):
                    continue
                payload=(model+'\n').encode() if member.filename==TARGET else source.read(member)
                member.extra=b''
                target.writestr(member,payload)
        sp.run([BT/'zipalign','-f','4',d/'model.apk',d/'aligned.apk'],check=True)
        sp.run([BT/'apksigner','sign','--ks',KEYS/'filmsim-cn.p12','--ks-pass','file:'+str(KEYS/'pass'),
                '--v1-signing-enabled','true','--v2-signing-enabled','false','--v3-signing-enabled','false',
                '--v4-signing-enabled','false','--min-sdk-version','10','--out',d/'final.apk',d/'aligned.apk'],check=True)
        if verify(d/'final.apk',model)!=baseline:
            raise ValueError('unexpected signer or payload: '+model)
        (d/'final.apk').replace(out)
    return out

def checks(files):
    return ''.join(sha256(p.read_bytes()).hexdigest()+'  '+p.name+'\n' for p in files)

def main():
    if not __debug__: raise RuntimeError('Run without -O for release validation')
    test()
    OUT.mkdir(exist_ok=True,parents=True)
    baseline=verify(BASE,'AUTO')
    with ThreadPoolExecutor(max_workers=3) as pool:
        files=list(pool.map(lambda name:variant(name,baseline),model_ids()))
    archive=OUT/(NAME+'-25-models.zip')
    with ZipFile(archive,'w') as z:
        for p in files:
            z.write(p,p.name,ZIP_STORED)
        z.writestr('SHA256SUMS.txt',checks(files),ZIP_DEFLATED)
        for doc in ['README.md','使用说明.md','LICENSE','app/assets/NOTICE.txt','docs/models.md','docs/LUT.md','BUILD.md',
                    'preview/README.md','preview/ricoh.png','preview/ricoh-fn.png',
                    'preview/focus.png','preview/playback-copy.png','preview/delete-confirm.png',
                    'preview/compact.png','preview/live-fn.png','preview/styles.png']:
            z.write(ROOT/doc,doc,ZIP_DEFLATED)
    with ZipFile(archive) as z:
        assert z.testzip() is None and all(z.read(p.name)==p.read_bytes() for p in files)
    auto=OUT/BASE.name
    shutil.copyfile(BASE,auto)
    downloads=[auto,archive]+files
    for name in ('FilmSim-CN-10-LUTs.zip','FilmSim-CN-Ricoh-10-LUTs.zip'):
        lut=ROOT/'build/luts'/name
        if not lut.exists(): continue
        shutil.copyfile(lut,OUT/lut.name)
        downloads.append(OUT/lut.name)
    (OUT/'SHA256SUMS.txt').write_text(checks(downloads),encoding='utf-8')
    print('PASS: universal and 25 targeted APKs. v1/API 10, signer, alignment, model, DEX and 376 profiles checked.')
    print('Certificate SHA-256:',baseline[0])
    print('Output:',OUT)

if __name__=='__main__':
    main()
