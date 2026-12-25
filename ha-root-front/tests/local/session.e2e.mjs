import { expect, test } from "@playwright/test";
import { editDashboardUser } from "../e2e/edit-dashboard-user.mjs";

test("local の管理 API でセッションを復元し、更新とログアウトを行う", async ({ page, baseURL }) => {
  const api = "http://localhost:8082/api/root/";
  await page.route("**/*", (route) => {
    const url = route.request().url();
    return url.startsWith(baseURL + "/") || url.startsWith(api) ? route.continue() : route.abort();
  });
  await page.goto("/login");
  await page.getByLabel("ログインID").fill("42");
  await page.getByLabel("パスワード", { exact: true }).fill(process.env.ROOT_E2E_PASSWORD);
  await page.getByRole("button", { name: "ログイン", exact: true }).click();
  await expect(page).toHaveURL("/");
  const cookie = (await page.context().cookies(api)).find((item) => item.name === "ROOTSESSION");
  expect(cookie && [cookie.httpOnly, cookie.secure, cookie.sameSite, cookie.path]).toEqual([
    true, false, "Lax", "/api/root",
  ]);

  await page.getByRole("navigation", { name: "メインメニュー" }).getByRole("link", { name: "一般利用者" }).click();
  await expect(page).toHaveURL("/account");
  await page.reload();
  await expect(page.getByRole("row", { name: /before@example\.invalid/ })).toBeVisible();
  const rejected = await page.evaluate(async (url) => {
    const result = await fetch(url, {
      method: "PUT",
      credentials: "include",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ mail_address: "ignored@example.invalid", password_expire: "2028/01/02" }),
    });
    return result.status;
  }, api + "dashboard_user/21");
  expect(rejected).toBe(403);
  const response = page.waitForResponse((r) => r.url() === api + "dashboard_user/21" && r.request().method() === "PUT");
  await editDashboardUser(page);
  const updated = await response;
  expect(updated.status()).toBe(200);
  expect(updated.headers()["access-control-allow-origin"]).toBe(baseURL);
  expect(updated.headers()["access-control-allow-credentials"]).toBe("true");

  await page.reload();
  await expect(page.getByRole("row", { name: /after@example\.invalid/ })).toBeVisible();
  await page.getByRole("button", { name: "管理者メニュー" }).click();
  const logout = page.waitForResponse((r) => r.url() === api + "logout" && r.request().method() === "POST");
  await page.getByRole("button", { name: "ログアウト" }).click();
  expect((await logout).status()).toBe(204);
  await expect(page).toHaveURL("/login");
  expect((await page.request.get(api + "top")).status()).toBe(401);
});
