"""Convert the eight Sony Film sRGB cubes to a ZVE10-Plugin colour bundle."""

import argparse
import csv
import hashlib
import json
import os
from pathlib import Path
import runpy
import struct
import subprocess
import sys
import tempfile
from urllib.request import urlopen
import zlib

ROOT = Path(__file__).resolve().parents[2]
OUTPUT = ROOT / "build/adapters/zve10"
REV = "7214ac9c56267d2d6a95f0b501ff3da73f89c5e0"
FILES = {
    "tools/train_zve10_look.py": "82331078116766bfa0102b901e270330d4d2c08901f97881c4722d6d2229e11c",
    "tools/pack_zplook.py": "a97a16f7488d72b3da3a973ac44fd7db3b7670dc9d2ce1fef19112bab621f29a",
    "docs/zve10_calibrated_response.json": "1c28fc8e056148e22b3de9c50d51f6ffaba9b83bbf7e66ff1d1e9820d12bc043",
}
LOOKS = {
    "01NC": "富士 NC 经典负片",
    "02CC": "富士 CC 经典正片",
    "03NN": "富士 NN 怀旧负片",
    "04HN": "哈苏 自然色彩",
    "05LC": "徕卡 经典",
    "06RP": "理光 GR 正片",
    "07RN": "理光 GR 负片",
    "08BW": "理光 GR 高反差黑白",
}


def prepare(work, local):
    """Use only the two upstream colour tools and the calibration table."""
    for rel, digest in FILES.items():
        if local:
            data = (local / rel).read_bytes()
        else:
            url = f"https://raw.githubusercontent.com/nolan2628/ZVE10-Plugin/{REV}/{rel}"
            with urlopen(url, timeout=45) as response:
                data = response.read()
        data = data.replace(b"\r\n", b"\n")
        if hashlib.sha256(data).hexdigest() != digest:
            raise ValueError(f"请使用上游版本 {REV} 的 {rel}")
        path = work / rel
        path.parent.mkdir(exist_ok=True)
        path.write_bytes(data)


def fit(work, stem, name):
    cube = ROOT / "build/looks" / (stem + ".cube")
    path = work / (stem + ".json")
    # Compare against the source cubes on a separate grid. GR Negative
    # favours the default smoothing, while GR B&W needs stronger local changes.
    options = ["--lut-norm-w", "0.001", "--lut-lap-w", "0.001", "--preserve-gray", "0.25"]
    if stem == "07RN":
        options = []
    if stem == "08BW":
        options = ["--skin-weight", "0", "--lut-norm-w", "0", "--lut-lap-w", "0",
                   "--preserve-gray", "0.25"]
    subprocess.run([sys.executable, work / "tools/train_zve10_look.py", "--cube", cube,
                    "--input-space", "srgb", "--name", name, "--out", path, *options],
                   cwd=work, check=True)
    recipe = json.loads(path.read_text(encoding="utf-8"))
    metrics = recipe["metrics"]
    if not (metrics["monotone_ok"] and metrics["hardware_bounds_ok"]
            and metrics["quantized_mean_delta_e00"] <= 2.5
            and metrics["live_vs_photo_mean_delta_e00"] <= 1.0):
        raise ValueError(f"{stem} 的拟合结果超出预期，请检查输入色彩空间")
    spec = {"id": "sonyfilm_" + stem.lower(), "name": name, "short": stem[2:], "json": str(path)}
    return spec, recipe


def measure(model_api, calib, stem, recipe):
    """Compare quantized photo parameters to the cube at 32³ cell centres."""
    import numpy as np
    import torch

    levels = (np.arange(32, dtype=np.float32) + 0.5) / 32
    src = np.stack(np.meshgrid(levels, levels, levels), axis=-1).reshape(-1, 3)
    cube = ROOT / "build/looks" / (stem + ".cube")
    table, lo, hi, _ = model_api["load_cube_lut"](cube)
    if table.shape != (33, 33, 33, 3) or np.any(lo != 0) or np.any(hi != 1):
        raise ValueError(f"预期 33 点 sRGB LUT，范围 0 至 1：{stem}")
    target = model_api["eval_cube_trilinear"](src, table, lo, hi)
    with torch.no_grad():
        model = model_api["BionzLookForwardModel"](
            calib, max_cross=recipe["metrics"]["effective_max_cross"])
        inputs = torch.from_numpy(model.srgb_to_pre_ec_linear(src))
        model.set_ec_sub1_exps(recipe["ec_gamma"]["sub1_exps"])
        model.ec_y96.copy_(torch.tensor(recipe["ec_gamma"]["sub1_y96"]))
        model.mat_q10.copy_(torch.tensor(recipe["photo"]["mat3x3"]).view(3, 3))
        model.coef8.copy_(torch.tensor(recipe["photo"]["coef8"]))
        model.lut3d_delta.copy_(torch.tensor(recipe["lut3d"]["grid_deltas"]).view(5, 9, 9, 3))
        pred, _ = model(inputs, use_coef8=True, use_lut3d=True)
        m = model_api["compute_delta_e_metrics"](pred, torch.from_numpy(target))
    if not (m["de00_mean"] <= 2.5 and m["de00_p95"] <= 6):
        raise ValueError(f"{stem} 网格模拟偏差过大")
    return [stem, LOOKS[stem], len(src), round(m["de00_mean"], 4), round(m["de00_p95"], 4)]


def verify(bundle, packer, specs):
    data = bundle.read_bytes()
    if (len(data) != 24 + 2604 * len(LOOKS) + 4 or
            struct.unpack_from("<8sIIII", data) != (b"ZPLOOK01", 1, len(LOOKS), 2604, 0) or
            zlib.crc32(data[:-4]) != struct.unpack_from("<I", data, len(data)-4)[0]):
        raise ValueError("ZPLOOK01 整包校验失败")
    for index, spec in enumerate(specs):
        entry = packer["extract_bundle_entry_bytes"](bundle, spec["id"])
        start = 24 + index * 2604
        fields = struct.unpack_from("<32s64s8s", entry)
        names = [field.rstrip(b"\0").decode("utf-8") for field in fields]
        if (entry != data[start:start+2600] or names != [spec[k] for k in ("id", "name", "short")]
                or entry[104:110] != bytes([0, 0, 0, 0, 0, 10])):
            raise ValueError(f"滤镜 {index+1} 数据或名称错误")


def build(work, local):
    prepare(work, local)
    for key in ("OMP_NUM_THREADS", "MKL_NUM_THREADS", "VECLIB_MAXIMUM_THREADS", "OPENBLAS_NUM_THREADS"):
        os.environ[key] = "1"
    model_api = runpy.run_path(str(work / "tools/train_zve10_look.py"))
    packer = runpy.run_path(str(work / "tools/pack_zplook.py"))
    calib = json.loads((work / "docs/zve10_calibrated_response.json").read_text(encoding="utf-8"))
    specs, results = [], []
    for stem, name in LOOKS.items():
        spec, recipe = fit(work, stem, name)
        specs.append(spec)
        results.append(measure(model_api, calib, stem, recipe))
    bundle = work / "SonyFilm.zplook"
    bundle.write_bytes(packer["pack_zplook_bundle"](specs, version=1))
    verify(bundle, packer, specs)
    (OUTPUT / "ZVP").mkdir(parents=True, exist_ok=True)
    (OUTPUT / "ZVP" / bundle.name).write_bytes(bundle.read_bytes())
    with (OUTPUT / "拟合报告.csv").open("w", encoding="utf-8-sig", newline="") as fp:
        writer = csv.writer(fp)
        writer.writerow(["编号", "滤镜", "模拟采样数", "平均 ΔE00", "P95 ΔE00"])
        writer.writerows(results)
    print(f"Verified {len(specs)} looks in {OUTPUT / 'ZVP' / bundle.name}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    source = parser.add_mutually_exclusive_group(required=True)
    source.add_argument("--tools", type=Path, help="Local ZVE10-Plugin root, offline")
    source.add_argument("--fetch", action="store_true", help="Fetch only the three pinned colour files")
    args = parser.parse_args()
    with tempfile.TemporaryDirectory() as tmp:
        build(Path(tmp), args.tools)
