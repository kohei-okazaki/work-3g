import { expect, test } from "@playwright/test";
import { listResponses } from "./listResponses.mjs";
import localEnvironment from "../../env.local.js";
import { editDashboardUser } from "./edit-dashboard-user.mjs";

const apiBase = new URL(localEnvironment.api_base_url);
const anonymousCsrf = "e2e-before-login";
const signedInCsrf = "e2e-after-login";
const credentials = { seq_login_id: "42", password: "e2e-fixture-password" };
const defaultRoles = [{ value: "01", label: "照会" }, { value: "02", label: "登録" }];

async function mockAdminApi(page, appOrigin, { rejectLogin = false, roles = defaultRoles, respond } = {}) {
  const cors = {
    "access-control-allow-origin": appOrigin,
    "access-control-allow-methods": "GET, POST, PUT, DELETE, OPTIONS",
    "access-control-allow-headers": "X-CSRF-TOKEN, Content-Type",
    "access-control-allow-credentials": "true",
  };
  const dashboardUser = {
    seq_user_id: 21,
    mail_address: "before@example.invalid",
    password_expire: "2028/01/02",
  };
  const received = [];
  const sessionCookie = (id) => ({
    "set-cookie": `ROOTSESSION=${id}; HttpOnly; SameSite=Lax; Path=/api/root${id ? "" : "; Max-Age=0"}`,
  });

  await page.route("**/*", async (route) => {
    const request = route.request();
    const url = new URL(request.url());
    if (url.origin === appOrigin) {
      return route.continue();
    }
    if (!url.href.startsWith(apiBase.href)) {
      return route.abort();
    }
    const method = request.method();
    const path = url.pathname.slice(apiBase.pathname.length);
    const reply = (json, status = 200, headers = {}) =>
      route.fulfill({ status, json, headers: { ...cors, ...headers } });
    if (method === "OPTIONS") {
      return route.fulfill({ status: 204, headers: cors });
    }

    const headers = await request.allHeaders();
    const loggedIn = headers.cookie?.includes("ROOTSESSION=signed-in");
    expect(headers.authorization).toBeUndefined();
    if (method === "GET") {
      expect(headers["x-csrf-token"]).toBeUndefined();
    } else {
      expect(headers["x-csrf-token"]).toBe(loggedIn ? signedInCsrf : anonymousCsrf);
    }
    if (path === "session") {
      return loggedIn
        ? reply({ seq_login_id: "42", csrf_token: signedInCsrf, roles })
        : reply({ csrf_token: anonymousCsrf, roles: [] }, 200, sessionCookie("anonymous"));
    }
    if (method === "POST" && (path === "login" || path === "user")) {
      expect(headers.cookie).toContain("ROOTSESSION=anonymous");
    } else if (!loggedIn) {
      return reply({}, 401);
    }
    received.push({
      method,
      path,
      query: url.search,
      authenticated: Boolean(loggedIn),
      body: request.postDataJSON(),
    });
    const response = respond?.(received.at(-1));
    if (response) return reply(response);
    switch (`${method} ${path}`) {
      case "POST user":
        return reply({ result: "0", seq_login_id: 42 });
      case "POST login":
        return rejectLogin
          ? reply({ result: "1" }, 401)
          : route.fulfill({ status: 200, headers: { ...cors, ...sessionCookie("signed-in") } });
      case "POST logout":
        return route.fulfill({ status: 204, headers: { ...cors, ...sessionCookie("") } });
      case "GET top":
        return reply({ result: "0", health_info_reg_graph_list: [], user_reg_graph_list: [] });
      case "GET top/summary":
        return reply({
          result: "0", dashboard_user_count: 0, health_info_count: 0,
          api_error_count: 0, failed_job_count: 0,
        });
      case "GET top/recent":
        return reply({ result: "0", inquiry_list: [], job_list: [], api_error_list: [] });
      case "GET top/apidata":
        return reply({ result: "0", api_log_graph_list: [] });
      case "GET inquiry/notice":
        return reply({ result: "0", count: 0 });
      case "GET job": {
        const currentPage = Number(url.searchParams.get("page"));
        const jobs = Array.from({ length: currentPage === 0 ? 30 : 1 }, (_, index) => {
          const id = currentPage * 30 + index + 1;
          return {
            job_instance_id: id,
            job_name: `日次集計${id}`,
            start_time: "2028/02/29 01:00:00",
            end_time: "2028/02/29 01:00:10",
            status: id === 30 ? "FAILED" : "COMPLETED",
            ...(id === 30 && { parameter_list: [{ name: "day", value: "01" }, { name: "area", value: "A" }] }),
          };
        });
        return reply({
          result: "0",
          job_list: jobs,
          paging: { current_page_num: currentPage, total_record_num: 31, total_page: 2, record_per_page: 30 },
        });
      }
      case "GET inquiry/status":
        return reply({ result: "0", statuses: [{ label: "未対応", value: "00" }] });
      case "GET roles":
        return reply({ result: "0", roles: [{ value: "01", label: "照会" }] });
      case "GET user/42":
        return reply({ result: "0", seq_login_id: 42, password_expire: "2028/01/02", delete_flag: "0" });
      case "GET news":
        return reply({
          result: "0",
          paging: { current_page_num: 0, total_page: 1 },
          news_list: [{
            seq_news_info_id: 23, title: "お知らせ", date: "2028/01/02",
            tag: { color: "red", name: "注意" },
            detail: '<strong style="display:none" onclick="return false">掲載内容</strong><input name="dummy">',
          }],
        });
      case "GET apidata":
      case "GET healthinfo":
      case "GET note":
      case "GET inquiry": {
        const lists = { apidata: "api_log", healthinfo: "health_info" };
        return reply({ result: "0", paging: { current_page_num: 0, total_page: 1 }, [`${lists[path] ?? path}_list`]: [] });
      }
      case "GET dashboard_user":
        return reply({ result: "0", paging: { current_page_num: 0, total_page: 1 }, user_list: [dashboardUser] });
      case "PUT dashboard_user/21":
        Object.assign(dashboardUser, request.postDataJSON());
        return reply({ result: "0" });
      default:
        await route.abort();
        throw new Error(`未設定のAPIリクエスト: ${method} ${path}`);
    }
  });
  return received;
}

async function signIn(page) {
  await page.getByLabel("ログインID", { exact: true }).fill(credentials.seq_login_id);
  await page.getByLabel("パスワード", { exact: true }).fill(credentials.password);
  await page.getByRole("button", { name: "ログイン", exact: true }).click();
}

function mainMenu(page) {
  return page.getByRole("navigation", { name: "メインメニュー" });
}

async function expectNoHorizontalScroll(page) {
  await expect.poll(() => page.evaluate(() => {
    const root = document.documentElement;
    return root.scrollWidth - root.clientWidth;
  })).toBe(0);
}

test("運用概要で月別推移を独立して切り替え、失敗した集計と通知を再取得する", async ({ page, baseURL }) => {
  let count = 12;
  let fail = true;
  const received = await mockAdminApi(page, baseURL, {
    respond({ path, query }) {
      if (path === "inquiry/notice") return { result: "0", count };
      if (path === "top/summary") {
        return fail ? { result: "1" } : {
          result: "0", dashboard_user_count: 12345, health_info_count: 456,
          api_error_count: 10, failed_job_count: 2,
        };
      }
      if (path === "top/recent") return {
        result: "0",
        inquiry_list: [{
          seq_inquiry_mng_id: 120, title: "受付の確認", status: { value: "00", label: "未対応" },
          reg_date: "2024/02/29 12:00:00",
        }],
        job_list: [{ job_name: "日次集計", status: "STARTED", start_time: "2024/02/29 12:00:00", end_time: null }],
        api_error_list: [{ api_name: "照会", http_method: "GET", http_status: 599, request_date: "2024/02/29 12:00:00" }],
      };
      if (path === "top/apidata" && query === "?date=202402") return {
        result: "0", api_log_graph_list: [{ date: "2024/02/29", count: 1234 }],
      };
    },
  });
  await page.goto("/login");
  await signIn(page);
  const metrics = page.locator(".metric-card");
  const alerts = mainMenu(page).locator(".notice-count");
  await expect(metrics).toHaveCount(5);
  await expect(metrics.nth(2)).toContainText(/12\s*件/);
  await expect(alerts).toHaveText("12");
  await expect(page.locator(".recent-card")).toHaveText([/受付の確認/, /実行中/, /599/]);
  await expect(metrics.first()).toContainText("取得失敗");
  fail = false;
  await metrics.first().getByRole("button", { name: "再試行" }).click();
  await expect(metrics.locator("strong")).toHaveText(["12,345", "456", "12", "10", "2"]);
  const graphs = page.locator(".monthly-graph");
  await expect(graphs.nth(2)).toContainText("対象期間は0件です");
  const before = received.length;
  await page.getByLabel("API通信件数の対象年月").fill("2024-02");
  await expect(graphs.nth(2)).toContainText("1,234件");
  await graphs.nth(2).locator("summary").click();
  await expect(graphs.nth(2).locator("tbody tr")).toHaveCount(29);
  await expect(graphs.nth(2).locator("tbody tr").last()).toContainText("1,234件");
  expect(received.slice(before)).toMatchObject([{ path: "top/apidata", query: "?date=202402" }]);
  expect(received.filter(r => r.path === "inquiry/notice")).toHaveLength(1);
  count = 0;
  await page.getByRole("button", { name: "更新", exact: true }).click();
  await expect(metrics.nth(2)).toContainText(/0\s*件/);
  await expect(alerts).toHaveCount(0);
  await expect(page.getByLabel("API通信件数の対象年月")).toHaveValue("2024-02");
  await expect(page.getByText(/最終取得.*日本時間/)).toBeVisible();
  expect(received.filter(r => r.path === "inquiry/notice")).toHaveLength(2);
});

test("明暗テーマの運用概要で画面幅に合わせて列数が変わり、スマートフォンでも各一覧を開ける", async ({ page, baseURL }) => {
  await mockAdminApi(page, baseURL);
  await page.goto("/login");
  await signIn(page);
  const metrics = page.locator(".metric-card");
  await expect(metrics.locator("strong")).toHaveCount(5);
  for (const [width, columns] of [[1440, 5], [1280, 5], [1279, 3], [960, 3], [959, 2], [600, 2], [375, 1]]) {
    if (width === 960) await page.getByRole("button", { name: "ダークモードに切り替え" }).click();
    await page.setViewportSize({ width, height: 800 });
    await expect.poll(() => metrics.evaluateAll(cards =>
      new Set(cards.map(card => card.getBoundingClientRect().left)).size)).toBe(columns);
    await expectNoHorizontalScroll(page);
  }
  await expect(page.locator(".v-application")).toHaveClass(/v-theme--dark/);
  for (const path of ["/account", "/healthinfo", "/inquiry", "/apidata", "/job"]) {
    await metrics.locator(`a[href="${path}"]`).click();
    await expect(page).toHaveURL(path);
    await page.goBack();
    await expect(page).toHaveURL("/");
  }
});

test("バッチ実行ログで30件目の起動引数を確認し最終ページへ移動できる", async ({ page, baseURL }) => {
  const received = await mockAdminApi(page, new URL(baseURL).origin);
  await page.goto("/login");
  await signIn(page);
  await expect(page).toHaveURL("/");
  await mainMenu(page).getByRole("link", { name: "バッチ実行ログ" }).click();

  const rows = page.locator("tbody tr");
  await expect(rows).toHaveCount(30);
  await expect(rows.last()).toContainText("日次集計30");
  await expect(rows.last()).toContainText("FAILED");
  await expect(rows.last()).toContainText("day=01");
  await expect(rows.last()).toContainText("area=A");
  await page.locator(".v-pagination button").filter({ hasText: /^2$/ }).click();
  await expect(rows).toHaveCount(1);
  await expect(rows.first()).toContainText("日次集計31");
  await expect(rows.first()).toContainText("COMPLETED");
  expect(received.filter(({ path }) => path === "job")).toMatchObject([
    { method: "GET", query: "?page=0", authenticated: true },
    { method: "GET", query: "?page=1", authenticated: true },
  ]);
});

test("未認証時はログインに誘導し、ログイン後は画面から一般利用者を更新できる", async ({ page, baseURL }) => {
  const received = await mockAdminApi(page, new URL(baseURL).origin);
  await page.goto("/account");
  await expect(page).toHaveURL("/login");
  expect(received).toEqual([]);

  await signIn(page);
  await expect(page).toHaveURL("/");
  expect(received[0]).toMatchObject({ method: "POST", path: "login", body: credentials });
  expect(await page.evaluate(() => localStorage.getItem("vuex"))).toBeNull();
  await mainMenu(page).getByRole("link", { name: "一般利用者" }).click();
  await expect(page).toHaveURL("/account");
  await editDashboardUser(page);
  expect(received.filter(({ path }) => path.startsWith("dashboard_user"))).toEqual([
    { method: "GET", path: "dashboard_user", query: "?page=0", authenticated: true, body: null },
    {
      method: "PUT",
      path: "dashboard_user/21",
      query: "",
      authenticated: true,
      body: { mail_address: "after@example.invalid", password_expire: "2028/01/02" },
    },
    { method: "GET", path: "dashboard_user", query: "?page=0", authenticated: true, body: null },
  ]);
  expect(received).toContainEqual(expect.objectContaining({ method: "POST", path: "login", body: credentials }));
});

test("ログイン時に72文字を超えたら送信せず、上限まで直すと送信する", async ({ page, baseURL }) => {
  const received = await mockAdminApi(page, new URL(baseURL).origin, { rejectLogin: true });
  await page.goto("/login");
  await page.getByLabel("ログインID").fill(credentials.seq_login_id);
  const password = page.getByLabel("パスワード", { exact: true });
  const submit = page.getByRole("button", { name: "ログイン", exact: true });
  const boundary = "🌸".repeat(71) + "末";
  await password.fill(boundary + "a");
  await submit.click();
  await expect(page.getByText("パスワードは72文字以内にしてください")).toBeVisible();
  expect(received).toHaveLength(0);

  await password.fill(boundary);
  await submit.click();
  await expect(page.getByRole("alert").filter({ hasText: "401" })).toBeVisible();
  expect(received.map(({ method, path }) => [method, path])).toEqual([["POST", "login"]]);
  expect(received[0].body.password).toBe(boundary);
});

test("認証を拒否されたときはログイン画面にエラーを表示する", async ({ page, baseURL }) => {
  const received = await mockAdminApi(page, new URL(baseURL).origin, { rejectLogin: true });
  await page.goto("/login");

  await page.getByLabel("ログインID", { exact: true }).fill(credentials.seq_login_id);
  const password = page.getByLabel("パスワード", { exact: true });
  await password.fill(credentials.password);
  await page.getByRole("button", { name: "パスワードを表示" }).press("Enter");
  await expect(password).toHaveAttribute("type", "text");
  await page.getByRole("button", { name: "パスワードを隠す" }).press("Space");
  await expect(password).toHaveAttribute("type", "password");
  await password.press("Enter");

  const alert = page.getByRole("alert").filter({ hasText: "401" });
  await expect(alert).toBeVisible();
  await expect(alert).toContainText("ログインIDまたはパスワード");
  await expect(password).toHaveValue("");
  await expect(page).toHaveURL("/login");
  await expect(page.getByRole("button", { name: "ログイン", exact: true })).toBeEnabled();
  expect(received.map(({ method, path }) => [method, path])).toEqual([["POST", "login"]]);
});

test("4分類のメニューを巡回すると選択中のリンクとパンくずが切り替わる", async ({ page, baseURL }) => {
  await mockAdminApi(page, new URL(baseURL).origin);
  await page.goto("/login");
  await signIn(page);
  const menu = mainMenu(page);
  for (const category of ["概要", "運用管理", "データ管理", "システム"]) {
    await expect(menu.getByText(category, { exact: true })).toBeVisible();
  }
  for (const [name, path] of [
    ["問い合わせ", "/inquiry"],
    ["お知らせ", "/news"],
    ["メモ", "/note"],
    ["一般利用者", "/account"],
    ["健康情報", "/healthinfo"],
    ["API通信ログ", "/apidata"],
    ["バッチ実行ログ", "/job"],
    ["運用概要", "/"],
  ]) {
    const link = menu.getByRole("link", { name, exact: true });
    await link.click();
    await expect(page).toHaveURL(path);
    await expect(link).toHaveAttribute("aria-current", "page");
    await expect(menu.locator('[aria-current="page"]')).toHaveCount(1);
    await expect(page.getByRole("navigation", { name: /パンくず/ })).toContainText(name);
  }
});

test("サイドバーは幅に応じて展開・縮小・ドロワーに切り替わり、キーで操作できる", async ({ page, baseURL }) => {
  await mockAdminApi(page, new URL(baseURL).origin);
  await page.setViewportSize({ width: 1280, height: 800 });
  await page.goto("/login");
  await signIn(page);
  const menu = mainMenu(page);
  const category = menu.getByText("運用管理", { exact: true });
  const collapse = page.getByRole("button", { name: "サイドバーを縮小" });
  const expand = page.getByRole("button", { name: "サイドバーを展開" });
  await expect(category).toBeVisible();
  await collapse.press("Enter");
  await expect(category).toBeHidden();
  await menu.getByRole("link", { name: "メモ", exact: true }).hover();
  await expect(page.getByRole("tooltip").filter({ hasText: "メモ" })).toBeVisible();
  await expand.click();
  await expect(category).toBeVisible();

  for (const width of [1279, 960]) {
    await page.setViewportSize({ width, height: 800 });
    await expect(expand).toBeVisible();
    await expect(category).toBeHidden();
  }
  await page.setViewportSize({ width: 959, height: 800 });
  const open = page.getByRole("button", { name: "メニューを開く" });
  await expect(menu).not.toBeInViewport();
  await open.press("Enter");
  await expect(category).toBeInViewport();
  await expect(page.locator("#sidebar").getByRole("button", { name: "メニューを閉じる" })).toBeFocused();
  await expect(page.locator("header.console-header")).toHaveJSProperty("inert", true);
  await page.keyboard.press("Escape");
  await expect(menu).not.toBeInViewport();
  await expect(open).toBeFocused();

  await page.setViewportSize({ width: 375, height: 760 });
  await open.click();
  await menu.getByRole("link", { name: "バッチ実行ログ" }).click();
  await expect(page).toHaveURL("/job");
  await expect(menu).not.toBeInViewport();
  await expect(page.locator("tbody tr")).toHaveCount(30);
  await expectNoHorizontalScroll(page);
  await page.setViewportSize({ width: 600, height: 760 });
  await expectNoHorizontalScroll(page);
  const badge = page.getByText("LOCAL", { exact: true });
  await expect(badge).toBeVisible();
  expect(await badge.evaluate((element) => element.clientHeight)).toBeLessThan(32);
});

test("環境をログイン前後に表示し、テーマを再読み込み後も復元する", async ({ page, baseURL }) => {
  await mockAdminApi(page, new URL(baseURL).origin);
  await page.goto("/login");
  const badge = page.getByText("LOCAL", { exact: true });
  await expect(badge).toBeVisible();
  await signIn(page);
  await expect(page).toHaveURL("/");
  await expect(badge).toBeVisible();
  const dark = page.getByRole("button", { name: "ダークモードに切り替え" });
  await dark.click();
  await expect(page.locator(".v-application")).toHaveClass(/v-theme--dark/);
  expect(await page.evaluate(() => localStorage.getItem("themeDark"))).toBe("true");
  await page.reload();
  await expect(page.locator(".v-application")).toHaveClass(/v-theme--dark/);
  await mainMenu(page).getByRole("link", { name: "一般利用者" }).click();
  await page.getByRole("button", { name: "一般利用者を編集" }).click();
  const dialog = page.getByRole("dialog").filter({ hasText: "一般利用者情報更新" });
  await expect(dialog.locator(".v-card")).toHaveClass(/v-theme--dark/);
  await expect(dialog.getByRole("textbox", { name: "メールアドレス", exact: true })).toBeVisible();
  await dialog.getByRole("button", { name: "取消" }).click();
  await expect(dialog).not.toBeVisible();
  await page.getByRole("link", { name: "HA Admin", exact: true }).click();
  await expect(page).toHaveURL("/");
  await page.getByRole("button", { name: "ライトモードに切り替え" }).click();
  await expect(page.locator(".v-application")).toHaveClass(/v-theme--light/);
  expect(await page.evaluate(() => localStorage.getItem("themeDark"))).toBe("false");
});

test("権限不足時は集計を取得せず、本人の設定で権限を変更できない", async ({ page, baseURL }) => {
  const received = await mockAdminApi(page, new URL(baseURL).origin, { roles: [] });
  await page.goto("/login");
  await signIn(page);
  await expect(page.getByText("照会権限がありません。")).toBeVisible();
  expect(received.map(({ path }) => path)).toEqual(["login"]);
  await page.getByRole("button", { name: "管理者メニュー" }).press("Enter");
  await page.getByRole("link", { name: "管理者設定" }).click();
  await expect(page).toHaveURL("/user/edit/42");
  await expect(page.getByLabel("ログインID", { exact: true })).toHaveValue("42");
  await expect(page.getByRole("checkbox", { name: "照会" })).toBeDisabled();
});

test("スマートフォンで長い権限名を表示でき、セッション失効後はログインへ戻る", async ({ page, baseURL }) => {
  const label = "LongRole".repeat(12);
  await mockAdminApi(page, new URL(baseURL).origin, { roles: [{ value: "01", label }] });
  await page.setViewportSize({ width: 360, height: 740 });
  await page.goto("/login");
  await expect(page.getByRole("link", { name: "管理者登録" })).toBeVisible();
  await expectNoHorizontalScroll(page);
  await signIn(page);
  await page.getByRole("button", { name: "管理者メニュー" }).click();
  await expect(page.getByText(label)).toBeVisible();
  await expectNoHorizontalScroll(page);
  await page.keyboard.press("Escape");
  await page.context().clearCookies({ name: "ROOTSESSION" });
  const expired = page.waitForResponse((response) =>
    response.url().startsWith(apiBase.href + "dashboard_user") && response.status() === 401,
  );
  await page.getByRole("button", { name: "メニューを開く" }).click();
  await mainMenu(page).getByRole("link", { name: "一般利用者" }).click();
  await expired;
  await expect(page).toHaveURL("/login");
  await expect(page.getByRole("button", { name: "管理者メニュー" })).toHaveCount(0);
});

test("再読み込みでセッションを復元し、ログアウト後は旧保存値でも保護画面に入れない", async ({ page, baseURL }) => {
  const received = await mockAdminApi(page, new URL(baseURL).origin);
  await page.goto("/login");
  await signIn(page);
  await expect(page).toHaveURL("/");
  const cookie = (await page.context().cookies(apiBase.href)).find((item) => item.name === "ROOTSESSION");
  expect(cookie).toMatchObject({ httpOnly: true, sameSite: "Lax", path: "/api/root" });
  await page.reload();
  await page.getByRole("button", { name: "管理者メニュー" }).click();
  await expect(page.getByRole("button", { name: "ログアウト" })).toBeVisible();
  await page.getByRole("button", { name: "ログアウト" }).click();
  await expect(page).toHaveURL("/login");
  expect(received.at(-1)).toMatchObject({ method: "POST", path: "logout", authenticated: true });
  await page.evaluate(() => localStorage.setItem("vuex", JSON.stringify({ auth: { token: "obsolete" } })));
  await page.goto("/account");
  await expect(page).toHaveURL("/login");
  expect(await page.evaluate(() => localStorage.getItem("vuex"))).toBeNull();
  expect(received.some(({ path }) => path === "dashboard_user")).toBe(false);
});

test("各管理画面への直接アクセスで本人のセッションを復元して照会する", async ({ page, baseURL }) => {
  const received = await mockAdminApi(page, new URL(baseURL).origin);
  await page.goto("/login");
  await signIn(page);
  await expect(page).toHaveURL("/");
  for (const [path, title, requests] of [
    ["/apidata", "API通信ログ一覧", ["apidata"]],
    ["/healthinfo", "健康情報一覧", ["healthinfo"]],
    ["/news", "お知らせ一覧", ["news"]],
    ["/note", "メモ一覧", ["note"]],
    ["/inquiry", "問い合わせ一覧", ["inquiry", "inquiry/status"]],
    ["/user/edit/42", "管理者設定", ["user/42", "roles"]],
  ]) {
    await page.goto(path);
    await expect(page.locator("main")).toContainText(title);
    if (path === "/news") {
      const article = page.locator("tbody strong").filter({ hasText: "掲載内容" });
      await expect(article).toBeVisible();
      await expect(article).not.toHaveAttribute("style");
      await expect(article).not.toHaveAttribute("onclick");
      await expect(page.locator('tbody input[name="dummy"]')).toHaveCount(0);
    }
    for (const request of requests) {
      await expect.poll(() => received).toContainEqual(
        expect.objectContaining({ method: "GET", path: request, authenticated: true }),
      );
    }
  }
  expect(received.find(({ path }) => path === "note").query).toBe("?seq_login_id=42&page=0");
});

test("ログイン前の登録にも匿名セッションと CSRF トークンを使用する", async ({ page, baseURL }) => {
  const received = await mockAdminApi(page, new URL(baseURL).origin);
  await page.setViewportSize({ width: 375, height: 760 });
  await page.goto("/user/entry");
  await expect(page.getByRole("heading", { name: "管理者登録" })).toBeVisible();
  await expect(page.getByText("LOCAL", { exact: true })).toBeVisible();
  await expectNoHorizontalScroll(page);
  await page.getByLabel("パスワード", { exact: true }).fill(credentials.password);
  await page.getByLabel("確認用パスワード", { exact: true }).fill(credentials.password);
  await page.getByRole("button", { name: "作成", exact: true }).click();
  await page.getByRole("button", { name: "確認", exact: true }).click();
  await expect(page.getByText("ログインID = 42")).toBeVisible();
  expect(received).toMatchObject([{ method: "POST", path: "user", authenticated: false }]);
  await page.goto("/account");
  await expect(page).toHaveURL("/login");
});

async function openList(page, baseURL, path, roles = defaultRoles) {
  const received = await mockAdminApi(page, new URL(baseURL).origin, { roles, respond: listResponses() });
  await page.goto("/login");
  await signIn(page);
  await expect(page).toHaveURL("/");
  await page.goto(path);
  await expect(page.getByRole("search", { name: "このページ内で検索" })).toBeVisible();
  return received;
}

test("問い合わせの詳細を閉じると同じ行に戻り、検索0件から次のページへ移動して状態変更できる", async ({ page, baseURL }) => {
  const received = await openList(page, baseURL, "/inquiry");
  const rows = page.locator("tbody tr");
  await expect(rows).toHaveCount(20);
  const trigger = rows.last().getByRole("button", { name: "問い合わせの詳細を表示" });
  await trigger.scrollIntoViewIfNeeded();
  await trigger.focus();
  const scroll = await page.evaluate(() => window.scrollY);
  expect(scroll).toBeGreaterThan(0);
  await trigger.press("Enter");
  const drawer = page.getByRole("dialog", { name: "問い合わせ内容" });
  await expect(drawer).toContainText("確認用の本文19");
  await expect(drawer.getByRole("button", { name: "閉じる" })).toBeFocused();
  const box = await drawer.locator(".v-card").boundingBox();
  expect(box.width).toBe(500);
  expect(box.x + box.width).toBeCloseTo(page.viewportSize().width, 0);
  await page.keyboard.press("Escape");
  await expect(drawer).toBeHidden();
  await expect(trigger).toBeFocused();
  await expect.poll(() => page.evaluate(() => window.scrollY)).toBe(scroll);

  const title = page.getByRole("textbox", { name: "タイトル" });
  await title.fill("別ページ");
  await page.getByRole("tab", { name: "完了" }).click();
  await expect(page.locator("tbody")).toContainText("検索条件に一致するデータはありません");
  await page.locator(".v-pagination button").filter({ hasText: /^2$/ }).click();
  await rows.getByRole("button", { name: "別ページの質問" }).click();
  await expect(drawer).toContainText("確認用の本文20");
  await expect(drawer).not.toContainText("確認用の本文19");
  await drawer.getByRole("button", { name: "閉じる" }).click();
  await expect(title).toHaveValue("別ページ");
  await expect(page.locator(".v-pagination__item--is-active")).toHaveText("2");
  await rows.locator(".status-select").click();
  await page.getByRole("option", { name: "対応中" }).click();
  await expect(page.getByRole("status").filter({ hasText: "ステータスを更新" })).toBeVisible();
  await expect(page.locator(".list-footer")).toContainText("0 / 1 件");
  await page.getByRole("tab", { name: "対応中" }).click();
  await expect(rows).toContainText("42");
  await expect(rows.locator(".v-chip")).toHaveText("対応中");
  expect(received.filter(r => r.path === "inquiry").map(r => r.query)).toEqual(["?page=0", "?page=1", "?page=1"]);
  expect(received.find(r => r.method === "PUT").body).toEqual({ status: "01", seq_login_id: "42" });
  const badge = mainMenu(page).locator(".notice-count");
  await expect(badge).toHaveText("7");
  await rows.locator(".status-select").click();
  await page.getByRole("option", { name: "未対応" }).click();
  await expect(badge).toHaveText("8");
  await expect(page).toHaveURL("/inquiry");
  expect(await page.evaluate(() => JSON.stringify([localStorage, sessionStorage]))).not.toContain("別ページ");
});

test("照会権限だけのスマートフォンでダーク表示の7一覧を操作し、通信の時系列と本文を確認できる", async ({ page, baseURL }) => {
  test.setTimeout(60_000);
  await page.setViewportSize({ width: 375, height: 740 });
  const received = await openList(page, baseURL, "/apidata", [{ value: "01" }]);
  await page.getByRole("button", { name: "ダークモードに切り替え" }).click();
  await page.getByRole("textbox", { name: "API名" }).fill("照会");
  await expect(page.locator("tbody tr")).toHaveCount(1);
  await page.locator("tbody .v-chip").click();
  const panel = page.getByRole("dialog", { name: /情報|詳細|問い合わせ内容/ });
  await expect(panel.locator("li strong")).toHaveText(["#1 受付", "#2 照会"]);
  await expect(panel.locator(".v-card")).toHaveCSS("width", "375px");
  await panel.getByRole("button", { name: "閉じる" }).click();
  await expectNoHorizontalScroll(page);
  for (const path of ["/account", "/healthinfo", "/job", "/inquiry", "/news", "/note"]) {
    await page.goto(path);
    await expect(page.locator(".v-application")).toHaveClass(/v-theme--dark/);
    await expect(page.locator("tbody")).toBeVisible();
    await expect(page.locator(".status-select, .mdi-delete, .mdi-pencil")).toHaveCount(0);
    await expect(page.getByRole("button", { name: "新規登録" })).toHaveCount(0);
    await expectNoHorizontalScroll(page);
    if (path === "/inquiry") {
      await expect(page.getByRole("tab", { name: "完了" })).toBeInViewport({ ratio: 1 });
    }
    if (path === "/note") {
      await expect(page.locator("tbody")).toHaveText("データはありません。");
      continue;
    }
    await page.getByRole("button", { name: /の詳細を表示$/ }).first().click();
    await expect(panel.locator(".detail-fields").first()).toBeVisible();
    if (path === "/news") {
      await expect(panel.locator("strong")).toHaveText("掲載内容");
      await expect(panel.locator("strong[style], strong[onclick], input")).toHaveCount(0);
    }
    await panel.getByRole("button", { name: "閉じる" }).click();
    await expect(panel).toBeHidden();
  }
  expect(received.filter(r => r.method !== "GET").map(r => r.path)).toEqual(["login"]);
});

test("スマートフォンでメモ登録の失敗後も下書きを保ち、再登録、編集、削除できる", async ({ page, baseURL }) => {
  await page.setViewportSize({ width: 390, height: 800 });
  const received = await openList(page, baseURL, "/note");
  await page.getByRole("button", { name: "新規登録" }).click();
  const dialog = page.getByRole("dialog", { name: /メモの|削除確認/ });
  const subject = dialog.getByRole("textbox", { name: "件名" });
  await subject.fill("作業記録");
  await dialog.getByRole("textbox", { name: "本文" }).fill("長い本文を一覧で省略しても詳細で確認できる");
  await dialog.getByRole("button", { name: "登録", exact: true }).click();
  await expect(dialog).toContainText("登録をやり直してください");
  await expect(subject).toHaveValue("作業記録");
  await dialog.getByRole("button", { name: "登録", exact: true }).click();
  await expect(page.getByRole("button", { name: "作業記録" })).toBeVisible();
  await page.getByRole("button", { name: "メモを編集" }).click();
  await subject.fill("完了記録");
  await page.keyboard.press("Escape");
  await page.getByRole("button", { name: "編集を続ける" }).click();
  await expect(subject).toHaveValue("完了記録");
  await dialog.getByRole("button", { name: "更新" }).click();
  await page.getByRole("button", { name: "完了記録" }).click();
  await expect(dialog).toContainText("長い本文を一覧で省略しても詳細で確認できる");
  await dialog.getByRole("button", { name: "閉じる" }).click();
  await page.getByRole("button", { name: "メモを削除" }).click();
  await dialog.getByRole("button", { name: "確認" }).click();
  await expect(page.locator("tbody")).toContainText("データはありません。");
  expect(received.filter(r => r.path.startsWith("note") && r.method !== "GET").map(r => r.method))
    .toEqual(["POST", "POST", "PUT", "DELETE"]);
});

test("健康情報の体組成を解除すると再計算後の値を詳細に表示する", async ({ page, baseURL }) => {
  const received = await openList(page, baseURL, "/healthinfo");
  await page.getByRole("button", { name: "健康情報を編集" }).click();
  const dialog = page.getByRole("dialog", { name: /健康情報/ });
  await dialog.getByRole("textbox", { name: "体重" }).fill("65");
  await dialog.getByRole("textbox", { name: /体脂肪率/ }).fill("");
  await dialog.getByRole("button", { name: "更新" }).click();
  await expect(page.locator("tbody")).toContainText("22.49");
  await page.getByRole("button", { name: "健康情報の詳細を表示" }).click();
  await expect(dialog).toContainText("22.49");
  expect(received.find(r => r.method === "PUT").body).toMatchObject({
    seq_user_id: 21, weight: "65", body_fat_percentage: null, muscle_mass: 42, waist_circumference: 80,
  });
});
