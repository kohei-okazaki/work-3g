import { useNuxtApp } from "#imports";
import { mountSuspended } from "@nuxt/test-utils/runtime";
import { flushPromises } from "@vue/test-utils";
import { expect } from "vitest";
import { VChip } from "vuetify/components";
import AppLoading from "../../components/AppLoading.vue";
import ApiData from "../../pages/apidata/index.vue";
import Job from "../../pages/job/index.vue";
import { test } from "./apiRequest.mjs";
import { clickButton } from "./form.mjs";

const apiBase = "https://example.invalid/api/root/";
const token = "Bearer unit-test-token";

const apiLogs = {
  label: "API通信ログ",
  page: ApiData,
  resource: "apidata",
  listKey: "api_log_list",
  row: (id, name, status) => ({
    seq_api_log_id: id,
    transaction_id: `tx-${id}`,
    api_name: name,
    http_method: "GET",
    http_status: status,
  }),
};

const jobLogs = {
  label: "バッチ実行ログ",
  page: Job,
  resource: "job",
  listKey: "job_list",
  row: (id, name, status) => ({
    job_instance_id: id,
    job_name: name,
    status,
    start_time: "2028/02/29 01:00:00",
    end_time: "2028/02/29 01:00:10",
  }),
};

function listResponse(log, rows, page = 0, totalPages = 1) {
  return {
    data: {
      result: "0",
      paging: { current_page_num: page, total_page: totalPages },
      [log.listKey]: rows,
    },
  };
}

async function mountLogList(log, permissions = ["01"]) {
  const { $store } = useNuxtApp();
  $store.commit("auth/setToken", { seq_login_id: "42", token });
  $store.commit("auth/setUserData", { roles: permissions.map((value) => ({ value })) });
  const wrapper = await mountSuspended(log.page, { route: false });
  await flushPromises();
  return wrapper;
}

test.for([apiLogs, jobLogs])("$labelは照会権限がない場合に一覧取得を行わない", async (log, { apiRequest }) => {
  const wrapper = await mountLogList(log, ["02"]);

  expect(wrapper.find("table").exists()).toBe(false);
  expect(apiRequest).not.toHaveBeenCalled();
});

test.for([apiLogs, jobLogs])("$labelの2ページ目を認証付きで取得し、応答後に一覧を置き換える", async (log, { apiRequest }) => {
  const pageTwo = Promise.withResolvers();
  apiRequest
    .mockResolvedValueOnce(listResponse(log, [log.row(1, "最初の記録", null)], 0, 2))
    .mockReturnValueOnce(pageTwo.promise);
  const wrapper = await mountLogList(log);
  const initial = apiRequest.mock.calls[0][0];
  expect(initial).toMatchObject({ method: "get", url: `${apiBase}${log.resource}?page=0` });
  expect(initial.headers.get("Authorization")).toBe(token);
  expect(wrapper.get("tbody").text()).toContain("最初の記録");
  expect(wrapper.getComponent(AppLoading).props("loading")).toBe(false);

  await clickButton(wrapper, "2");

  expect(apiRequest).toHaveBeenCalledTimes(2);
  const [request] = apiRequest.mock.lastCall;
  expect(request).toMatchObject({ method: "get", url: `${apiBase}${log.resource}?page=1` });
  expect(request.headers.get("Authorization")).toBe(token);
  expect(wrapper.getComponent(AppLoading).props("loading")).toBe(true);
  expect(wrapper.get("tbody").text()).toContain("最初の記録");
  pageTwo.resolve(listResponse(log, [log.row(2, "次の記録", null)], 1, 2));
  await flushPromises();

  expect(wrapper.get("tbody").text()).toContain("次の記録");
  expect(wrapper.get("tbody").text()).not.toContain("最初の記録");
  expect(wrapper.getComponent(AppLoading).props("loading")).toBe(false);
});

test.for([apiLogs, jobLogs])("$labelの取得が拒否されるとエラーを表示し、読み込みを解除する", async (log, { apiRequest }) => {
  const message = `${log.label}を取得できませんでした`;
  apiRequest.mockResolvedValueOnce({ data: { result: "1", error: { message } } });
  const wrapper = await mountLogList(log);

  expect(wrapper.get('[role="alert"]').text()).toBe(message);
  expect(wrapper.get("tbody").text()).toContain("No data available");
  expect(wrapper.getComponent(AppLoading).props("loading")).toBe(false);
  expect(apiRequest).toHaveBeenCalledTimes(1);
});

test("API通信ログはHTTPステータスを色で区別し、結果なしの行も表示する", async ({ apiRequest }) => {
  apiRequest.mockResolvedValueOnce(listResponse(apiLogs, [
    apiLogs.row(1, "正常応答の通信", 200),
    apiLogs.row(2, "入力エラーの通信", 400),
    apiLogs.row(3, "サーバーエラーの通信", 500),
    apiLogs.row(4, "応答待ちの通信", null),
  ]));
  const wrapper = await mountLogList(apiLogs);
  const rows = wrapper.get("tbody").findAll("tr");

  expect(rows).toHaveLength(4);
  expect(rows[0].getComponent(VChip).text()).toBe("200");
  expect(rows[0].getComponent(VChip).props("color")).toBe("green");
  expect(rows[1].getComponent(VChip).text()).toBe("400");
  expect(rows[1].getComponent(VChip).props("color")).toBe("yellow");
  expect(rows[2].getComponent(VChip).text()).toBe("500");
  expect(rows[2].getComponent(VChip).props("color")).toBe("red");
  expect(rows[3].text()).toContain("応答待ちの通信");
  expect(rows[3].findComponent(VChip).exists()).toBe(false);
});

test("バッチ実行ログは管理APIの入力エラーを表示して読み込みを解除する", async ({ apiRequest }) => {
  apiRequest.mockRejectedValueOnce({
    response: { status: 400, data: { result: "1", errors: [{ message: "page is positive" }] } },
  });
  const wrapper = await mountLogList(jobLogs);

  expect(wrapper.get('[role="alert"]').text()).toBe("page is positive");
  expect(wrapper.getComponent(AppLoading).props("loading")).toBe(false);
});

test("バッチ実行ログの次ページ取得に失敗しても同じページを再試行できる", async ({ apiRequest }) => {
  apiRequest
    .mockResolvedValueOnce(listResponse(jobLogs, [jobLogs.row(1, "最初の記録", "FAILED")], 0, 2))
    .mockRejectedValueOnce(new Error("network error"))
    .mockResolvedValueOnce(listResponse(jobLogs, [jobLogs.row(2, "次の記録", "COMPLETED")], 1, 2));
  const wrapper = await mountLogList(jobLogs);
  await clickButton(wrapper, "2");
  await flushPromises();
  expect(wrapper.get('[role="alert"]').text()).toBe("バッチ実行ログを取得できませんでした");
  expect(wrapper.get("tbody").text()).toContain("最初の記録");
  await clickButton(wrapper, "2");
  await flushPromises();
  expect(wrapper.find('[role="alert"]').exists()).toBe(false);
  expect(wrapper.get("tbody").text()).toContain("次の記録");
});

test("バッチ実行ログは先頭ページの30件と最終ページの残りを漏れなく表示する", async ({ apiRequest }) => {
  const firstPage = Array.from({ length: 30 }, (_, index) =>
    jobLogs.row(index + 1, `集計ジョブ${index + 1}`, "COMPLETED"),
  );
  apiRequest
    .mockResolvedValueOnce(listResponse(jobLogs, firstPage, 0, 2))
    .mockResolvedValueOnce(listResponse(jobLogs, [jobLogs.row(31, "最終ジョブ", "FAILED")], 1, 2));

  const wrapper = await mountLogList(jobLogs);
  const rows = wrapper.get("tbody").findAll("tr");
  expect(rows).toHaveLength(30);
  expect(rows[29].text()).toContain("集計ジョブ30");

  await clickButton(wrapper, "2");
  await flushPromises();
  expect(apiRequest.mock.lastCall[0].url).toBe(`${apiBase}job?page=1`);
  expect(wrapper.get("tbody").findAll("tr")).toHaveLength(1);
  expect(wrapper.get("tbody").text()).toContain("最終ジョブ");
});

test("バッチ実行ログは同一履歴の起動引数を名前と値の組で表示する", async ({ apiRequest }) => {
  apiRequest.mockResolvedValueOnce(listResponse(jobLogs, [
    {
      ...jobLogs.row(1, "日次集計", "COMPLETED"),
      parameter_list: [{ name: "day", value: "01" }, { name: "area", value: "A" }],
    },
    jobLogs.row(2, "引数なし", "FAILED"),
  ]));

  const wrapper = await mountLogList(jobLogs);
  const rows = wrapper.get("tbody").findAll("tr");
  expect(rows[0].text()).toContain("day=01");
  expect(rows[0].text()).toContain("area=A");
  expect(rows[1].findAll("td").at(-1).text()).toBe("");
});

test("バッチ実行ログは成功・失敗・実行中の状態と実行時刻を表示する", async ({ apiRequest }) => {
  apiRequest.mockResolvedValueOnce(listResponse(jobLogs, [
    jobLogs.row(1, "日次集計", "COMPLETED"),
    jobLogs.row(2, "通知バッチ", "FAILED"),
    { ...jobLogs.row(3, "データ連携", "STARTED"), end_time: null },
  ]));
  const wrapper = await mountLogList(jobLogs);
  const rows = wrapper.get("tbody").findAll("tr");

  expect(rows).toHaveLength(3);
  expect(rows[0].text()).toContain("日次集計");
  expect(rows[0].text()).toContain("2028/02/29 01:00:10");
  expect(rows[0].getComponent(VChip).text()).toBe("COMPLETED");
  expect(rows[0].getComponent(VChip).props("color")).toBe("green");
  expect(rows[1].getComponent(VChip).text()).toBe("FAILED");
  expect(rows[1].getComponent(VChip).props("color")).toBe("red");
  expect(rows[2].text()).toContain("2028/02/29 01:00:00");
  expect(rows[2].text()).not.toContain("2028/02/29 01:00:10");
  expect(rows[2].getComponent(VChip).text()).toBe("STARTED");
  expect(rows[2].getComponent(VChip).props("color")).toBe("gray");
});
