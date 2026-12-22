import { useNuxtApp } from "#imports";
import { mountSuspended } from "@nuxt/test-utils/runtime";
import { flushPromises } from "@vue/test-utils";
import { expect } from "vitest";
import AppLoading from "../../components/AppLoading.vue";
import AppMessageError from "../../components/AppMessageError.vue";
import DashboardUser from "../../pages/dashboard-user/index.vue";
import HealthInfo from "../../pages/healthinfo/index.vue";
import News from "../../pages/news/index.vue";
import Note from "../../pages/note/index.vue";
import { expectSessionRequest, test } from "./apiRequest.mjs";
import { dialogStub } from "./dialogStub.mjs";
import { clickButton, inputByLabel } from "./form.mjs";

const detailLabel = "詳細(htmlタグの入力も可能です)";
const editIcon = "tbody .mdi-pencil";
const deleteIcon = "tbody .mdi-delete";
const dialogSelector = '[role="dialog"]';

const editors = [
  {
    label: "一般利用者編集",
    page: DashboardUser,
    resource: "dashboard_user",
    listUrl: "dashboard_user?page=0",
    listKey: "user_list",
    id: 21,
    row: { seq_user_id: 21, mail_address: "old@example.invalid", password_expire: "2027/01/02" },
    fields: { "メールアドレス": "updated@example.invalid", "パスワード有効期限": "2028-02-29" },
    request: { mail_address: "updated@example.invalid", password_expire: "2028/02/29" },
  },
  {
    label: "健康情報編集",
    page: HealthInfo,
    resource: "healthinfo",
    listUrl: "healthinfo?page=0",
    listKey: "health_info_list",
    id: 22,
    row: { seq_health_info_id: 22, seq_user_id: 21, height: 170, weight: 65 },
    fields: { "身長": "171.5", "体重": "65.2" },
    request: {
      seq_user_id: 21, height: "171.5", weight: "65.2",
      body_fat_percentage: null, muscle_mass: null, waist_circumference: null,
    },
  },
  {
    label: "お知らせ編集",
    page: News,
    resource: "news",
    listUrl: "news?page=0",
    listKey: "news_list",
    id: 23,
    row: { seq_news_info_id: 23, title: "更新前", date: "2027/01/02", detail: "更新前の本文", tag: { color: "red", name: "注意" } },
    fields: { "タイトル": "更新後", "日付": "2028-02-29", [detailLabel]: "更新後の本文", "タグ名": "重要" },
    request: { seq_news_info_id: 23, title: "更新後", date: "2028/02/29", detail: "更新後の本文", tag: { color: "red", name: "重要" } },
  },
  {
    label: "メモ編集",
    page: Note,
    resource: "note",
    listUrl: "note?seq_login_id=42&page=0",
    listKey: "note_list",
    id: 24,
    row: { seq_root_user_note_info_id: 24, title: "更新前", detail: "更新前の本文" },
    fields: { "タイトル": "更新後", [detailLabel]: "更新後の本文" },
    request: { title: "更新後", detail: "更新後の本文" },
  },
];

function listResponse(editor, rows = [structuredClone(editor.row)], paging = { current_page_num: 0, total_page: 1 }) {
  return { data: { result: "0", paging, [editor.listKey]: rows } };
}

async function mountPage(editor, permissions) {
  const { $store } = useNuxtApp();
  $store.commit("auth/setSession", { seq_login_id: "42" });
  $store.commit("auth/setUserData", { roles: permissions.map((value) => ({ value })) });
  const wrapper = await mountSuspended(editor.page, {
    route: false,
    global: { stubs: { VDialog: dialogStub } },
  });
  await flushPromises();
  return wrapper;
}

async function openEditForm(wrapper) {
  await wrapper.get(editIcon).trigger("click");
  return wrapper.get(dialogSelector);
}

const requiredFields = editors.flatMap((editor) =>
  Object.keys(editor.fields).map((fieldLabel) => ({ label: editor.label, editor, fieldLabel })),
);

test.for(requiredFields)("$labelで$fieldLabelだけを空にすると更新を止める", async ({ editor, fieldLabel }, { apiRequest }) => {
  apiRequest.mockResolvedValueOnce(listResponse(editor));
  const wrapper = await mountPage(editor, ["01", "02"]);
  const dialog = await openEditForm(wrapper);
  const field = inputByLabel(dialog, fieldLabel);
  expect(field.element.value).not.toBe("");

  await field.setValue("");
  await clickButton(dialog, "更新");

  expect(field.element.closest(".v-input").textContent).toContain("必ず入力してください");
  expect(wrapper.find(dialogSelector).exists()).toBe(true);
  expect(apiRequest).toHaveBeenCalledTimes(1);
});

test.for(editors)("$labelは選択行に認証付きPUTを送り、成功後に一覧を再取得する", async (editor, { apiRequest }) => {
  apiRequest
    .mockResolvedValueOnce(listResponse(editor))
    .mockResolvedValueOnce({ data: { result: "0" } })
    .mockResolvedValueOnce(listResponse(editor, []));
  const wrapper = await mountPage(editor, ["01", "02"]);
  const dialog = await openEditForm(wrapper);
  for (const [label, value] of Object.entries(editor.fields)) {
    await inputByLabel(dialog, label).setValue(value);
  }

  await clickButton(dialog, "更新");

  expect(apiRequest).toHaveBeenCalledTimes(3);
  const [[initial], [update], [refresh]] = apiRequest.mock.calls;
  expect(initial).toMatchObject({ method: "get", url: editor.listUrl });
  expect(update).toMatchObject({ method: "put", url: `${editor.resource}/${editor.id}` });
  expectSessionRequest(update);
  expect(JSON.parse(update.data)).toEqual(editor.request);
  expect(refresh).toMatchObject({ method: "get", url: editor.listUrl });
  expectSessionRequest(refresh);
  expect(wrapper.find(editIcon).exists()).toBe(false);
  expect(wrapper.findComponent(AppMessageError).exists()).toBe(false);
});

test.for(editors)("$labelは照会権限だけの場合に一覧を表示し、編集操作を表示しない", async (editor, { apiRequest }) => {
  apiRequest.mockResolvedValueOnce(listResponse(editor));
  const wrapper = await mountPage(editor, ["01"]);

  expect(wrapper.find("table").exists()).toBe(true);
  expect(wrapper.find("table").text()).not.toContain("APIキー");
  expect(wrapper.find(editIcon).exists()).toBe(false);
  expect(apiRequest).toHaveBeenCalledTimes(1);
  const [request] = apiRequest.mock.lastCall;
  expect(request).toMatchObject({ method: "get", url: editor.listUrl });
  expectSessionRequest(request);
});

test.for(editors)("$labelは照会権限がない場合に一覧を表示せず、APIを呼び出さない", async (editor, { apiRequest }) => {
  const wrapper = await mountPage(editor, ["02"]);

  expect(wrapper.find("table").exists()).toBe(false);
  expect(apiRequest).not.toHaveBeenCalled();
});

const deletable = editors.filter(({ resource }) => resource === "news" || resource === "note");

test.for(deletable)("$labelの行削除を取り消すと一覧を維持してAPIを呼び出さない", async (editor, { apiRequest }) => {
  apiRequest.mockResolvedValueOnce(listResponse(editor));
  const wrapper = await mountPage(editor, ["01", "02"]);

  await wrapper.get(deleteIcon).trigger("click");
  const confirm = wrapper.get(dialogSelector);
  expect(confirm.text()).toContain("削除確認");
  await clickButton(confirm, "取消");

  expect(wrapper.find(dialogSelector).exists()).toBe(false);
  expect(wrapper.find(deleteIcon).exists()).toBe(true);
  expect(apiRequest).toHaveBeenCalledTimes(1);
});

test.for(deletable)("$labelの行削除を確認すると対象IDにDELETEを送り、一覧を更新する", async (editor, { apiRequest }) => {
  apiRequest
    .mockResolvedValueOnce(listResponse(editor))
    .mockResolvedValueOnce({ data: { result: "0" } })
    .mockResolvedValueOnce(listResponse(editor, []));
  const wrapper = await mountPage(editor, ["01", "02"]);

  await wrapper.get(deleteIcon).trigger("click");
  await clickButton(wrapper.get(dialogSelector), "確認");

  expect(apiRequest).toHaveBeenCalledTimes(3);
  const [, [deletion], [refresh]] = apiRequest.mock.calls;
  expect(deletion).toMatchObject({ method: "delete", url: `${editor.resource}/${editor.id}` });
  expectSessionRequest(deletion);
  expect(refresh).toMatchObject({ method: "get", url: editor.listUrl });
  expect(wrapper.get(dialogSelector).text()).toContain("削除");
  expect(wrapper.find(deleteIcon).exists()).toBe(false);
});

test("一般利用者一覧の2ページ目で選んだ行のメールアドレスと有効期限を編集欄に表示する", async ({ apiRequest }) => {
  const editor = editors.find(({ resource }) => resource === "dashboard_user");
  const secondDashboardUser = {
    seq_user_id: 22,
    mail_address: "second@example.invalid",
    password_expire: "2028/02/29",
  };
  apiRequest
    .mockResolvedValueOnce(listResponse(editor, [editor.row], { current_page_num: 0, total_page: 2 }))
    .mockResolvedValueOnce(listResponse(editor, [secondDashboardUser], { current_page_num: 1, total_page: 2 }));
  const wrapper = await mountPage(editor, ["01", "02"]);
  expect(wrapper.get("tbody").text()).toContain(editor.row.mail_address);

  await clickButton(wrapper, "2");
  const dialog = await openEditForm(wrapper);

  expect(wrapper.get("tbody").text()).not.toContain(editor.row.mail_address);
  expect(inputByLabel(dialog, "メールアドレス").element.value).toBe(secondDashboardUser.mail_address);
  expect(inputByLabel(dialog, "パスワード有効期限").element.value).toBe("2028-02-29");
  await clickButton(dialog, "取消");
  expect(wrapper.find(dialogSelector).exists()).toBe(false);
  expect(apiRequest).toHaveBeenCalledTimes(2);
  const [request] = apiRequest.mock.lastCall;
  expect(request).toMatchObject({ method: "get", url: "dashboard_user?page=1" });
  expectSessionRequest(request);
});

test("健康情報の更新が拒否されるとエラーを表示し、再取得した保存済みの値を一覧に表示する", async ({ apiRequest }) => {
  const editor = editors.find(({ resource }) => resource === "healthinfo");
  const message = "健康情報を更新できませんでした";
  apiRequest
    .mockResolvedValueOnce(listResponse(editor))
    .mockResolvedValueOnce({ data: { result: "1", error: { message } } })
    .mockResolvedValueOnce(listResponse(editor, [{ ...editor.row, height: 172.3 }]));
  const wrapper = await mountPage(editor, ["01", "02"]);
  const dialog = await openEditForm(wrapper);
  await inputByLabel(dialog, "身長").setValue("173.5");

  await clickButton(dialog, "更新");

  expect(wrapper.get('[role="alert"]').text()).toBe(message);
  expect(wrapper.find(dialogSelector).exists()).toBe(false);
  expect(wrapper.getComponent(AppLoading).props("loading")).toBe(false);
  const cells = wrapper.get("tbody").findAll("td").map((cell) => cell.text());
  expect(cells).toContain("172.3");
  expect(cells).not.toContain("173.5");
  expect(apiRequest.mock.calls.map(([request]) => [request.method, request.url])).toEqual([
    ["get", "healthinfo?page=0"],
    ["put", `healthinfo/${editor.id}`],
    ["get", "healthinfo?page=0"],
  ]);
  expect(JSON.parse(apiRequest.mock.calls[1][0].data)).toMatchObject({ height: "173.5" });
});

test("メモの削除に失敗すると完了画面を開かず、一覧に元のメモを残す", async ({ apiRequest }) => {
  const editor = editors.find(({ resource }) => resource === "note");
  apiRequest
    .mockResolvedValueOnce(listResponse(editor))
    .mockRejectedValueOnce(new Error("メモの削除に失敗しました"));
  const wrapper = await mountPage(editor, ["01", "02"]);

  await wrapper.get(deleteIcon).trigger("click");
  await clickButton(wrapper.get(dialogSelector), "確認");

  expect(wrapper.get('[role="alert"]').text()).toContain("メモの削除に失敗しました");
  expect(wrapper.find(dialogSelector).exists()).toBe(false);
  expect(wrapper.get("tbody").text()).toContain(editor.row.title);
  expect(wrapper.find(deleteIcon).exists()).toBe(true);
  expect(wrapper.getComponent(AppLoading).props("loading")).toBe(false);
  expect(apiRequest).toHaveBeenCalledTimes(2);
  const [request] = apiRequest.mock.lastCall;
  expect(request).toMatchObject({ method: "delete", url: `note/${editor.id}` });
  expectSessionRequest(request);
});

test("メモ一覧の本文は15文字まではそのまま表示し、16文字目から省略する", async ({ apiRequest }) => {
  const editor = editors.find(({ resource }) => resource === "note");
  const detail = "あいうえおかきくけこさしすせそ";
  apiRequest.mockResolvedValueOnce(listResponse(editor, [
    { ...editor.row, detail },
    { ...editor.row, seq_root_user_note_info_id: 25, detail: `${detail}た` },
  ]));
  const wrapper = await mountPage(editor, ["01"]);
  const rows = wrapper.findAll("tbody tr");

  expect(rows).toHaveLength(2);
  expect(rows[0].findAll("td").map((cell) => cell.text())).toContain(detail);
  expect(rows[1].findAll("td").map((cell) => cell.text())).toContain(`${detail}...`);
});

test("体組成の範囲外入力を止め、修正した測定値と解除した項目を送る", async ({ apiRequest }) => {
  const editor = editors.find(({ resource }) => resource === "healthinfo");
  apiRequest
    .mockResolvedValueOnce(listResponse(editor, [{ ...editor.row, waist_circumference: 75 }]))
    .mockResolvedValueOnce({ data: { result: "0" } })
    .mockResolvedValueOnce(listResponse(editor, []));
  const wrapper = await mountPage(editor, ["01", "02"]);
  const dialog = await openEditForm(wrapper);
  for (const [label, invalid, valid] of [
    ["体脂肪率 (%)", "100", "20.125"],
    ["筋肉量 (kg)", "66", "32"],
    ["腹囲 (cm)", "0.1234", ""],
  ]) {
    const field = inputByLabel(dialog, label);
    await field.setValue(invalid);
    await clickButton(dialog, "更新");
    expect(apiRequest).toHaveBeenCalledTimes(1);
    await field.setValue(valid);
  }
  await clickButton(dialog, "更新");
  expect(JSON.parse(apiRequest.mock.calls[1][0].data)).toMatchObject({
    body_fat_percentage: 20.125, muscle_mass: 32, waist_circumference: null,
  });
});
