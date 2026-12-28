import { createSearch } from "./navigation.mjs";

const normalize = value => value.normalize("NFKC").toLowerCase();
const words = query => [...new Set(normalize(query).trim().split(/\s+/).filter(Boolean))];

// 表やコードを含む長い節でも、一致箇所の前後だけを表示する。
function excerpt(content, terms) {
  const offset = Math.min(...terms.map(term => content.lower.indexOf(term)).filter(n => n >= 0));
  if (!Number.isFinite(offset)) return "";
  const start = Math.max(0, offset - 24);
  return (start ? "…" : "") + content.text.slice(start, offset + 64) + (offset + 64 < content.text.length ? "…" : "");
}

export function highlightParts(value, query) {
  const text = value.normalize("NFKC");
  const lower = text.toLowerCase();
  const parts = [];
  const terms = words(query);
  let start = 0;
  while (start < text.length) {
    const hits = terms.map(term => ({ index: lower.indexOf(term, start), term }))
      .filter(hit => hit.index >= 0).sort((a, b) => a.index - b.index || b.term.length - a.term.length);
    if (!hits.length) {
      parts.push({ text: text.slice(start) });
      break;
    }
    const { index, term } = hits[0];
    if (index > start) parts.push({ text: text.slice(start, index) });
    start = index + term.length;
    parts.push({ text: text.slice(index, start), match: true });
  }
  return parts;
}

export function createFullTextSearch(pages, sections) {
  const originals = new Map(pages.map(page => [page.to, page]));
  const articles = new Map(sections.filter(item => !item.id.includes("#")).map(item => [item.id + "/", item]));
  const findMetadata = createSearch(pages.filter(page => articles.has(page.to)));
  const index = sections.map(item => {
    const [path, hash] = item.id.split("#");
    const page = originals.get(path + "/");
    if (!page) return;
    const heading = hash ? item.title : "";
    const title = item.titles[0] || (heading ? page.title : item.title);
    const text = item.content.normalize("NFKC").replace(/\s+/g, " ");
    return {
      page, title, heading, category: item.category, icon: item.icon,
      to: page.to + (hash ? "#" + encodeURIComponent(hash) : ""),
      content: { text, lower: text.toLowerCase() },
      label: normalize(title), anchor: normalize(heading),
      meta: normalize([item.category, ...item.titles, ...(item.tags || []), page.file].join(" ")),
    };
  }).filter(Boolean);

  return query => {
    const terms = words(query);
    if (!terms.length) return [];
    const term = normalize(query).trim();
    const best = new Map();
    const add = (key, hit) => {
      if (!best.has(key) || best.get(key).score < hit.score) best.set(key, hit);
    };
    for (const item of findMetadata(query)) {
      const article = articles.get(item.to);
      if (item.file && !article) continue;
      const label = normalize(item.title);
      // 既存の入口名や原本パスも検索できるようにし、表示には Collection の値を使う。
      add(item.to, { ...item, title: article?.title || item.title, icon: article?.icon || item.icon,
        category: article?.category || item.section || "開発ガイド",
        score: label === term ? 110 : label.includes(term) ? 90 : 45 });
    }
    for (const entry of index) {
      const { label, anchor, meta, content, title, heading, category, to, icon, page } = entry;
      if (!terms.every(word => label.includes(word) || anchor.includes(word)
        || meta.includes(word) || content.lower.includes(word))) continue;
      const score = label === term ? 105 : label.includes(term) ? 95
        : anchor === term ? 88 : anchor.includes(term) ? 80
        : terms.every(word => label.includes(word) || anchor.includes(word)) ? 75
        : terms.some(word => anchor.includes(word)) ? 60 : 35;
      if (best.get(page.to)?.score >= score) continue;
      add(page.to, { title, heading, category, icon, to, score, snippet: excerpt(content, terms) });
    }
    return [...best.values()].sort((a, b) => b.score - a.score);
  };
}
