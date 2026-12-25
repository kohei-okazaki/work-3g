import { useNuxtApp } from "#imports";
import { mountSuspended } from "@nuxt/test-utils/runtime";
import { flushPromises } from "@vue/test-utils";
import { expect } from "vitest";
import AppDatePicker from "../../components/AppDatePicker.vue";
import DashboardUser from "../../pages/dashboard-user/index.vue";
import HealthInfo from "../../pages/healthinfo/index.vue";
import News from "../../pages/news/index.vue";
import Note from "../../pages/note/index.vue";
import { expectSessionRequest, test } from "./apiRequest.mjs";
import { dialogStub } from "./dialogStub.mjs";
import { buttonByText, clickButton, inputByLabel } from "./form.mjs";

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
    fields: { "タイトル": "更新後", "日付": "2028-02-29", "本文": "更新後の本文", "タグ名": "重要" },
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
    fields: { "件名": "更新後", "本文": "更新後の本文" },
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

test("更新後に再取得だけ失敗した場合、保存前のデータを再編集させず再試行で復帰する", async ({ apiRequest }) => {
  const editor = editors.find(item => item.resource === "healthinfo");
  apiRequest.mockResolvedValueOnce(listResponse(editor))
    .mockResolvedValueOnce({ data: { result: "0" } })
    .mockRejectedValueOnce(new Error("offline"))
    .mockResolvedValueOnce(listResponse(editor, [{ ...editor.row, weight: 67 }]));
  const wrapper = await mountPage(editor, ["01", "02"]);
  const dialog = await openEditForm(wrapper);
  await inputByLabel(dialog, "体重").setValue("67");
  await clickButton(dialog, "更新");
  expect(wrapper.text()).toContain("健康情報を更新しました");
  expect(wrapper.get('[role="alert"]').text()).toContain("更新前の一覧です");
  expect(wrapper.get('[aria-label="健康情報を編集"]').element.disabled).toBe(true);
  await clickButton(wrapper, "再試行");
  const fresh = await openEditForm(wrapper);
  expect(inputByLabel(fresh, "体重").element.value).toBe("67");
  expect(apiRequest.mock.calls.map(([request]) => request.method)).toEqual(["get", "put", "get", "get"]);
});

test("編集中に変更権限を失うとエラーと下書きを表示し、再送信を止める", async ({ apiRequest, sessionRequest }) => {
  const editor = editors.find(item => item.resource === "note");
  apiRequest.mockResolvedValueOnce(listResponse(editor))
    .mockRejectedValueOnce({ response: { status: 403 }, config: { url: "note/24" } });
  sessionRequest.mockResolvedValueOnce({
    data: { seq_login_id: "42", roles: [{ value: "01" }, { value: "02" }], csrf_token: "masked-csrf" },
  }).mockResolvedValueOnce({
    data: { seq_login_id: "42", roles: [{ value: "01" }], csrf_token: "masked-csrf" },
  });
  const wrapper = await mountPage(editor, ["01", "02"]);
  const dialog = await openEditForm(wrapper);
  await inputByLabel(dialog, "本文").setValue("作業中の内容");
  await clickButton(dialog, "更新");
  expect(dialog.text()).toContain("この操作を行う権限がありません。");
  expect(inputByLabel(dialog, "本文").element.value).toBe("作業中の内容");
  expect(dialog.findAll("button").map(button => button.text())).not.toContain("更新");
  expect(wrapper.find(editIcon).exists()).toBe(false);
  expect(apiRequest).toHaveBeenCalledTimes(2);
});

test.for(requiredFields)("「$label」で「$fieldLabel」だけを空にすると更新を止める", async ({ editor, fieldLabel }, { apiRequest }) => {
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

test.for(editors)("「$label」は選択行に認証付きPUTを送り、成功後に一覧を再取得する", async (editor, { apiRequest }) => {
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
  expect(wrapper.find(dialogSelector).exists()).toBe(false);
  expect(wrapper.text()).toContain("更新しました");
  expect(wrapper.find('.v-alert[role="alert"]').exists()).toBe(false);
});

test.for(editors)("「$label」は照会権限だけの場合に一覧を表示し、編集操作を表示しない", async (editor, { apiRequest }) => {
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

test.for(editors)("「$label」は二重送信を防ぎ、通信失敗後に同じ入力値で再試行できる", async (editor, { apiRequest }) => {
  const response = Promise.withResolvers();
  apiRequest
    .mockResolvedValueOnce(listResponse(editor))
    .mockReturnValueOnce(response.promise)
    .mockResolvedValueOnce({ data: { result: "0" } })
    .mockResolvedValueOnce(listResponse(editor, []));
  const wrapper = await mountPage(editor, ["01", "02"]);
  const dialog = await openEditForm(wrapper);
  for (const [label, value] of Object.entries(editor.fields)) {
    await inputByLabel(dialog, label).setValue(value);
  }

  const submit = buttonByText(dialog, "更新");
  await Promise.all([submit.trigger("click"), submit.trigger("click")]);
  await flushPromises();
  expect(apiRequest).toHaveBeenCalledTimes(2);
  expect(submit.element.disabled).toBe(true);

  response.reject(new Error("通信に失敗しました"));
  await flushPromises();
  expect(dialog.get('.v-alert[role="alert"]').text()).toContain("通信に失敗しました");
  expect(submit.element.disabled).toBe(false);
  for (const [label, value] of Object.entries(editor.fields)) {
    expect(inputByLabel(dialog, label).element.value).toBe(value);
  }
  await clickButton(dialog, "更新");
  expect(apiRequest.mock.calls.map(([request]) => request.method)).toEqual(["get", "put", "put", "get"]);
  expect(JSON.parse(apiRequest.mock.calls[2][0].data)).toEqual(editor.request);
  expect(wrapper.find(editIcon).exists()).toBe(false);
});

test.for(editors)("「$label」は照会権限がない場合に一覧を表示せず、APIを呼び出さない", async (editor, { apiRequest }) => {
  const wrapper = await mountPage(editor, ["02"]);

  expect(wrapper.find("table").exists()).toBe(false);
  expect(apiRequest).not.toHaveBeenCalled();
});

const deletable = editors.filter(({ resource }) => resource === "news" || resource === "note");

test.for(deletable)("「$label」の行削除を取り消すと一覧を維持してAPIを呼び出さない", async (editor, { apiRequest }) => {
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

test.for(deletable)("「$label」の行削除を確認すると対象IDにDELETEを送り、一覧を更新する", async (editor, { apiRequest }) => {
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
  expect(wrapper.find(dialogSelector).exists()).toBe(false);
  expect(wrapper.text()).toContain("削除しました");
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

test("一般利用者30件から利用者IDとメールアドレスで絞り込み、ファイル設定と備考の全文を確認できる", async ({ apiRequest }) => {
  const editor = editors.find(({ resource }) => resource === "dashboard_user");
  const remarks = "備考の全文を表示".repeat(10);
  const rows = Array.from({ length: 30 }, (_, index) => ({
    ...editor.row, seq_user_id: 30 - index, mail_address: `user-${30 - index}@example.invalid`,
    header_flag: "1", footer_flag: "0", mask_flag: "1", enclosure_char_flag: "0", remarks,
  }));
  apiRequest.mockResolvedValueOnce(listResponse(editor, rows));
  const wrapper = await mountPage(editor, ["01"]);
  expect(wrapper.findAll("tbody tr")).toHaveLength(30);
  const search = wrapper.get('[role="search"]');
  await inputByLabel(search, "利用者ID").setValue("2");
  await inputByLabel(search, "メールアドレス").setValue("USER-1");
  expect(wrapper.findAll("tbody tr")).toHaveLength(1);
  expect(wrapper.get("tbody").text()).toContain("user-12@example.invalid");
  await wrapper.get("tbody .list-link").trigger("click");
  const dialog = wrapper.get(dialogSelector);
  expect(dialog.text()).toContain(remarks);
  expect(dialog.text()).toContain("ファイル設定");
  expect(dialog.findAll("dd").slice(-4).map(cell => cell.text())).toEqual(["あり", "なし", "あり", "なし"]);
  await clickButton(dialog, "閉じる");
  expect(wrapper.findAll("tbody tr")).toHaveLength(1);
  await clickButton(search, "クリア");
  expect(wrapper.findAll("tbody tr")).toHaveLength(30);
  expect(apiRequest).toHaveBeenCalledTimes(1);
});

test("未設定の有効期限をカレンダーで選び、入力エラー後も日付を保持し、変更破棄を確認する", async ({ apiRequest }) => {
  const editor = editors.find(({ resource }) => resource === "dashboard_user");
  const message = "未来の日付を指定してください";
  apiRequest
    .mockResolvedValueOnce(listResponse(editor, [{ ...editor.row, password_expire: null }]))
    .mockRejectedValueOnce({ response: { status: 400, data: { errors: [{ message }] } } });
  const wrapper = await mountPage(editor, ["01", "02"]);
  const dialog = await openEditForm(wrapper);
  const expiry = inputByLabel(dialog, "パスワード有効期限");
  expect(expiry.element.value).toBe("");
  await dialog.get('button[aria-label="パスワード有効期限のカレンダー"]').trigger("click");
  wrapper.getComponent(AppDatePicker).vm.$emit("update:modelValue", "2020-02-29");
  await clickButton(dialog, "更新");
  expect(wrapper.findComponent(AppDatePicker).exists()).toBe(false);
  expect(dialog.text()).toContain(message);
  expect(expiry.element.value).toBe("2020-02-29");
  expect(JSON.parse(apiRequest.mock.lastCall[0].data).password_expire).toBe("2020/02/29");
  await clickButton(dialog, "取消");
  await clickButton(wrapper, "編集を続ける");
  expect(expiry.element.value).toBe("2020-02-29");
  await dialog.trigger("keydown", { key: "Escape" });
  await clickButton(wrapper, "破棄する");
  expect(wrapper.find(dialogSelector).exists()).toBe(false);
  expect(apiRequest).toHaveBeenCalledTimes(2);
});

test("健康情報30件を全て表示し、ページ移動と再計算後もIDの組合せで絞り込む", async ({ apiRequest }) => {
  const editor = editors.find(({ resource }) => resource === "healthinfo");
  const rows = Array.from({ length: 30 }, (_, index) => ({ ...editor.row, seq_health_info_id: 60 - index }));
  const next = { current_page_num: 1, total_page: 2 };
  const calculated = {
    ...editor.row, height: 172.5, bmi: 21.85, standard_weight: 65.46, bmi_status: { message: "普通体重" },
    body_fat_percentage: 20, muscle_mass: 30, waist_circumference: 80, body_fat_mass: 13, lean_body_mass: 52,
  };
  apiRequest
    .mockResolvedValueOnce(listResponse(editor, rows, { current_page_num: 0, total_page: 2 }))
    .mockResolvedValueOnce(listResponse(editor, [editor.row, { ...editor.row, seq_health_info_id: 21, seq_user_id: 8 }], next))
    .mockResolvedValueOnce({ data: { result: "0" } })
    .mockResolvedValueOnce(listResponse(editor, [calculated], next));
  const wrapper = await mountPage(editor, ["01", "02"]);
  expect(wrapper.findAll("tbody tr")).toHaveLength(30);
  const search = wrapper.get('[role="search"]');
  await inputByLabel(search, "健康情報ID").setValue("2");
  await inputByLabel(search, "利用者ID").setValue("21");
  await clickButton(wrapper, "2");
  expect(wrapper.findAll("tbody tr")).toHaveLength(1);
  const edit = await openEditForm(wrapper);
  await inputByLabel(edit, "身長").setValue("0");
  await clickButton(edit, "更新");
  expect(apiRequest).toHaveBeenCalledTimes(2);
  await inputByLabel(edit, "身長").setValue("172.5");
  await clickButton(edit, "更新");
  expect(apiRequest.mock.lastCall[0].url).toBe("healthinfo?page=1");
  expect(inputByLabel(search, "健康情報ID").element.value).toBe("2");
  expect(inputByLabel(search, "利用者ID").element.value).toBe("21");
  expect(wrapper.get("tbody").text()).toContain("普通体重");
  await wrapper.get('button[aria-label="健康情報の詳細を表示"]').trigger("click");
  const values = wrapper.get(dialogSelector).findAll("dd").map(cell => cell.text());
  expect(values).toEqual(expect.arrayContaining(["172.5", "65", "20", "30", "80", "21.85", "65.46", "13", "52", "普通体重"]));
  expect(apiRequest).toHaveBeenCalledTimes(4);
});

test("健康情報の更新が拒否されると、一覧の保存済みの値とダイアログの入力値を分けて保持する", async ({ apiRequest }) => {
  const editor = editors.find(({ resource }) => resource === "healthinfo");
  const message = "健康情報を更新できませんでした";
  apiRequest
    .mockResolvedValueOnce(listResponse(editor))
    .mockResolvedValueOnce({ data: { result: "1", errors: [{ message }] } });
  const wrapper = await mountPage(editor, ["01", "02"]);
  const dialog = await openEditForm(wrapper);
  await inputByLabel(dialog, "身長").setValue("173.5");

  await clickButton(dialog, "更新");

  expect(dialog.get('.v-alert[role="alert"]').text()).toContain(message);
  expect(inputByLabel(wrapper.get(dialogSelector), "身長").element.value).toBe("173.5");
  expect(buttonByText(dialog, "更新").element.disabled).toBe(false);
  const cells = wrapper.get("tbody").findAll("td").map((cell) => cell.text());
  expect(cells).toContain("170");
  expect(cells).not.toContain("173.5");
  expect(apiRequest.mock.calls.map(([request]) => [request.method, request.url])).toEqual([
    ["get", "healthinfo?page=0"],
    ["put", `healthinfo/${editor.id}`],
  ]);
  expect(JSON.parse(apiRequest.mock.calls[1][0].data)).toMatchObject({ height: "173.5" });
});

test("健康情報編集の通信障害と403を区別し、自動再送せず変更の破棄を確認してリセットする", async ({ apiRequest }) => {
  const editor = editors.find(({ resource }) => resource === "healthinfo");
  apiRequest
    .mockResolvedValueOnce(listResponse(editor))
    .mockRejectedValueOnce({ isAxiosError: true, message: "Network Error" })
    .mockRejectedValueOnce({ response: { status: 403 } });
  const wrapper = await mountPage(editor, ["01", "02"]);
  const dialog = await openEditForm(wrapper);
  const field = inputByLabel(dialog, "体重");
  await field.setValue("66");
  await clickButton(dialog, "更新");
  expect(dialog.text()).toContain("健康情報を更新できませんでした。");
  await clickButton(dialog, "更新");
  expect(dialog.text()).toContain("この操作を行う権限がありません。");
  expect(field.element.value).toBe("66");
  await clickButton(dialog, "リセット");
  await clickButton(wrapper, "破棄する");
  expect(field.element.value).toBe("");
  expect(dialog.find(".v-alert").exists()).toBe(false);
  expect(apiRequest.mock.calls.map(([request]) => request.method)).toEqual(["get", "put", "put"]);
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
  expect(wrapper.get("tbody .mdi-delete").element.closest("button").disabled).toBe(false);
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
