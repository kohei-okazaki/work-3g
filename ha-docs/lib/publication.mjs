// 代表的な認証情報の混入を検出する。個人情報や業務上の機密は掲載前にも人が確認する。
const credentials = [
  /\b(?:AKIA|ASIA)[A-Z0-9]{16}\b/,
  /\b(?:gh[pousr]_|github_pat_|xox[baprs]-)[a-zA-Z0-9_-]{20,}/,
  /-----BEGIN (?:[A-Z0-9]+ )*PRIVATE KEY-----/,
  /\beyJ[\w-]{8,}\.eyJ[\w-]{8,}\.[\w-]{10,}/,
  /\b(?:password|api[_-]?key|access[_-]?token|secret[_-]?(?:key|access[_-]?key)|client[_-]?secret)["']?\s*[:=]\s*["']?(?![$<*{])[\w/+.-]{8,}/i,
  /https?:\/\/[^\s/:@]+:[^\s/@]+@/i,
];

export function assertPublishable(file, text) {
  if (credentials.some(pattern => pattern.test(text))) {
    throw new Error("認証情報の可能性があります。掲載内容を確認してください: " + file);
  }
}

// 未定義の Frontmatter も Content の meta として配信されるため、明示した項目に絞る。
const fields = new Set(["title", "description", "category", "order", "icon", "navigation", "search", "updatedAt", "tags"]);

export function checkFrontmatter(file, data) {
  if (Object.keys(data).some(key => !fields.has(key))
    || ["navigation", "search"].some(key => key in data && typeof data[key] !== "boolean")
    || ("description" in data && typeof data.description !== "string")) {
    throw new Error("Frontmatter の項目と型を確認してください: " + file);
  }
}
