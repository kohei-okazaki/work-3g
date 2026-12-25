import { useNuxtApp } from "#imports";
import { mountSuspended } from "@nuxt/test-utils/runtime";
import { flushPromises } from "@vue/test-utils";
import { expect } from "vitest";
import AppDatePicker from "../../components/AppDatePicker.vue";
import NewsTagPullDown from "../../components/news/NewsTagPullDown.vue";
import News from "../../pages/news/index.vue";
import Note from "../../pages/note/index.vue";
import { expectSessionRequest, test } from "./apiRequest.mjs";
import { dialogStub } from "./dialogStub.mjs";
import { buttonByText, clickButton, inputByLabel } from "./form.mjs";

const title = "登録テスト";
const detail = "<p>登録する本文</p>";
const dialogSelector = '[role="dialog"]';
const forms = [
  {
    label: "お知らせ登録",
    component: News,
    endpoint: "news",
    listUrl: "news?page=0",
    requiredFields: ["タイトル", "日付", "本文", "タグ名"],
    payload: { title, detail, date: "2026/12/04", tag: { color: "red", name: "重要" } },
  },
  {
    label: "メモ登録",
    component: Note,
    endpoint: "note",
    listUrl: "note?seq_login_id=42&page=0",
    requiredFields: ["件名", "本文"],
    payload: { seq_login_id: 42, title, detail },
  },
];

async function mountForm(form, read = false) {
  useNuxtApp().$store.commit("auth/setSession", {
    seq_login_id: 42, roles: read ? [{ value: "01" }, { value: "02" }] : [{ value: "02" }],
  });
  const wrapper = await mountSuspended(form.component, {
    route: false,
    global: { stubs: { VDialog: dialogStub, VDatePicker: true } },
  });
  await flushPromises();
  await clickButton(wrapper, "新規登録");
  return wrapper;
}

async function fillForm(dialog, form) {
  await inputByLabel(dialog, form.requiredFields[0]).setValue(title);
  await inputByLabel(dialog, "本文").setValue(detail);

  if (form.component === News) {
    await inputByLabel(dialog, "日付").setValue("2026-12-04");
    await inputByLabel(dialog, "タグ名").setValue("重要");
    dialog.getComponent(NewsTagPullDown).vm.$emit("update:modelValue", "red");
  }
}

const missingFields = forms.flatMap((form) =>
  form.requiredFields.map((fieldLabel) => ({ label: form.label, form, fieldLabel })),
);

test.for(missingFields)("$label で $fieldLabel だけを空にすると入力エラーを表示する", async ({ form, fieldLabel }, { apiRequest }) => {
  const wrapper = await mountForm(form);
  const dialog = wrapper.get(dialogSelector);
  await fillForm(dialog, form);
  const field = inputByLabel(dialog, fieldLabel);
  await field.setValue("");

  await clickButton(dialog, "登録");

  expect(field.element.closest(".v-input").textContent).toContain("必ず入力してください");
  expect(apiRequest).not.toHaveBeenCalled();
  expect(buttonByText(dialog, "登録").element.disabled).toBe(false);
});

test.for(forms)("$label のリセットと取消は未保存の変更を破棄する前に確認する", async (form, { apiRequest }) => {
  const wrapper = await mountForm(form);
  const dialog = wrapper.get(dialogSelector);
  await fillForm(dialog, form);
  await clickButton(dialog, "取消");
  await clickButton(wrapper, "編集を続ける");
  expect(inputByLabel(dialog, "本文").element.value).toBe(detail);

  await clickButton(dialog, "リセット");
  expect(inputByLabel(dialog, "本文").element.value).toBe(detail);
  await clickButton(wrapper, "破棄する");
  expect(inputByLabel(dialog, form.requiredFields[0]).element.value).toBe("");
  expect(inputByLabel(dialog, "本文").element.value).toBe("");
  expect(apiRequest).not.toHaveBeenCalled();
});

test.for(forms)("$label は一度だけ認証付きで送信し、成功後に完了表示と一覧更新を行う", async (form, { apiRequest }) => {
  const response = Promise.withResolvers();
  const list = { data: {
    result: "0", paging: { current_page_num: 0, total_page: 1 }, [`${form.endpoint}_list`]: [],
  } };
  apiRequest.mockResolvedValueOnce(list).mockReturnValueOnce(response.promise).mockResolvedValueOnce(list);
  const wrapper = await mountForm(form, true);
  const dialog = wrapper.get(dialogSelector);
  await fillForm(dialog, form);

  const submit = buttonByText(dialog, "登録");
  await Promise.all([submit.trigger("click"), submit.trigger("click")]);
  await flushPromises();
  expect(submit.element.disabled).toBe(true);
  expect(apiRequest).toHaveBeenCalledTimes(2);
  const [request] = apiRequest.mock.lastCall;
  expect(request).toMatchObject({ method: "post", url: form.endpoint });
  expectSessionRequest(request);
  expect(JSON.parse(request.data)).toEqual(form.payload);

  response.resolve({ data: { result: "0" } });
  await flushPromises();

  expect(wrapper.find(dialogSelector).exists()).toBe(false);
  expect(wrapper.text()).toContain("登録しました");
  expect(buttonByText(wrapper, "新規登録").element.disabled).toBe(false);
  expect(apiRequest).toHaveBeenCalledTimes(3);
  const [refresh] = apiRequest.mock.lastCall;
  expect(refresh).toMatchObject({ method: "get", url: form.listUrl });
  expectSessionRequest(refresh);
});

test.for(forms)("$label の通信・業務エラー時に入力を保持し、作成権限だけでは一覧を取得しない", async (form, { apiRequest }) => {
  apiRequest
    .mockRejectedValueOnce(new Error("登録APIとの通信に失敗しました"))
    .mockResolvedValueOnce({ data: { result: "1", errors: [{ message: "登録できません" }] } })
    .mockResolvedValueOnce({ data: { result: "0" } });
  const wrapper = await mountForm(form);
  const dialog = wrapper.get(dialogSelector);
  await fillForm(dialog, form);

  for (const message of ["登録APIとの通信に失敗しました", "登録できません"]) {
    await clickButton(dialog, "登録");
    expect(dialog.get('.v-alert[role="alert"]').text()).toContain(message);
    expect(inputByLabel(dialog, "本文").element.value).toBe(detail);
    expect(buttonByText(dialog, "登録").element.disabled).toBe(false);
    expect(wrapper.text()).not.toContain("登録しました");
  }
  await clickButton(dialog, "登録");
  expect(wrapper.find(dialogSelector).exists()).toBe(false);
  expect(wrapper.text()).toContain("登録しました");
  expect(apiRequest.mock.calls.map(([request]) => request.method)).toEqual(["post", "post", "post"]);
});

test("メモの件名をUTF-8で30バイトまでに制限する", async ({ apiRequest }) => {
  const wrapper = await mountForm(forms[1]);
  const dialog = wrapper.get(dialogSelector);
  await fillForm(dialog, forms[1]);
  const field = inputByLabel(dialog, "件名");
  const valid = "あ".repeat(10);
  await field.setValue(valid + "a");
  await clickButton(dialog, "登録");
  expect(dialog.text()).toContain("30バイト以内で入力してください");
  expect(apiRequest).not.toHaveBeenCalled();
  apiRequest.mockResolvedValueOnce({ data: { result: "0" } });
  await field.setValue(valid);
  await clickButton(dialog, "登録");
  expect(JSON.parse(apiRequest.mock.lastCall[0].data).title).toEqual(valid);
});

test("お知らせ登録でカレンダーを開き、選択した日付を入力欄へ反映する", async ({ apiRequest }) => {
  const wrapper = await mountForm(forms[0]);
  const dialog = wrapper.get(dialogSelector);
  const input = inputByLabel(dialog, "日付");
  expect(wrapper.findComponent(AppDatePicker).exists()).toBe(false);

  await dialog.get('button[aria-label="日付のカレンダー"]').trigger("click");
  const calendar = wrapper.getComponent(AppDatePicker);
  calendar.vm.$emit("update:modelValue", "2028-02-29");
  await flushPromises();

  expect(input.element.value).toBe("2028-02-29");
  expect(wrapper.findComponent(AppDatePicker).exists()).toBe(false);
  expect(apiRequest).not.toHaveBeenCalled();
});
