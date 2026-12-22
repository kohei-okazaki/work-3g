import { useNuxtApp, useRouter, useRuntimeConfig, useState } from "#imports";
import { AxiosError } from "axios";
import { expect, vi } from "vitest";
import { nextTick } from "vue";
import { test } from "./apiRequest.mjs";

const auth = { seq_login_id: "42", roles: [{ value: "01", label: "照会" }] };

function validateForm(form) {
  const { $isValidForm } = useNuxtApp().vueApp.config.globalProperties;
  return $isValidForm(form);
}

test.each([
  ["従来形式のtrue", true, true],
  ["従来形式のfalse", false, false],
  ["Vuetifyの検証成功", { valid: true, errors: [] }, true],
  ["Vuetifyの検証失敗", { valid: false, errors: [{ errorMessages: ["入力エラー"] }] }, false],
  ["真偽値以外のvalid", { valid: "true" }, false],
  ["検証結果なし", undefined, false],
])("共通フォーム検証は%sを正しく判定する", async (_label, value, expected) => {
  const validate = vi.fn().mockResolvedValue(value);

  await expect(validateForm({ validate })).resolves.toBe(expected);

  expect(validate).toHaveBeenCalledTimes(1);
});

test("共通フォーム検証は検証メソッドを持たないフォームを許可する", async () => {
  await expect(validateForm(undefined)).resolves.toBe(true);
  await expect(validateForm({})).resolves.toBe(true);
});

test("共通フォーム検証は検証処理の例外を呼び出し元へ返す", async () => {
  const error = new Error("フォームを検証できません");
  const validate = vi.fn().mockRejectedValue(error);

  await expect(validateForm({ validate })).rejects.toBe(error);
});

test("Nuxtの共有状態はメモリだけで管理し、Web Storageには書き込まない", async () => {
  const { $store } = useNuxtApp();
  const authState = useState("auth");
  $store.commit("auth/setSession", auth);
  $store.commit("auth/setUserData", { roles: auth.roles });
  expect(authState.value).toEqual(auth);

  const updated = { ...auth, roles: [] };
  authState.value = updated;
  await nextTick();

  expect($store.state.auth).toEqual(updated);
  expect(localStorage.getItem("vuex")).toBeNull();
  expect(sessionStorage.getItem("vuex")).toBeNull();
});

test("認証クライアントはRuntime ConfigのURLへJSONを送り、HTTP 401を呼び出し元へ返す", async ({ apiRequest }) => {
  const { $auth } = useNuxtApp();
  const { apiBaseURL } = useRuntimeConfig().public;
  expect(apiBaseURL).toBe("https://example.invalid/api/root/");
  apiRequest.mockImplementationOnce(async (config) => {
    throw new AxiosError("HTTP 401", AxiosError.ERR_BAD_REQUEST, config, undefined, {
      status: 401, data: { message: "Unauthorized" }, headers: {},
    });
  });

  const data = { seq_login_id: "42", password: "test-password" };
  await expect($auth.loginWith("local", { data })).rejects.toMatchObject({ response: { status: 401 } });

  expect(apiRequest).toHaveBeenCalledTimes(1);
  const [request] = apiRequest.mock.lastCall;
  expect(request).toMatchObject({ baseURL: apiBaseURL, method: "post", url: "login" });
  expect(request.headers.get("Content-Type")).toBe("application/json");
  expect(JSON.parse(request.data)).toEqual(data);
});

test("未対応の認証方式はリクエストを送らずに拒否する", async ({ apiRequest }) => {
  const { $auth } = useNuxtApp();

  await expect($auth.loginWith("unsupported")).rejects.toThrow("Unsupported auth strategy: unsupported");

  expect(apiRequest).not.toHaveBeenCalled();
});

test("管理 API 外には CSRF トークンもリクエストも送らない", async ({ apiRequest, sessionRequest }) => {
  for (const path of ["https://other.invalid/api/root/", "https://example.invalid/public"]) {
    await expect(useNuxtApp().$axios.post(path)).rejects.toThrow("管理 API 以外");
  }
  expect(apiRequest).not.toHaveBeenCalled();
  expect(sessionRequest).not.toHaveBeenCalled();
});

test("CSRF の取得に失敗するとログインを送らない", async ({ apiRequest, sessionRequest }) => {
  sessionRequest.mockResolvedValueOnce({ data: {} });
  await expect(useNuxtApp().$auth.loginWith("local")).rejects.toThrow("セッション");
  expect(apiRequest).not.toHaveBeenCalled();
});

test("保護 API の 401 で状態を破棄してログインへ移る", async ({ apiRequest }) => {
  const { $store, $axios } = useNuxtApp();
  const replace = vi.spyOn(useRouter(), "replace").mockResolvedValue(undefined);
  $store.commit("auth/setSession", auth);
  apiRequest.mockRejectedValueOnce({ response: { status: 401 } });
  await expect($axios.get("dashboard_user")).rejects.toMatchObject({ response: { status: 401 } });
  expect($store.state.auth).toEqual({ seq_login_id: "", roles: [] });
  expect(replace).toHaveBeenCalledExactlyOnceWith("/login");
});

test("権限不足の 403 ではセッションを再確認し、更新を再送しない", async ({ apiRequest, sessionRequest }) => {
  const { $store, $axios } = useNuxtApp();
  const replace = vi.spyOn(useRouter(), "replace").mockResolvedValue(undefined);
  $store.commit("auth/setSession", auth);
  apiRequest.mockRejectedValueOnce({ response: { status: 403 }, config: { url: "news" } });
  await expect($axios.post("news")).rejects.toMatchObject({ response: { status: 403 } });
  expect(sessionRequest).toHaveBeenCalledTimes(2);
  expect(apiRequest).toHaveBeenCalledTimes(1);
  expect($store.state.auth).toEqual(auth);
  expect(replace).not.toHaveBeenCalled();
});

test("更新時にセッションが失効していればデータを再送せずログインへ戻す", async ({ apiRequest, sessionRequest }) => {
  const { $auth, $store, $axios } = useNuxtApp();
  const replace = vi.spyOn(useRouter(), "replace").mockResolvedValue(undefined);
  $store.commit("auth/setSession", auth);
  await $auth.refresh();
  apiRequest.mockRejectedValueOnce({ response: { status: 403 }, config: { url: "news" } });
  sessionRequest.mockResolvedValueOnce({ data: { csrf_token: "anonymous", roles: [] } });
  await expect($axios.post("news")).rejects.toMatchObject({ response: { status: 403 } });
  expect(apiRequest).toHaveBeenCalledTimes(1);
  expect($store.state.auth).toEqual({ seq_login_id: "", roles: [] });
  expect(replace).toHaveBeenCalledExactlyOnceWith("/login");
});

test("並行するセッション確認をまとめ、ログアウト前の応答で認証を復元しない", async ({ apiRequest, sessionRequest }) => {
  const { $auth, $store } = useNuxtApp();
  vi.spyOn(useRouter(), "replace").mockResolvedValue(undefined);
  $store.commit("auth/setSession", auth);
  await $auth.refresh();
  const pending = Promise.withResolvers();
  sessionRequest.mockReturnValueOnce(pending.promise);
  const first = $auth.refresh();
  const second = $auth.refresh();
  apiRequest.mockResolvedValueOnce({ status: 204 });
  await $auth.logout();
  pending.resolve({ data: { ...auth, csrf_token: "outdated" } });
  expect(await Promise.all([first, second])).toEqual([false, false]);
  expect(sessionRequest).toHaveBeenCalledTimes(2);
  expect($store.state.auth).toEqual({ seq_login_id: "", roles: [] });
});
