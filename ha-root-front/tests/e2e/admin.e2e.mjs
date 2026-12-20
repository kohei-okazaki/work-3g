import { expect, test } from "@playwright/test";
import localEnvironment from "../../env.local.js";

const apiBase = new URL(localEnvironment.api_base_url);
const token = "Bearer e2e-test-token";
const credentials = { seq_login_id: "42", password: "e2e-fixture-password" };

async function mockAdminApi(page, appOrigin, { rejectLogin = false } = {}) {
  const cors = {
    "access-control-allow-origin": appOrigin,
    "access-control-allow-methods": "GET, POST, PUT, OPTIONS",
    "access-control-allow-headers": "Authorization, Content-Type",
    "access-control-expose-headers": "Authorization",
  };
  const account = {
    seq_user_id: 21,
    mail_address: "before@example.invalid",
    password_expire: "2028/01/02",
  };
  const received = [];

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

    received.push({
      method,
      path,
      query: url.search,
      authorization: request.headers().authorization,
      body: request.postDataJSON(),
    });
    switch (`${method} ${path}`) {
      case "POST login":
        return rejectLogin
          ? reply({ result: "1" }, 401)
          : reply({ result: "0" }, 200, { authorization: token });
      case "GET user/42":
        return reply({ result: "0", roles: [{ value: "01", label: "照会" }, { value: "02", label: "登録" }] });
      case "GET top":
        return reply({ result: "0", health_info_reg_graph_list: [], account_reg_graph_list: [] });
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
      case "GET account":
        return reply({ result: "0", paging: { current_page_num: 0, total_page: 1 }, account_list: [account] });
      case "PUT account/21":
        Object.assign(account, request.postDataJSON());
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
    { method: "GET", query: "?page=0", authorization: token },
    { method: "GET", query: "?page=1", authorization: token },
  ]);
});

test("未認証時はログインに誘導し、ログイン後は画面からアカウントを更新できる", async ({ page, baseURL }) => {
  const received = await mockAdminApi(page, new URL(baseURL).origin);
  await page.goto("/account");
  await expect(page).toHaveURL("/login");
  expect(received).toEqual([]);

  await signIn(page);
  await expect(page).toHaveURL("/");
  expect(received[0]).toMatchObject({ method: "POST", path: "login", body: credentials });
  expect(received[1]).toMatchObject({ method: "GET", path: "user/42", authorization: token });
  await page.getByRole("link", { name: "アカウント情報一覧" }).click();
  await expect(page).toHaveURL("/account");
  const row = page.getByRole("row", { name: /before@example\.invalid/ });
  await expect(row).toBeVisible();
  await row.getByRole("button").click();
  const edit = page.getByRole("dialog").filter({ hasText: "アカウント情報更新" });
  const mail = edit.getByRole("textbox", { name: "メールアドレス", exact: true });
  await expect(mail).toHaveValue("before@example.invalid");
  await expect(edit.getByLabel("パスワード有効期限", { exact: true })).toHaveValue("2028-01-02");
  await mail.fill("after@example.invalid");
  await edit.getByRole("button", { name: "更新", exact: true }).click();

  const finished = page.getByRole("dialog").filter({ hasText: "アカウント情報 更新処理" });
  await expect(finished).toBeVisible();
  await expect(edit).toBeHidden();
  await expect(page.getByRole("row", { name: /after@example\.invalid/ })).toBeVisible();
  await expect(row).toHaveCount(0);
  expect(received.filter(({ path }) => path.startsWith("account"))).toEqual([
    { method: "GET", path: "account", query: "?page=0", authorization: token, body: null },
    {
      method: "PUT",
      path: "account/21",
      query: "",
      authorization: token,
      body: { mail_address: "after@example.invalid", password_expire: "2028/01/02" },
    },
    { method: "GET", path: "account", query: "?page=0", authorization: token, body: null },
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
