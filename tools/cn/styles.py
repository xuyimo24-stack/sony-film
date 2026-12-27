"""Create the original CN.2 and CN.4 looks and a stable quick-access order.

Desktop build step only. No downloads, vendor LUTs or camera firmware. Curves
are authored in output-referred RGB like the app's built-in FilmLook model.
Knot values use an 8-bit design scale; runtime tables use full 10-bit values.
Matrix rows operate on the three channels *after* the shared tone curve.
"""
from pathlib import Path
from struct import pack
from hashlib import sha256
from bisect import bisect_right

ASSETS = Path(__file__).resolve().parents[2] / 'app' / 'assets'
X = (0, 12, 32, 64, 96, 128, 160, 192, 220, 240, 255)
# The rows of each matrix are quantised signed coefficients scaled by 1024.
# Preserve neutral greys for Natural. Portrait opens shadows and reduces cyan;
# landscape uses slightly deeper blue, with separation between yellow and green.
STYLES = [
    ('Hasselblad', 'Natural Colour',
     (2, 13, 33, 66, 100, 134, 166, 197, 223, 240, 252),
     (990,  23, 11,   18, 1002, 4,    -9, 46, 987)),
    ('Hasselblad', 'Medium Format Portrait',
     (9, 19, 40, 77, 113, 147, 177, 204, 225, 238, 247),
     (960, 88, -7,   51, 942, 30,    16, 116, 852)),
    ('Hasselblad', 'Natural Landscape',
     (2, 10, 26, 55, 89, 127, 164, 198, 224, 240, 250),
     (1062, -59, 4,   -35, 1072, -9,   -60, -32, 1135)),
    # Retained warm tones in Classic; deeper reds and blues in Vivid.
    ('Leica', 'Classic',
     (1, 7, 21, 50, 86, 124, 163, 199, 224, 240, 251),
     (1024, -22, 29,    28, 942, 47,   -34, 145, 885)),
    ('Leica', 'Vivid',
     (0, 7, 20, 51, 91, 135, 177, 211, 234, 247, 254),
     (1142, -95, -23,   -47, 1094, -23,    -65, -87, 1176)),
    # Equal rows give true monochrome at full strength. The red-weighted mix
    # lightens faces while darkening the sky, as with a mild orange filter.
    ('Leica', 'Contrasty Monochrome',
     (0, 4, 14, 40, 81, 132, 181, 218, 239, 249, 255),
     (410, 543, 71) * 3),
    # M Street: moderate desaturation, lifted toe, warmer mids, soft shoulder.
    ('Leica', 'M Street',
     (8, 13, 24, 49, 84, 124, 162, 193, 216, 233, 246),
     (904, 151, -1,    87, 881, 50,    53, 184, 741)),
    # Ricoh GR-inspired interpretations. Preserve previous filenames for favourites.
    # A deeper toe and separated reds/greens for positive, a soft warm toe for negative.
    ('Ricoh', 'GR Positive Film',
     (3, 8, 19, 48, 84, 125, 166, 203, 229, 243, 251),
     (1130, -87, -9,    -48, 1043, 27,    -52, 45, 1014)),
    ('Ricoh', 'GR Negative Film',
     (14, 22, 38, 68, 105, 141, 175, 203, 222, 233, 242),
     (905, 174, -19,     76, 875, 68,      14, 214, 750)),
    # Equal matrix rows produce neutral B&W. Midtone slope is steepest here.
    ('Ricoh', 'GR Hi-Contrast B&W',
     (0, 1, 5, 24, 72, 129, 184, 230, 248, 253, 255),
     (275, 653, 96) * 3),
    # Warm straw versus cool jade. Shoulder kept below clipping on neutral highlights.
    ('Ricoh', 'GR Cinema Yellow',
     (6, 10, 21, 48, 85, 126, 165, 198, 220, 234, 243),
     (970, 130, -27,    45, 970, 19,    -73, 207, 809)),
    ('Ricoh', 'GR Cinema Green',
     (6, 12, 25, 53, 87, 122, 159, 193, 219, 234, 244),
     (846, 87, 21,      24, 983, 55,    -51, 167, 918)),
    ('Ricoh', 'GR Bleach Bypass',
     (1, 4, 12, 39, 80, 131, 180, 218, 239, 248, 253),
     (635, 303, 65,     142, 808, 72,    132, 350, 559)),
    ('Ricoh', 'GR Retro',
     (21, 30, 46, 78, 113, 146, 172, 194, 211, 222, 232),
     (818, 262, -6,      73, 878, 53,     57, 260, 634)),
    # Cross-channel rotation. Negative terms shift foliage and cyan without an overlay.
    ('Ricoh', 'GR Cross Processing',
     (6, 10, 22, 48, 88, 137, 180, 212, 231, 242, 250),
     (1080, -198, 128,   79, 1048, -62,  -159, 244, 881)),
    ('Ricoh', 'GR Soft Monotone',
     (17, 26, 43, 77, 110, 142, 171, 196, 217, 231, 242),
     (370, 511, 143) * 3),
    ('Ricoh', 'GR Hard Monotone',
     (1, 5, 15, 41, 76, 118, 161, 201, 230, 246, 254),
     (215, 675, 134) * 3),
]
FIRST = ('X-Trans Classic Neg', 'X-Trans Classic Chrome', 'X-Trans Nostalgic Neg')
MORE_FUJI = ('X-Trans Reala Ace','X-Trans Eterna','X-Trans Acros','X-Trans Astia',
             'X-Trans Velvia','X-Trans Provia','X-Trans Pro Neg Std','X-Trans Pro Neg Hi')

def curve(y):
    """Monotone cubic Hermite interpolation, no overshoot at shadow/highlight knots."""
    assert len(X)==len(y) and all(a<b for a,b in zip(y,y[1:]))
    slopes=[(y[i+1]-y[i])/(X[i+1]-X[i]) for i in range(len(X)-1)]
    deriv=[slopes[0]]+[2*a*b/(a+b) for a,b in zip(slopes,slopes[1:])]+[slopes[-1]]
    samples=[]
    for i in range(1024):
        x=i*255/1023
        j=min(bisect_right(X,x)-1,len(X)-2)
        h=X[j+1]-X[j]
        t=(x-X[j])/h
        v=((2*t+1)*(1-t)**2*y[j] + t*(1-t)**2*h*deriv[j] +
           (3-2*t)*t*t*y[j+1] - t*t*(1-t)*h*deriv[j+1])
        samples.append(round(v*1023/255))
    assert 0<=samples[0]<samples[-1]<=1023
    assert all(0<=b-a<=2 for a,b in zip(samples,samples[1:]))
    return samples

def build():
    index=ASSETS/'films.txt'
    prev=[r.split('|') for r in index.read_text().splitlines() if r]
    old=[r for r in prev if r[2] not in ('Hasselblad','Leica','Ricoh')]
    assert len(old)==359 and len({row[0] for row in old})==359
    byid={(r[2],r[1]):r for r in old}
    quick=[byid['Fujifilm',t] for t in FIRST]
    popular=[byid['Fujifilm',t] for t in MORE_FUJI]
    rest=[r for r in old if r not in quick+popular]
    generated=[]
    for i,(group,title,y,m) in enumerate(STYLES,359):
        filename=str(i)+'.bin'
        assert all(r[0]!=filename for r in old)
        assert len(m)==9 and all(-2048<=v<=2047 for v in m)
        assert all(942<=sum(m[j:j+3])<=1076 for j in (0,3,6))
        table=curve(y)
        blob=pack('>1034i',1,*table,*m)
        assert len(blob)==4136
        (ASSETS/'films'/filename).write_bytes(blob)
        generated.append([filename,title,group,'Black & white' if m[:3]==m[3:6]==m[6:] else 'Colour','-1.0'])
        print(filename,group,title,sha256(blob).hexdigest()[:12])
    ordered=(quick+generated+popular+[r for r in rest if r[2]=='Fujifilm']+
             [r for r in rest if r[2]!='Fujifilm'])
    assert len({(r[1],r[2]) for r in ordered})==len(ordered)==376
    index.write_text(''.join('|'.join(row)+'\n' for row in ordered))
    assert len({sha256((ASSETS/'films'/r[0]).read_bytes()).hexdigest() for r in generated})==17

if __name__=='__main__':
    build()
