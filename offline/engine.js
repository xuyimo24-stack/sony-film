// Browser port of app/src/com/filmsim/cn/FilmLook.java for 8-bit canvas pixels.
(() => {
  "use strict";

  function create(bytes, strength) {
    // FilmLibrary reads big-endian Java ints. A preset can be a slice of the
    // full library, so the view must respect both the offset and the length.
    if (bytes.byteLength !== 4 * (1 + 1024 + 9)) throw new Error("滤镜数据长度错误");
    const data = new DataView(bytes.buffer, bytes.byteOffset, bytes.byteLength);
    if (data.getInt32(0) !== 1) throw new Error("不支持的滤镜版本");
    const amount = Math.trunc(strength);
    if (!Number.isFinite(amount)) throw new RangeError("滤镜强度无效");
    const a = Math.max(0, Math.min(100, amount)) / 100;
    const gamma = new Int32Array(1024);
    let identity = true;
    for (let i = 0; i < 1024; i++) {
      gamma[i] = data.getInt32(4 * (1 + i));
      if (Math.round((1 - a) * i + a * gamma[i]) !== i) identity = false;
    }

    // Interpolate first, then mix and round to 255 * 16 exactly as in Java.
    const curve = new Int32Array(256);
    for (let i = 0; i < 256; i++) {
      const pos = i * 1023 / 255;
      const k = Math.min(Math.floor(pos), 1022);
      const fr = pos - k;
      const g = gamma[k] * (1 - fr) + gamma[k + 1] * fr;
      curve[i] = Math.round(((1 - a) * pos + a * g) / 1023 * 4080);
    }

    const tables = [];
    for (let i = 0; i < 9; i++) {
      const id = i % 4 === 0 ? 1024 : 0;
      const m = Math.round((1 - a) * id + a * data.getInt32(4 * (1025 + i)));
      if (m !== id) identity = false;
      const bias = i % 3 === 0 ? 8192 : 0;
      const table = new Int32Array(256);
      for (let v = 0; v < 256; v++) table[v] = m * curve[v] + bias;
      tables.push(table);
    }
    const [rr, rg, rb, gr, gg, gb, br, bg, bb] = tables;

    return function apply(rgba) {
      if (!(rgba instanceof Uint8ClampedArray) || rgba.length % 4) {
        throw new TypeError("需要 RGBA 格式的 Uint8ClampedArray");
      }
      if (identity) return rgba;
      // Each sum includes a half unit before shifting. Clamped writes handle
      // negative values and bright highlights without branching or touching A.
      for (let i = 0, end = rgba.length; i < end; i += 4) {
        const r = rgba[i], g = rgba[i + 1], b = rgba[i + 2];
        rgba[i]     = (rr[r] + rg[g] + rb[b]) >> 14;
        rgba[i + 1] = (gr[r] + gg[g] + gb[b]) >> 14;
        rgba[i + 2] = (br[r] + bg[g] + bb[b]) >> 14;
      }
      return rgba;
    };
  }

  globalThis.FilmEngine = Object.freeze({ create });
})();
