import { designSection } from "./navigation.mjs";

// 旧サイトのブックマーク用。設計書名と公開 URL は Markdown の掲載一覧から引く。
const groups = [
  {
    base: "/healthinfoapp/api", folder: "02_api", list: "interface",
    details: {
      "healthinfo/regist": "2.1",
      "healthinfo/refer": "2.2",
      "healthcheck": "2.0.1",
    },
  },
  {
    base: "/healthinfoapp/dashboard", folder: "01_dashboard", list: "list",
    details: {
      "login": "1.0",
      "top": "1.0#_32-top画面",
      "healthinfo/regist": "1.1",
      "healthinfo/refer": "1.2",
      "healthinfo/detail": "1.2#_32-健康情報詳細画面",
      "healthinfo/fileRegist": "1.3",
      "account/regist": "1.4",
      "account/setting": "1.4#_34-ユーザ設定変更入力画面",
      "account/password": "1.7",
      "calorie": "1.5",
      "breath": "1.8",
      "news": "1.6",
    },
  },
  {
    base: "/healthinfoapp/batch", folder: "03_batch", list: "list",
    details: {
      "healthinfo/regist": "3.0",
      "healthinfo/monthlySummary": "3.2",
      "healthcheck": "3.1",
      "healthinfo/migrate": "3.3",
      "sqs/import": "3.4",
      "daily/jobset": "3.5",
      "daily/healthinfo": "3.6",
      "daily/user": "3.7",
      "daily/api_log": "3.8",
      "daily/batch_log": "3.9",
    },
  },
  {
    base: "/docs/design/03_batch", folder: "03_batch",
    details: {
      "設計書_3.11.栄養情報JobSet/": "3.12",
      "設計書_3.13.栄養情報ファイル連携バッチ/": "3.13",
    },
  },
  {
    base: "/calc_api", folder: "04_calcapi", list: "interface",
    details: {
      "basic": "4.2",
      "calorie": "4.3",
      "breath_capacity": "4.4",
    },
  },
  {
    base: "/root/api", folder: "05_rootapi", list: "interface",
    details: {
      "healthcheck": "5.0.1",
      "login": "5.1.1",
      "top": "5.9.1",
      "top/healthinfo": "5.9.2",
      "top/account": "5.9.3",
      "user": "5.2.3",
      "user/entry": "5.2.1",
      "user/edit": "5.2.2",
      "account": "5.3.1",
      "account/edit": "5.3.2",
      "apidata": "5.4",
      "healthinfo": "5.5.1",
      "healthinfo/edit": "5.5.2",
      "news": "5.6.1",
      "news/entry": "5.6.2",
      "news/edit": "5.6.3",
      "news/delete": "5.6.4",
      "note": "5.7.1",
      "note/entry": "5.7.2",
      "note/edit": "5.7.3",
      "note/delete": "5.7.4",
      "roles": "5.8.1",
      "inquiry": "5.10.1",
      "inquiry/edit": "5.10.2",
      "inquiry/status": "5.8.2",
      "inquiry/notice": "5.10.3",
      "job": "5.11",
    },
  },
];

export function designRedirects(pages) {
  const targets = new Map();
  for (const page of pages) {
    const match = page.file.match(/^03_design\/([^/]+)\/設計書_([\d.]+)\./);
    if (!match) continue;
    const key = match[1] + "/" + match[2];
    if (targets.has(key)) throw new Error("設計番号が重複しています: " + key);
    targets.set(key, page.to);
  }

  const redirects = new Map();
  for (const { base, folder, list, details } of groups) {
    if (list) {
      redirects.set(base, designSection(folder));
      redirects.set(base + "/" + list, designSection(folder));
    }
    for (const [path, ref] of Object.entries(details)) {
      const [number, anchor] = ref.split("#");
      const target = targets.get(folder + "/" + number);
      if (!target) throw new Error("旧 URL の転送先が見つかりません: " + base + "/" + path);
      redirects.set(base + "/" + path, target + (anchor ? "#" + anchor : ""));
    }
  }
  return redirects;
}
