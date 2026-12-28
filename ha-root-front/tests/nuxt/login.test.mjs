import { useNuxtApp, useRouter } from "#imports";
import { mountSuspended } from "@nuxt/test-utils/runtime";
import { flushPromises } from "@vue/test-utils";
import { expect, vi } from "vitest";
import AppLogout from "../../components/AppLogout.vue";
import Login from "../../pages/login/index.vue";
import { expectSessionRequest, test } from "./apiRequest.mjs";
import { buttonByText, clickButton, inputByLabel } from "./form.mjs";

const roles = [{ value: "01", label: "照会" }];

async function mountLogin() {
  return mountSuspended(Login, { route: false, attachTo: document.body });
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

test("ログイン後のセッションを再確認してから Top に移り、認証情報を保存しない", async ({ apiRequest, sessionRequest }) => {
  const replace = vi.spyOn(useRouter(), "replace").mockResolvedValue(undefined);
  const userResponse = Promise.withResolvers();
  apiRequest.mockResolvedValueOnce({ status: 200, data: "" });
  sessionRequest.mockResolvedValueOnce({ data: { csrf_token: "masked-csrf" } })
    .mockReturnValueOnce(userResponse.promise);
  const wrapper = await mountLogin();
  await fillCredentials(wrapper);
  await clickButton(wrapper, "ログイン");

  expect(apiRequest).toHaveBeenCalledTimes(1);
  const [[login]] = apiRequest.mock.calls;
  expect(login).toMatchObject({ method: "post", baseURL: "https://example.invalid/api/root/", url: "login" });
  expect(JSON.parse(login.data)).toEqual({ seq_login_id: "42", password: "test-password" });
  expectSessionRequest(login);
  expect(sessionRequest).toHaveBeenCalledTimes(2);
  expect(inputByLabel(wrapper, "パスワード").element.value).toBe("");
  expect(buttonByText(wrapper, "ログイン").element.disabled).toBe(true);
  expect(replace).not.toHaveBeenCalled();

  userResponse.resolve({ data: { seq_login_id: "42", roles, csrf_token: "next-csrf" } });
  await flushPromises();

  expect(useNuxtApp().$store.state.auth).toEqual({ seq_login_id: "42", roles });
  expect(localStorage.getItem("vuex")).toBeNull();
  expect(replace).toHaveBeenCalledExactlyOnceWith("/");
  expect(buttonByText(wrapper, "ログイン").element.disabled).toBe(false);
});

test("Cookie が使えずログイン後のセッションを確認できなければ遷移しない", async ({ apiRequest }) => {
  const replace = vi.spyOn(useRouter(), "replace").mockResolvedValue(undefined);
  apiRequest.mockResolvedValueOnce({ status: 200 });
  const wrapper = await mountLogin();
  await fillCredentials(wrapper);
  await clickButton(wrapper, "ログイン");

  expect(wrapper.get('[role="alert"]').text()).toContain("ログイン状態を確認できませんでした");
  expect(localStorage.getItem("vuex")).toBeNull();
  expect(replace).not.toHaveBeenCalled();
  expect(apiRequest).toHaveBeenCalledTimes(1);
  expect(buttonByText(wrapper, "ログイン").element.disabled).toBe(false);
});

test("認証失敗を表示してログイン操作を再度行えるようにする", async ({ apiRequest }) => {
  apiRequest.mockRejectedValueOnce(Object.assign(new Error("HTTP 401"), {
    config: { url: "login", data: { password: "test-password" } },
    response: { status: 401 },
  }));
  const wrapper = await mountLogin();
  await fillCredentials(wrapper);
  await clickButton(wrapper, "ログイン");

  expect(wrapper.get('[role="alert"]').text()).toBe("ログインIDまたはパスワードを確認してください。（401）");
  expect(wrapper.text()).not.toContain("test-password");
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
  expect(button.find('[role="progressbar"]').exists()).toBe(true);
  await button.trigger("click");
  await wrapper.get("form").trigger("submit");
  await flushPromises();
  expect(apiRequest).toHaveBeenCalledTimes(1);
  expect(apiRequest.mock.lastCall[0]).toMatchObject({ method: "post", url: "login" });
  expect(replace).not.toHaveBeenCalled();

  request.reject(new Error("Network Error"));
  await flushPromises();

  expect(wrapper.get('[role="alert"]').text()).toContain("Network Error");
  expect(button.element.disabled).toBe(false);
  expect(localStorage.getItem("vuex")).toBeNull();
  expect(apiRequest).toHaveBeenCalledTimes(1);
  expect(replace).not.toHaveBeenCalled();
});

test("ログアウトの完了後に画面の認証状態を破棄する", async ({ apiRequest }) => {
  const { $store } = useNuxtApp();
  const replace = vi.spyOn(useRouter(), "replace").mockResolvedValue(undefined);
  $store.commit("auth/setSession", { seq_login_id: "42", roles });
  const wrapper = await mountSuspended(AppLogout, { route: false });
  apiRequest.mockResolvedValueOnce({ status: 204 });
  await clickButton(wrapper, "ログアウト");
  expect(apiRequest).toHaveBeenCalledTimes(1);
  const [request] = apiRequest.mock.lastCall;
  expect(request).toMatchObject({ method: "post", url: "logout" });
  expectSessionRequest(request);
  expect($store.state.auth).toEqual({ seq_login_id: "", roles: [] });
  expect(replace).toHaveBeenCalledExactlyOnceWith("/login");
});

test("ログアウトの通信失敗を成功扱いせず、再操作できる", async ({ apiRequest }) => {
  const { $store } = useNuxtApp();
  const replace = vi.spyOn(useRouter(), "replace").mockResolvedValue(undefined);
  $store.commit("auth/setSession", { seq_login_id: "42", roles });
  const wrapper = await mountSuspended(AppLogout, { route: false });
  apiRequest.mockRejectedValueOnce(new Error("offline"));
  await clickButton(wrapper, "ログアウト");
  expect(wrapper.vm.failed).toBe(true);
  expect(wrapper.vm.loading).toBe(false);
  expect($store.state.auth.seq_login_id).toBe("42");
  expect(replace).not.toHaveBeenCalled();
});
