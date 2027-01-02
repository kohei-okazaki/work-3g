import { randomUUID } from "node:crypto";
import { readFile } from "node:fs/promises";
import { join } from "node:path";
import { digest } from "./targets.mjs";

const button = (page, name) => page.getByRole("button", { name, exact: true });
const link = (page, name) => page.getByRole("link", { name, exact: true });
const confirm = page => button(page, "確 認").click();
const submit = page => button(page, "確 定").click();

// DashboardPlaywrightIT の使い捨てメールボックス。識別子は同じ条件なら同じ、秘密値は毎回生成する。
async function account({ page, device, name, shot, done }) {
  const email = "e2e" + digest(name + device).slice(0, 20) + "@example.test";
  const password = randomUUID();
  await page.goto("/accountregist/input");
  await shot("1.4/input");
  if (done()) return;
  await page.getByLabel("メールアドレス").fill(email);
  await page.getByLabel("パスワード", { exact: true }).fill(password);
  await page.getByLabel("確認用パスワード", { exact: true }).fill(password);
  await page.getByText("男性", { exact: true }).click();
  await page.getByLabel("誕生日", { exact: true }).fill("1990/01/01");
  await page.getByLabel("目標体重").fill("60");
  await confirm(page);
  const code = page.getByLabel("確認コード（8桁）");
  await code.waitFor();
  await shot("1.4/confirm");
  if (done()) return;
  await code.fill(await readFile(join(process.env.DASHBOARD_MAILBOX, email), "utf8"));
  await submit(page);
  await page.getByText("メールアドレスの確認が完了しました。").waitFor();
  await shot("1.4/complete");
  return { email, password };
}

async function login(page, { email, password }) {
  await page.goto("/login");
  await page.getByLabel("メールアドレス").fill(email);
  await page.getByLabel("パスワード", { exact: true }).fill(password);
  await button(page, "ログイン").click();
}

// 一連の操作は同じセッションで行い、別シナリオの登録データには依存しない。
const signedIn = flow => async context => {
  const user = await account(context);
  await login(context.page, user);
  if (new URL(context.page.url()).pathname !== "/top") throw new Error("login");
  await context.page.getByRole("heading", { name: "今日の健康記録" }).waitFor();
  await flow({ ...context, ...user });
};

async function upload({ page, shot, done }, weights, composition = []) {
  await button(page, "メニュー").click();
  const menu = page.getByRole("dialog", { name: "メニュー" });
  const user = await menu.getByText(/ユーザID\s*:/).textContent();
  const id = user.match(/\d+/)[0];
  await link(menu, "一括登録").click();
  await shot("1.3/input");
  if (done()) return;
  await page.getByLabel("ファイルを選択").setInputFiles({
    name: "history.csv", mimeType: "text/csv",
    buffer: Buffer.from(weights.map(w => [id, 170, w, ...composition].join(",")).join("\r\n")),
  });
  await button(page, "アップロード").click();
  await page.getByText("登録件数 " + weights.length).waitFor();
  await shot("1.3/confirm");
  // 確認だけの指定でも結合試験の一時ファイルを読み切って後処理を完了する。
  await submit(page);
  await page.getByRole("heading", { name: "健康情報一括登録完了" }).waitFor();
  await shot("1.3/complete");
}

async function overview(context) {
  const { page, shot, wants, done } = context;
  await shot("1.0/top-empty");
  if (wants("1.0/menu") || wants("1.0/base-metabolism")) {
    await button(page, "メニュー").click();
    await shot("1.0/menu");
    if (wants("1.0/base-metabolism")) {
      await button(page, "基礎代謝量").click();
      await shot("1.0/base-metabolism");
    }
    await page.goto("/top");
  }
  if (done()) return;
  // TOP の掲載例は体組成あり、一括登録・照会の掲載例は必須列だけの CSV を使う。
  await upload(context, [66, 65.6, 65.2, 65.5, 65, 64.8, 65.2, 64.9, 64.9, 64.5], [20, 31, 80]);
  await agreeToAnalysis(page);
  await analyze(page, 7);
  await page.goto("/top");
  await shot("1.0/top");
  for (const [key, label] of [["bmi", "BMI"], ["standard-weight", "標準体重"]]) {
    if (!wants("1.0/" + key)) continue;
    await button(page, label + "の説明").click();
    await shot("1.0/" + key);
    await page.keyboard.press("Escape");
  }
  if (wants("1.0/dark")) {
    await button(page, "ダークモード").click();
    await shot("1.0/dark");
  }
}

async function agreeToAnalysis(page) {
  await page.goto("/ai-health/settings");
  await page.locator("input[name=agreed]").check();
  await button(page, "同意して利用を開始").click();
  await link(page, "分析画面へ").waitFor();
}

async function analyze(page, days) {
  await page.goto("/ai-health?days=" + days);
  await page.locator("input[name=confirmed]").check();
  await button(page, "分析を実行").click();
  await page.locator("#ai-result").waitFor();
}

async function aiHealth(context) {
  const { page, shot, done } = context;
  await page.goto("/ai-health/settings");
  await shot("1.14.4/consent");
  if (done()) return;
  await agreeToAnalysis(page);
  await button(page, "定期分析を有効にする").click();
  await button(page, "定期分析を無効にする").waitFor();
  await page.reload();
  await shot("1.14.4/settings");
  if (done()) return;
  await upload(context, [64.5], [20, 31, 80]);
  await page.goto("/workouts/training");
  const entry = page.locator("[data-entry]").first();
  await entry.getByLabel("時間（分）").fill("20");
  await entry.getByLabel("重量（kg）").fill("10");
  await entry.getByLabel("回数").fill("8");
  await button(page, "運動を記録する").click();
  await link(page, "記録を編集").waitFor();
  await page.goto("/nutrition");
  await link(page, "食事を追加").click();
  await addNoodles(page);
  await analyze(page, 7);
  await page.reload();
  await shot("1.14.1/analysis");
  if (done()) return;
  await analyze(page, 30);
  await link(page, "AI分析履歴").click();
  await shot("1.14.2/history");
  if (done()) return;
  await link(page, "詳細を見る").first().click();
  await shot("1.14.3/detail");
}

async function batch(context) {
  const { page, shot, wants, done } = context;
  await upload(context, [64, 65]);
  if (done()) return;
  await page.goto("/healthinforeference/index");
  await shot("1.2/index");
  if (done()) return;
  const search = async end => {
    await page.locator("#fromHealthInfoRegDate").fill("2000/01/01");
    await page.locator("#toHealthInfoRegDate").fill(end);
    await button(page, "検 索").click();
  };
  if (wants("1.2/search-empty")) {
    await search("2000/01/02");
    await shot("1.2/search-empty");
  }
  if (wants("1.2/result") || wants("1.2/detail")) {
    await search("2099/12/31");
    await shot("1.2/result");
    if (wants("1.2/detail")) {
      await link(page, "詳細").first().click();
      await shot("1.2/detail");
    }
  }
  if (done()) return;
  await page.goto("/healthinforeference/detail?seqHealthInfoId=98765");
  await shot("1.2/detail-empty");
}

async function settings({ page, password, shot, name, done }) {
  await page.goto("/accountsetting/input");
  const withdraw = name === "withdraw";
  if (!withdraw) await page.locator("#mailAddress").fill("sample@example.com");
  await shot("1.4.1/input");
  if (done()) return;
  await page.locator("#currentPassword").fill(password);
  await page.locator("#password").fill(randomUUID());
  if (withdraw) await page.locator("#deleteFlagTrue").check();
  else await page.locator("#goalWeight").fill("61");
  await confirm(page);
  if (withdraw) return shot("1.4.1/withdraw-confirm");
  await shot("1.4.1/confirm");
  if (done()) return;
  await submit(page);
  await page.getByText(/ユーザの更新が正常に完了しました/).waitFor();
  await shot("1.4.1/complete");
}

async function recovery({ page, shot, done }) {
  await page.goto("/accountrecovery/edit/12");
  await shot("1.11/recovery-denied");
  if (done()) return;
  await link(page, "パスワード再設定を申し込む").click();
  await shot("1.7/request");
  if (done()) return;
  await page.getByLabel("メールアドレス").fill("recovery@example.test");
  await button(page, "メール送信").click();
  await shot("1.7/accepted");
  if (done()) return;
  // 結合試験の回復サービスだけが受け付ける架空のリンク。検証後の転送先で取得する。
  await page.goto("/accountrecovery/edit/12?token=example-link");
  await shot("1.7/edit");
  if (done()) return;
  const password = randomUUID();
  await page.locator("#password").fill(password);
  await page.locator("#confirmPassword").fill(password);
  await confirm(page);
  await shot("1.7/confirm");
  if (done()) return;
  await submit(page);
  await page.getByRole("alert").filter({ hasText: "パスワードが更新されました" }).waitFor();
  await shot("1.7/complete");
}

async function workout({ page, shot, done }) {
  await page.goto("/workouts");
  await shot("1.10/empty");
  await link(page, "運動登録").click();
  await shot("1.10/input");
  await page.getByText("自分の種目を追加").click();
  await shot("1.10/add-exercise");
  if (done()) return;
  await page.goto("/workouts/training");
  const first = page.locator("[data-entry]").first();
  await first.getByLabel("時間（分）").fill("20");
  await first.getByLabel("重量（kg）").fill("60");
  await first.getByLabel("回数").fill("5");
  await button(page, "＋ セットを追加").click();
  await first.getByLabel("重量（kg）").last().fill("50");
  await first.getByLabel("回数").last().fill("8");
  await button(page, "＋ 種目を追加").click();
  const walk = page.locator("[data-entry]").last();
  await walk.locator("[name=exercise]").selectOption({ label: "ウォーキング ・ ウォーキング" });
  await walk.getByLabel("時間（分）").fill("15");
  await walk.getByLabel("歩数", { exact: true }).fill("1500");
  await walk.getByLabel("消費量（kcal）", { exact: true }).fill("45");
  await walk.getByLabel("カロリー区分").selectOption("ESTIMATED");
  await shot("1.10/training");
  if (done()) return;
  await button(page, "運動を記録する").click();
  await link(page, "記録を編集").waitFor();
  await shot("1.10/detail");
  const original = page.url();
  await link(page, "記録を編集").click();
  await shot("1.10/edit");
  await page.goto(original);
  await page.getByText("記録を削除", { exact: true }).click();
  await shot("1.10/delete-confirm");
  await page.goto("/workouts");
  await shot("1.10/history");
  await page.goto("/workouts/analysis");
  await shot("1.10/analysis");
  await page.goto("/workouts?page=invalid");
  await shot("1.10/invalid");
}

async function meal({ page, shot, done, wants }) {
  await page.goto("/meals");
  await shot("1.13.4/empty");
  await link(page, "食事を記録").click();
  await shot("1.13.3/input");
  if (done()) return;
  await page.getByLabel("食事区分").selectOption("LUNCH");
  await page.getByLabel("メモ", { exact: true }).fill("試験用");
  await button(page, "食品を検索して追加").click();
  await shot("1.13.1/choose");
  await page.getByRole("link", { name: /試験ごはん.*炊き/ }).click();
  await page.getByLabel("可食部の重量（g）").fill("150");
  await shot("1.13.2/add");
  if (done()) return;
  await button(page, "食事に追加").click();
  await button(page, "よく利用する食品に登録").click();
  await button(page, "食品を検索して追加").click();
  await page.getByRole("link", { name: /試験うどん.*ゆで/ }).click();
  await button(page, "食事に追加").click();
  await shot("1.13.3/items");
  if (wants("1.13.3/weight-error")) {
    await page.locator("#weight0").fill("0");
    await button(page, "下へ").click();
    await shot("1.13.3/weight-error");
    if (done()) return;
    await page.locator("#weight1").fill("150");
    await button(page, "上へ").click();
  }
  await button(page, "食事内容を確認").click();
  await shot("1.13.3/confirm");
  if (done()) return;
  await button(page, "食事を保存").click();
  await shot("1.13.4/history");
  await page.getByText("明細とメモを見る").click();
  await shot("1.13.4/detail");
  await link(page, "編集する").click();
  await shot("1.13.3/edit");
  await page.goto("/meals");
  await page.getByText("食事を削除").first().click();
  await shot("1.13.4/delete-confirm");
}

async function addNoodles(page) {
  await button(page, "食品を検索して追加").click();
  await page.getByRole("link", { name: /試験うどん.*ゆで/ }).click();
  await page.getByLabel("可食部の重量（g）").fill("200");
  await button(page, "換算する").click();
  await button(page, "食事に追加").click();
  await button(page, "食事内容を確認").click();
  await button(page, "食事を保存").click();
  await page.locator("#energy output").filter({ hasText: "190 kcal" }).waitFor();
}

async function nutrition({ page, shot, done, wants }) {
  await page.goto("/nutrition");
  await shot("1.13.5/empty");
  if (done()) return;
  await link(page, "目標を設定").click();
  await shot("1.13.6/input");
  if (done()) return;
  const energy = page.getByLabel("摂取カロリー", { exact: true });
  const protein = page.getByLabel("たんぱく質", { exact: true });
  const fat = page.getByLabel("脂質", { exact: true });
  await energy.fill("0");
  await protein.fill("3.25");
  await fat.fill("10");
  await button(page, "目標を保存").click();
  await shot("1.13.6/input-error");
  if (done()) return;
  await energy.fill("200");
  await protein.fill("5");
  await button(page, "目標を保存").click();
  await link(page, "食事を追加").click();
  await addNoodles(page);
  // 登録直後の通知を含めず、記録のある日を開いた状態で撮影する。
  await page.goto("/nutrition");
  await page.locator("#energy").filter({ hasText: "-10 kcal" }).waitFor();
  await shot("1.13.5/day");
  for (const period of ["week", "month"]) {
    if (!wants("1.13.5/" + period)) continue;
    await page.getByLabel("集計期間").selectOption(period.toUpperCase());
    await button(page, "表示する").click();
    await shot("1.13.5/" + period);
  }
  if (done()) return;
  await link(page, "目標を設定").click();
  for (const input of [energy, protein, fat]) await input.fill("");
  await button(page, "目標を保存").click();
  await shot("1.13.6/clear-confirm");
}

export const dashboard = {
  async signup(context) {
    const { page, shot, wants, done } = context;
    await page.goto("/login");
    await shot("1.0/login");
    if (wants("1.0/help")) {
      await button(page, "ヘルプ").click();
      await shot("1.0/help");
    }
    if (done()) return;
    const user = await account(context);
    if (wants("1.0/login-error")) {
      await login(page, { email: user.email, password: randomUUID() });
      await shot("1.0/login-error");
    }
  },
  recovery,
  overview: signedIn(overview),
  aiHealth: signedIn(aiHealth),
  batch: signedIn(batch),
  settings: signedIn(settings),
  withdraw: signedIn(settings),
  workout: signedIn(workout),
  meal: signedIn(meal),
  nutrition: signedIn(nutrition),
  health: signedIn(async ({ page, shot, wants, done }) => {
    await page.goto("/healthinfo/input");
    await shot("1.1/input");
    if (done()) return;
    const height = page.getByLabel("身長", { exact: true });
    const weight = page.getByLabel("体重", { exact: true });
    if (wants("1.1/input-error")) {
      await height.fill("301");
      await weight.fill("64");
      await confirm(page);
      await shot("1.1/input-error");
      if (done()) return;
      await page.goto("/healthinfo/input");
    }
    if (wants("1.1/composition-error")) {
      await height.fill("170");
      await weight.fill("64");
      await page.locator("#muscleMass").fill("65");
      await confirm(page);
      await shot("1.1/composition-error");
      if (done()) return;
      await page.goto("/healthinfo/input");
    }
    await height.fill("170");
    await weight.fill("64");
    await confirm(page);
    await shot("1.1/confirm");
    if (!wants("1.1/complete")) return;
    await submit(page);
    await shot("1.1/complete");
  }),
  key: signedIn(async ({ page, shot, password, wants }) => {
    await page.goto("/accountsetting/api-key");
    await shot("1.4.2/index");
    if (!wants("1.4.2/revoked")) return;
    await page.getByLabel("現在のパスワード").fill(password);
    await page.getByLabel("失効させる").check();
    await button(page, "選択した操作を実行").click();
    await shot("1.4.2/revoked");
  }),
  calorie: signedIn(async ({ page, shot }) => {
    await page.goto("/caloriecalc/index");
    await shot("1.5/input");
    await button(page, "生活活動代謝について").click();
    await shot("1.5/activity");
    await page.keyboard.press("Escape");
    await page.locator("#height").fill("170");
    await page.locator("#weight").fill("65");
    await page.locator("#lifeWorkMetabolism").fill("500");
    await button(page, "計 算").click();
    await shot("1.5/result");
    await button(page, "1日のカロリーの計算方法").click();
    await shot("1.5/method");
  }),
  news: signedIn(async ({ page, shot }) => {
    await page.goto("/news/list");
    await shot("1.6/list");
    await page.getByRole("button", { name: /テスト用のお知らせ/ }).click();
    await shot("1.6/detail");
  }),
  lung: signedIn(async ({ page, shot }) => {
    await page.goto("/breathingcapacity/index");
    await shot("1.8/input");
    await page.locator("#height").fill("170");
    await button(page, "計 算").click();
    await shot("1.8/result");
  }),
  inquiry: signedIn(async ({ page, shot, done }) => {
    await page.goto("/inquiry/input");
    await shot("1.9/input");
    if (done()) return;
    await page.locator("#title").fill("記録の確認方法について");
    await page.getByLabel("問い合わせカテゴリー").selectOption({ label: "操作方法" });
    await page.getByLabel("問い合わせ内容").fill("以前の記録を日付で絞り込む方法を教えてください。");
    await confirm(page);
    await shot("1.9/confirm");
    if (done()) return;
    await submit(page);
    await shot("1.9/complete");
  }),
  errors: signedIn(async ({ page, shot }) => {
    await page.goto("/healthinforeference/detail");
    await shot("1.11/error");
  }),
  food: signedIn(async ({ page, shot }) => {
    await page.goto("/foods");
    await shot("1.13.1/search");
    await page.getByLabel("食品名").fill("該当なし");
    await button(page, "検索").click();
    await shot("1.13.1/empty");
    await page.getByLabel("食品名").fill("ごはん");
    await page.getByLabel("食品群").selectOption("01");
    await button(page, "検索").click();
    await shot("1.13.1/result");
    await page.getByRole("link", { name: /試験ごはん.*炊き/ }).click();
    await shot("1.13.2/detail");
    await page.getByLabel("可食部の重量（g）").fill("150");
    await button(page, "換算する").click();
    await shot("1.13.2/converted");
  }),
};
