import { contentSections, sections } from "./navigation.mjs";

const names = { plans: "実装計画", operations: "運用・開発" };

// 自動生成されたフォルダ名も原本の案内に合わせて「04 Calc API」のように表示する。
function folderTitle(part) {
  if (part === "07_rootfront") return "07 Root Front";
  return part.replace(/(\d+)_/, "$1 ").replaceAll("_", " ")
    .replace(/api$/i, " API").replace(/ +/g, " ").trim()
    .replace(/\b[a-z]/g, letter => letter.toUpperCase());
}

// Content の page:false は配下を束ねるディレクトリ。実在する記事だけにリンクを付ける。
export function articleMenu(navigation) {
  const root = navigation.find(item => item.path === "/docs");
  function convert(item, depth) {
    const key = item.path + "/";
    const section = contentSections.find(group => group.base === key);
    const part = item.path.split("/").at(-1);
    const children = (item.children || []).filter(child => child.path !== item.path);
    const label = depth === 0 && (section?.title || names[part]);
    return {
      key, to: item.page === false ? undefined : key,
      title: label || (item.page === false ? folderTitle(part) : item.title), articleTitle: item.title,
      icon: item.icon || section?.icon || "mdi-folder-outline",
      children: children.map(child => convert(child, depth + 1)),
    };
  }
  return (root?.children || []).map(item => convert(item, 0));
}

export const vueMenu = sections.map(group => ({
  ...group, key: group.to, children: group.pages.map(page => ({ ...page, key: page.to, children: [] })),
}));

export function menuTrail(items, to) {
  for (const item of items) {
    if (item.to === to) return [item];
    const path = menuTrail(item.children, to);
    if (path.length) return [item, ...path];
  }
  return [];
}

export function menuArticles(items) {
  return items.flatMap(item => [...(item.to ? [item] : []), ...menuArticles(item.children)]);
}
