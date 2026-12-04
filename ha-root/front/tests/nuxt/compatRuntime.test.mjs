import { useNuxtApp, useRuntimeConfig, useState } from "#imports";
import { AxiosError } from "axios";
import { expect, vi } from "vitest";
import { nextTick } from "vue";
import { test } from "./apiRequest.mjs";

const auth = { seq_login_id: "42", token: "Bearer unit-test-token", roles: [{ value: "01", label: "照会" }] };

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

test("Nuxtの認証共有状態の更新をストアと保存データに反映する", async () => {
  const { $store } = useNuxtApp();
  const authState = useState("auth");
  $store.commit("auth/setToken", auth);
  $store.commit("auth/setUserData", { roles: auth.roles });
  expect(authState.value).toEqual(auth);

  const updated = { ...auth, token: "Bearer refreshed-token", roles: [] };
  authState.value = updated;
  await nextTick();

  expect($store.state.auth).toEqual(updated);
  expect(JSON.parse(localStorage.getItem("vuex")).auth).toEqual(updated);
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
