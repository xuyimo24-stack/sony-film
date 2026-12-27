#!/usr/bin/env python3
"""Build API declarations for javac and D8 only. Never bundle them into an app."""
from pathlib import Path
import hashlib
import os
import shutil
import subprocess
import tempfile
import zipfile

ROOT = Path(__file__).resolve().parent
REF = "f8df3504d8684433a331ee869e64f67cc8be9730"
URL = "https://github.com/ma1co/OpenMemories-Framework.git"
SOURCE = ROOT / "OpenMemories-Framework"
JASMIN_URL = "https://downloads.sourceforge.net/project/jasmin/jasmin/jasmin-2.4/jasmin-2.4.zip"
JASMIN_SHA256 = "eaa10c68cec68206fd102e9ec7113739eccd790108a1b95a6e8c3e93f20e449d"
TOOLS = ROOT / "tools"
ARCHIVE = TOOLS / "jasmin-2.4.zip"
OUT = ROOT / "sony-stubs.jar"

def jdk():
    home = os.getenv("JAVA_HOME")
    if home and (Path(home) / "bin/java").is_file():
        return str(Path(home) / "bin/java")
    return shutil.which("java") or "java"

def build():
    if not SOURCE.exists():
        with tempfile.TemporaryDirectory(dir=ROOT) as tmp:
            checkout = Path(tmp) / SOURCE.name
            checkout.mkdir()
            subprocess.run(["git", "init", "-q"], cwd=checkout, check=True)
            subprocess.run(["git", "fetch", "-q", "--depth=1", URL, REF], cwd=checkout, check=True)
            subprocess.run(["git", "checkout", "-q", "--detach", "FETCH_HEAD"], cwd=checkout, check=True)
            checkout.rename(SOURCE)
    rev = subprocess.check_output(["git","rev-parse","HEAD"],cwd=SOURCE).decode().strip()
    if rev != REF or subprocess.check_output(["git","status","--porcelain","--","LICENSE.txt","stubs/src"],cwd=SOURCE):
        raise SystemExit("OpenMemories stubs must match " + REF)
    TOOLS.mkdir(exist_ok=True)
    if not ARCHIVE.is_file():
        with tempfile.TemporaryDirectory(dir=TOOLS) as tmp:
            archive = Path(tmp) / ARCHIVE.name
            subprocess.run(["curl", "-fsSL", "--retry", "2", "--max-time", "60", JASMIN_URL,
                            "-o", str(archive)], check=True)
            if hashlib.sha256(archive.read_bytes()).hexdigest() != JASMIN_SHA256:
                raise SystemExit("Unexpected Jasmin archive checksum")
            archive.rename(ARCHIVE)
    if hashlib.sha256(ARCHIVE.read_bytes()).hexdigest() != JASMIN_SHA256:
        raise SystemExit("Unexpected Jasmin archive checksum")
    src = SOURCE / "stubs/src/main/jasmin"
    files = sorted(p.relative_to(src).as_posix() for p in src.rglob("*.j"))
    with tempfile.TemporaryDirectory(dir=ROOT) as dirname:
        work = Path(dirname)
        jasmin = work / "jasmin.jar"
        with zipfile.ZipFile(ARCHIVE) as arc:
            jasmin.write_bytes(arc.read("jasmin-2.4/jasmin.jar"))
            (TOOLS/"license-jasmin.txt").write_bytes(arc.read("jasmin-2.4/license-jasmin.txt"))
        classes = work / "classes"
        classes.mkdir()
        subprocess.run([jdk(), "-Djava.io.tmpdir=" + dirname, "-cp", str(jasmin), "jasmin.Main", "-d", str(classes)] + files, cwd=src,check=True)
        expected = {str(Path(p).with_suffix(".class")) for p in files}
        compiled = {p.relative_to(classes).as_posix() for p in classes.rglob("*.class")}
        if len(expected) != 322 or compiled != expected:
            raise SystemExit("Unexpected class set: " + str(sorted(expected ^ compiled)))
        entries = {p:(classes/p).read_bytes() for p in sorted(compiled)}
        if not all(blob.startswith(bytes.fromhex("CAFEBABE")) for blob in entries.values()):
            raise SystemExit("Invalid class")
        entries["META-INF/LICENSE.txt"] = (SOURCE / "LICENSE.txt").read_bytes()
        entries["META-INF/UPSTREAM.txt"] = (URL + "\n" + REF + "\nCompile only.\n").encode()
        with zipfile.ZipFile(work/OUT.name, "w") as jar:
            for name, data in entries.items():
                entry=zipfile.ZipInfo(name)
                entry.external_attr = 0o100644 << 16
                jar.writestr(entry, data, compress_type=zipfile.ZIP_DEFLATED, compresslevel=9)
        (work/OUT.name).replace(OUT)
    print(f"{len(compiled)} API class stubs in {OUT}, sha256 {hashlib.sha256(OUT.read_bytes()).hexdigest()}")

if __name__ == "__main__":
    build()
