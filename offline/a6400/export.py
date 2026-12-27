"""Use the standalone upstream colour converter as an external program. No USB or camera."""
import hashlib
import struct
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "offline"))
from looks import STEMS

# PCIEARIA/A6400-Extra-Menu 6835c63d9646cdb7591386d3add49339ab8f648a
# v5-tab7/tools/cube2a6400.py (PolyForm Noncommercial 1.0.0, not vendored).
DIGEST = "829601c701df2337ea1c6787b7e6bf8cdda3692214404beac49c4c38e1588a56"
LABELS = ("NC经典负片", "CC经典正片", "NN怀旧负片", "哈苏自然色", "徕卡经典", "理光正片", "理光负片", "高反差黑白")


def verify(folder):
    seen = set()
    for stem, label in zip(STEMS, LABELS):
        data = (folder / (stem+".bin")).read_bytes()
        magic, version, mode, name, digest, reserved = struct.unpack("<4sHH16sII", data[:32])
        assert len(data) == 1888 and magic == b"FLUT" and version == 1
        assert mode in {0, 1} and reserved == 0 and name.endswith(b"\0")
        assert name.rstrip(b"\0").decode("utf-8") == label
        # FLUT v1 layout uses FNV-1a over the payload only.
        value = 2166136261
        for byte in data[32:]:
            value = ((value ^ byte) * 16777619) % (2**32)
        assert value == digest and value not in seen
        seen.add(value)
    print(f"PASS A6400 • {len(seen)} FLUT v1 files with Chinese labels")


if __name__ == "__main__":
    folder = ROOT/"build/adapters/a6400/A6400/LUT"
    if len(sys.argv) == 2:
        program = Path(sys.argv[1]).resolve()
        if hashlib.sha256(program.read_bytes()).hexdigest() != DIGEST:
            raise SystemExit("Expected the pinned upstream cube2a6400.py. See docs/compat-a6400.md")
        folder.mkdir(exist_ok=True, parents=True)
        for stem, label in zip(STEMS, LABELS):
            subprocess.run([sys.executable, "-I", program, ROOT/"build/looks"/(stem+".cube"),
                            folder/(stem+".bin"), "--name", label], check=True)
    verify(folder)
