import { useNuxtApp } from "#imports";
import { mountSuspended } from "@nuxt/test-utils/runtime";
import { flushPromises } from "@vue/test-utils";
import { expect } from "vitest";
import AppDatePicker from "../../components/AppDatePicker.vue";
import AppLoading from "../../components/AppLoading.vue";
import AppMessageError from "../../components/AppMessageError.vue";
import NewsEntry from "../../components/news/NewsEntry.vue";
import NewsTagPullDown from "../../components/news/NewsTagPullDown.vue";
import NoteEntry from "../../components/note/NoteEntry.vue";
import { test } from "./apiRequest.mjs";
import { dialogStub } from "./dialogStub.mjs";
import { clickButton, inputByLabel } from "./form.mjs";

const token = "Bearer unit-test-token";
const title = "登録テスト";
const detail = "<p>登録する本文</p>";
const detailLabel = "詳細(htmlタグの入力も可能です)";

const forms = [
  {
    label: "お知らせ登録",
    component: NewsEntry,
    endpoint: "news",
    refreshEvent: "get-news",
    finishTitle: "お知らせ情報登録処理",
    requiredFields: ["タイトル", "日付", detailLabel, "タグ名"],
    payload: { title, detail, date: "2026/12/04", tag: { color: "red", name: "重要" } },
  },
  {
    label: "メモ登録",
    component: NoteEntry,
    endpoint: "note",
    refreshEvent: "get-notes",
    finishTitle: "メモ登録処理",
    requiredFields: ["タイトル", detailLabel],
    payload: { seq_login_id: 42, title, detail },
  },
];

function mountForm(component) {
  useNuxtApp().$store.commit("auth/setToken", { seq_login_id: 42, token });
  return mountSuspended(component, {
    route: false,
    global: { stubs: { VDialog: dialogStub, VDatePicker: true } },
  });
}

async function fillForm(wrapper, form) {
  await inputByLabel(wrapper, "タイトル").setValue(title);
  await wrapper.get("textarea").setValue(detail);

  if (form.component === NewsEntry) {
    await inputByLabel(wrapper, "日付").setValue("2026-12-04");
    await inputByLabel(wrapper, "タグ名").setValue("重要");
    wrapper.getComponent(NewsTagPullDown).vm.$emit("update:modelValue", "red");
  }
}

const missingFields = forms.flatMap((form) =>
  form.requiredFields.map((fieldLabel) => ({ label: form.label, form, fieldLabel })),
);

test.for(missingFields)("$labelで$fieldLabelを空にすると入力エラーを表示する", async ({ form, fieldLabel }, { apiRequest }) => {
  const wrapper = await mountForm(form.component);
  await fillForm(wrapper, form);
  const field = inputByLabel(wrapper, fieldLabel);
  await field.setValue("");

  await clickButton(wrapper, "登録");

  expect(field.element.closest(".v-input").textContent).toContain("必ず入力してください");
  expect(apiRequest).not.toHaveBeenCalled();
  expect(wrapper.getComponent(AppLoading).props("loading")).toBe(false);
});

test.for(forms)("$labelのリセットで入力値をクリアする", async (form, { apiRequest }) => {
  const wrapper = await mountForm(form.component);
  await fillForm(wrapper, form);

  await clickButton(wrapper, "リセット");

  expect(inputByLabel(wrapper, "タイトル").element.value).toBe("");
  expect(wrapper.get("textarea").element.value).toBe("");
  expect(apiRequest).not.toHaveBeenCalled();
});

test.for(forms)("$labelは認証付きで入力値を送信し、成功後に完了表示と一覧更新を行う", async (form, { apiRequest }) => {
  const response = Promise.withResolvers();
  apiRequest.mockReturnValueOnce(response.promise);
  const wrapper = await mountForm(form.component);
  await fillForm(wrapper, form);

  await clickButton(wrapper, "登録");

  expect(wrapper.getComponent(AppLoading).props("loading")).toBe(true);
  expect(wrapper.emitted(form.refreshEvent)).toBeUndefined();
  expect(apiRequest).toHaveBeenCalledTimes(1);
  const [request] = apiRequest.mock.lastCall;
  expect(request).toMatchObject({ method: "post", url: `https://example.invalid/api/root/${form.endpoint}` });
  expect(request.headers.get("Authorization")).toBe(token);
  expect(JSON.parse(request.data)).toEqual(form.payload);

  response.resolve({ data: { result: "0" } });
  await flushPromises();

  expect(wrapper.get('[role="dialog"]').text()).toContain(form.finishTitle);
  expect(wrapper.getComponent(AppLoading).props("loading")).toBe(false);
  expect(wrapper.emitted(form.refreshEvent)).toEqual([[]]);
});

test.for(forms)("$labelのAPIリクエストが失敗するとエラーを表示して読み込みを解除する", async (form, { apiRequest }) => {
  apiRequest.mockRejectedValueOnce(new Error("登録APIとの通信に失敗しました"));
  const wrapper = await mountForm(form.component);
  await fillForm(wrapper, form);

  await clickButton(wrapper, "登録");

  expect(wrapper.getComponent(AppMessageError).text()).toContain("登録APIとの通信に失敗しました");
  expect(wrapper.getComponent(AppLoading).props("loading")).toBe(false);
  expect(wrapper.find('[role="dialog"]').exists()).toBe(false);
  expect(wrapper.emitted(form.refreshEvent)).toBeUndefined();
});

test("お知らせ登録で日付入力欄をクリックするとカレンダーを開き、選択した日付を入力欄へ反映する", async ({ apiRequest }) => {
  const wrapper = await mountForm(NewsEntry);
  const input = inputByLabel(wrapper, "日付");
  expect(wrapper.findComponent(AppDatePicker).exists()).toBe(false);

  await input.trigger("click");
  const calendar = wrapper.getComponent(AppDatePicker);
  calendar.vm.$emit("update:modelValue", "2028-02-29");
  await flushPromises();

  expect(input.element.value).toBe("2028-02-29");
  expect(wrapper.findComponent(AppDatePicker).exists()).toBe(false);
  expect(apiRequest).not.toHaveBeenCalled();
});
