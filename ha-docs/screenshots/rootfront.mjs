import { randomUUID } from "node:crypto";
import { prepare } from "./root-data.mjs";

const button = (page, name) => page.getByRole("button", { name, exact: true }).first();
const visible = locator => locator.first().waitFor({ state: "visible", timeout: 12_000 });

const signedIn = flow => async context => {
  const { page, name } = context;
  await prepare(context);
  await page.goto("/login");
  await page.getByLabel("ログインID", { exact: true }).fill("42");
  await page.getByLabel("パスワード", { exact: true }).fill(process.env.ROOT_E2E_PASSWORD);
  await button(page, "ログイン").click();
  try {
    await page.waitForURL("/", { timeout: 12_000 });
    await visible(button(page, "管理者メニュー"));
  } catch {
    throw new Error("login");
  }
  await visible(name === "denied" ? page.getByText("照会権限がありません。") : page.locator(".metric-card"));
  await flow(context);
};

async function entry(context) {
  const { page, shot, done } = context;
  await prepare(context);
  await page.goto("/login");
  await shot("7.1/login");
  if (done()) return;
  await page.goto("/user/entry");
  await visible(button(page, "作成"));
  await shot("7.2/entry");
  if (done()) return;
  const password = randomUUID();
  await page.getByLabel("パスワード", { exact: true }).fill(password);
  await page.getByLabel("確認用パスワード", { exact: true }).fill(password);
  await button(page, "作成").click();
  await visible(button(page, "確認"));
  await shot("7.2/entry-confirm");
  if (done()) return;
  await button(page, "確認").click();
  await shot("7.2/entry-complete");
}

async function home({ page, shot, device, wants }) {
  await visible(page.locator(".monthly-graph").nth(2));
  await visible(page.locator(".recent-card").filter({ hasText: "確認用API" }));
  await shot("7.3/top");
  if (wants("7.3/daily")) {
    const summary = page.locator(".monthly-graph summary").first();
    await summary.click();
    await shot("7.3/daily");
    await summary.click();
  }
  if (wants("7.0/dark")) {
    await button(page, "ダークモードに切り替え").click();
    await visible(button(page, "ライトモードに切り替え"));
    await shot("7.0/dark");
    await button(page, "ライトモードに切り替え").click();
  }
  if (wants("7.1/account-menu")) {
    await button(page, "管理者メニュー").click();
    await shot("7.1/account-menu");
    await page.keyboard.press("Escape");
  }
  if (!wants("7.1/navigation")) return;
  await button(page, device === "pc" ? "サイドバーを縮小" : "メニューを開く").click();
  await visible(button(page, device === "pc" ? "サイドバーを展開" : "メニューを閉じる"));
  await shot("7.1/navigation");
}

async function settings({ page, name, shot, wants, done }) {
  const open = async () => {
    await page.goto("/user/edit/42");
    await visible(page.getByRole("checkbox", { name: "照会" }));
  };
  await open();
  await shot(name === "admin" ? "7.2/roles" : "7.2/edit");
  if (wants("7.0/calendar")) {
    await button(page, "有効期限のカレンダー").click();
    await shot("7.0/calendar");
    if (done()) return;
    await open();
  }
  if (done()) return;
  await button(page, "更新").click();
  await visible(button(page, "確認"));
  await shot("7.2/edit-confirm");
  if (name === "admin") {
    await button(page, "確認").click();
    await shot("7.2/edit-complete");
  }
}

function list(path, feature, title) {
  return signedIn(async ({ page, shot, name, wants, done }) => {
    const open = async () => {
      await page.goto("/" + path);
      await visible(button(page, title + "の詳細を表示"));
    };
    await open();
    const snap = state => shot(feature + "/" + state);
    if (name === "reader") return snap("read-only");
    await snap("list");
    if (done()) return;
    if (wants(feature + "/detail") || wants(feature + "/timeline")) {
      await button(page, title + "の詳細を表示").click();
      const panel = page.locator(".detail-drawer .v-card-text");
      await visible(panel);
      await snap("detail");
      if (done()) return;
      if (path === "apidata") {
        await panel.evaluate(element => { element.scrollTop = element.scrollHeight; });
        await snap("timeline");
      }
      if (done()) return;
      await button(page.locator(".detail-drawer"), "閉じる").click();
      await panel.waitFor({ state: "hidden" });
    }
    if (path === "inquiry") {
      await page.locator(".status-select").first().click();
      await snap("status");
      await page.keyboard.press("Escape");
      await page.getByRole("textbox", { name: "タイトル" }).fill("該当なし");
      await snap("search-empty");
      return;
    }
    if (wants("7.4/filter")) {
      await page.getByRole("textbox", { name: "メールアドレス" }).fill("sample1");
      await snap("filter");
      if (wants("7.4/edit")) await open();
    }
    if (wants(feature + "/edit")) {
      await button(page, title + "を編集").click();
      await snap("edit");
    }
    if (path !== "news" && path !== "note") return;
    if (wants(feature + "/delete-confirm")) {
      await open();
      await button(page, title + "を削除").click();
      await snap("delete-confirm");
    }
    if (wants(feature + "/create") || wants("7.0/discard")) {
      await open();
      await button(page, "新規登録").click();
      await snap("create");
      if (wants("7.0/discard")) {
        await page.locator(".list-editor").getByRole("textbox", { name: "件名" }).fill("確認事項");
        await button(page, "取消").click();
        await shot("7.0/discard");
      }
    }
  });
}

export const rootfront = {
  entry, home: signedIn(home), settings: signedIn(settings), admin: signedIn(settings),
  denied: signedIn(async ({ page, shot }) => {
    await shot("7.3/no-access");
    await page.goto("/healthinfo");
    await shot("7.0/no-access");
  }),
  reader: list("healthinfo", "7.5", "健康情報"),
  account: list("account", "7.4", "一般利用者"),
  healthinfo: list("healthinfo", "7.5", "健康情報"),
  news: list("news", "7.6", "お知らせ"),
  note: list("note", "7.7", "メモ"),
  inquiry: list("inquiry", "7.8", "問い合わせ"),
  apidata: list("apidata", "7.9", "API通信ログ"),
  job: list("job", "7.10", "バッチ実行ログ"),
};
