"""Bundle only the translated on-camera source changes and their checks."""
from pathlib import Path
import argparse
import subprocess
import tempfile
from zipfile import ZipFile, ZipInfo

from apply_ui import HERE, MODELS, manifest

ROOT = HERE.parent
DEST = ROOT / "build/menus"
TAG = "menus-v1.0.0"
URL = "https://github.com/xuyimo24-stack/sony-film/blob/"+TAG+"/"
ALLOWED = {".md", ".json", ".patch", ".png", ".py", ".txt"}


def contents(key):
    info = manifest(key)
    root = HERE/key
    guide = (root/"README.md").read_text(encoding="utf-8")
    if info["commit"] not in guide:
        raise ValueError("Unpinned upstream in "+key)
    with tempfile.TemporaryDirectory() as work:
        diff = subprocess.check_output(["git", "apply", "--numstat","--unidiff-zero",
                                        root/"menu.patch"], cwd=work).decode("utf8")
        if set(line.split("\t")[-1] for line in diff.splitlines()) != set(info["files"]):
            raise ValueError("Patch inventory mismatch: "+key)
    paths = [HERE/"apply_ui.py"]
    for path in root.rglob("*"):
        if path.is_dir() or path.name.startswith(".") or "__pycache__" in path.parts:
            continue
        if path.is_symlink() or (path.suffix not in ALLOWED and path.name not in {"LICENSE","NOTICE"}):
            raise ValueError("Review file before publishing: "+str(path))
        paths.append(path)
    if key == "a6700":
        paths.append(ROOT/"LICENSE")
    files = {str(p.relative_to(ROOT)):p.read_bytes() for p in paths}
    for name in files:
        if name.endswith(".md"):
            files[name] = files[name].replace(b"](../../docs/",("]("+URL+"docs/").encode())
    upstream = "https://github.com/"+info["upstream"]+"/tree/"+info["commit"]
    files["README.md"]=(f"# Sony Film · {MODELS[key]} 机内中文菜单\n\n"
        f"[界面改动与验证](incamera/{key}/README.md) · [固定的上游源码]({upstream})\n\n"
        "这是机内插件源码补丁，不能当作固件或 APK 安装。需要 Python 3.9+ 和 Git。"
        "在解压目录运行，第二个位置参数填写固定版本的上游源码目录。输出目录须为新目录。\n\n"
        f"```sh\npython3 incamera/apply_ui.py {key} /path/to/upstream --output edited-{key}\n```\n\n"
        "程序会检查原始文件，生成修改后的菜单源码，核对每份输出的 SHA-256。"
        "不访问相机。尚未在实际机身验证。\n").encode()
    return files


def run(folder, check):
    if not check:
        folder.mkdir(parents=True,exist_ok=True)
    for key, name in MODELS.items():
        path = folder/("Sony-Film-Menu-"+name+".zip")
        files=contents(key)
        if not check:
            with ZipFile(path, "w") as z:
                for n, data in sorted(files.items()):
                    entry = ZipInfo(n)
                    entry.create_system = 3
                    entry.external_attr = 0o100644 << 16
                    z.writestr(entry,data)
        with ZipFile(path) as z:
            assert z.namelist()==sorted(files)
            assert all(z.read(k)==v for k,v in files.items())
        print("PASS", path.name, len(files), "files")


if __name__=="__main__":
    parser=argparse.ArgumentParser()
    parser.add_argument("--check",type=Path)
    args=parser.parse_args()
    run(args.check or DEST, bool(args.check))
