import { useNuxtApp, useRouter, useState } from "#imports";
import { expect, test, vi } from "vitest";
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
])("未ログインでも%sへの遷移を許可する", (_name, path, meta) => {
  const { result, push } = runMiddleware(path, meta);
  expect(result).toBeUndefined();
  expect(push).not.toHaveBeenCalled();
});

test.each([
  ["トークンがない", null],
  ["保存データが不正なJSON", "{"],
])("%s場合は保護画面からログイン画面へ誘導する", async (_name, persisted) => {
  if (persisted !== null) localStorage.setItem("vuex", persisted);
  const { result, push } = runMiddleware("/inquiry");
  await result;
  expect(push).toHaveBeenCalledExactlyOnceWith("/login");
});

test.each([
  ["現在の保存形式", { auth: { seq_login_id: "42", token: "Bearer saved-token" } }],
  ["従来の保存形式", { seq_login_id: "42", token: "Bearer saved-token" }],
])("%sから認証状態を復元して保護画面への遷移を許可する", (_name, persisted) => {
  localStorage.setItem("vuex", JSON.stringify(persisted));
  const { result, push } = runMiddleware("/inquiry");

  expect(result).toBeUndefined();
  expect(push).not.toHaveBeenCalled();
  expect(useState("auth").value).toEqual({ seq_login_id: "42", token: "Bearer saved-token", roles: [] });
});
