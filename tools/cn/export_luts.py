"""Export quick picks or Ricoh-style looks as 33-point desktop .cube files. Requires JDK 17."""
import argparse
from hashlib import sha256
from pathlib import Path
from subprocess import run
from tempfile import TemporaryDirectory
from zipfile import ZIP_DEFLATED, ZipFile, ZipInfo

ROOT = Path(__file__).resolve().parents[2]
SRC = ROOT / "app/src/com/filmsim/cn"
ASSETS = ROOT / "app/assets"
OUTPUT = ROOT / "build/luts"
NAMES = [
    ("153.bin", "01_Fuji_NC_Classic_Neg"),
    ("132.bin", "02_Fuji_CC_Classic_Chrome"),
    ("154.bin", "03_Fuji_NN_Nostalgic_Neg"),
    ("359.bin", "04_Hasselblad_Natural_Colour"),
    ("360.bin", "05_Hasselblad_Medium_Format_Portrait"),
    ("361.bin", "06_Hasselblad_Natural_Landscape"),
    ("362.bin", "07_Leica_Classic"),
    ("363.bin", "08_Leica_Vivid"),
    ("364.bin", "09_Leica_Contrasty_Monochrome"),
    ("365.bin", "10_Leica_M_Street"),
]

RICOH = [
    ("366.bin", "01_Ricoh_GR_Positive_Film"),
    ("367.bin", "02_Ricoh_GR_Negative_Film"),
    ("368.bin", "03_Ricoh_GR_Hi_Contrast_BW"),
    ("369.bin", "04_Ricoh_GR_Cinema_Yellow"),
    ("370.bin", "05_Ricoh_GR_Cinema_Green"),
    ("371.bin", "06_Ricoh_GR_Bleach_Bypass"),
    ("372.bin", "07_Ricoh_GR_Retro"),
    ("373.bin", "08_Ricoh_GR_Cross_Processing"),
    ("374.bin", "09_Ricoh_GR_Soft_Monotone"),
    ("375.bin", "10_Ricoh_GR_Hard_Monotone"),
]
PACKS = {
    "classic": (NAMES, "FilmSim-CN-10-LUTs.zip", "富士、哈苏与徕卡风格"),
    "ricoh": (RICOH, "FilmSim-CN-Ricoh-10-LUTs.zip", "理光 GR 风格"),
}
MONO = {"364.bin", "368.bin", "374.bin", "375.bin"}

# Compile only desktop-compatible application classes. Keep the original
# integer math, rounding and clipping in FilmLook, with no parallel colour model.
JAVA = r"""
import com.filmsim.cn.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;

class ExportLooks {
    static final int SIZE = 33, COUNT = SIZE*SIZE*SIZE, TEST = 16384;
    static int level(int i) { return Math.round(i * 255f / (SIZE-1)); }

    static void export(File input, Path output, boolean mono) throws Exception {
        LutParams params = LutParams.load(input);
        FilmLook look = new FilmLook(params.gamma, params.matrix, 100);
        int[] grid = new int[COUNT];
        for (int b=0; b<SIZE; b++) for (int g=0; g<SIZE; g++) for (int r=0; r<SIZE; r++) {
            grid[(b*SIZE+g)*SIZE+r] = level(r)<<16 | level(g)<<8 | level(b);
        }
        look.apply(grid, 0, COUNT);
        String[] v = new String[256];
        for (int i=0; i<256; i++) v[i] = String.format(Locale.ROOT, "%.8f", i/255.0);
        String name = output.getFileName().toString().replace(".cube", "");
        try (BufferedWriter f = Files.newBufferedWriter(output)) {
            f.write("TITLE \"" + name + "\"\n");
            f.write("# Film Sim CN | sRGB to sRGB | 100% | unofficial style\n");
            f.write("LUT_3D_SIZE " + SIZE + "\nDOMAIN_MIN 0 0 0\nDOMAIN_MAX 1 1 1\n");
            for (int c : grid)
                f.write(v[(c>>16)&255]+" "+v[(c>>8)&255]+" "+v[c&255]+"\n");
        }

        // Read back the actual text through the app's trilinear sampler. Test all
        // grid nodes plus independently chosen 8-bit colours between the nodes.
        Cube table = Cube.load(output.toFile());
        if (table.size != SIZE) throw new IOException("Wrong dimensions");
        int[] rgb = new int[COUNT+TEST];
        float[] x = new float[rgb.length*3], y = new float[x.length];
        Random rand = new Random(2026L);
        for (int i=0; i<rgb.length; i++) {
            if (i>=COUNT) rgb[i] = rand.nextInt(1<<24);
            for (int k=0, n=i; k<3; k++, n/=SIZE) {
                int shift=16-8*k;
                if (i<COUNT) {
                    x[3*i+k] = (n%SIZE)/(float)(SIZE-1);
                    rgb[i] |= level(n%SIZE)<<shift;
                } else x[3*i+k] = ((rgb[i]>>shift)&255)/255f;
            }
        }
        table.sample(x,y);
        look.apply(rgb,0,rgb.length);
        int max=0, total=0;
        boolean allGrey=true;
        for (int i=0; i<y.length; i++) {
            if (!(y[i]>=-1e-6 && y[i]<=1.000001)) throw new IOException("Out of range");
            if (y[i]!=y[i-i%3]) allGrey=false;
            int reference = (rgb[i/3]>>(16-8*(i%3)))&255;
            int error = Math.abs(Math.round(255*y[i])-reference);
            if (i<COUNT*3 && error!=0) throw new IOException("Grid mismatch at " + i);
            if (i>=COUNT*3) { max=Math.max(error,max); total+=error; }
        }
        if (mono!=allGrey) throw new IOException("Unexpected monochrome result: " + name);
        double mae = total/(3.0*TEST);
        if (max>5 || mae>1) throw new IOException("Interpolation error " + max + " / " + mae);
        System.out.printf(Locale.ROOT,"%s grid=%d exact, random=%d MAE=%.4f max=%d%s%n",
                          name,COUNT,TEST,mae,max,mono?" monochrome OK":"");
    }

    public static void main(String[] args) throws Exception {
        for (int i=0; i<args.length; i+=3)
            export(new File(args[i]),Paths.get(args[i+1]),Boolean.parseBoolean(args[i+2]));
    }
}
"""


def export_pack(pack):
    names, archive_name, title = PACKS[pack]
    dest = OUTPUT / archive_name
    index = [line.split("|") for line in
             (ASSETS / "films.txt").read_text(encoding="utf-8").splitlines() if line]
    selected = [row for row in index if row[2] == "Ricoh"] if pack == "ricoh" else index[:10]
    if [row[0] for row in selected] != [key for key, _ in names]:
        raise ValueError("Review the film names and order before exporting: " + pack)
    if any((row[0] in MONO) != (row[3] == "Black & white") for row in selected):
        raise ValueError("Unexpected monochrome flags in films.txt")
    OUTPUT.mkdir(parents=True, exist_ok=True)
    with TemporaryDirectory(dir=OUTPUT) as work:
        tmp = Path(work)
        harness = tmp / "ExportLooks.java"
        harness.write_text(JAVA, encoding="utf-8")
        run(["javac", "-encoding", "UTF-8", "-d", tmp, SRC / "FilmLook.java",
             SRC / "Cube.java", SRC / "LutParams.java", harness], check=True)
        files = {}
        args = []
        for key, label in names:
            path = tmp / (label + ".cube")
            args.extend((ASSETS / "films" / key, path, str(key in MONO)))
            files[path.name] = path
        run(["java", "-cp", tmp, "ExportLooks", *args], check=True)
        # Reject duplicate tables even if their titles differ.
        tables = {sha256(p.read_bytes().split(b"\n", 1)[1]).digest() for p in files.values()}
        if len(tables) != 10:
            raise ValueError("Expected ten distinct LUTs")
        readme = tmp / "README.md"
        guide = (ROOT / "docs/LUT.md").read_text(encoding="utf-8")
        readme.write_text(guide.replace("桌面调色 LUT", "桌面调色 LUT · " + title, 1),
                          encoding="utf-8")
        files.update({
            "README.md": readme,
            "licenses/GPL-3.0.txt": ROOT / "LICENSE",
            "licenses/LICENSE-OpenMemoriesLUT.txt": ROOT / "tools/LICENSE-OpenMemoriesLUT.txt",
        })
        if pack == "classic":
            files["licenses/LICENSE-Film-Luts.txt"] = ASSETS / "LICENSE-Film-Luts.txt"
        archive = tmp / archive_name
        with ZipFile(archive, "w") as z:
            for name, path in files.items():
                item = ZipInfo(name)
                item.create_system = 3
                item.external_attr = 0o100644 << 16
                z.writestr(item, path.read_bytes(), ZIP_DEFLATED, compresslevel=9)
        with ZipFile(archive) as z:
            if any(z.read(name) != path.read_bytes() for name, path in files.items()):
                raise IOError("ZIP verification failed")
        archive.replace(dest)
    print(sha256(dest.read_bytes()).hexdigest(), dest.relative_to(ROOT))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--pack", choices=(*PACKS, "all"), default="classic",
                        help="Select the original ten (default), the Ricoh ten, or both ZIPs")
    pack = parser.parse_args().pack
    for key in (PACKS if pack == "all" else [pack]):
        export_pack(key)


if __name__ == "__main__":
    main()
