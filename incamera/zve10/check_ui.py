"""Check patch replay and label widths against the upstream ZV-E10 font tables."""
import argparse
from pathlib import Path
import re
import sys
import tempfile

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from apply_ui import materialize


def advances(root, size):
    text = (root / f"src/zvp_font_zh{size}.c").read_text(encoding="utf-8")
    metrics = re.findall(r"\.adv_w = (\d+),[^\n]*?U\+([0-9A-Fa-f]+)", text)
    return {chr(int(code, 16)): (int(width) + 8) // 16 for width, code in metrics}


def check(root):
    with tempfile.TemporaryDirectory() as work:
        out = Path(work) / "labels"
        materialize("zve10", root, out)
        source = (out / "src/ui/overlay_lut_drawer.c").read_text(encoding="utf-8")
    rows = re.findall(r'\{"sonyfilm_[0-9a-z]+", "([^"]+)"\}', source)
    block = source.split("static const char *const k_param_icons[ZVP_DRW_FINE_COUNT] = {", 1)[1]
    captions = re.findall('"([^"]+)"', block.split("};", 1)[0])
    hints = re.findall(r'"([^"]*[一-鿿][^"]*)"', source.split("bool hint_visible", 1)[1].split("#endif", 1)[0])
    if len(rows) != 8 or len(captions) != 9 or not hints:
        raise ValueError("Unexpected drawer labels")
    sizes = {
        18: [(76, rows), (52, captions + ["200%", "黑柔", "原生", "柔边", "+9", "-9"]),
             (74, ["索尼胶片"]), (96, ["重新扫描"]), (432, hints),
             (107, ["哈苏/徕卡 >", "胶片库 >"]), (64, ["SD卡", "收藏"]), (73, ["重置本项"])],
        20: [(110, ["哈苏/徕卡"]), (67, ["胶片库"]), (99, ["重置本款", "取消收藏", "收藏滤镜", "关闭滤镜"])],
    }
    count = 0
    for size, tests in sizes.items():
        widths = advances(root, size)
        for available, strings in tests:
            for text in strings:
                width = sum(widths[char] for char in text)
                if width > available:
                    raise ValueError(f"{text} needs {width}px, only {available}px available")
                count += 1
    print(f"PASS {count} Simplified Chinese label and value checks")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path, help="Pinned local ZVE10-Plugin source directory")
    check(parser.parse_args().source)
