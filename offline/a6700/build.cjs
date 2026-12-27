// SPDX-License-Identifier: GPL-3.0-only
// Generates local PowerBox photo color profiles. No camera or network access.
'use strict';

const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const { createHash } = require('node:crypto');
const { parse, profile, fitFine, decodeFit, lab, deltaE, packCube, parseLookV2 } = require('./powerbox.cjs');

const build = path.resolve(__dirname, '../../build');
const destination = path.join(build, 'adapters/a6700');
const looks = [
  ['01NC', '富士 NC 经典负片', '暗部偏冷，柔化饱和度。'],
  ['02CC', '富士 CC 经典正片', '低饱和色彩，适合街景。'],
  ['03NN', '富士 NN 怀旧负片', '暖色调，适合日光人像。'],
  ['04HN', '哈苏 自然色彩', '保留柔和的明暗层次。'],
  ['05LC', '徕卡 经典', '增强反差，适合光影街拍。'],
  ['06RP', '理光 GR 正片', '加深暗部，突出红绿差异。'],
  ['07RN', '理光 GR 负片', '提亮暗部，柔化色彩。'],
  ['08BW', '理光 GR 高反差黑白', '模拟高反差黑白，拟合后可能保留少量颜色。'],
];

// Deterministic hold-out colors independent of the upstream fit and selection grids.
function measure(cube, estimate) {
  let state = 6700;
  const random = () => (state = (Math.imul(1664525, state) + 1013904223) >>> 0) / 2 ** 32;
  const errors = [];
  let maxSpread = 0;
  for (let i = 0; i < 4096; i++) {
    const rgb = [random(), random(), random()];
    const target = cube.lookup(rgb), result = estimate(rgb);
    assert.ok(result.every(v => Number.isFinite(v) && v >= 0 && v <= 1));
    errors.push(deltaE(lab(target), lab(result)));
    maxSpread = Math.max(maxSpread, Math.max(...result) - Math.min(...result));
  }
  errors.sort((a, b) => a - b);
  const mean = errors.reduce((s, e) => s + e, 0) / errors.length;
  assert.ok(Number.isFinite(mean));
  return { mean, p95: errors[Math.floor(errors.length * 0.95)], maxSpread };
}

function verify(file, name, label, desc, source, base) {
  const bytes = Uint8Array.from(fs.readFileSync(file));
  const info = parseLookV2(bytes.buffer); // model, firmware, icon, length and CRC
  assert.deepEqual([info.name, info.label, info.desc], [name, label, desc]);
  const payload = bytes.subarray(686, 11246);
  const id = createHash('sha256').update(name).update(payload).digest();
  assert.ok(id.subarray(0, 16).equals(bytes.subarray(152, 168)));
  const decoded = decodeFit(payload, base);
  const stats = measure(source, decoded.estimate);
  const corrupted = bytes.slice();
  corrupted[700] ^= 1;
  assert.throws(() => parseLookV2(corrupted.buffer), /校验失败/);
  return stats;
}

async function main() {
  const base = await profile();
  fs.mkdirSync(destination, { recursive: true });
  const temporary = fs.mkdtempSync(path.join(destination, '.tmp-'));
  try {
    for (const [stem, name, note] of looks) {
      const raw = fs.readFileSync(path.join(build, 'looks', stem + '.cube'), 'utf8');
      assert.match(raw, /^# Film Sim CN \| sRGB to sRGB \| 100% /m, 'Use offline/looks.py photo LUTs');
      const source = parse(raw);
      assert.deepEqual([source.title, source.size, source.clipped], [stem, 33, false]);
      const label = stem.slice(2);
      const desc = 'Sony Film 照片风格。' + note + '软件拟合，未做实机标定。';
      const file = path.join(temporary, stem + '.pblook');
      const bytes = packCube(fitFine(source, base), name, label, desc);
      fs.writeFileSync(file, bytes);
      const { mean, p95, maxSpread } = verify(file, name, label, desc, source, base);
      const spread = label === 'BW' ? ' max RGB spread=' + (255 * maxSpread).toFixed(1) + '/255' : '';
      console.log(`PASS ${stem}.pblook  ΔE00 mean=${mean.toFixed(2)} p95=${p95.toFixed(2)}${spread}`);
    }
    for (const [stem] of looks) {
      const file = stem + '.pblook';
      fs.renameSync(path.join(temporary, file), path.join(destination, file));
    }
  } finally {
    fs.rmSync(temporary, { recursive: true, force: true });
  }
}

main().catch(error => {
  console.error(error);
  process.exitCode = 1;
});
