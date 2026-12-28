import { useNuxtApp } from "#imports";
import { mountSuspended } from "@nuxt/test-utils/runtime";
import { flushPromises } from "@vue/test-utils";
import { afterEach, beforeEach, expect, vi } from "vitest";
import Top from "../../pages/index.vue";
import { expectSessionRequest, test } from "./apiRequest.mjs";
import { clickButton } from "./form.mjs";

const summary = {
  dashboard_user_count: 12345, health_info_count: 2345, api_error_count: 32, failed_job_count: 3,
};
const recent = {
  inquiry_list: [{
    seq_inquiry_mng_id: 24, title: "操作について", status: { value: "00", label: "未対応" },
    reg_date: "2026/01/01 00:10:00",
  }],
  job_list: [
    { job_name: "取込", status: "STARTED", start_time: "2026/01/01 00:11:00", end_time: null },
    { job_name: "取込", status: "FAILED", start_time: "2026/01/01 00:09:00", end_time: "2026/01/01 00:10:00" },
    { job_name: "集計", status: "COMPLETED", start_time: null, end_time: "2026/01/01 00:08:00" },
  ],
  api_error_list: [
    { api_name: "照会", http_method: "GET", http_status: 404, request_date: "2026/01/01 00:04:00" },
    { api_name: "登録", http_method: "POST", http_status: 500, request_date: "2026/01/01 00:03:00" },
  ],
};
const responses = {
  top: { health_info_reg_graph_list: [], user_reg_graph_list: [] },
  "top/dashboard_user": { user_reg_graph_list: [] },
  "top/healthinfo": { health_info_reg_graph_list: [] },
  "top/apidata": { api_log_graph_list: [] },
  "top/summary": summary,
  "top/recent": recent,
  "inquiry/notice": { count: 1012 },
};

function mockResponses(apiRequest, overrides = {}) {
  apiRequest.mockImplementation(async ({ url }) => {
    const path = url.split("?")[0];
    const body = overrides[path] ?? responses[path];
    if (typeof body === "function") return body();
    return { data: { result: "0", ...body } };
  });
}
function signIn(value, id = "42") {
  useNuxtApp().$store.commit("auth/setSession", { seq_login_id: id, roles: [{ value }] });
}
async function mountTop(value = "01") {
  signIn(value);
  const wrapper = await mountSuspended(Top, { route: false });
  await flushPromises();
  return wrapper;
}

const urls = mock => mock.mock.calls.map(([request]) => request.url);
beforeEach(() => vi.setSystemTime(new Date("2025-12-31T15:30:00Z")));
afterEach(() => vi.useRealTimers());

test("照会権限がない場合は統計と通知を取得しない", async ({ apiRequest }) => {
  const wrapper = await mountTop("02");
  expect(wrapper.text()).toContain("照会権限がありません");
  expect(wrapper.find(".metric-card").exists()).toBe(false);
  expect(apiRequest).not.toHaveBeenCalled();
});

test("セッションを使って本日と全期間の指標、最新の運用情報を取得する", async ({ apiRequest }) => {
  mockResponses(apiRequest);
  const wrapper = await mountTop();
  expect(urls(apiRequest).sort()).toEqual([
    "inquiry/notice", "top", "top/apidata?date=202601", "top/recent", "top/summary",
  ]);
  for (const [request] of apiRequest.mock.calls) expectSessionRequest(request);
  expect(wrapper.text()).toContain("2026/01/01 00:30:00");
  const cards = wrapper.findAll(".metric-card");
  expect(cards.map(card => card.get("strong").text())).toEqual(["12,345", "2,345", "1,012", "32", "3"]);
  expect(cards.map(card => card.get("a").attributes("href"))).toEqual([
    "/account", "/healthinfo", "/inquiry", "/apidata", "/job",
  ]);
  expect(cards[2].get("strong").classes()).toContain("text-warning");
  for (const card of cards.slice(3)) expect(card.get("strong").classes()).toContain("text-error");
  const lists = wrapper.findAll(".recent-card");
  expect(lists.map(list => list.get("a").attributes("href"))).toEqual(["/inquiry", "/job", "/apidata"]);
  expect(lists[0].text()).toContain("操作について");
  expect(lists[0].text()).toContain("24");
  expect(lists[0].get(".text-warning").text()).toBe("未対応");
  expect(lists[1].text()).toContain("実行中");
  expect(lists[1].get(".text-error").text()).toBe("FAILED");
  expect(lists[1].get(".text-success").text()).toBe("COMPLETED");
  expect(lists[2].text()).toContain("POST");
  expect(lists[2].get(".text-warning").text()).toBe("404");
  expect(lists[2].get(".text-error").text()).toBe("500");
});

test("一般利用者の月切替中に遅れて届いた前の月の応答を反映しない", async ({ apiRequest }) => {
  const pending = Promise.withResolvers();
  mockResponses(apiRequest, { "top/dashboard_user": () => pending.promise });
  const wrapper = await mountTop();
  const [users] = wrapper.findAll(".monthly-graph");
  apiRequest.mockClear();
  await users.get("input").setValue("2024-02");
  await flushPromises();
  expect(users.attributes("aria-busy")).toBe("true");
  expect(urls(apiRequest)).toEqual(["top/dashboard_user?date=202402"]);
  expectSessionRequest(apiRequest.mock.calls[0][0]);
  mockResponses(apiRequest, {
    "top/dashboard_user": { user_reg_graph_list: [{ date: "2024/03/02", count: 7 }] },
  });
  await users.get("input").setValue("2024-03");
  await flushPromises();
  pending.resolve({ data: { result: "0", user_reg_graph_list: [{ date: "2024/02/29", count: 3 }] } });
  await flushPromises();
  expect(users.get("input").element.value).toBe("2024-03");
  expect(users.get("table").text()).toContain("7人");
  expect(users.findAll("tbody tr")).toHaveLength(31);
  expect(users.attributes("aria-busy")).toBe("false");
  expect(wrapper.findAll(".metric-card")[1].text()).toContain("2,345");
});

test("健康情報とAPIの月選択は独立し、更新でも選択月を維持する", async ({ apiRequest }) => {
  mockResponses(apiRequest);
  const wrapper = await mountTop();
  const [, health, api] = wrapper.findAll(".monthly-graph");
  apiRequest.mockClear();
  await health.get("input").setValue("2025-12");
  await api.get("input").setValue("2025-11");
  await flushPromises();
  expect(urls(apiRequest)).toEqual(["top/healthinfo?date=202512", "top/apidata?date=202511"]);
  apiRequest.mockClear();
  await clickButton(wrapper, "更新");
  expect(urls(apiRequest).sort()).toEqual([
    "inquiry/notice", "top/apidata?date=202511", "top/dashboard_user?date=202601",
    "top/healthinfo?date=202512", "top/recent", "top/summary",
  ]);
});

test("読み込み中・取得失敗・0件を区別し、失敗しても他の情報を表示して再試行できる", async ({ apiRequest }) => {
  const pending = Promise.withResolvers();
  mockResponses(apiRequest, {
    "top/summary": () => pending.promise,
    "top/apidata": { result: "1" },
    "top/recent": { inquiry_list: [], job_list: [], api_error_list: [] },
    "inquiry/notice": { count: 0 },
  });
  const wrapper = await mountTop();
  const cards = wrapper.findAll(".metric-card");
  expect(cards[0].attributes("aria-busy")).toBe("true");
  expect(cards[0].find("strong").exists()).toBe(false);
  expect(cards[2].get("strong").text()).toBe("0");
  expect(cards[2].get("strong").classes()).not.toContain("text-warning");
  expect(wrapper.findAll(".recent-card").every(card => card.text().includes("ありません"))).toBe(true);
  pending.reject(new Error("通信失敗"));
  await flushPromises();
  expect(cards[0].text()).toContain("取得失敗");
  expect(cards[0].find("strong").exists()).toBe(false);
  const api = wrapper.findAll(".monthly-graph")[2];
  expect(api.text()).toContain("取得失敗");
  expect(api.find("table").exists()).toBe(false);
  mockResponses(apiRequest);
  apiRequest.mockClear();
  await clickButton(cards[0], "再試行");
  await clickButton(api, "再試行");
  expect(urls(apiRequest)).toEqual(["top/summary", "top/apidata?date=202601"]);
  expect(cards[0].get("strong").text()).toBe("12,345");
  expect(api.text()).toContain("0件");
});

test("手動更新で通知を含めて再取得し、すべて失敗した場合は取得日時を進めない", async ({ apiRequest }) => {
  mockResponses(apiRequest);
  const wrapper = await mountTop();
  vi.setSystemTime(new Date("2025-12-31T16:00:00Z"));
  apiRequest.mockClear().mockRejectedValue(new Error("通信失敗"));
  await clickButton(wrapper, "更新");
  expect(urls(apiRequest).sort()).toEqual([
    "inquiry/notice", "top/apidata?date=202601", "top/recent", "top/summary", "top?date=202601",
  ]);
  expect(wrapper.text()).toContain("2026/01/01 00:30:00");
  expect(wrapper.text()).not.toContain("12,345");
  expect(wrapper.text()).not.toContain("操作について");
  mockResponses(apiRequest, { "inquiry/notice": { count: 7 } });
  await clickButton(wrapper.findAll(".metric-card")[2], "再試行");
  await clickButton(wrapper.get(".recent-card"), "再試行");
  expect(wrapper.findAll(".metric-card")[2].get("strong").text()).toBe("7");
  expect(wrapper.text()).toContain("操作について");
  expect(wrapper.text()).toContain("2026/01/01 01:00:00");
});

test("ログアウトで内容を消し、別の管理者には古い応答を表示しない", async ({ apiRequest }) => {
  const pending = Promise.withResolvers();
  mockResponses(apiRequest, { "top/summary": () => pending.promise });
  const wrapper = await mountTop();
  expect(wrapper.text()).toContain("操作について");
  useNuxtApp().$store.commit("auth/clear");
  await flushPromises();
  expect(wrapper.text()).not.toContain("操作について");
  mockResponses(apiRequest, { "top/summary": { ...summary, dashboard_user_count: 5 } });
  signIn("01", "43");
  await flushPromises();
  pending.resolve({ data: { result: "0", ...summary } });
  await flushPromises();
  expect(wrapper.get(".metric-card strong").text()).toBe("5");
});
