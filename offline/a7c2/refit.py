"""Developer-only numerical refit against QAQLeonard/a7c2-tools v3.0.0 (MIT).

Use a local copy of the pinned source. Only the numerical files listed in
v3.0.0.sha256 are loaded. No USB, camera utility, or firmware input is needed.
"""
import argparse
from base64 import b64decode
from hashlib import sha256
import json
import os
from pathlib import Path
import shutil
import sys
import tempfile

from build import CUBES, HERE, NAMES, STEMS, check, validate


def load_numerical_files(source, scratch):
    for line in (HERE / 'v3.0.0.sha256').read_text(encoding='ascii').splitlines():
        expected, relative = line.split()
        src = source / relative
        dest = scratch / relative
        dest.parent.mkdir(exist_ok=True, parents=True)
        shutil.copyfile(src, dest)
        check(sha256(dest.read_bytes()).hexdigest() == expected, f'wrong v3.0.0 file: {relative}')
    sys.path.insert(0, str(scratch / 'src/looks'))


def fit(tools, cache, output):
    for key in ('OPENBLAS_NUM_THREADS', 'VECLIB_MAXIMUM_THREADS', 'OMP_NUM_THREADS'):
        os.environ[key] = '1'
    with tempfile.TemporaryDirectory() as tmp:
        root = Path(tmp)
        load_numerical_files(tools, root)
        from looktool import compilelook, lookfile, measuredmodel, photobasis, photoformat
        response = measuredmodel.Response(root / 'calibration/a7c2-2.01.virtual.npz')
        baseline = photoformat.PhotoBank.unpack(response.arrays['baseline_bank'].tobytes())
        cache.mkdir(exist_ok=True, parents=True)
        output.mkdir(exist_ok=True, parents=True)
        for stem in STEMS:
            cube = CUBES / (stem + '.cube')
            candidate = cache / (stem + '.a7look')
            if not candidate.exists():
                compilelook.main([str(cube), '--name', NAMES[stem],
                                  '--input-space', 'sony-st-srgb', '--output', str(candidate),
                                  '--passes', '2', '--evaluations', '36'])
            doc = lookfile.read(candidate)
            # Cached numerical fits may predate the localized display names.
            doc['name'] = NAMES[stem]
            # Source CUBE files ship separately. Match every byte before removing
            # the optional embedded copy and keeping its digest instead.
            original = b64decode(doc.pop('source_reference')['cube_base64'], validate=True)
            check(cube.read_bytes() == original, f'stale CUBE in {candidate}')
            metrics = doc['validation']['metrics']
            check(metrics['budget'] == {'passes': 2, 'max_evaluations_per_solve': 36}, stem)
            metrics['source_CUBE_sha256'] = sha256(original).hexdigest()
            doc['attribution'] = f'Sony Film / {cube.name} / QAQLeonard a7c2-tools v3.0.0 (MIT)'
            mae = validate(doc, stem)
            # Reconstruct the same deltas from the fitted integer basis, then
            # read the compact export with the upstream file reader as well.
            photobasis.compile_delta(baseline, doc['native_photo'])
            rendered = root / candidate.name
            rendered.write_text(json.dumps(doc, ensure_ascii=False, allow_nan=False, separators=(',', ':')) + '\n',
                                encoding='utf-8')
            check(lookfile.read(rendered) == doc, f'color profile round trip failed: {stem}')
            shutil.copyfile(rendered, output / candidate.name)
            print(f'{stem} verified, virtual holdout MAE {mae:.2f}/255', flush=True)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('tools', type=Path, help='a7c2-tools v3.0.0 checkout')
    parser.add_argument('--cache', type=Path, default=CUBES.parent / 'a7c2-cache')
    parser.add_argument('--output', type=Path, default=CUBES.parent / 'a7c2-refitted')
    args = parser.parse_args()
    fit(args.tools, args.cache, args.output)
