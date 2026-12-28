import { useNuxtApp } from "#imports";
import { mountSuspended } from "@nuxt/test-utils/runtime";
import { flushPromises } from "@vue/test-utils";
import { expect } from "vitest";
import { VChip, VSelect } from "vuetify/components";
import Inquiry from "../../pages/inquiry/index.vue";
import { expectSessionRequest, test } from "./apiRequest.mjs";
import { dialogStub } from "./dialogStub.mjs";
import { clickButton, inputByLabel } from "./form.mjs";

const url = "inquiry";

function statusResponse() {
  return {
    data: {
      result: "0",
      statuses: [
        { label: "未対応", value: "00" },
        { label: "対応中", value: "01" },
        { label: "完了", value: "02" },
      ],
    },
  };
}

function pageResponse(page, title) {
  return {
    data: {
      result: "0",
      paging: { current_page_num: page, total_page: 2 },
      inquiry_list: [{
        seq_inquiry_mng_id: 123,
        title,
        status: { label: "未対応", value: "00" },
        type: { label: "その他" },
      }],
    },
  };
}

async function mountInquiry(permissions) {
  const { $store } = useNuxtApp();
  $store.commit("auth/setSession", { seq_login_id: "42" });
  $store.commit("auth/setUserData", { roles: permissions.map((value) => ({ value })) });
  const wrapper = await mountSuspended(Inquiry, {
    route: false,
    global: { stubs: { VDialog: dialogStub } },
  });
  await flushPromises();
  return wrapper;
}

test("照会権限がない場合は一覧とステータスを取得せず、テーブルを表示しない", async ({ apiRequest }) => {
  const wrapper = await mountInquiry([]);

  expect(wrapper.find("table").exists()).toBe(false);
  expect(apiRequest).not.toHaveBeenCalled();
});

test("照会権限だけの場合は一覧を表示し、ステータス変更欄を表示しない", async ({ apiRequest }) => {
  apiRequest.mockResolvedValueOnce(pageResponse(0, "照会対象")).mockResolvedValueOnce(statusResponse());
  const wrapper = await mountInquiry(["01"]);

  expect(wrapper.get("tbody").text()).toContain("照会対象");
  expect(wrapper.get("tbody").text()).toContain("未対応");
  expect(wrapper.get("tbody").findComponent(VSelect).exists()).toBe(false);
  const [request] = apiRequest.mock.calls[0];
  expect(request).toMatchObject({ method: "get", url: `${url}?page=0` });
  expectSessionRequest(request);
});

test("問い合わせが0件のときは一覧に空表示を出し、更新操作を表示しない", async ({ apiRequest }) => {
  apiRequest.mockResolvedValueOnce({
    data: {
      result: "0",
      paging: { current_page_num: 0, total_page: 0 },
      inquiry_list: [],
    },
  }).mockResolvedValueOnce(statusResponse());
  const wrapper = await mountInquiry(["01", "02"]);

  expect(wrapper.get("tbody").text()).toContain("データはありません。");
  expect(wrapper.get("tbody").findComponent(VSelect).exists()).toBe(false);
  expect(wrapper.find('[role="alert"]').exists()).toBe(false);
  expect(apiRequest.mock.calls.map(([request]) => [request.method, request.url])).toEqual([
    ["get", `${url}?page=0`],
    ["get", `${url}/status`],
  ]);
});

test("問い合わせ一覧の取得失敗を表示し、ステータスの変更を送信しない", async ({ apiRequest }) => {
  apiRequest
    .mockRejectedValueOnce(new Error("Network Error"))
    .mockResolvedValueOnce(statusResponse());
  const wrapper = await mountInquiry(["01", "02"]);

  expect(wrapper.get('[role="alert"]').text()).toContain("問い合わせを取得できませんでした");
  expect(wrapper.get("tbody").findComponent(VSelect).exists()).toBe(false);
  expect(apiRequest.mock.calls.map(([request]) => [request.method, request.url])).toEqual([
    ["get", `${url}?page=0`],
    ["get", `${url}/status`],
  ]);
});

test("画面の2ページ目を選ぶとAPIのページ番号1を送り、一覧を置き換える", async ({ apiRequest }) => {
  apiRequest
    .mockResolvedValueOnce(pageResponse(0, "最初の問い合わせ"))
    .mockResolvedValueOnce(statusResponse())
    .mockResolvedValueOnce(pageResponse(1, "次の問い合わせ"));
  const wrapper = await mountInquiry(["01", "02"]);
  expect(wrapper.get("tbody").text()).toContain("最初の問い合わせ");

  await clickButton(wrapper, "2");

  const [request] = apiRequest.mock.lastCall;
  expect(request).toMatchObject({ method: "get", url: `${url}?page=1` });
  expectSessionRequest(request);
  expect(wrapper.get("tbody").text()).toContain("次の問い合わせ");
  expect(wrapper.get("tbody").text()).not.toContain("最初の問い合わせ");
});

test("ステータス変更が失敗するとエラーを表示し、一覧を再取得する", async ({ apiRequest }) => {
  apiRequest
    .mockResolvedValueOnce(pageResponse(0, "更新対象"))
    .mockResolvedValueOnce(statusResponse())
    .mockResolvedValueOnce({ data: { result: "1", error: { message: "ステータスを更新できませんでした" } } })
    .mockResolvedValueOnce(pageResponse(0, "更新対象"));
  const wrapper = await mountInquiry(["01", "02"]);
  const select = wrapper.get("tbody").getComponent(VSelect);
  expect(select.props("modelValue")).toBe("00");

  select.vm.$emit("update:modelValue", "02");
  await flushPromises();

  const [request] = apiRequest.mock.calls[2];
  expect(request).toMatchObject({ method: "put", url: `${url}/123` });
  expectSessionRequest(request);
  expect(JSON.parse(request.data)).toEqual({ status: "02", seq_login_id: "42" });
  expect(apiRequest).toHaveBeenCalledTimes(4);
  expect(apiRequest.mock.lastCall[0]).toMatchObject({ method: "get", url: `${url}?page=0` });
  expect(wrapper.get("tbody").getComponent(VSelect).props("modelValue")).toBe("00");
  expect(wrapper.get('[role="alert"]').text()).toBe("ステータスを更新できませんでした");
});

test("問い合わせ一覧で選んだ行の本文を詳細に表示し、閉じても一覧を維持する", async ({ apiRequest }) => {
  const response = pageResponse(0, "最初の問い合わせ");
  const first = response.data.inquiry_list[0];
  first.body = "最初の問い合わせ本文";
  response.data.inquiry_list.push({
    ...first,
    seq_inquiry_mng_id: 124,
    title: "次の問い合わせ",
    body: "次の問い合わせ本文",
  });
  apiRequest.mockResolvedValueOnce(response).mockResolvedValueOnce(statusResponse());
  const wrapper = await mountInquiry(["01"]);
  const rows = wrapper.findAll("tbody tr");
  expect(rows).toHaveLength(2);

  await rows[1].get('[aria-label="問い合わせの詳細を表示"]').trigger("click");

  const dialog = wrapper.get('[role="dialog"]');
  expect(dialog.text()).toContain("問い合わせ内容");
  expect(dialog.text()).toContain("次の問い合わせ本文");
  expect(dialog.text()).not.toContain("最初の問い合わせ本文");
  await clickButton(dialog, "閉じる");
  expect(wrapper.find('[role="dialog"]').exists()).toBe(false);
  expect(wrapper.get("tbody").text()).toContain("最初の問い合わせ");
  expect(wrapper.get("tbody").text()).toContain("次の問い合わせ");
  expect(apiRequest).toHaveBeenCalledTimes(2);
});

test("ステータス変更が成功すると、再取得したステータスを選択欄に表示する", async ({ apiRequest }) => {
  const refreshed = pageResponse(0, "対応する問い合わせ");
  refreshed.data.inquiry_list[0].status = { label: "完了", value: "02" };
  apiRequest
    .mockResolvedValueOnce(pageResponse(0, "対応する問い合わせ"))
    .mockResolvedValueOnce(statusResponse())
    .mockResolvedValueOnce({ data: { result: "0" } })
    .mockResolvedValueOnce({ data: { result: "0", count: 12 } })
    .mockResolvedValueOnce(refreshed);
  const wrapper = await mountInquiry(["01", "02"]);
  const select = wrapper.get("tbody").getComponent(VSelect);
  expect(select.props("modelValue")).toBe("00");
  expect(wrapper.get("tbody").getComponent(VChip).text()).toBe("未対応");

  select.vm.$emit("update:modelValue", "02");
  await flushPromises();

  expect(wrapper.get("tbody").getComponent(VSelect).props("modelValue")).toBe("02");
  expect(wrapper.get("tbody").getComponent(VChip).text()).toBe("完了");
  expect(wrapper.find('[role="alert"]').exists()).toBe(false);
  expect(apiRequest).toHaveBeenCalledTimes(5);
  const [, , [update], [notice], [refresh]] = apiRequest.mock.calls;
  expect(notice).toMatchObject({ method: "get", url: "inquiry/notice" });
  expect(useNuxtApp().$inquiryNotice.count).toBe(12);
  expect(update).toMatchObject({ method: "put", url: `${url}/123` });
  expectSessionRequest(update);
  expect(JSON.parse(update.data)).toEqual({ status: "02", seq_login_id: "42" });
  expect(refresh).toMatchObject({ method: "get", url: `${url}?page=0` });
});

test("取得した20件をすべて表示し、状態タブとID・タイトル・種別を組み合わせて解除できる", async ({ apiRequest }) => {
  const response = pageResponse(0, "test");
  const statuses = statusResponse().data.statuses;
  response.data.inquiry_list = Array.from({ length: 20 }, (_, i) => ({
    seq_inquiry_mng_id: 100 + i,
    title: "受付ABC" + i,
    status: statuses[i % 3],
    type: { label: i % 2 ? "登録" : "照会" },
  }));
  apiRequest.mockResolvedValueOnce(response).mockResolvedValueOnce(statusResponse());
  const wrapper = await mountInquiry(["01"]);
  expect(wrapper.findAll("tbody tr")).toHaveLength(20);
  expect(wrapper.get("tbody").findAllComponents(VChip).slice(0, 3).map(b => b.props("color")))
    .toEqual(["warning", "info", "success"]);
  await clickButton(wrapper, "対応中");
  await inputByLabel(wrapper, "管理ID").setValue("11");
  await inputByLabel(wrapper, "タイトル").setValue(" bc1 ");
  wrapper.getComponent(VSelect).vm.$emit("update:modelValue", "登録");
  await flushPromises();
  expect(wrapper.findAll("tbody tr")).toHaveLength(2);
  expect(wrapper.get("tbody").text()).toContain("受付ABC13");
  expect(wrapper.get("tbody").text()).toContain("受付ABC19");
  expect(wrapper.get(".list-footer").text()).toContain("2 / 20 件");
  await clickButton(wrapper, "クリア");
  expect(wrapper.findAll("tbody tr")).toHaveLength(20);
  expect(apiRequest).toHaveBeenCalledTimes(2);
});

test("更新の二重送信を防ぎ、再取得が失敗しても確定した状態と対応者を反映する", async ({ apiRequest }) => {
  const update = Promise.withResolvers();
  apiRequest.mockResolvedValueOnce(pageResponse(0, "変更対象")).mockResolvedValueOnce(statusResponse())
    .mockReturnValueOnce(update.promise)
    .mockResolvedValueOnce({ data: { result: "0", count: 0 } })
    .mockRejectedValueOnce(new Error("offline"));
  const wrapper = await mountInquiry(["01", "02"]);
  await clickButton(wrapper, "未対応");
  const select = wrapper.get("tbody").getComponent(VSelect);
  select.vm.$emit("update:modelValue", "02");
  select.vm.$emit("update:modelValue", "01");
  await flushPromises();
  expect(select.props("disabled")).toBe(true);
  expect(apiRequest).toHaveBeenCalledTimes(3);
  update.resolve({ data: { result: "0" } });
  await flushPromises();
  expect(wrapper.get(".list-footer").text()).toContain("0 / 1 件");
  expect(wrapper.get('[role="alert"]').text()).toContain("取得できません");
  await clickButton(wrapper, "完了");
  expect(wrapper.get("tbody").text()).toContain("42");
  expect(wrapper.get("tbody").getComponent(VChip).props("color")).toBe("success");
  expect(useNuxtApp().$inquiryNotice.count).toBe(0);
  expect(apiRequest).toHaveBeenCalledTimes(5);
});

test("マスタだけが失敗した場合は状態変更を止め、マスタだけを再試行する", async ({ apiRequest }) => {
  apiRequest.mockResolvedValueOnce(pageResponse(0, "表示対象"))
    .mockResolvedValueOnce({ data: { result: "1", error: { message: "マスタ取得失敗" } } })
    .mockResolvedValueOnce(statusResponse());
  const wrapper = await mountInquiry(["01", "02"]);
  expect(wrapper.get('[role="alert"]').text()).toContain("マスタ取得失敗");
  expect(wrapper.get("tbody").text()).toContain("表示対象");
  expect(wrapper.get("tbody").findComponent(VSelect).exists()).toBe(false);
  await clickButton(wrapper, "再試行");
  expect(wrapper.get("tbody").getComponent(VSelect).props("items")).toEqual(statusResponse().data.statuses);
  expect(apiRequest.mock.lastCall[0].url).toBe("inquiry/status");
});

test("検索0件でも次へ進め、遅れて届いた旧応答はページも検索結果も上書きしない", async ({ apiRequest }) => {
  const first = pageResponse(0, "最初");
  first.data.paging.total_page = 3;
  const old = Promise.withResolvers();
  const last = pageResponse(2, "新しい記録");
  last.data.paging.total_page = 3;
  apiRequest.mockResolvedValueOnce(first).mockResolvedValueOnce(statusResponse())
    .mockReturnValueOnce(old.promise).mockResolvedValueOnce(last);
  const wrapper = await mountInquiry(["01"]);
  await inputByLabel(wrapper, "タイトル").setValue("記録");
  expect(wrapper.get("tbody").text()).toContain("検索条件に一致するデータはありません。");
  await clickButton(wrapper, "2");
  await clickButton(wrapper, "3");
  expect(wrapper.get("tbody").text()).toContain("新しい記録");
  old.resolve(pageResponse(1, "古い記録"));
  await flushPromises();
  expect(wrapper.get("tbody").text()).toContain("新しい記録");
  expect(wrapper.get(".v-pagination__item--is-active").text()).toBe("3");
  expect(apiRequest.mock.calls.map(([request]) => request.url)).toEqual([
    "inquiry?page=0", "inquiry/status", "inquiry?page=1", "inquiry?page=2",
  ]);
});
