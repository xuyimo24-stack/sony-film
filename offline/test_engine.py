"""Run with Python 3, javac, java and node on PATH. No Android SDK or network."""

import itertools
from pathlib import Path
import random
import subprocess
import tempfile
import zipfile


HERE = Path(__file__).resolve().parent
APP = HERE.parent / "app"
STRENGTHS = (0, 1, 25, 50, 73, 99, 100)

# Use the actual Android implementation as the reference. Its packed pixels
# become opaque, so use only its RGB channels and keep the input alpha.
JAVA = """
import com.filmsim.cn.FilmLook;
import java.io.*;
import java.nio.file.*;

public class Reference {
    public static void main(String[] args) throws IOException {
        byte[] image = Files.readAllBytes(Paths.get("samples"));
        int[] pixels = new int[image.length / 4];
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(new FileInputStream("films")));
             OutputStream out = new BufferedOutputStream(new FileOutputStream("expected"))) {
            for (int f = 0; f < Integer.parseInt(args[0]); f++) {
                if (in.readInt() != 1) throw new IOException("Unknown preset format");
                int[] gamma = new int[1024], matrix = new int[9];
                for (int i = 0; i < gamma.length; i++) gamma[i] = in.readInt();
                for (int i = 0; i < matrix.length; i++) matrix[i] = in.readInt();
                for (int s = 1; s < args.length; s++) {
                    FilmLook look = new FilmLook(gamma, matrix, Integer.parseInt(args[s]));
                    for (int p = 0, i = 0; p < pixels.length; p++, i += 4) {
                        pixels[p] = ((image[i] & 255) << 16) | ((image[i+1] & 255) << 8) | (image[i+2] & 255);
                    }
                    if (!look.isIdentity()) look.apply(pixels, 0, pixels.length);
                    for (int p = 0; p < pixels.length; p++) {
                        out.write(pixels[p] >> 16);
                        out.write(pixels[p] >> 8);
                        out.write(pixels[p]);
                        out.write(image[4*p+3]);
                    }
                }
            }
        }
    }
}
"""

NODE = """
const assert = require("node:assert/strict");
const fs = require("node:fs");
const [engine, count, ...strengths] = process.argv.slice(1);
require(engine);
const {create} = globalThis.FilmEngine;
const samples = fs.readFileSync("samples");
const expected = fs.readFileSync("expected");
const films = Buffer.concat([Buffer.from([0]), fs.readFileSync("films")]);
const outer = new Uint8ClampedArray(samples.length + 2).fill(173);
const pixels = outer.subarray(1, -1);
let offset = 0;
for (let f = 0; f < Number(count); f++) {
  const bytes = films.subarray(1 + 4136*f, 1 + 4136*(f+1));
  for (const strength of strengths.map(Number)) {
    const apply = create(bytes, strength);
    pixels.set(samples);
    assert.equal(apply(pixels), pixels);
    assert.equal(outer[0], 173);
    assert.equal(outer[outer.length-1], 173);
    for (let i = 0; i < pixels.length; i++) {
      if (pixels[i] !== expected[offset+i]) {
        throw new Error([f, strength, i >> 2, "RGBA"[i%4], pixels[i], expected[offset+i]].join(" "));
      }
      if (strength === 0 || i%4 === 3) assert.equal(pixels[i], samples[i]);
    }
    offset += pixels.length;
  }
}
assert.equal(offset, expected.length);
assert.throws(() => create(films.subarray(1, 4136), 100));
assert.throws(() => create(new Uint8Array(4136), 100));
assert.throws(() => create(films.subarray(1, 4137), 50)(new Uint8ClampedArray(3)));
"""


def main():
    rng = random.Random(6400)
    colors = [(i, i, i) for i in range(256)]
    colors.extend(itertools.product((0, 1, 16, 64, 127, 128, 192, 235, 254, 255), repeat=3))
    colors.extend(tuple(rng.randrange(256) for _ in range(3)) for _ in range(1024))
    samples = b"".join(bytes((*rgb, i % 256)) for i, rgb in enumerate(colors))
    with tempfile.TemporaryDirectory() as temp:
        work = Path(temp)
        with zipfile.ZipFile(APP / "films.zip") as library:
            presets = sorted((f for f in library.namelist() if f.endswith(".bin")),
                             key=lambda f: int(Path(f).stem))
            assert len(presets) == 376
            (work / "films").write_bytes(b"".join(library.read(f) for f in presets))
        (work / "samples").write_bytes(samples)
        (work / "Reference.java").write_text(JAVA, encoding="utf-8")
        args = [str(len(presets)), *map(str, STRENGTHS)]
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", ".",
                        APP / "src/com/filmsim/cn/FilmLook.java", "Reference.java"], cwd=work, check=True)
        subprocess.run(["java", "-cp", ".", "Reference", *args], cwd=work, check=True)
        subprocess.run(["node", "-e", NODE, HERE / "engine.js", *args], cwd=work, check=True)
    print(f"PASS {len(presets)} presets × {len(STRENGTHS)} strengths × {len(colors)} pixels, exact RGB and preserved alpha")


if __name__ == "__main__":
    main()
