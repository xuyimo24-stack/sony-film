"""Check the Sony Film ZPLOOK01 v1 bundle using only the Python standard library."""

import argparse
from pathlib import Path
import struct
import zlib

from build import LOOKS


def check_crc(blob):
    if zlib.crc32(blob[:-4]) != struct.unpack_from("<I", blob, len(blob)-4)[0]:
        raise ValueError("CRC mismatch")


def verify(data):
    if (len(data) != 24 + 2604 * len(LOOKS) + 4 or
            struct.unpack_from("<8sIIII", data) != (b"ZPLOOK01", 1, len(LOOKS), 2604, 0)):
        raise ValueError("Invalid Sony Film bundle header or length")
    check_crc(data)
    for i, (stem, name) in enumerate(LOOKS.items()):
        start = 24 + 2604 * i
        entry = data[start:start+2604]
        check_crc(entry)
        names = [b.rstrip(b"\0").decode("utf-8") for b in struct.unpack_from("<32s64s8s", entry)]
        if names != ["sonyfilm_" + stem.lower(), name, stem[2:]]:
            raise ValueError(f"{stem}: incorrect ID, name or short name")
        if struct.unpack_from("<8BII", entry, 104) != (0, 0, 0, 0, 0, 10, 0, 0, 15, 2):
            raise ValueError(f"{stem}: unexpected adjustments or channels")
        if any(abs(v) > 4096 for v in struct.unpack_from("<18h", entry, 120)):
            raise ValueError(f"{stem}: invalid matrix")
        for off in (156, 172):
            coeffs = struct.unpack_from("<8h", entry, off)
            if any(abs(c) > 255 for c in coeffs) or min(coeffs[4:]) < 0:
                raise ValueError(f"{stem}: invalid colour coefficients")
        if any(word & ~0x007F7F7F for word in struct.unpack_from("<405I", entry, 192)):
            raise ValueError(f"{stem}: invalid LUT")
        for off, exp in ((1812, 2580), (2196, 2589)):
            curve = struct.unpack_from("<96I", entry, off)
            if curve[-1] > 65500 or tuple(sorted(curve)) != curve or sum(1 << x for x in entry[exp:exp+9]) != 96:
                raise ValueError(f"{stem}: invalid tone curve")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("bundle", type=Path, nargs="?", default=Path(__file__).with_name("SonyFilm.zplook"))
    blob = parser.parse_args().bundle.read_bytes()
    verify(blob)
    # The inner CRC must still detect a corrupt entry when the outer CRC is valid.
    broken = bytearray(blob)
    broken[24 + 192] ^= 1
    broken[-4:] = struct.pack("<I", zlib.crc32(broken[:-4]))
    try:
        verify(broken)
    except ValueError:
        pass
    else:
        raise RuntimeError("Corrupted entry passed verification")
    print(f"PASS ZPLOOK01 v1, {len(LOOKS)} looks, {len(blob)} bytes, corrupted entry rejected")
