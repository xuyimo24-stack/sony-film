"""Materialize the edited menu source from a local upstream tree. No camera I/O."""
import argparse
from hashlib import sha256
import json
from pathlib import Path, PurePosixPath
import re
import shutil
import subprocess
import tempfile

HERE = Path(__file__).resolve().parent
MODELS = {"a6400":"A6400", "zve10":"ZV-E10", "a7c2":"A7C2", "a6700":"A6700"}


def manifest(model):
    path = HERE/model
    data = json.loads((path/"files.json").read_text(encoding="utf8"))
    if not re.fullmatch(r"[0-9a-f]{40}", data["commit"]):
        raise ValueError(model+": invalid revision")
    patch = (path/"menu.patch").read_text(encoding="utf8")
    paths = re.findall(r"^diff --git a/(\S+) b/\1$",patch,re.M)
    if not paths or sorted(paths) != sorted(data["files"]):
        raise ValueError(model+": patch path mismatch")
    for name, hashes in data["files"].items():
        parts = PurePosixPath(name).parts
        if (not re.fullmatch(r"[A-Za-z0-9._/-]+",name) or name.startswith("/") or
                any(k in ("",".","..",".git") for k in parts) or
                not name.endswith((".h",".c",".inc",".txt"))):
            raise ValueError("Unexpected source path: "+name)
        for key in ("before","after"):
            if hashes[key] is None and key=="before":
                continue
            if not re.fullmatch(r"[0-9a-f]{64}",hashes[key]):
                raise ValueError("Missing SHA-256 for "+name)
    return data


def verify(root, data, field):
    for name, digests in data["files"].items():
        file = root/name
        if file.is_symlink() or root not in file.resolve().parents:
            raise ValueError("Source path leaves project: "+name)
        actual = sha256(file.read_bytes()).hexdigest() if file.is_file() else None
        if actual != digests[field] or (actual is None and file.exists()):
            raise ValueError("文件版本不符或有本地改动。请核对 "+data["commit"]+" 中的 "+name)


def materialize(model, source, output=None):
    data = manifest(model)
    source = source.resolve(strict=True)
    verify(source,data,"before")
    if output is not None and (output.exists() or output.is_symlink()):
        raise FileExistsError("输出路径必须是新目录。"+str(output))
    with tempfile.TemporaryDirectory() as work:
        tmp = Path(work).resolve()
        # Copy only the pinned menu files. Never write to the upstream checkout.
        for name, hashes in data["files"].items():
            if hashes["before"] is not None:
                (tmp/name).parent.mkdir(exist_ok=True,parents=True)
                (tmp/name).write_bytes((source/name).read_bytes())
        verify(tmp,data,"before")
        patch = HERE/model/"menu.patch"
        for extra in (["--check"], []):
            subprocess.run(["git","apply","--unidiff-zero","--whitespace=nowarn",
                            *extra,patch], cwd=tmp, check=True)
        names = {p.relative_to(tmp).as_posix() for p in tmp.rglob("*") if p.is_file()}
        if names != set(data["files"]):
            raise ValueError("Unexpected output")
        verify(tmp,data,"after")
        if output is not None:
            shutil.copytree(tmp,output)
    print(f"PASS {MODELS[model]}  {data['commit'][:12]}  {len(data['files'])} files")


if __name__=="__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("model",choices=[m for m in MODELS if (HERE/m/"files.json").exists()])
    parser.add_argument("source",type=Path,help="local upstream source directory")
    parser.add_argument("--output",type=Path,help="new directory for the complete changed menu files")
    options=parser.parse_args()
    materialize(options.model,options.source,options.output)
