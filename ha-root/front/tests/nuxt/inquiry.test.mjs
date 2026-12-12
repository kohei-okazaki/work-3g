import { useNuxtApp } from "#imports";
import { mountSuspended } from "@nuxt/test-utils/runtime";
import { flushPromises } from "@vue/test-utils";
import { expect } from "vitest";
import { VSelect } from "vuetify/components";
import Inquiry from "../../pages/inquiry/index.vue";
import { test } from "./apiRequest.mjs";
import { dialogStub } from "./dialogStub.mjs";
import { clickButton } from "./form.mjs";

const url = "https://example.invalid/api/root/inquiry";
const token = "Bearer unit-test-token";

function statusResponse() {
  return {
    data: {
      result: "0",
      statuses: [
        { label: "未対応", value: "01" },
        { label: "対応済み", value: "02" },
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
        status: { label: "未対応", value: "01" },
        type: { label: "その他" },
      }],
    },
  };
}

async function mountInquiry(permissions) {
  const { $store } = useNuxtApp();
  $store.commit("auth/setToken", { seq_login_id: "42", token });
  $store.commit("auth/setUserData", { roles: permissions.map((value) => ({ value })) });
  const wrapper = await mountSuspended(Inquiry, {
    route: false,
    global: { stubs: { VDialog: dialogStub } },
  });
  await flushPromises();
  return wrapper;
}

test("照会権限がない場合は一覧を取得せず、テーブルを表示しない", async ({ apiRequest }) => {
  apiRequest.mockResolvedValueOnce(statusResponse());
  const wrapper = await mountInquiry([]);

  expect(wrapper.find("table").exists()).toBe(false);
  expect(apiRequest).toHaveBeenCalledTimes(1);
  expect(apiRequest.mock.lastCall[0]).toMatchObject({ method: "get", url: `${url}/status` });
});

test("照会権限だけの場合は一覧を表示し、ステータス変更欄を表示しない", async ({ apiRequest }) => {
  apiRequest.mockResolvedValueOnce(pageResponse(0, "照会対象")).mockResolvedValueOnce(statusResponse());
  const wrapper = await mountInquiry(["01"]);

  expect(wrapper.get("tbody").text()).toContain("照会対象");
  expect(wrapper.get("tbody").text()).toContain("未対応");
  expect(wrapper.findComponent(VSelect).exists()).toBe(false);
  const [request] = apiRequest.mock.calls[0];
  expect(request).toMatchObject({ method: "get", url: `${url}?page=0` });
  expect(request.headers.get("Authorization")).toBe(token);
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

  expect(wrapper.get("tbody").text()).toContain("No data available");
  expect(wrapper.findComponent(VSelect).exists()).toBe(false);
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

  expect(wrapper.get('[role="alert"]').text()).toContain("Network Error");
  expect(wrapper.findComponent(VSelect).exists()).toBe(false);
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
  expect(request.headers.get("Authorization")).toBe(token);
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
  expect(select.props("modelValue")).toBe("01");

  select.vm.$emit("update:modelValue", "02");
  await flushPromises();

  const [request] = apiRequest.mock.calls[2];
  expect(request).toMatchObject({ method: "put", url: `${url}/123` });
  expect(request.headers.get("Authorization")).toBe(token);
  expect(JSON.parse(request.data)).toEqual({ status: "02", seq_login_id: "42" });
  expect(apiRequest).toHaveBeenCalledTimes(4);
  expect(apiRequest.mock.lastCall[0]).toMatchObject({ method: "get", url: `${url}?page=0` });
  expect(wrapper.get("tbody").getComponent(VSelect).props("modelValue")).toBe("01");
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

  await rows[1].get(".mdi-information").trigger("click");

  const dialog = wrapper.get('[role="dialog"]');
  expect(dialog.text()).toContain("問い合わせ内容");
  expect(dialog.get("textarea").element.value).toBe("次の問い合わせ本文");
  await clickButton(dialog, "閉じる");
  expect(wrapper.find('[role="dialog"]').exists()).toBe(false);
  expect(wrapper.get("tbody").text()).toContain("最初の問い合わせ");
  expect(wrapper.get("tbody").text()).toContain("次の問い合わせ");
  expect(apiRequest).toHaveBeenCalledTimes(2);
});

test("ステータス変更が成功すると、再取得したステータスを選択欄に表示する", async ({ apiRequest }) => {
  const refreshed = pageResponse(0, "対応する問い合わせ");
  refreshed.data.inquiry_list[0].status = { label: "対応済み", value: "02" };
  apiRequest
    .mockResolvedValueOnce(pageResponse(0, "対応する問い合わせ"))
    .mockResolvedValueOnce(statusResponse())
    .mockResolvedValueOnce({ data: { result: "0" } })
    .mockResolvedValueOnce(refreshed);
  const wrapper = await mountInquiry(["01", "02"]);
  const select = wrapper.get("tbody").getComponent(VSelect);
  expect(select.text()).toContain("未対応");

  select.vm.$emit("update:modelValue", "02");
  await flushPromises();

  expect(wrapper.get("tbody").getComponent(VSelect).text()).toContain("対応済み");
  expect(wrapper.find('[role="alert"]').exists()).toBe(false);
  expect(apiRequest).toHaveBeenCalledTimes(4);
  const [, , [update], [refresh]] = apiRequest.mock.calls;
  expect(update).toMatchObject({ method: "put", url: `${url}/123` });
  expect(update.headers.get("Authorization")).toBe(token);
  expect(JSON.parse(update.data)).toEqual({ status: "02", seq_login_id: "42" });
  expect(refresh).toMatchObject({ method: "get", url: `${url}?page=0` });
});
