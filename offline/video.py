"""Build and verify 33³ S-Gamut3.Cine/S-Log3 movie LUTs. Python 3 standard library."""

import math
import re
import struct
from pathlib import Path
from tempfile import TemporaryDirectory
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
DEST = ROOT / "build/video/Private/Sony/PRO/LUT"
SIZE = 33
LOOKS = (
    (153, "01NC"), (132, "02CC"), (154, "03NN"), (359, "04HASS"),
    (362, "05LEICA"), (366, "06GRPOS"), (367, "07GRNEG"), (368, "08GRBW"),
)
PROFILE = struct.Struct(">1034i")  # version, 1024 curve entries, 9 coefficients

# inv(Rec.709 -> XYZ) @ (S-Gamut3.Cine -> XYZ), both D65. Primaries and
# S-Log3 decoding: Sony Technical Summary, appendix (linked in docs/video.md).
CINE_TO_709 = (
    (1.626947409729081, -0.540138538869636, -0.086808870859445),
    (-0.178515527114877, 1.417940927464079, -0.239425400349203),
    (-0.044436115009298, -0.195919966172016, 1.240356081181313),
)


def mul(matrix, rgb):
    r, g, b = rgb
    return tuple(a * r + c * g + d * b for a, c, d in matrix)


def linear_slog3(value):
    code = value * 1023.0  # Full-range normalized signal, no legal-range expansion.
    if code < 171.2102946929:
        return (code - 95.0) * 0.01125 / (171.2102946929 - 95.0)
    return 0.19 * 10 ** ((code - 420.0) / 261.5) - 0.01


def srgb(value):
    return 12.92 * value if value <= 0.0031308 else 1.055 * value ** (1 / 2.4) - 0.055


def srgb_to_709(value):
    v = min(1.0, max(0.0, value))
    linear = v / 12.92 if v <= 0.04045 else ((v + 0.055) / 1.055) ** 2.4
    return 4.5 * linear if linear < 0.018 else 1.099 * linear ** 0.45 - 0.099


def scene_to_srgb(scene):
    """One gain for all channels, preserving chromaticity across the shoulder."""
    rgb = mul(CINE_TO_709, scene)
    peak = max(rgb)
    knee = 0.45
    gain = 1.0
    if peak > knee:
        # The two segments match in both value and slope at the knee.
        gain = (knee + (peak - knee) * (1 - knee) / (peak - knee + 1 - knee)) / peak
    return tuple(srgb(max(0.0, channel * gain)) for channel in rgb)


def read_look(bundle, number):
    name = f"{number}.bin"
    if bundle.getinfo(name).file_size != PROFILE.size:
        raise ValueError(f"{name}: invalid profile length")
    data = PROFILE.unpack(bundle.read(name))
    curve = tuple(x / 1023.0 for x in data[1:1025])
    matrix = tuple(tuple(x / 1024.0 for x in data[i:i + 3]) for i in (1025, 1028, 1031))
    if data[0] != 1 or min(curve) < 0 or max(curve) > 1:
        raise ValueError(f"{name}: unsupported profile")

    def interpolate(x):
        pos = x * 1023
        i = min(int(pos), 1022)
        return curve[i] + (curve[i + 1] - curve[i]) * (pos - i)

    def apply(rgb):
        styled = mul(matrix, tuple(interpolate(v) for v in rgb))
        return tuple(srgb_to_709(v) for v in styled)

    return apply


def check_color_math():
    for code, reference, tolerance in (
        (95, 0, 1e-10), (171.2102946929, 0.01125, 1e-10),
        (420, 0.18, 1e-10), (598, 0.9, 0.004),
    ):
        if abs(linear_slog3(code / 1023) - reference) > tolerance:
            raise ValueError(f"S-Log3 reference failed at {code}")
    xyz709 = (
        (0.4123907993, 0.3575843394, 0.1804807884),
        (0.2126390059, 0.7151686788, 0.0721923154),
        (0.0193308187, 0.1191947798, 0.9505321522),
    )
    for rgb, x, y in (
        ((1, 0, 0), 0.766, 0.275), ((0, 1, 0), 0.225, 0.8),
        ((0, 0, 1), 0.089, -0.087), ((1, 1, 1), 0.3127, 0.329),
    ):
        xyz = mul(xyz709, mul(CINE_TO_709, rgb))
        if max(abs(xyz[0] / sum(xyz) - x), abs(xyz[1] / sum(xyz) - y)) > 1e-8:
            raise ValueError(f"S-Gamut3.Cine chromaticity failed at {rgb}")
    ramp = [scene_to_srgb((v, v, v))[0] for v in (0, 0.18, 0.45, 0.9, 2, 8, 32)]
    if not all(a < b < 1 for a, b in zip(ramp, ramp[1:])):
        raise ValueError("Highlight roll-off failed")
    if abs(srgb_to_709(ramp[1]) - 0.4090077289) > 1e-7:
        raise ValueError("18% gray BT.709 level failed")


def verify(path, apply, mono):
    last = (0.0,) * 3
    with path.open(encoding="ascii") as file:
        if file.readline().strip() != f"LUT_3D_SIZE {SIZE}":
            raise ValueError(f"{path.name}: wrong size")
        for index in range(SIZE ** 3):
            values = tuple(map(float, file.readline().split()))
            if len(values) != 3 or not all(0 <= v <= 1 for v in values):
                raise ValueError(f"{path.name}: invalid node {index}")
            r, g, b = index % SIZE, index // SIZE % SIZE, index // (SIZE * SIZE)
            scene = tuple(linear_slog3(i / (SIZE - 1)) for i in (r, g, b))
            expected = apply(scene_to_srgb(scene))
            if not all(math.isclose(v, e, abs_tol=5.1e-9) for v, e in zip(values, expected)):
                raise ValueError(f"{path.name}: unexpected mapping at node {index}")
            if mono and len(set(values)) != 1:
                raise ValueError(f"{path.name}: non-neutral B&W at node {index}")
            if r == g == b:
                if any(a < b0 for a, b0 in zip(values, last)):
                    raise ValueError(f"{path.name}: neutral ramp reversed at {r}")
                last = values
        if file.read().strip() or min(last) < 0.8:
            raise ValueError(f"{path.name}: extra nodes or invalid white point")


def main():
    check_color_math()
    DEST.mkdir(parents=True, exist_ok=True)
    levels = [linear_slog3(i / (SIZE - 1)) for i in range(SIZE)]
    # CUBE files enumerate red fastest. The input grid stays floating point.
    grid = [scene_to_srgb((r, g, b)) for b in levels for g in levels for r in levels]
    with ZipFile(ROOT / "app/films.zip") as bundle, TemporaryDirectory(dir=DEST) as tmp:
        for number, name in LOOKS:
            if not re.fullmatch("[A-Z0-9]{1,8}", name):
                raise ValueError(f"Invalid LUT name {name}")
            path = Path(tmp) / (name + ".cube")
            apply = read_look(bundle, number)
            with path.open("w", encoding="ascii", newline="\n") as file:
                file.write(f"LUT_3D_SIZE {SIZE}\n")
                for rgb in grid:
                    file.write("{:.8f} {:.8f} {:.8f}\n".format(*apply(rgb)))
            verify(path, apply, number == 368)
            print(f"PASS {path.name} ({SIZE ** 3:,} nodes)")
        for _, name in LOOKS:
            path = Path(tmp) / (name + ".cube")
            path.replace(DEST / path.name)
    print(f"{len(LOOKS)} verified LUTs -> {DEST.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
