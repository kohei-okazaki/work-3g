import { expect, test } from "@playwright/test";
import localEnvironment from "../../env.local.js";

const apiBase = new URL(localEnvironment.api_base_url);
const anonymousCsrf = "e2e-before-login";
const signedInCsrf = "e2e-after-login";
const credentials = { seq_login_id: "42", password: "e2e-fixture-password" };

async function mockAdminApi(page, appOrigin, { rejectLogin = false } = {}) {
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
        ? reply({ seq_login_id: "42", csrf_token: signedInCsrf, roles: [
            { value: "01", label: "照会" }, { value: "02", label: "登録" },
          ] })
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
        return reply({ result: "0", statuses: [] });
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
  await page.getByLabel("ログインID").fill(credentials.seq_login_id);
  await page.getByLabel("パスワード", { exact: true }).fill(credentials.password);
  await page.getByRole("button", { name: "ログイン", exact: true }).click();
}

test("バッチ実行ログで30件目の起動引数を確認し最終ページへ移動できる", async ({ page, baseURL }) => {
  const received = await mockAdminApi(page, new URL(baseURL).origin);
  await page.goto("/login");
  await signIn(page);
  await expect(page).toHaveURL("/");
  await page.getByRole("link", { name: "バッチ実行ログ一覧" }).click();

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
  await page.getByRole("link", { name: "一般利用者情報一覧" }).click();
  await expect(page).toHaveURL("/account");
  const row = page.getByRole("row", { name: /before@example\.invalid/ });
  await expect(row).toBeVisible();
  await row.getByRole("button").click();
  const edit = page.getByRole("dialog").filter({ hasText: "一般利用者情報更新" });
  const mail = edit.getByRole("textbox", { name: "メールアドレス", exact: true });
  await expect(mail).toHaveValue("before@example.invalid");
  await expect(edit.getByLabel("パスワード有効期限", { exact: true })).toHaveValue("2028-01-02");
  await mail.fill("after@example.invalid");
  await edit.getByRole("button", { name: "更新", exact: true }).click();

  const finished = page.getByRole("dialog").filter({ hasText: "一般利用者情報 更新処理" });
  await expect(finished).toBeVisible();
  await expect(edit).toBeHidden();
  await expect(page.getByRole("row", { name: /after@example\.invalid/ })).toBeVisible();
  await expect(row).toHaveCount(0);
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

  await signIn(page);

  await expect(page.getByRole("alert").filter({ hasText: "401" })).toBeVisible();
  await expect(page).toHaveURL("/login");
  await expect(page.getByRole("button", { name: "ログイン", exact: true })).toBeEnabled();
  expect(received.map(({ method, path }) => [method, path])).toEqual([["POST", "login"]]);
});

test("再読み込みでセッションを復元し、ログアウト後は旧保存値でも保護画面に入れない", async ({ page, baseURL }) => {
  const received = await mockAdminApi(page, new URL(baseURL).origin);
  await page.goto("/login");
  await signIn(page);
  await expect(page).toHaveURL("/");
  const cookie = (await page.context().cookies(apiBase.href)).find((item) => item.name === "ROOTSESSION");
  expect(cookie).toMatchObject({ httpOnly: true, sameSite: "Lax", path: "/api/root" });
  await page.reload();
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
    ["/user/edit/42", "ユーザ編集", ["user/42", "roles"]],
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
  await page.goto("/user/entry");
  await page.getByLabel("パスワード", { exact: true }).fill(credentials.password);
  await page.getByLabel("確認用パスワード", { exact: true }).fill(credentials.password);
  await page.getByRole("button", { name: "作成", exact: true }).click();
  await page.getByRole("button", { name: "確認", exact: true }).click();
  await expect(page.getByText("ログインID = 42")).toBeVisible();
  expect(received).toMatchObject([{ method: "POST", path: "user", authenticated: false }]);
  await page.goto("/account");
  await expect(page).toHaveURL("/login");
});
