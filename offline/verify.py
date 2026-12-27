"""Run after package.py, or pass the directory of downloaded release files."""
from base64 import b64decode
from hashlib import sha256
import json
from pathlib import Path
import re
import subprocess
import sys
from zipfile import ZipFile
from package import NAMES, HERE, OUT, make
from build import LOOKS
from video import LOOKS as VIDEO_LOOKS

# Compare files inside ZIPs, independently of zlib's compression choices.
def members(path):
    with ZipFile(path) as z:
        assert len(set(z.namelist())) == len(z.namelist()) and z.testzip() is None
        return {p: sha256(z.read(p)).hexdigest() for p in z.namelist()}


def verify(folder):
    subprocess.run(["node", "--check", HERE/"app.js"], check=True)
    source = (folder / "Sony-Film.html").read_text(encoding="utf-8")
    assert "connect-src" not in source and "default-src 'none'" in source
    assert source == (OUT / "Sony-Film.html").read_text(encoding="utf-8")
    data = json.loads(re.search(r'<script type="application/json" id="data">(.*?)</script>', source)[1])
    assert list(data["cameras"]) == list(NAMES) and data["looks"] == LOOKS
    assert len(data["films"]) == 376 and data["films"][0]["id"] == 153
    assert [x["title"][:2] for x in data["films"][:3]] == ["NC", "CC", "NN"]
    assert all(len(b64decode(f["data"], validate=True)) == 4136 for f in data["films"])
    formats = {"a6400":(".bin",8), "zv-e10":(".zplook",1), "a7c2":(".a7look",7), "a6700":(".pblook",8)}
    for key, model in NAMES.items():
        camera = data["cameras"][key]
        assert len(camera["rows"]) == 8 and len(camera["steps"]) == 4
        assert len(camera["fields"]) == (10 if key in {"a7c2", "a6700"} else 5)
        name = f"Sony-Film-{model}.zip"
        assert name == camera["filename"]
        assert b64decode(camera["archive"], validate=True) == (folder/name).read_bytes()
        names = members(folder/name)
        assert names == members(OUT/name)
        ext,count = formats[key]
        assert sum(n.endswith(ext) for n in names) == count
        assert {"使用说明.md", key+".md", "licenses/GPL-3.0.txt"}.issubset(names)
        print("PASS", model, count, ext)
    name = "Sony-Film-Video.zip"
    video = members(folder/name)
    assert members(OUT/name) == video
    assert {n for n in video if n.endswith(".cube")} == {
        "Private/Sony/PRO/LUT/"+stem+".cube" for _,stem in VIDEO_LOOKS}
    print("PASS 8 video LUTs, 32 recipes, 376 looks and embedded packages")


if __name__ == "__main__":
    folder = Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else OUT
    if folder != OUT.resolve():
        make()
    verify(folder)
