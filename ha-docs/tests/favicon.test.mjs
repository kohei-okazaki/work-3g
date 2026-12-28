import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import test from 'node:test';

test('favicon.ico はタブの標準・高解像度表示に使える正方形のアイコンを含む', async () => {
  const ico = await readFile(new URL('../static/favicon.ico', import.meta.url));
  assert.equal(ico.readUInt32LE(0), 0x00010000, 'ICO ファイルのヘッダー');
  const sizes = new Set();
  for (let i = 0; i < ico.readUInt16LE(4); i++) {
    const entry = 6 + i * 16;
    assert.equal(ico[entry], ico[entry + 1], '幅と高さが一致する');
    const length = ico.readUInt32LE(entry + 8);
    const offset = ico.readUInt32LE(entry + 12);
    assert.ok(length > 0 && offset + length <= ico.length, '画像データが欠落していない');
    sizes.add(ico[entry]);
  }
  assert.ok(sizes.has(16) && sizes.has(32));
});
