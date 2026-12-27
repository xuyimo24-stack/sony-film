#!/usr/bin/env python3
"""Compare Sony API references between two locally built, single-DEX PMCA apps."""
import argparse
from pathlib import Path
import struct
from zipfile import ZipFile

def load(file):
    if file.suffix.lower() == ".dex":
        return file.read_bytes()
    with ZipFile(file) as package:
        dex_files = [name for name in package.namelist() if name.endswith(".dex")]
        if dex_files != ["classes.dex"]:
            raise ValueError(f"Unexpected DEX entries: {dex_files}")
        return package.read("classes.dex")

def api(file):
    d = load(file)
    if d[:8] != b"dex\n035\x00":
        raise ValueError(f"{file} does not use DEX 035")

    def u4(i):
        return struct.unpack_from("<I", d, i)[0]

    def text_data(i):
        while d[i] > 127:
            i += 1
        return d[i+1:d.index(0, i+1)].decode("utf-8", errors="replace")

    strings = [text_data(u4(u4(60) + 4*i)) for i in range(u4(56))]
    types = [strings[u4(u4(68) + 4*i)] for i in range(u4(64))]
    prototypes = []
    for i in range(u4(72)):
        _, ret, params = struct.unpack_from("<III", d, u4(76) + i*12)
        args = [types[struct.unpack_from("<H", d, params+4+j*2)[0]]
                for j in range(u4(params) if params else 0)]
        prototypes.append("(" + "".join(args) + ")" + types[ret])
    classes = {types[u4(u4(100)+32*i)] for i in range(u4(96))}
    forbidden = [c for c in classes if c.startswith(("Lcom/sony/", "Landroid/"))]
    if forbidden:
        raise ValueError(f"Bundled system classes: {forbidden}")
    fields, methods = set(), set()
    for off, items, table in ((80, fields, types), (88, methods, prototypes)):
        for i in range(u4(off)):
            c, kind, name = struct.unpack_from("<HHI", d, u4(off+4) + 8*i)
            if types[c].startswith(("Lcom/sony/", "Landroid/app/DAConnectionManager")):
                items.add((types[c], strings[name], table[kind]))
    print(f"{file}: DEX 035, {len(classes)} classes, {len(fields)} Sony fields, {len(methods)} Sony methods")
    return fields, methods

if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("original", type=Path)
    parser.add_argument("candidate", type=Path)
    args = parser.parse_args()
    reference = api(args.original)
    candidate = api(args.candidate)
    for old, new in zip(reference, candidate):
        for item in sorted(old - new):
            print("Removed reference:", *item)
        for item in sorted(new - old):
            print("Added reference:", *item)
    if candidate != reference:
        raise SystemExit("Review changed Sony API references.")
    print("Sony API references match. No Sony or Android framework class definitions in app.")
