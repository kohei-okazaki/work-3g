import { z } from "@nuxt/content";

// title、description、navigation は page 型の標準フィールド。
export const articleSchema = z.object({
  category: z.string(),
  order: z.number(),
  icon: z.string(),
  search: z.boolean(),
  tags: z.array(z.string()),
  updatedAt: z.string().optional(),
  sortKey: z.string(),
});

const naturalKey = path => path.replace(/\d+/g, n => n.padStart(10, "0"));
const text = node => node.value ?? node.children?.map(text).join("") ?? "";

export function articleTitle(tree, frontmatter, file) {
  if (frontmatter?.title != null && typeof frontmatter.title !== "string") {
    throw new Error(`title には文字列を指定してください: ${file}`);
  }
  const heading = tree.children?.find(node => node.type === "heading" && node.depth === 1);
  return frontmatter?.title?.trim() || (heading && text(heading).trim()) || file.split("/").at(-1).slice(0, -3);
}

export function prepareArticle(content) {
  // Content 3 の minimark からタイトルを移し、本文中のリンクを含む導入段落は残す。
  const nodes = content.body?.value;
  if (!Array.isArray(nodes)) return;
  const first = nodes.findIndex(node => node[0] === "h1");
  if (first >= 0) {
    const [heading] = nodes.splice(first, 1);
    content.meta.headingId = heading[1].id;
  }
  const plain = node => typeof node === "string" ? node : node.slice(2).map(plain).join("");
  const intro = nodes[0]?.[0] === "p" ? plain(nodes[0]) : "";
  if (intro && intro === content.description) {
    content.meta.hasIntro = true;
  } else if (!content.description) {
    const outline = nodes.filter(node => node[0] === "h2").slice(0, 3).map(plain);
    content.description = outline.join(" ・ ") || content.category;
  }
}

export function articleMetadata(page, content) {
  const { file, section, title, icon, to } = page;
  const group = to.split("/")[2];
  const parts = file.split("/");
  const folder = parts.slice(1, -1).join("/");
  const isEntry = !section && !["plans", "operations"].includes(group);
  const name = parts.at(-1).slice(0, -3);
  const number = name.match(/^(?:設計書_)?(\d+)/)?.[1];
  const order = content.order ?? (isEntry || name === "README" ? -1 : Number(number ?? 9999));
  const updatedAt = z.iso.date().safeParse(content.updatedAt);
  const category = content.category || section || ({ plans: "実装計画", operations: "運用・開発" })[group] || title;
  // 同じフォルダ内は指定順、同順ならファイル名の数値順。入口を子ディレクトリより先に置く。
  const prefix = page.fromRoot ? "05_operations" : parts[0];
  const rank = String(order + 1).padStart(10, "0");
  const sortKey = [prefix, naturalKey(folder), rank, naturalKey(name)].join("/");
  return articleSchema.parse({
    category, order, icon: content.icon || icon, search: content.search ?? true,
    tags: content.tags ?? [], updatedAt: updatedAt.success ? updatedAt.data : undefined, sortKey,
  });
}
