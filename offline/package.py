"""Rebuild the four camera archives and the optional, separate S-Log3 video set."""
from pathlib import Path
import subprocess
import sys
import zipfile

import build
from looks import ROOT, STEMS, export
from a6400.export import verify as verify_flut
from video import DEST as MOVIES, LOOKS as VIDEO_LOOKS

HERE = Path(__file__).resolve().parent
OUT = build.OUT
DOCS = ROOT / "docs"
NAMES = {"a6400":"A6400", "zv-e10":"ZV-E10", "a7c2":"A7C2", "a6700":"A6700"}
LICENSES = {"licenses/GPL-3.0.txt": ROOT/"LICENSE"}
for name in ("NOTICE.txt", "LICENSE-Film-Luts.txt", "SPEKTRAFILM_LICENSE.txt"):
    LICENSES["licenses/"+name] = ROOT/"app/assets"/name


def write_archive(model, files, compressed=False):
    dest = OUT / ("Sony-Film-"+model+".zip")
    with zipfile.ZipFile(dest, "w") as z:
        for name, path in sorted({**LICENSES, **files}.items()):
            info = zipfile.ZipInfo(name)
            info.create_system = 3
            info.external_attr = 0o100644 << 16
            info.compress_type = zipfile.ZIP_DEFLATED if compressed else zipfile.ZIP_STORED
            data = path.read_bytes()
            if name.endswith(".md"):
                data = data.replace(b"](../LICENSE)", b"](licenses/GPL-3.0.txt)")
                # Keep source links usable when the user extracts just one archive.
                for ref in ("LUT.md", "a7c2.md", "a6700.md", "video.md", "a6400.md", "zv-e10.md"):
                    if ref not in files:
                        data = data.replace(("]("+ref).encode(),
                            ("](https://github.com/xuyimo24-stack/sony-film/blob/main/docs/"+ref).encode())
            z.writestr(info, data)
    print(dest.name, dest.stat().st_size)


def make():
    OUT.mkdir(parents=True, exist_ok=True)
    export()
    verify_flut(HERE/"a6400/fitted")
    subprocess.run([sys.executable, HERE/"zve10/verify.py"], check=True)
    subprocess.run([sys.executable, HERE/"a7c2/build.py"], check=True)
    subprocess.run(["node", HERE/"a6700/build.cjs"], check=True)
    adapters = ROOT/"build/adapters"
    packs = {
        "a6400": {"A6400/LUT/"+s+".bin": HERE/"a6400/fitted"/(s+".bin") for s in STEMS},
        "zv-e10": {"ZVP/SonyFilm.zplook": HERE/"zve10/SonyFilm.zplook"},
        "a7c2": {s+".a7look": adapters/"a7c2"/(s+".a7look") for s in STEMS[:7]},
        "a6700": {s+".pblook": adapters/"a6700"/(s+".pblook") for s in STEMS},
    }
    packs["a7c2"]["LICENSE-A7C2.txt"] = HERE/"a7c2/LICENSE-A7C2.txt"
    for key, model in NAMES.items():
        files = packs[key]
        files["使用说明.md"] = DOCS / ("compat-"+key.replace("-", "")+".md")
        files[key+".md"] = DOCS / (key+".md")
        write_archive(model, files)
    subprocess.run([sys.executable, HERE/"video.py"], check=True)
    video = {"Private/Sony/PRO/LUT/"+s+".cube": MOVIES/(s+".cube") for _,s in VIDEO_LOOKS}
    video["使用说明.md"] = DOCS/"video.md"
    write_archive("Video", video, compressed=True)
    build.render()


if __name__ == "__main__":
    make()
