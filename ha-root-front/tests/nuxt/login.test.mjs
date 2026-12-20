import { useNuxtApp, useRouter } from "#imports";
import { mountSuspended } from "@nuxt/test-utils/runtime";
import { flushPromises } from "@vue/test-utils";
import { expect, vi } from "vitest";
import AppLogout from "../../components/AppLogout.vue";
import Login from "../../pages/login/index.vue";
import { test } from "./apiRequest.mjs";
import { buttonByText, clickButton, inputByLabel } from "./form.mjs";

const token = "Bearer unit-test-token";
const roles = [{ value: "01", label: "照会" }];

async function mountLogin() {
  return mountSuspended(Login, { route: false });
}

async function fillCredentials(wrapper) {
  await inputByLabel(wrapper, "ログインID").setValue("42");
  await inputByLabel(wrapper, "パスワード").setValue("test-password");
}

test.for(["ログインID", "パスワード"])("ログイン時に%sが空なら必須エラーを表示して送信しない", async (label, { apiRequest }) => {
  const wrapper = await mountLogin();
  await fillCredentials(wrapper);
  const field = inputByLabel(wrapper, label);
  await field.setValue("");
  await clickButton(wrapper, "ログイン");

  expect(field.element.closest(".v-input").textContent).toContain("必ず入力してください");
  expect(buttonByText(wrapper, "ログイン").element.disabled).toBe(false);
  expect(apiRequest).not.toHaveBeenCalled();
});

test("ログイン時に73文字の入力を送信しない", async ({ apiRequest }) => {
  const wrapper = await mountLogin();
  await fillCredentials(wrapper);
  const field = inputByLabel(wrapper, "パスワード");
  await field.setValue("🌸".repeat(71) + "末" + "a");
  await clickButton(wrapper, "ログイン");

  expect(field.element.closest(".v-input").textContent).toContain("72文字以内");
  expect(apiRequest).not.toHaveBeenCalled();
});

test("認証後はトークンを付けて権限を取得し、保存後にトップ画面へ遷移する", async ({ apiRequest }) => {
  const replace = vi.spyOn(useRouter(), "replace").mockResolvedValue(undefined);
  const userResponse = Promise.withResolvers();
  apiRequest
    .mockResolvedValueOnce({ headers: { Authorization: token } })
    .mockReturnValueOnce(userResponse.promise);
  const wrapper = await mountLogin();
  await fillCredentials(wrapper);
  await clickButton(wrapper, "ログイン");

  expect(apiRequest).toHaveBeenCalledTimes(2);
  const [[login], [user]] = apiRequest.mock.calls;
  expect(login).toMatchObject({ method: "post", baseURL: "https://example.invalid/api/root/", url: "login" });
  expect(JSON.parse(login.data)).toEqual({ seq_login_id: "42", password: "test-password" });
  expect(user).toMatchObject({ method: "get", url: "https://example.invalid/api/root/user/42" });
  expect(user.headers.get("Authorization")).toBe(token);
  expect(inputByLabel(wrapper, "パスワード").element.value).toBe("");
  expect(buttonByText(wrapper, "ログイン").element.disabled).toBe(true);
  expect(replace).not.toHaveBeenCalled();

  userResponse.resolve({ data: { result: "0", roles } });
  await flushPromises();

  expect(JSON.parse(localStorage.getItem("vuex")).auth).toEqual({ seq_login_id: "42", token, roles });
  expect(replace).toHaveBeenCalledExactlyOnceWith("/");
  expect(buttonByText(wrapper, "ログイン").element.disabled).toBe(false);
});

test("Authorizationヘッダーがない場合はエラーを表示し、権限を取得しない", async ({ apiRequest }) => {
  apiRequest.mockResolvedValueOnce({ headers: {} });
  const wrapper = await mountLogin();
  await fillCredentials(wrapper);
  await clickButton(wrapper, "ログイン");

  expect(wrapper.get('[role="alert"]').text()).toContain("ログイントークンを取得できませんでした");
  expect(JSON.parse(localStorage.getItem("vuex")).auth.token).toBe("");
  expect(apiRequest).toHaveBeenCalledTimes(1);
  expect(buttonByText(wrapper, "ログイン").element.disabled).toBe(false);
});

test("認証失敗を表示してログイン操作を再度行えるようにする", async ({ apiRequest }) => {
  apiRequest.mockRejectedValueOnce(Object.assign(new Error("HTTP 401"), {
    config: { data: { password: "test-password" } },
  }));
  const wrapper = await mountLogin();
  await fillCredentials(wrapper);
  await clickButton(wrapper, "ログイン");

  expect(wrapper.get('[role="alert"]').text()).toContain("HTTP 401");
  expect(wrapper.vm.error.message).toBe("HTTP 401");
  expect(inputByLabel(wrapper, "パスワード").element.value).toBe("");
  expect(apiRequest).toHaveBeenCalledTimes(1);
  expect(buttonByText(wrapper, "ログイン").element.disabled).toBe(false);
});

test("認証の応答を待つ間はログインを二重送信しない", async ({ apiRequest }) => {
  const replace = vi.spyOn(useRouter(), "replace").mockResolvedValue(undefined);
  const request = Promise.withResolvers();
  apiRequest.mockReturnValueOnce(request.promise);
  const wrapper = await mountLogin();
  await fillCredentials(wrapper);
  await clickButton(wrapper, "ログイン");

  const button = buttonByText(wrapper, "ログイン");
  expect(button.element.disabled).toBe(true);
  await button.trigger("click");
  expect(apiRequest).toHaveBeenCalledTimes(1);
  expect(apiRequest.mock.lastCall[0]).toMatchObject({ method: "post", url: "login" });
  expect(replace).not.toHaveBeenCalled();

  request.reject(new Error("Network Error"));
  await flushPromises();

  expect(wrapper.get('[role="alert"]').text()).toContain("Network Error");
  expect(button.element.disabled).toBe(false);
  expect(JSON.parse(localStorage.getItem("vuex")).auth.token).toBe("");
  expect(apiRequest).toHaveBeenCalledTimes(1);
  expect(replace).not.toHaveBeenCalled();
});

test("ログアウト操作で保存済みトークンを消去し、ログイン画面に戻る", async ({ apiRequest }) => {
  const { $store } = useNuxtApp();
  const push = vi.spyOn(useRouter(), "push").mockResolvedValue(undefined);
  $store.commit("auth/setToken", { seq_login_id: "42", token });
  $store.commit("auth/setUserData", { roles });
  const wrapper = await mountSuspended(AppLogout, { route: false });
  expect(JSON.parse(localStorage.getItem("vuex")).auth.token).toBe(token);

  await clickButton(wrapper, "ログアウト");

  expect(JSON.parse(localStorage.getItem("vuex")).auth).toEqual({ seq_login_id: "", token: "", roles: [] });
  expect(push).toHaveBeenCalledExactlyOnceWith("/login");
  expect(apiRequest).not.toHaveBeenCalled();
});
