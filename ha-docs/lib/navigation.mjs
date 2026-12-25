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
  section("健康管理API", "/healthinfoapp/api", "mdi-api", [
    ["IF一覧", "interface"],
    ["健康情報登録API", "healthinfo/regist"],
    ["健康情報照会API", "healthinfo/refer"],
    ["ヘルスチェックAPI", "healthcheck"],
  ]),
  section("健康管理Dashboard", "/healthinfoapp/dashboard", "mdi-view-dashboard-outline", [
    ["画面一覧", "list"],
    ["ログイン", "login"],
    ["TOP", "top"],
    ["健康情報登録", "healthinfo/regist"],
    ["健康情報照会", "healthinfo/refer"],
    ["健康情報詳細", "healthinfo/detail"],
    ["健康情報一括登録", "healthinfo/fileRegist"],
    ["一般利用者登録", "account/regist"],
    ["一般利用者設定", "account/setting"],
    ["パスワード再設定", "account/password"],
    ["カロリー計算", "calorie"],
    ["肺活量計算", "breath"],
    ["お知らせ情報一覧", "news"],
  ]),
  section("健康管理バッチ", "/healthinfoapp/batch", "mdi-clock-outline", [
    ["バッチ一覧", "list"],
    ["健康情報一括登録バッチ", "healthinfo/regist"],
    ["月次健康情報集計バッチ", "healthinfo/monthlySummary"],
    ["ヘルスチェックバッチ", "healthcheck"],
    ["健康情報連携バッチ", "healthinfo/migrate"],
    ["AWS SQS取込バッチ", "sqs/import"],
    ["日次データ分析連携JobSet", "daily/jobset"],
    ["日次健康情報データ分析連携バッチ", "daily/healthinfo"],
    ["日次ユーザ情報データ分析連携バッチ", "daily/user"],
    ["日次API通信ログデータ分析連携バッチ", "daily/api_log"],
    ["日次バッチ実行ログデータ分析連携バッチ", "daily/batch_log"],
  ]),
  section("健康情報計算API", "/calc_api", "mdi-calculator-variant-outline", [
    ["IF一覧", "interface"],
    ["基礎健康情報計算API", "basic"],
    ["カロリー計算API", "calorie"],
    ["肺活量計算API", "breath_capacity"],
  ]),
  section("管理者サイト用API", "/root/api", "mdi-shield-account-outline", [
    ["IF一覧", "interface"],
    ["ヘルスチェックAPI", "healthcheck"],
    ["ログインAPI", "login"],
    ["Top情報取得API", "top"],
    ["Top情報(健康情報)取得API", "top/healthinfo"],
    ["Top情報(一般利用者情報)取得API", "top/account"],
    ["管理ユーザ取得API", "user"],
    ["管理ユーザ作成API", "user/entry"],
    ["管理ユーザ編集API", "user/edit"],
    ["一般利用者情報一覧取得API", "account"],
    ["一般利用者情報編集API", "account/edit"],
    ["API通信ログ一覧取得API", "apidata"],
    ["健康情報一覧取得API", "healthinfo"],
    ["健康情報編集API", "healthinfo/edit"],
    ["お知らせ情報一覧取得API", "news"],
    ["お知らせ情報登録API", "news/entry"],
    ["お知らせ情報編集API", "news/edit"],
    ["お知らせ情報削除API", "news/delete"],
    ["メモ情報一覧取得API", "note"],
    ["メモ情報登録API", "note/entry"],
    ["メモ情報編集API", "note/edit"],
    ["メモ情報削除API", "note/delete"],
    ["権限マスタ一覧取得API", "roles"],
    ["問い合わせ情報一覧取得API", "inquiry"],
    ["問い合わせ情報編集API", "inquiry/edit"],
    ["問い合わせステータスマスタ一覧取得API", "inquiry/status"],
    ["問い合わせ情報通知API", "inquiry/notice"],
    ["Job履歴情報一覧取得API", "job"],
  ]),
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
].map(page => ({ ...page, parent: page.to }));

export const contentEntries = [...entrances, ...selectedPages];

export function originalPath(page) {
  return (page.fromRoot ? "ha-docs/" : "ha-docs/content/") + page.file;
}

export const categories = [
  ...entrances,
  {
    title: "API仕様", icon: "mdi-api", to: "/healthinfoapp/api",
    description: "健康管理API・健康情報計算API・管理者API・連携API",
  },
  {
    title: "バッチ処理", icon: "mdi-clock-outline", to: "/healthinfoapp/batch",
    description: "バッチ一覧・処理フロー・実行スケジュール",
  },
  {
    title: "DB定義", icon: "mdi-database-outline", to: "/db",
    description: "テーブル定義・DDL・DML・SQL生成",
  },
  {
    title: "インフラ・運用", icon: "mdi-cloud-outline",
    description: "AWS構成・環境構築・運用手順",
    to: source + "ha-infra/README.md",
  },
  {
    title: "開発ガイド", icon: "mdi-code-tags", to: "/wiki",
    description: "開発環境・開発用リンク・Wiki・テスト",
  },
];

const trackApi = {
  title: "連携API", icon: "mdi-api",
  to: source + "ha-docs/content/03_design/06_trackapi/openapi.yaml",
};

export const apiLinks = [...sections.filter(group => group.to.endsWith("api")), trackApi];

const databaseLinks = [
  { title: "テーブル定義書", icon: "mdi-table", to: source + "ha-docs/db/DB.xlsx" },
  { title: "DDL", icon: "mdi-database-outline", to: directory + "ha-docs/db/ddl" },
  { title: "DML", icon: "mdi-database-outline", to: directory + "ha-docs/db/dml" },
];

export function relatedDocuments(group) {
  if (apiLinks.includes(group)) return apiLinks.filter(item => item !== group);
  if (group?.to === "/db") return databaseLinks;
  if (group?.to === "/wiki") {
    return [findDocument("/developlink"), ...selectedPages, ...categories.filter(c => c.file || c.to.startsWith("https"))];
  }
  return [];
}

export const primaryLinks = [
  ["API仕様", "/healthinfoapp/api"],
  ["Dashboard", "/healthinfoapp/dashboard"],
  ["バッチ処理", "/healthinfoapp/batch"],
  ["DB定義", "/db"],
  ["Wiki", "/wiki"],
  ["開発用リンク", "/developlink"],
];

export const shortcuts = ["/healthinfoapp/dashboard", "/calc_api", "/root/api", "/developlink"].map(path => findDocument(path));

const normalize = value => value.normalize("NFKC").toLowerCase().trim();

function categoryName(item) {
  if (item.parent === "/healthinfoapp/dashboard") return "ダッシュボード";
  if (apiLinks.some(api => api.to === item.parent)) return "API仕様";
  if (item.title.endsWith("設計") || item.title === "要件定義") return "設計書";
  return categories.find(category => category.to === item.parent)?.title;
}

export function createSearch(pages) {
  const articles = pages.filter(page => !categories.some(category => category.to === page.to));
  const items = [...categories, ...documents, trackApi, ...databaseLinks, ...articles];
  const searchIndex = items.map(item => ({
    item,
    title: normalize(item.title),
    text: normalize([categoryName(item), item.section, item.title, item.description, item.to, item.file].join(" ")),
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
