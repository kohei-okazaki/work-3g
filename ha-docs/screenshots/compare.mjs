import { createRequire } from "node:module";
import { join } from "node:path";
import { channelTolerance } from "./config.mjs";
import { baseline, docs, localFile, save } from "./targets.mjs";
import { inspect } from "./run.mjs";

// Chromium と Node のテストで同じ比較を使う。余白は透明として扱い、追加・欠落した領域も数える。
export function diffPixels(input) {
  const { left, right, output, width, height, tolerance = 0 } = input ?? globalThis.rasters;
  function differs(a, b) {
    if (a === b) return false;
    for (let shift = 0; shift < 32; shift += 8) {
      if (Math.abs(((a >>> shift) & 255) - ((b >>> shift) & 255)) > tolerance) return true;
    }
    return false;
  }
  let changed = 0;
  let total = 0;
  for (let y = 0; y < height; y++) {
    for (let x = 0; x < width; x++) {
      const a = x < left.width && y < left.height;
      const b = x < right.width && y < right.height;
      if (!a && !b) continue;
      total++;
      const i = y * width + x;
      if (a !== b || differs(left.pixels[i], right.pixels[i])) {
        changed++;
        output[i] = 0xff3040ff;
      } else {
        output[i] = (right.pixels[i] & 0xffffff) | 0x40000000;
      }
    }
  }
  return { changed, total, ratio: changed / total };
}

// 既存の Chromium で PNG をデコード・再エンコードする。アプリや外部URLには接続しない。
async function openComparator(module) {
  const app = module === "dashboard" ? "ha-dashboard" : "ha-root-front";
  const require = createRequire(join(docs, "..", app, "package.json"));
  const { chromium } = require("@playwright/test");
  const browser = await chromium.launch();
  const page = await browser.newPage();
  const uri = bytes => "data:image/png;base64," + bytes.toString("base64");
  return {
    close: () => browser.close(),
    async diff(before, after) {
      await page.evaluate(async ({ sources, tolerance }) => {
        const images = await Promise.all(sources.map(async src => {
          const image = new Image();
          image.src = src;
          await image.decode();
          return image;
        }));
        const width = Math.max(...images.map(image => image.width));
        const height = Math.max(...images.map(image => image.height));
        const canvas = new OffscreenCanvas(width, height);
        const ctx = canvas.getContext("2d", { willReadFrequently: true });
        const [left, right] = images.map(image => {
          ctx.clearRect(0, 0, width, height);
          ctx.drawImage(image, 0, 0);
          const pixels = new Uint32Array(ctx.getImageData(0, 0, width, height).data.buffer);
          return { width: image.width, height: image.height, pixels };
        });
        globalThis.rasters = { left, right, width, height, tolerance, output: new Uint32Array(width * height) };
      }, { sources: [uri(before), uri(after)], tolerance: channelTolerance });
      const stats = await page.evaluate(diffPixels);
      const delta = await page.evaluate(() => {
        const { width, height, output } = globalThis.rasters;
        delete globalThis.rasters;
        const canvas = document.createElement("canvas");
        canvas.width = width;
        canvas.height = height;
        canvas.getContext("2d").putImageData(new ImageData(new Uint8ClampedArray(output.buffer), width, height), 0, 0);
        return canvas.toDataURL("image/png").split(",")[1];
      });
      return { ...stats, png: Buffer.from(delta, "base64") };
    },
  };
}

export async function compare(root, run, rows, threshold, update, open = openComparator) {
  const items = inspect(run, rows);
  let comparator;
  try {
    for (const item of items) {
      const { row, info, bytes } = item;
      if (!bytes) continue;
      try {
        const { path, bytes: before } = baseline(root, row);
        item.destination = path;
        info.threshold = threshold;
        info.channelTolerance = channelTolerance;
        info.before = before ? "before/" + row.file : null;
        info.diff = null;
        if (!before) {
          info.status = "NEW";
          continue;
        }
        save(localFile(run, info.before), before);
        if (bytes.equals(before)) {
          info.changed = info.ratio = 0;
          continue;
        }
        comparator ??= await open(row.module);
        const { changed, total, ratio, png } = await comparator.diff(before, bytes);
        Object.assign(info, { changed, total, ratio, status: ratio > threshold ? "CHANGED" : "PASS" });
        if (changed) {
          info.diff = "diff/" + row.file;
          save(localFile(run, info.diff), png);
        }
      } catch {
        info.status = "FAILED";
        info.reason = "comparison";
      }
    }
  } finally {
    await comparator?.close();
  }
  // 対象すべての撮影・比較に成功した時だけ同じディレクトリでファイル単位に置換する。
  if (update && !items.some(item => item.info.status === "FAILED")) {
    for (const { info, bytes, destination } of items) {
      if (info.status === "CHANGED" || info.status === "NEW") {
        save(destination, bytes);
        info.updated = true;
      }
    }
  }
  return items.map(item => item.info);
}
