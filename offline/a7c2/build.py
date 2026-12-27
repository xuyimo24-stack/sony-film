"""Package the A7C II v3.0.0 color fits. Standard library, no camera/network."""
from base64 import b64decode
from hashlib import sha256
import json
import math
from pathlib import Path
import shutil
import struct

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
CUBES = ROOT / 'build/looks'
OUTPUT = ROOT / 'build/adapters/a7c2'
NAMES = {
    '01NC': '富士 NC 经典负片',
    '02CC': '富士 CC 经典正片',
    '03NN': '富士 NN 怀旧负片',
    '04HN': '哈苏 自然色彩',
    '05LC': '徕卡 经典',
    '06RP': '理光 GR 正片',
    '07RN': '理光 GR 负片',
}
STEMS = tuple(NAMES)
MODEL = {'model': 'ILCE-7CM2', 'firmware': '2.01'}


def check(condition, message):
    if not condition:
        raise ValueError(message)


def validate(doc, stem):
    """Reject stale fits, malformed relative color corrections and false claims."""
    check(doc['schema'] == 'a7c2-creative-look/1' and doc['target'] == MODEL and
          doc['base'] == 'ST' and doc['name'] == NAMES[stem] and
          1 <= len(doc['name'].encode('utf-8')) <= 63, stem)
    check('source_reference' not in doc and 'raw_profile' not in doc, stem)
    validation = doc['validation']
    metrics = validation['metrics']
    source = CUBES / (stem + '.cube')
    check(metrics['source_CUBE'] == source.name and
          metrics['source_CUBE_sha256'] == sha256(source.read_bytes()).hexdigest(),
          f'{source.name} changed, regenerate the A7C II fit')
    check(metrics['cube_contract']['input_space'] == 'sony-st-srgb' and
          metrics['cube_contract']['output_space'] == 'srgb', stem)
    check(validation['camera_photos_and_preview_verified'] is False and
          metrics['physical_color_accuracy_verified'] is False and
          metrics['camera_io'] is False, stem)
    mae = metrics['virtual_heldout_validation_replica']['RGB_MAE_8bit']
    check(math.isfinite(mae) and 0 <= mae <= 3, f'{stem} needs review: virtual MAE {mae}')

    grid = b64decode(doc['table_base64'], validate=True)
    check(doc['table_format'] == 'native-5x9x9-s7-planar' and
          any(grid) and all(-64 <= x <= 63 for x in struct.unpack('1215b', grid)), stem)
    photo = doc['native_photo']
    basis = photo['runtime_basis']
    check(photo['schema'] == 'a7c2-native-photo-relative/1' and
          basis['schema'] == 'a7c2-photo-q10-endpoint-uniform-matrix/1', stem)

    def check_vector(row, size, limit=1024):
        check(len(row) == size and all(type(x) is int and abs(x) <= limit for x in row), stem)

    check_vector(basis['tone_q10'], 3)
    check(len(basis['matrix_planes']) == len(basis['chroma_planes']) == 3, stem)
    for matrix, chroma in zip(basis['matrix_planes'], basis['chroma_planes']):
        check_vector(matrix, 6)
        check_vector(chroma, 8)
    check(photo['matrix_coefficient_delta'] == [[p] * 16 for p in basis['matrix_planes']] and
          photo['chroma_plane_delta'] == basis['chroma_planes'], stem)
    for mode in ('regular', 'still'):
        curve = photo['curves'][mode]
        x = curve['coordinates']
        check_vector(x, 129, 65535)
        check(x[0] == 0 and x[-1] == 65535 and all(a < b for a, b in zip(x, x[1:])), stem)
        check_vector(curve['ordinate_delta'], 129, 262143)
    return mae


def build():
    sources = [HERE / 'fitted' / (s + '.a7look') for s in STEMS]
    seen = set()
    for src in sources:
        doc = json.loads(src.read_text(encoding='utf-8'))
        mae = validate(doc, src.stem)
        check(doc['table_base64'] not in seen, f'duplicate fit {src.stem}')
        seen.add(doc['table_base64'])
        print(f'{src.name}  virtual holdout MAE {mae:.2f}/255')
    OUTPUT.mkdir(parents=True, exist_ok=True)
    for src in sources + [HERE / 'LICENSE-A7C2.txt', ROOT / 'docs/compat-a7c2.md']:
        shutil.copyfile(src, OUTPUT / src.name)


if __name__ == '__main__':
    build()
