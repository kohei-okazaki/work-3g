import { mountSuspended } from "@nuxt/test-utils/runtime";
import { flushPromises } from "@vue/test-utils";
import { expect } from "vitest";
import { VBtn } from "vuetify/components";
import AppLoading from "../../components/AppLoading.vue";
import AppMessageError from "../../components/AppMessageError.vue";
import UserEntry from "../../pages/user/entry/index.vue";
import { expectSessionRequest, test } from "./apiRequest.mjs";
import { dialogStub } from "./dialogStub.mjs";
import { clickButton, inputByLabel } from "./form.mjs";

const password = "test-password-01";

async function mountEntry() {
  return mountSuspended(UserEntry, {
    route: false,
    attachTo: document.body,
    global: { stubs: { VDialog: dialogStub } },
  });
}

async function fillForm(wrapper, confirmation = password) {
  await inputByLabel(wrapper, "パスワード").setValue(password);
  await inputByLabel(wrapper, "確認用パスワード").setValue(confirmation);
}

async function submit(wrapper) {
  await clickButton(wrapper, "作成");
  await clickButton(wrapper, "確認");
}

function expectFailure(wrapper, message) {
  expect(wrapper.get('[role="alert"]').text()).toBe(message);
  expect(wrapper.getComponent(AppLoading).props("loading")).toBe(false);
  expect(wrapper.find("a").exists()).toBe(false);
}

test("管理者登録の2欄を個別に表示でき、リセットで値と表示状態を初期化する", async ({ apiRequest }) => {
  const wrapper = await mountEntry();
  expect(wrapper.get("h1").text()).toBe("管理者登録");
  await fillForm(wrapper);
  const first = inputByLabel(wrapper, "パスワード");
  const second = inputByLabel(wrapper, "確認用パスワード");
  expect(first.attributes("type")).toBe("password");
  expect(second.attributes("type")).toBe("password");

  await wrapper.get('button[aria-label="パスワードを表示"]').trigger("click");
  expect(first.attributes("type")).toBe("text");
  expect(second.attributes("type")).toBe("password");
  await wrapper.get('button[aria-label="確認用パスワードを表示"]').trigger("click");
  await wrapper.get('button[aria-label="パスワードを隠す"]').trigger("click");
  expect(first.attributes("type")).toBe("password");
  expect(second.attributes("type")).toBe("text");

  await clickButton(wrapper, "リセット");
  for (const field of [first, second]) {
    expect(field.element.value).toBe("");
    expect(field.attributes("type")).toBe("password");
  }
  expect(apiRequest).not.toHaveBeenCalled();
});

test.for(["パスワード", "確認用パスワード"])("作成時に%sが空なら必須エラーを表示し、確認画面もAPI送信も行わない", async (label, { apiRequest }) => {
  const wrapper = await mountEntry();
  await fillForm(wrapper);
  const field = inputByLabel(wrapper, label);
  await field.setValue("");
  await clickButton(wrapper, "作成");

  expect(field.element.closest(".v-input").textContent).toContain("必ず入力してください");
  expect(wrapper.find('[role="dialog"]').exists()).toBe(false);
  expect(apiRequest).not.toHaveBeenCalled();
});

test.for(["パスワード", "確認用パスワード"])("作成時に%sが73文字なら送信前にエラーを表示する", async (label, { apiRequest }) => {
  const wrapper = await mountEntry();
  await fillForm(wrapper);
  const field = inputByLabel(wrapper, label);
  await field.setValue("a".repeat(73));
  await clickButton(wrapper, "作成");

  expect(field.element.closest(".v-input").textContent).toContain("72文字以内");
  expect(wrapper.find('[role="dialog"]').exists()).toBe(false);
  expect(apiRequest).not.toHaveBeenCalled();
});

test("新規パスワードは補助文字を含む14文字を拒否し、15文字から受け付ける", async ({ apiRequest }) => {
  const wrapper = await mountEntry();
  await fillForm(wrapper);
  const input = inputByLabel(wrapper, "パスワード");
  await input.setValue("🌸".repeat(13) + "末");
  await clickButton(wrapper, "作成");
  expect(input.element.closest(".v-input").textContent).toContain("15〜72文字");
  expect(apiRequest).not.toHaveBeenCalled();
  await input.setValue("🌸".repeat(14) + "末");
  await clickButton(wrapper, "作成");
  expect(wrapper.find('[role="dialog"]').exists()).toBe(true);
});

test("作成時に72文字の入力を変更せず送信する", async ({ apiRequest }) => {
  apiRequest.mockResolvedValueOnce({ data: { result: "0", seq_login_id: 123 } });
  const wrapper = await mountEntry();
  const value = "🌸".repeat(71) + "末";
  await inputByLabel(wrapper, "パスワード").setValue(value);
  await inputByLabel(wrapper, "確認用パスワード").setValue(value);
  await submit(wrapper);

  expect(JSON.parse(apiRequest.mock.lastCall[0].data)).toEqual({ password: value, conf_password: value });
});

test("確認後に再検証して入力欄が空になっていればユーザを作成しない", async ({ apiRequest }) => {
  const wrapper = await mountEntry();
  await fillForm(wrapper);
  await clickButton(wrapper, "作成");
  const confirmation = wrapper.get('[role="dialog"]');

  const field = inputByLabel(wrapper, "確認用パスワード");
  await field.setValue("");
  await clickButton(confirmation, "確認");

  expect(field.element.closest(".v-input").textContent).toContain("必ず入力してください");
  expect(apiRequest).not.toHaveBeenCalled();
});

test("確認を取り消すと入力値を保持し、APIには送信しない", async ({ apiRequest }) => {
  const wrapper = await mountEntry();
  await fillForm(wrapper);
  await clickButton(wrapper, "作成");
  expect(wrapper.get('[role="dialog"]').text()).toContain("ユーザ作成");
  await clickButton(wrapper, "取消");

  expect(inputByLabel(wrapper, "パスワード").element.value).toBe(password);
  expect(wrapper.find('[role="dialog"]').exists()).toBe(false);
  expect(apiRequest).not.toHaveBeenCalled();
});

test("作成を再送信すると前回のエラーを消し、応答後に採番されたログインIDを表示する", async ({ apiRequest }) => {
  const request = Promise.withResolvers();
  apiRequest
    .mockResolvedValueOnce({ data: { result: "1", errors: [{ message: "先行リクエストのエラー" }] } })
    .mockReturnValueOnce(request.promise);
  const wrapper = await mountEntry();
  await fillForm(wrapper);
  await submit(wrapper);
  expectFailure(wrapper, "先行リクエストのエラー");
  expect(wrapper.vm.password).toBe("");
  await fillForm(wrapper);

  await submit(wrapper);
  expect(wrapper.getComponent(AppLoading).props("loading")).toBe(true);
  expect(wrapper.findComponent(AppMessageError).exists()).toBe(false);
  expect(wrapper.find("a").exists()).toBe(false);
  expect(apiRequest).toHaveBeenCalledTimes(2);
  const [config] = apiRequest.mock.lastCall;
  expect(config).toMatchObject({ method: "post", url: "user" });
  expectSessionRequest(config);
  expect(JSON.parse(config.data)).toEqual({ password, conf_password: password });

  request.resolve({ data: { result: "0", seq_login_id: 123 } });
  await flushPromises();
  expect(wrapper.getComponent(AppLoading).props("loading")).toBe(false);
  expect(wrapper.findComponent(AppMessageError).exists()).toBe(false);
  expect(wrapper.text()).toContain("ログインID = 123");
  expect(wrapper.text()).not.toContain(password);
  expect(wrapper.find("input").exists()).toBe(false);
  expect(wrapper.vm.password).toBe("");
  expect(wrapper.vm.confPassword).toBe("");
  expect(wrapper.get("a").text()).toContain("ログイン");
  expect(wrapper.getComponent(VBtn).props("to")).toBe("/login");
});

test.for([
  ["複数エラー", { result: "1", errors: [{ message: "入力エラー1" }, { message: "入力エラー2" }] }, "入力エラー1\n入力エラー2"],
  ["従来形式のエラー", { result: "1", error: { message: "従来のエラー" } }, "従来のエラー"],
  ["詳細のないエラー", { result: "1" }, "ユーザ作成に失敗しました。"],
  ["予期しない空レスポンス", null, "ユーザ作成に失敗しました。"],
])("%sの文言を表示して読み込みを解除する", async ([_label, data, message], { apiRequest }) => {
  apiRequest.mockResolvedValueOnce({ data });
  const wrapper = await mountEntry();
  await fillForm(wrapper);
  await submit(wrapper);

  expectFailure(wrapper, message);
});

test("パスワードが不一致の場合はHTTP 400の検証メッセージを表示して読み込みを解除する", async ({ apiRequest }) => {
  const message = "password and conf_password is not match";
  apiRequest.mockRejectedValueOnce(Object.assign(new Error("HTTP 400"), {
    response: { status: 400, data: { result: "1", errors: [{ message }] } },
  }));
  const wrapper = await mountEntry();
  await fillForm(wrapper, "different-password");
  await submit(wrapper);

  expect(JSON.parse(apiRequest.mock.lastCall[0].data)).toEqual({
    password,
    conf_password: "different-password",
  });
  expectFailure(wrapper, message);
});

test("応答を受け取れない通信エラーでも読み込みを解除する", async ({ apiRequest }) => {
  apiRequest.mockRejectedValueOnce(new Error("Network Error"));
  const wrapper = await mountEntry();
  await fillForm(wrapper);
  await submit(wrapper);

  expectFailure(wrapper, "Network Error");
});
