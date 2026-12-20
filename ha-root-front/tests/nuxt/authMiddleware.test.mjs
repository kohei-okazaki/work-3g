import { useNuxtApp, useRouter, useState } from "#imports";
import { expect, vi } from "vitest";
import { test } from "./apiRequest.mjs";
import authMiddleware from "../../middleware/auth.global.js";

function runMiddleware(path, meta = {}) {
  const router = useRouter();
  const push = vi.spyOn(router, "push").mockResolvedValue(undefined);
  const target = { ...router.resolve(path), meta };
  return { result: useNuxtApp().runWithContext(() => authMiddleware(target)), push };
}

test.each([
  ["ログイン", "/login", {}],
  ["管理ユーザ作成", "/user/entry", {}],
  ["認証不要のルート", "/note", { auth: false }],
])("未ログインでも%sへの遷移を許可する", async (_name, path, meta) => {
  const { result, push } = runMiddleware(path, meta);
  expect(await result).toBeUndefined();
  expect(push).not.toHaveBeenCalled();
});

test.for([
  ["保存値なし", null],
  ["不正なJSON", "{"],
  ["旧形式", JSON.stringify({ seq_login_id: "42", token: "obsolete" })],
  ["旧ストア形式", JSON.stringify({ auth: { seq_login_id: "42", token: "obsolete" } })],
])("%sでセッションがなければログインへ移動する", async ([_label, persisted], { apiRequest, sessionRequest }) => {
  if (persisted) localStorage.setItem("vuex", persisted);
  const { result, push } = runMiddleware("/inquiry");
  await result;
  expect(sessionRequest).toHaveBeenCalledTimes(1);
  expect(apiRequest).not.toHaveBeenCalled();
  expect(push).toHaveBeenCalledExactlyOnceWith("/login");
  expect(useState("auth").value.seq_login_id).toBe("");
});

test("再読込で API が確認した本人と権限だけを復元する", async ({ apiRequest, sessionRequest }) => {
  const session = { seq_login_id: "42", roles: [{ value: "01", label: "照会" }] };
  sessionRequest.mockResolvedValueOnce({ data: { ...session, csrf_token: "masked-csrf" } });
  const { result, push } = runMiddleware("/inquiry");
  await result;
  expect(sessionRequest.mock.lastCall[0].withCredentials).toBe(true);
  expect(apiRequest).not.toHaveBeenCalled();
  expect(useState("auth").value).toEqual(session);
  expect(push).not.toHaveBeenCalled();
  await runMiddleware("/account").result;
  expect(sessionRequest).toHaveBeenCalledTimes(1);
});

test("セッション確認の通信失敗で保護画面を表示しない", async ({ apiRequest, sessionRequest }) => {
  sessionRequest.mockRejectedValueOnce(new Error("offline"));
  const { result, push } = runMiddleware("/inquiry");
  await result;
  expect(apiRequest).not.toHaveBeenCalled();
  expect(push).toHaveBeenCalledExactlyOnceWith("/login");
});
