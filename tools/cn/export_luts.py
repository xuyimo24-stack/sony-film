"""Export the ten quick looks as 33-point desktop .cube files. Requires JDK 17."""
from hashlib import sha256
from pathlib import Path
from subprocess import run
from tempfile import TemporaryDirectory
from zipfile import ZIP_DEFLATED, ZipFile, ZipInfo

ROOT = Path(__file__).resolve().parents[2]
SRC = ROOT / "app/src/com/filmsim/cn"
ASSETS = ROOT / "app/assets"
DEST = ROOT / "build/luts/FilmSim-CN-10-LUTs.zip"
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

    static void export(File input, Path output) throws Exception {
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
        boolean mono = input.getName().equals("364.bin");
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
        for (int i=0; i<y.length; i++) {
            if (!(y[i]>=-1e-6 && y[i]<=1.000001)) throw new IOException("Out of range");
            if (mono && y[i]!=y[i-i%3]) throw new IOException("Colour in monochrome");
            int reference = (rgb[i/3]>>(16-8*(i%3)))&255;
            int error = Math.abs(Math.round(255*y[i])-reference);
            if (i<COUNT*3 && error!=0) throw new IOException("Grid mismatch at " + i);
            if (i>=COUNT*3) { max=Math.max(error,max); total+=error; }
        }
        double mae = total/(3.0*TEST);
        if (max>5 || mae>1) throw new IOException("Interpolation error " + max + " / " + mae);
        System.out.printf(Locale.ROOT,"%s grid=%d exact, random=%d MAE=%.4f max=%d%s%n",
                          name,COUNT,TEST,mae,max,mono?" monochrome OK":"");
    }

    public static void main(String[] args) throws Exception {
        for (int i=0; i<args.length; i+=2) export(new File(args[i]),Paths.get(args[i+1]));
    }
}
"""


def main():
    index = (ASSETS / "films.txt").read_text(encoding="utf-8").splitlines()
    if [line.split("|")[0] for line in index[:10]] != [key for key, _ in NAMES]:
        raise ValueError("Review the current quick looks before exporting with these names")
    DEST.parent.mkdir(parents=True, exist_ok=True)
    with TemporaryDirectory(dir=DEST.parent) as work:
        tmp = Path(work)
        harness = tmp / "ExportLooks.java"
        harness.write_text(JAVA, encoding="utf-8")
        run(["javac", "-encoding", "UTF-8", "-d", tmp, SRC / "FilmLook.java",
             SRC / "Cube.java", SRC / "LutParams.java", harness], check=True)
        files = {}
        args = []
        for key, label in NAMES:
            path = tmp / (label + ".cube")
            args.extend((ASSETS / "films" / key, path))
            files[path.name] = path
        run(["java", "-cp", tmp, "ExportLooks", *args], check=True)
        # Reject duplicate tables even if their titles differ.
        tables = {sha256(p.read_bytes().split(b"\n", 1)[1]).digest() for p in files.values()}
        if len(tables) != 10:
            raise ValueError("Expected ten distinct LUTs")
        files.update({
            "README.md": ROOT / "docs/LUT.md",
            "licenses/GPL-3.0.txt": ROOT / "LICENSE",
            "licenses/LICENSE-Film-Luts.txt": ASSETS / "LICENSE-Film-Luts.txt",
            "licenses/LICENSE-OpenMemoriesLUT.txt": ROOT / "tools/LICENSE-OpenMemoriesLUT.txt",
        })
        archive = tmp / DEST.name
        with ZipFile(archive, "w") as z:
            for name, path in files.items():
                item = ZipInfo(name)
                item.create_system = 3
                item.external_attr = 0o100644 << 16
                z.writestr(item, path.read_bytes(), ZIP_DEFLATED, compresslevel=9)
        with ZipFile(archive) as z:
            if any(z.read(name) != path.read_bytes() for name, path in files.items()):
                raise IOError("ZIP verification failed")
        archive.replace(DEST)
    print(sha256(DEST.read_bytes()).hexdigest(), DEST.relative_to(ROOT))


if __name__ == "__main__":
    main()
