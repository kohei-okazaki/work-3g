import { useNuxtApp } from "#imports";
import { mountSuspended } from "@nuxt/test-utils/runtime";
import { flushPromises } from "@vue/test-utils";
import { AxiosError } from "axios";
import { expect } from "vitest";
import AppDatePicker from "../../components/AppDatePicker.vue";
import AppLoading from "../../components/AppLoading.vue";
import AppMessageError from "../../components/AppMessageError.vue";
import AppMessageSuccess from "../../components/AppMessageSuccess.vue";
import UserEdit from "../../pages/user/edit/[seq_login_id].vue";
import { expectSessionRequest, test } from "./apiRequest.mjs";
import { dialogStub } from "./dialogStub.mjs";
import { clickButton, inputByLabel } from "./form.mjs";

const userUrl = "user/42";
const adminRole = { value: "00", label: "管理者" };
const readRole = { value: "01", label: "照会" };
const editRole = { value: "02", label: "登録" };
const dialogSelector = '[role="dialog"]';

async function mountEditor(apiRequest, roles = [adminRole, readRole]) {
  const { $store } = useNuxtApp();
  $store.commit("auth/setSession", { seq_login_id: "42" });
  $store.commit("auth/setUserData", { roles });
  apiRequest.mockImplementation(async ({ method, url }) => {
    if (method === "get" && url === userUrl) {
      return { data: { result: "0", seq_login_id: 42, delete_flag: "0", password_expire: "2027/01/02", remarks: "初期値" } };
    }
    if (method === "get" && url === "roles") {
      return { data: { result: "0", roles: [adminRole, readRole, editRole] } };
    }
    throw new Error(`未設定のAPIリクエスト: ${method} ${url}`);
  });

  const wrapper = await mountSuspended(UserEdit, {
    route: false,
    attachTo: document.body,
    global: { stubs: { VDialog: dialogStub } },
  });
  await flushPromises();
  expect(apiRequest.mock.calls.map(([config]) => [config.method, config.url]).sort()).toEqual([
    ["get", "roles"], ["get", userUrl],
  ]);
  return wrapper;
}

async function confirmEdit(wrapper) {
  await clickButton(wrapper, "更新");
  const dialog = wrapper.get(dialogSelector);
  expect(dialog.text()).toContain("ユーザ更新");
  await clickButton(dialog, "確認");
}

test("管理者設定には本人のIDを表示し、パスワード変更時は現在のパスワードを必須にする", async ({ apiRequest }) => {
  const wrapper = await mountEditor(apiRequest);
  expect(wrapper.get("h1").text()).toContain("管理者設定");
  const loginId = inputByLabel(wrapper, "ログインID");
  expect(loginId.element.value).toBe("42");
  expect(loginId.element.readOnly).toBe(true);
  const current = inputByLabel(wrapper, "現在のパスワード");
  expect(current.attributes("type")).toBe("password");
  await inputByLabel(wrapper, "更新後パスワード").setValue("test-new-password");
  await wrapper.get("form").trigger("submit");
  await flushPromises();
  expect(current.element.closest(".v-input").textContent).toContain("必ず入力してください");
  expect(wrapper.find(dialogSelector).exists()).toBe(false);
  expect(apiRequest).toHaveBeenCalledTimes(2);
});

test("管理者ユーザ編集で最後の権限を外すと確認や変更リクエストを行わない", async ({ apiRequest }) => {
  const wrapper = await mountEditor(apiRequest);
  await inputByLabel(wrapper, "管理者").setValue(false);
  const checkbox = inputByLabel(wrapper, "照会");
  expect(checkbox.element.checked).toBe(true);
  await checkbox.setValue(false);

  await clickButton(wrapper, "更新");

  expect(wrapper.getComponent(AppMessageError).text()).toBe("権限が未指定です");
  expect(wrapper.find(dialogSelector).exists()).toBe(false);
  expect(apiRequest).toHaveBeenCalledTimes(2);
});

test("管理者ユーザ編集で有効期限だけを空にすると入力エラーで止める", async ({ apiRequest }) => {
  const wrapper = await mountEditor(apiRequest);
  const expiration = inputByLabel(wrapper, "パスワード有効期限");
  expect(expiration.element.value).toBe("2027-01-02");
  await expiration.setValue("");

  await clickButton(wrapper, "更新");

  expect(expiration.element.closest(".v-input").textContent).toContain("必ず入力してください");
  expect(wrapper.find(dialogSelector).exists()).toBe(false);
  expect(apiRequest).toHaveBeenCalledTimes(2);
});

test("有効期限のカレンダーを開閉し、日付を選択すると入力欄に反映して閉じる", async ({ apiRequest }) => {
  const wrapper = await mountEditor(apiRequest);
  const button = wrapper.get('button[aria-label="有効期限のカレンダー"]');
  expect(button.attributes("aria-expanded")).toBe("false");
  await button.trigger("click");
  expect(button.attributes("aria-expanded")).toBe("true");
  await button.trigger("keydown", { key: "Escape" });
  expect(wrapper.findComponent(AppDatePicker).exists()).toBe(false);
  const expiration = inputByLabel(wrapper, "パスワード有効期限");
  await expiration.trigger("click");
  wrapper.getComponent(AppDatePicker).vm.$emit("update:modelValue", "2028-02-29");
  await flushPromises();
  expect(expiration.element.value).toBe("2028-02-29");
  expect(button.attributes("aria-expanded")).toBe("false");
  expect(apiRequest).toHaveBeenCalledTimes(2);
});

test("管理者ユーザ編集の確認を取り消すと入力値を維持し、更新を送信しない", async ({ apiRequest }) => {
  const wrapper = await mountEditor(apiRequest);
  const remarks = inputByLabel(wrapper, "備考");
  await remarks.setValue("変更後の備考");
  await clickButton(wrapper, "更新");

  await clickButton(wrapper.get(dialogSelector), "取消");

  expect(remarks.element.value).toBe("変更後の備考");
  expect(wrapper.find(dialogSelector).exists()).toBe(false);
  expect(apiRequest).toHaveBeenCalledTimes(2);
});

test("管理者ユーザを更新し、権限を再取得して保存する", async ({ apiRequest }) => {
  const wrapper = await mountEditor(apiRequest);
  apiRequest
    .mockResolvedValueOnce({ data: { result: "0" } })
    .mockResolvedValueOnce({ data: { result: "0", roles: [editRole] } });
  await inputByLabel(wrapper, "管理者").setValue(false);
  await inputByLabel(wrapper, "登録").setValue(true);
  await inputByLabel(wrapper, "照会").setValue(false);
  await inputByLabel(wrapper, "パスワード有効期限").setValue("2028-02-29");
  await inputByLabel(wrapper, "備考").setValue("更新後");
  const password = inputByLabel(wrapper, "更新後パスワード");
  await password.setValue("test-new-password");
  await inputByLabel(wrapper, "現在のパスワード").setValue("test-old-password");

  await confirmEdit(wrapper);

  expect(apiRequest).toHaveBeenCalledTimes(4);
  const [, , [update], [reload]] = apiRequest.mock.calls;
  expect(update).toMatchObject({ method: "put", url: userUrl });
  expectSessionRequest(update);
  expect(JSON.parse(update.data)).toEqual({
    roles: ["02"], delete_flag: false, remarks: "更新後", password: "test-new-password", current_password: "test-old-password", password_expire: "2028/02/29",
  });
  expect(reload).toMatchObject({ method: "get", url: userUrl });
  expectSessionRequest(reload);
  expect(useNuxtApp().$store.state.auth.roles).toEqual([editRole]);
  expect(localStorage.getItem("vuex")).toBeNull();
  expect(password.element.value).toBe("");
  expect(wrapper.getComponent(AppMessageSuccess).text()).toBe("更新完了");
  expect(wrapper.getComponent(AppLoading).props("loading")).toBe(false);
});

test("管理者ユーザ編集のHTTP 400ではAPIの入力エラーを表示し、権限を再取得しない", async ({ apiRequest }) => {
  const wrapper = await mountEditor(apiRequest);
  apiRequest.mockRejectedValueOnce(new AxiosError("HTTP 400", AxiosError.ERR_BAD_REQUEST, undefined, undefined, {
    status: 400,
    headers: {},
    data: { result: "1", errors: [{ message: "日付の書式が不正です" }, { message: "備考が長すぎます" }] },
  }));

  await confirmEdit(wrapper);

  expect(wrapper.getComponent(AppMessageError).text()).toBe("日付の書式が不正です\n備考が長すぎます");
  expect(wrapper.findComponent(AppMessageSuccess).exists()).toBe(false);
  expect(wrapper.getComponent(AppLoading).props("loading")).toBe(false);
  expect(apiRequest).toHaveBeenCalledTimes(3);
  expect(apiRequest.mock.lastCall[0]).toMatchObject({ method: "put", url: userUrl });
});

test("管理者権限がなければ自己編集で権限を変更できない", async ({ apiRequest }) => {
  const wrapper = await mountEditor(apiRequest, [readRole]);
  expect(wrapper.text()).toContain("権限を変更できるのは管理者権限を持つ場合のみです。");
  for (const role of [adminRole, readRole, editRole]) {
    expect(inputByLabel(wrapper, role.label).element.disabled).toBe(true);
  }
});
