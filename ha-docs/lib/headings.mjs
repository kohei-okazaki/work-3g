// 描画側が扱う目次は { id, title, level } の配列のみ。
export function collectHeadings(elements) {
  const ids = new Set();
  const headings = [];
  for (const element of elements) {
    const title = (element.querySelector?.(".panel-name") ?? element).textContent.trim().replace(/\s+/g, " ");
    if (!title) continue;
    const base = element.id || "section-" + title.replace(/[^\p{L}\p{N}]+/gu, "-");
    let id = base;
    for (let n = 2; ids.has(id); n++) id = base + "-" + n;
    ids.add(id);
    element.id = id;
    element.tabIndex = -1;
    headings.push({ id, title, level: Number(element.tagName.slice(1)) });
  }
  return headings;
}

export function currentHeading(positions, offset) {
  if (!positions.length) return -1;
  return Math.max(0, positions.findLastIndex(top => top <= offset));
}
