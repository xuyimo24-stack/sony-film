#!/usr/bin/env python3
"""Pack the built-in camera curves, or restore missing assets without overwriting edits."""
import argparse
import hashlib
import stat
import tempfile
import zipfile
from pathlib import Path

APP = Path(__file__).resolve().parents[2] / "app"
ASSETS = APP / "assets"
FILMS = ASSETS / "films"
ARCHIVE = APP / "films.zip"
NAMES = tuple(f"{i:02d}.bin" for i in range(376))
SIZE = 4 * (1 + 1024 + 9)  # format version, gamma table, 3 x 3 matrix


def validate(name, data):
    if len(data) != SIZE or data[:4] != b"\0\0\0\1":
        raise ValueError(f"Invalid camera profile: {name}")
    return data


def read_bundle(path):
    with zipfile.ZipFile(path) as source:
        members = source.infolist()
        if [m.filename for m in members] != list(NAMES):
            raise ValueError("Missing, out-of-order, duplicate or unknown filename in films.zip")
        for member in members:
            if member.file_size != SIZE or not stat.S_ISREG(member.external_attr >> 16):
                raise ValueError(f"Invalid ZIP member: {member.filename}")
        return {name: validate(name, source.read(name)) for name in NAMES}


def pack():
    # Write fixed timestamps and permissions and check every file before replacing the bundle.
    with tempfile.TemporaryDirectory(dir=APP) as tmp:
        archive = Path(tmp) / ARCHIVE.name
        with zipfile.ZipFile(archive, "w") as out:
            for name in NAMES:
                info = zipfile.ZipInfo(name, (1980, 1, 1, 0, 0, 0))
                info.create_system = 3
                info.external_attr = (stat.S_IFREG | 0o644) << 16
                data = validate(name, (FILMS / name).read_bytes())
                out.writestr(info, data, compress_type=zipfile.ZIP_DEFLATED, compresslevel=9)
        compare(read_bundle(archive), restore=False)
        archive.replace(ARCHIVE)


def compare(profiles, restore):
    # Only write expected basenames. Never extract paths supplied by a ZIP archive.
    missing = []
    for name, data in profiles.items():
        target = FILMS / name
        if not target.exists() and restore:
            missing.append(target)
        elif not target.is_file() or target.read_bytes() != data:
            raise ValueError(f"Missing or modified: {target}. Back up edits or run pack explicitly.")
    if missing:
        FILMS.mkdir(exist_ok=True)
        for target in missing:
            with target.open("xb") as out:
                out.write(profiles[target.name])


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("action", choices=("pack", "unpack", "check"))
    action = parser.parse_args().action
    index = (ASSETS / "films.txt").read_text(encoding="utf-8").splitlines()
    if sorted(row.split("|", 1)[0] for row in index) != sorted(NAMES):
        raise ValueError("Expected one entry per built-in film in assets/films.txt")
    if ASSETS.is_symlink() or FILMS.is_symlink() or ARCHIVE.is_symlink():
        raise ValueError("Refusing linked asset directories or archives")
    if FILMS.exists():
        for item in FILMS.iterdir():
            if item.is_symlink() or (item.name not in NAMES and item.name != ".DS_Store"):
                raise ValueError(f"Unexpected file in assets/films: {item.name}")
    if action == "pack":
        pack()
    else:
        compare(read_bundle(ARCHIVE), restore=(action == "unpack"))
    digest = hashlib.sha256(ARCHIVE.read_bytes()).hexdigest()
    print(f"{action}: {len(NAMES)} film profiles verified. films.zip SHA-256 {digest}")


if __name__ == "__main__":
    try:
        main()
    except (OSError, ValueError, zipfile.BadZipFile) as exc:
        raise SystemExit(str(exc))
