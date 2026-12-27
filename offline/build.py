"""Build the standalone HTML directly from the camera catalogue and four guides."""
import base64
import html
import json
import re
import subprocess
import tempfile
import zipfile
from pathlib import Path
from looks import IDS

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent
OUT = ROOT / "build" / "offline"
BODIES = {"a6400": "A6400", "zv-e10": "ZV-E10", "a7c2": "A7C II", "a6700": "A6700"}
LOOKS = list(IDS)
NAMES = """package com.filmsim.cn;
import java.nio.file.*;
public class Labels {
    public static void main(String[] args) throws Exception {
        for (String line: Files.readAllLines(Paths.get(args[0]))) {
            String[] f = line.split("[|]");
            System.out.println(FilmNames.brand(f[2])+"|"+FilmNames.film(f[1]));
        }
    }
}
"""


def b64(data):
    return base64.b64encode(data).decode("ascii")


def catalogue():
    index = ROOT / "app/assets/films.txt"
    rows = [line.split("|") for line in index.read_text(encoding="utf8").splitlines()]
    with tempfile.TemporaryDirectory() as folder:
        (Path(folder) / "Labels.java").write_text(NAMES)
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", ".",
                        ROOT / "app/src/com/filmsim/cn/FilmNames.java", "Labels.java"],
                       cwd=folder, check=True)
        names = subprocess.check_output(["java", "-Dfile.encoding=UTF-8", "com.filmsim.cn.Labels", index],
                                        cwd=folder).decode("utf8").splitlines()
    assert len(rows) == len(names) == 376
    with zipfile.ZipFile(ROOT / "app/films.zip") as z:
        result = []
        for row, label in zip(rows, names):
            key, name, brand = row[:3]
            cn, title = label.split("|")
            raw = z.read(key)
            assert len(raw) == 4136 and raw[:4] == bytes([0, 0, 0, 1])
            result.append(dict(id=int(key[:-4]), title=title, brand=cn, en=brand+" "+name,
                               mono=row[3]=="Black & white", data=b64(raw)))
    assert sorted(x["id"] for x in result) == list(range(376))
    return result


def plain(line):
    return re.sub(r"\[([^]]*)\]\(https?://[^)]+\)", r"\1", line).replace("**", "").strip()


def guide(key):
    text = (ROOT / "docs" / (key + ".md")).read_text(encoding="utf8")
    table = [[plain(s) for s in line.strip().strip("|").split("|")]
             for line in text.splitlines() if line.startswith("|")]
    assert len(table) == 10 and all(len(row) == len(table[0]) for row in table), key
    assert len(table[0]) == (6 if key in ("a6400", "zv-e10") else 11)
    steps = [plain(line[3:]) for line in text.splitlines() if re.match(r"^\d\. ", line)]
    recall = [plain(line[2:]) for line in text.split("## 保存和切换")[-1].splitlines()
              if line.startswith("- ")]
    assert len(steps) == 4 and len(recall) >= 3, key
    setup = plain(text.split("## 第一次设置")[0].split("\n\n")[1]).split("。")[0].split("，在室外")[0].split("，室外日光")[0]
    if key in ("a6400", "zv-e10"):
        setup += "。按 MENU → 拍摄设置1"
    return dict(name=BODIES[key], fields=table[0][1:], rows=table[2:], setup=setup+"。",
                steps=steps, recall=recall)


def render():
    guides = {k: guide(k) for k in BODIES}
    for key, item in guides.items():
        model = "A7C2" if key == "a7c2" else item["name"]
        item["filename"] = "Sony-Film-" + model + ".zip"
        item["archive"] = b64((OUT / item["filename"]).read_bytes())
        assert [r[0] for r in item["rows"]] == [r[0] for r in guides["a6400"]["rows"]]
    content = {"cameras": guides, "looks": LOOKS, "films": catalogue(),
               "sample": "data:image/png;base64,"+b64((ROOT/"preview/coffee.png").read_bytes())}
    src = (HERE / "index.html.in").read_text(encoding="utf8")
    assets = ROOT / "app/assets"
    licenses = [ROOT/"LICENSE", assets/"NOTICE.txt", assets/"SPEKTRAFILM_LICENSE.txt",
                assets/"LICENSE-Film-Luts.txt"]
    data = json.dumps(content, ensure_ascii=False, separators=(",", ":")).replace("<", r"\u003c")
    for name, value in [("STYLE", (HERE / "screen.css").read_text(encoding="utf8")),
                        ("DATA", data), ("ENGINE", (HERE / "engine.js").read_text(encoding="utf8")),
                        ("APP", (HERE / "app.js").read_text(encoding="utf8")),
                        ("LICENSES", html.escape("\n\n".join(p.read_text(encoding="utf8") for p in licenses)))]:
        marker = "<!--" + name + "-->"
        assert src.count(marker) == 1
        src = src.replace(marker, value)
    OUT.mkdir(parents=True, exist_ok=True)
    target = OUT / "Sony-Film.html"
    target.write_bytes(src.encode("utf-8"))
    print(f"{target.name} • {len(content['films'])} profiles • {len(guides)} bodies • {target.stat().st_size} bytes")


if __name__ == "__main__":
    render()
