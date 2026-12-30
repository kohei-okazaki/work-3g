export const repository = "https://github.com/kohei-okazaki/work-3g";
const branch = "feature/version1.0.0";
export const source = repository + "/blob/" + branch + "/";
export const directory = repository + "/tree/" + branch + "/";
export const edit = repository + "/edit/" + branch + "/";
// 既存の Wiki 手順は既定ブランチの最新版を参照する。
export const defaultSource = repository + "/blob/HEAD/";

export function githubUrl(file, base = source) {
  return base + file.split("/").map(encodeURIComponent).join("/");
}

// 公開 URL を基準にする。ページファイルの配置と異なるルートもある。
function section(title, to, icon, entries) {
  return {
    title, to, icon,
    pages: entries.map(([name, path]) => ({ title: name, to: to + "/" + path })),
  };
}

export const sections = [
  section("開発用リンク", "/developlink", "mdi-link-variant", []),
  section("DB", "/db", "mdi-database-outline", [
    ["テーブル一覧", "tables"],
    ["カラム追加", "addColumn"],
    ["カラム変更", "modColumn"],
    ["カラム削除", "dropColumn"],
    ["検索", "select"],
    ["更新", "update"],
  ]),
  section("Wiki", "/wiki", "mdi-book-open-page-variant-outline", [
    ["プロジェクト構成", "project"],
    ["ライブラリ一覧", "libraries"],
    ["エラーコード一覧", "errorcode"],
    ["Docker環境構築手順", "dockerEnv"],
    ["ローカル環境構築手順", "localEnv"],
    ["ローカル環境ビルド手順", "localBuild"],
    ["DB変更手順", "dbMod"],
    ["接続先一覧", "dest"],
    ["健康情報計算方法", "healthinfoCalc"],
  ]),
];

export const documents = sections.flatMap(group =>
  [group, ...group.pages].map(({ title, to }) => ({
    title, to, section: group.title, parent: group.to, icon: group.icon,
  })),
);

export function findDocument(path, pages = contentEntries) {
  if (path.startsWith("/docs/")) {
    let url;
    try {
      url = decodeURI(path).normalize("NFC");
    } catch {
      return undefined;
    }
    if (!url.endsWith("/")) url += "/";
    return pages.find(page => page.to === url);
  }
  const key = path.replace(/\/$/, "").toLowerCase();
  return documents.find(doc => doc.to.toLowerCase() === key);
}

// TOP の入口と、配下の Markdown を掲載するディレクトリ。
export const contentSections = [
  {
    title: "要件定義", icon: "mdi-clipboard-text-outline",
    description: "システム概要・機能要件・非機能要件・用語集",
    folder: "01_requirements", base: "/docs/requirements/", index: "README.md",
  },
  {
    title: "基本設計", icon: "mdi-file-tree-outline",
    description: "システム構成・業務フロー・画面設計",
    folder: "02_basic-design", base: "/docs/basic-design/", index: "README.md",
  },
  {
    title: "詳細設計", icon: "mdi-file-document-outline",
    description: "機能一覧・処理フロー・実装仕様",
    folder: "03_design", base: "/docs/design/", index: "機能一覧.md",
  },
];

export function articleUrl(base, file) {
  const slug = file.replace(/(^|\/)README\.md$/, "").replace(/\.md$/, "");
  return (base + (slug ? slug + "/" : "")).normalize("NFC");
}

const entrances = contentSections.map(({ folder, base, index, ...item }) => {
  const to = articleUrl(base, index);
  return { ...item, file: folder + "/" + index, to, parent: to };
});

// 計画・開発資料は個別に許可する。content/ 外の原本も既存の場所から読む。
const selectedPages = [
  {
    title: "HA Docs Phase 1 実装計画", icon: "mdi-file-document-outline",
    file: "04_plans/1391/plan.md", to: "/docs/plans/1391/plan/",
  },
  {
    title: "テスト・品質検証", icon: "mdi-check-circle-outline",
    file: "verification.md", to: "/docs/operations/verification/", fromRoot: true,
  },
  {
    title: "食品成分表の更新・復旧手順", icon: "mdi-file-document-outline",
    file: "food-import.md", to: "/docs/operations/food-import/", fromRoot: true,
  },
  {
    title: "開発環境の移行手順（Windows 11・WSL2）", icon: "mdi-laptop",
    file: "04_plans/1439/migration.md", to: "/docs/operations/migration/",
  },
].map(page => ({ ...page, parent: page.to }));

export const contentEntries = [...entrances, ...selectedPages];

export function originalPath(page) {
  return (page.fromRoot ? "ha-docs/" : "ha-docs/content/") + page.file;
}

export const categories = [
  ...entrances,
  { ...selectedPages[0], title: "実装計画", description: "開発の目的・変更内容・検証計画" },
  { ...selectedPages[1], title: "運用・開発", description: "テスト・品質検証・食品成分表の更新と復旧" },
  { ...findDocument("/developlink"), description: "開発環境・関連サービスへのリンク" },
  { ...findDocument("/db"), description: "DB定義・テーブル一覧・SQL生成" },
  { ...findDocument("/wiki"), description: "プロジェクト構成・環境構築・開発ガイド" },
];

const infrastructure = {
  title: "インフラ・運用", icon: "mdi-cloud-outline",
  description: "AWS構成・環境構築・運用手順", to: source + "ha-infra/README.md",
};

export function designSection(folder) {
  return entrances.find(item => item.file === "03_design/機能一覧.md").to + "#_" + folder;
}

const databaseLinks = [
  { title: "テーブル定義書", icon: "mdi-table", to: source + "ha-docs/db/DB.xlsx" },
  { title: "DDL", icon: "mdi-database-outline", to: directory + "ha-docs/db/ddl" },
  { title: "DML", icon: "mdi-database-outline", to: directory + "ha-docs/db/dml" },
];

export function relatedDocuments(group) {
  if (group?.to === "/db") return databaseLinks;
  if (group?.to === "/wiki") {
    return [findDocument("/developlink"), ...selectedPages, ...entrances, infrastructure];
  }
  return [];
}

export const primaryLinks = [
  ["API仕様", designSection("02_api")],
  ["Dashboard", designSection("01_dashboard")],
  ["バッチ処理", designSection("03_batch")],
  ["DB", "/db"],
  ["Wiki", "/wiki"],
  ["開発用リンク", "/developlink"],
];

export const shortcuts = [
  { title: "Dashboard", icon: "mdi-view-dashboard-outline", to: designSection("01_dashboard") },
  { title: "一般API", icon: "mdi-api", to: designSection("02_api") },
  { title: "バッチ処理", icon: "mdi-clock-outline", to: designSection("03_batch") },
  { title: "計算API", icon: "mdi-calculator-variant-outline", to: designSection("04_calcapi") },
  { title: "管理API", icon: "mdi-shield-account-outline", to: designSection("05_rootapi") },
  { title: "連携API", icon: "mdi-api", to: designSection("06_trackapi") },
  { title: "管理画面", icon: "mdi-view-dashboard-outline", to: designSection("07_rootfront") },
];

const normalize = value => value.normalize("NFKC").toLowerCase().trim();

const searchLabels = {
  "01_dashboard": "Dashboard ダッシュボード",
  "02_api": "API仕様 健康管理API",
  "03_batch": "バッチ処理 健康管理バッチ",
  "04_calcapi": "API仕様 健康情報計算API",
  "05_rootapi": "API仕様 管理者サイト用API",
  "06_trackapi": "API仕様 連携API",
  "07_rootfront": "管理者サイト 管理画面",
};

function categoryName(item) {
  if (item.file?.startsWith("03_design/")) {
    const folder = item.file.split("/")[1];
    if (searchLabels[folder]) return searchLabels[folder];
  }
  if (item.title.endsWith("設計") || item.title === "要件定義") return "設計書";
  return categories.find(category => category.to === item.parent)?.title;
}

export function createSearch(pages) {
  const articles = pages.filter(page => !entrances.some(category => category.to === page.to));
  const items = [...entrances, ...documents, infrastructure, ...databaseLinks, ...articles];
  const searchIndex = items.map(item => ({
    item,
    title: normalize(item.title),
    text: normalize([
      categoryName(item), item.section, item.title, item.description, item.to, item.file,
      ...(item.aliases ?? []), categories.find(category => category.to === item.to)?.description,
    ].join(" ")),
  }));
  return query => searchDocuments(searchIndex, query);
}

export const searchDocs = createSearch(selectedPages);

function searchDocuments(searchIndex, query) {
  const term = normalize(query);
  if (!term) return [];
  const words = term.split(/\s+/);
  const matches = searchIndex
    .filter(entry => words.every(word => entry.text.includes(word)))
    .sort((a, b) => Number(b.title === term) - Number(a.title === term)
      || Number(b.title.includes(term)) - Number(a.title.includes(term)));
  const results = new Map();
  for (const { item } of matches) {
    if (!results.has(item.to)) results.set(item.to, item);
  }
  return [...results.values()];
}
