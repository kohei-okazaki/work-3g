export const navigation = [
  {
    category: "概要",
    items: [
      { to: "/", label: "運用概要", icon: "mdi-view-dashboard-outline" },
    ],
  },
  {
    category: "運用管理",
    items: [
      { to: "/inquiry", label: "問い合わせ", title: "問い合わせ一覧", icon: "mdi-message-text-outline" },
      { to: "/news", label: "お知らせ", title: "お知らせ一覧", icon: "mdi-bullhorn-outline" },
      { to: "/note", label: "メモ", title: "メモ一覧", icon: "mdi-note-text-outline" },
    ],
  },
  {
    category: "データ管理",
    items: [
      { to: "/account", label: "一般利用者", title: "一般利用者情報一覧", icon: "mdi-account-multiple-outline" },
      { to: "/healthinfo", label: "健康情報", title: "健康情報一覧", icon: "mdi-heart-pulse" },
    ],
  },
  {
    category: "システム",
    items: [
      { to: "/apidata", label: "API通信ログ", title: "API通信ログ一覧", icon: "mdi-swap-horizontal" },
      { to: "/job", label: "バッチ実行ログ", title: "バッチ実行ログ一覧", icon: "mdi-history" },
    ],
  },
];

const pages = navigation.flatMap(({ category, items }) =>
  items.map((item) => ({ category, ...item })),
);

export function pageFor(path) {
  const current = path.replace(/\/$/, "") || "/";
  if (current === "/login") return { label: "ログイン" };
  if (current === "/user/entry") return { label: "管理者登録" };
  if (current.startsWith("/user/edit/")) return { category: "管理者", label: "管理者設定" };
  return pages.find(({ to }) => to === current) ?? { label: "ページが見つかりません" };
}
