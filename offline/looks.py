"""Generate the shared sRGB input with the same exporter as the PMCA builds."""
from pathlib import Path
import subprocess
import sys
import tempfile

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools/cn"))
from export_luts import JAVA, SRC, ASSETS, MONO

STEMS = ("01NC", "02CC", "03NN", "04HN", "05LC", "06RP", "07RN", "08BW")
IDS = (153, 132, 154, 359, 362, 366, 367, 368)


def export():
    out = ROOT / "build/looks"
    out.mkdir(exist_ok=True, parents=True)
    with tempfile.TemporaryDirectory() as tmp:
        harness = Path(tmp) / "ExportLooks.java"
        harness.write_text(JAVA, encoding="utf-8")
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, SRC / "FilmLook.java",
                        SRC / "Cube.java", SRC / "LutParams.java", harness], check=True)
        args = []
        for pid, name in zip(IDS, STEMS):
            key = f"{pid}.bin"
            args.extend([ASSETS / "films" / key, out / (name+".cube"), str(key in MONO)])
        subprocess.run(["java", "-cp", tmp, "ExportLooks", *args], check=True)


if __name__ == "__main__":
    export()
