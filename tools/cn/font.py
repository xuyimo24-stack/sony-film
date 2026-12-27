"""Build a small static TTF for Android 2.3 from Google Fonts ofl/notosanssc (OFL)."""
from pathlib import Path
from fontTools import subset
from fontTools.ttLib import TTFont
from fontTools.varLib.instancer import instantiateVariableFont
import sys
app=Path(__file__).resolve().parents[2]/'app'
texts = [p.read_text(encoding="utf8") for p in (app/"src").rglob("*.java") if p.name in ("FilmSimActivity.java", "FilmNames.java", "FinderLayout.java", "FinderView.java", "SonyPhotoIndex.java", "PlaybackFiles.java", "FocusModes.java")]
texts += [(app/'assets/films.txt').read_text(),(app/'res/values/strings.xml').read_text()]
chars=sorted(set(''.join(texts)) | {chr(k) for k in range(32,127)} | set('…，。！？【】“”‘’（）—、×－·'))
chars=''.join(c for c in chars if ord(c)>=32)
target=app/'assets/FinderSC.ttf'
if len(sys.argv)>1:
    font=TTFont(sys.argv[1])
    opts=subset.Options()
    opts.layout_features=[]
    opts.hinting=False
    opts.drop_tables+=['DSIG','BASE','GPOS','GSUB','GDEF','vhea','vmtx','VORG','STAT']
    cut=subset.Subsetter(options=opts)
    cut.populate(text=chars)
    cut.subset(font)
    instantiateVariableFont(font,{'wght':535},inplace=True)
    for tag in ['STAT','avar','fvar','gvar','HVAR','VVAR','MVAR']:
        if tag in font: del font[tag]
    names=font['name']
    values={1:'Finder SC',2:'Regular',3:'FinderSC:CN1',4:'Finder SC Regular',6:'FinderSC-Regular',16:'Finder SC',17:'Regular'}
    for r in names.names:
        if r.nameID in values:
            r.string=values[r.nameID].encode(r.getEncoding())
    font.save(target)
f=TTFont(target)
assert 'glyf' in f and 'fvar' not in f
missing=[c for c in chars if ord(c) not in f.getBestCmap()]
print('Required characters:',len(chars),'missing:',missing,'font size:',target.stat().st_size)
assert not missing
