import { useNuxtApp } from "#imports";
import { mountSuspended } from "@nuxt/test-utils/runtime";
import { flushPromises } from "@vue/test-utils";
import { expect } from "vitest";
import { VChip, VDataTable, VSelect } from "vuetify/components";
import ApiData from "../../pages/apidata/index.vue";
import Job from "../../pages/job/index.vue";
import { expectSessionRequest, test } from "./apiRequest.mjs";
import { dialogStub } from "./dialogStub.mjs";
import { clickButton, inputByLabel } from "./form.mjs";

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
  $store.commit("auth/setSession", { seq_login_id: "42" });
  $store.commit("auth/setUserData", { roles: permissions.map((value) => ({ value })) });
  const wrapper = await mountSuspended(log.page, {
    route: false,
    global: { stubs: { VDialog: dialogStub } },
  });
  await flushPromises();
  return wrapper;
}

test.for([apiLogs, jobLogs])("$label は照会権限がない場合に一覧取得を行わない", async (log, { apiRequest }) => {
  const wrapper = await mountLogList(log, ["02"]);

  expect(wrapper.find("table").exists()).toBe(false);
  expect(apiRequest).not.toHaveBeenCalled();
});

test.for([apiLogs, jobLogs])("$label の2ページ目を認証付きで取得し、応答後に一覧を置き換える", async (log, { apiRequest }) => {
  const pageTwo = Promise.withResolvers();
  apiRequest
    .mockResolvedValueOnce(listResponse(log, [log.row(1, "最初の記録", null)], 0, 2))
    .mockReturnValueOnce(pageTwo.promise);
  const wrapper = await mountLogList(log);
  const initial = apiRequest.mock.calls[0][0];
  expect(initial).toMatchObject({ method: "get", url: `${log.resource}?page=0` });
  expectSessionRequest(initial);
  expect(wrapper.get("tbody").text()).toContain("最初の記録");
  expect(wrapper.getComponent(VDataTable).props("loading")).toBe(false);

  await clickButton(wrapper, "2");

  expect(apiRequest).toHaveBeenCalledTimes(2);
  const [request] = apiRequest.mock.lastCall;
  expect(request).toMatchObject({ method: "get", url: `${log.resource}?page=1` });
  expectSessionRequest(request);
  expect(wrapper.getComponent(VDataTable).props("loading")).toBe(true);
  expect(wrapper.get("tbody").text()).toContain("最初の記録");
  pageTwo.resolve(listResponse(log, [log.row(2, "次の記録", null)], 1, 2));
  await flushPromises();

  expect(wrapper.get("tbody").text()).toContain("次の記録");
  expect(wrapper.get("tbody").text()).not.toContain("最初の記録");
  expect(wrapper.getComponent(VDataTable).props("loading")).toBe(false);
});

test.for([apiLogs, jobLogs])("$label の取得が拒否されるとエラーを表示し、読み込みを解除する", async (log, { apiRequest }) => {
  const message = `${log.label}を取得できませんでした`;
  apiRequest.mockResolvedValueOnce({ data: { result: "1", error: { message } } });
  const wrapper = await mountLogList(log);

  expect(wrapper.get('[role="alert"]').text()).toBe(message);
  expect(wrapper.get("tbody").text()).toContain("データはありません。");
  expect(wrapper.getComponent(VDataTable).props("loading")).toBe(false);
  expect(apiRequest).toHaveBeenCalledTimes(1);
});

test("API通信ログはHTTPステータスを色で区別し、結果なしの行も表示する", async ({ apiRequest }) => {
  apiRequest.mockResolvedValueOnce(listResponse(apiLogs, [
    apiLogs.row(1, "正常応答の通信", 200),
    apiLogs.row(2, "入力エラーの通信", 400),
    apiLogs.row(3, "サーバーエラーの通信", 500),
    apiLogs.row(4, "応答待ちの通信", null),
    apiLogs.row(5, "転送した通信", 302),
    apiLogs.row(6, "登録した通信", 201),
  ]));
  const wrapper = await mountLogList(apiLogs);
  const rows = wrapper.get("tbody").findAll("tr");

  expect(rows).toHaveLength(6);
  expect(rows[0].getComponent(VChip).text()).toBe("200");
  expect(rows[0].getComponent(VChip).props("color")).toBe("success");
  expect(rows[1].getComponent(VChip).text()).toBe("400");
  expect(rows[1].getComponent(VChip).props("color")).toBe("warning");
  expect(rows[2].getComponent(VChip).text()).toBe("500");
  expect(rows[2].getComponent(VChip).props("color")).toBe("error");
  expect(rows[3].text()).toContain("応答待ちの通信");
  expect(rows[3].getComponent(VChip).text()).toBe("不明");
  expect(rows[3].getComponent(VChip).props("color")).toBe("on-surface-variant");
  expect(rows[4].getComponent(VChip).text()).toBe("302");
  expect(rows[4].getComponent(VChip).props("color")).toBe("info");
  expect(rows[5].getComponent(VChip).props("color")).toBe("success");
});

test("API通信ログの条件を組み合わせ、検索前の同一ページから送信順に通信を確認できる", async ({ apiRequest }) => {
  apiRequest.mockResolvedValueOnce(listResponse(apiLogs, [
    {
      ...apiLogs.row(5, "計算API", 201),
      transaction_id: "tx-1",
      request_date: "2028/02/29 01:00:05",
      response_date: "2028/02/29 01:00:06",
      url: "https://example.invalid/calculate",
      body: "<b>要求</b>",
      detail: "応答の詳細",
    },
    { ...apiLogs.row(4, "別の計算API", 201), transaction_id: "tx-2" },
    { ...apiLogs.row(3, "計算APIの再試行", 500), transaction_id: "tx-1", request_date: "2028/02/29 01:00:03" },
    { ...apiLogs.row(2, "入力チェック", 201), transaction_id: "tx-1", request_date: "2028/02/29 01:00:03" },
    { ...apiLogs.row(1, "受け付け", 200), request_date: "2028/02/29 01:00:01" },
  ]));
  const wrapper = await mountLogList(apiLogs);
  await inputByLabel(wrapper, "API名").setValue("計算");
  await inputByLabel(wrapper, "トランザクションID").setValue("x-1");
  wrapper.getComponent(VSelect).vm.$emit("update:modelValue", "201");
  await flushPromises();
  expect(wrapper.findAll("tbody tr")).toHaveLength(1);
  await wrapper.get("tbody tr").trigger("click");
  const drawer = wrapper.get('[role="dialog"]');
  expect(drawer.text()).toContain("https://example.invalid/calculate");
  expect(drawer.text()).toContain("<b>要求</b>");
  expect(drawer.find("dd b").exists()).toBe(false);
  expect(drawer.text()).toContain("応答の詳細");
  expect(drawer.text()).toContain("2028/02/29 01:00:06");
  const timeline = drawer.findAll("ol li");
  expect(timeline).toHaveLength(4);
  expect(timeline[0].text()).toContain("受け付け");
  expect(timeline[1].text()).toContain("入力チェック");
  expect(timeline[2].text()).toContain("計算APIの再試行");
  expect(timeline[2].getComponent(VChip).text()).toBe("500");
  expect(timeline[3].text()).toContain("計算API");
  expect(drawer.text()).not.toContain("別の計算API");
  await drawer.trigger("keydown.esc");
  expect(wrapper.find('[role="dialog"]').exists()).toBe(false);
  expect(wrapper.findAll("tbody tr")).toHaveLength(1);
  expect(inputByLabel(wrapper, "API名").element.value).toBe("計算");
  expect(apiRequest).toHaveBeenCalledTimes(1);
});

test("トランザクションIDが未設定の通信同士を関連付けない", async ({ apiRequest }) => {
  apiRequest.mockResolvedValueOnce(listResponse(apiLogs, [
    { ...apiLogs.row(2, "選択した通信", null), transaction_id: null },
    { ...apiLogs.row(1, "関係ない通信", null), transaction_id: null },
  ]));
  const wrapper = await mountLogList(apiLogs);
  await clickButton(wrapper, "選択した通信");
  const drawer = wrapper.get('[role="dialog"]');
  expect(drawer.text()).toContain("選択した通信");
  expect(drawer.text()).not.toContain("関係ない通信");
  expect(drawer.find("ol").exists()).toBe(false);
});

test("送信日時がない場合は受信日時順、日時が両方ない場合は末尾でログID順とする", async ({ apiRequest }) => {
  apiRequest.mockResolvedValueOnce(listResponse(apiLogs, [
    { ...apiLogs.row(4, "未記録4", null), transaction_id: "tx-1" },
    { ...apiLogs.row(3, "受信のみ", 200), transaction_id: "tx-1", response_date: "2028/02/29 01:00:00" },
    { ...apiLogs.row(2, "未記録2", null), transaction_id: "tx-1" },
    { ...apiLogs.row(1, "送信のみ", null), request_date: "2028/02/29 02:00:00" },
  ]));
  const wrapper = await mountLogList(apiLogs);
  await clickButton(wrapper, "未記録4");
  expect(wrapper.findAll("ol li strong").map(entry => entry.text())).toEqual([
    "#3 受信のみ", "#1 送信のみ", "#2 未記録2", "#4 未記録4",
  ]);
  await clickButton(wrapper, "閉じる");
  expect(wrapper.get("tbody tr").text()).toContain("未記録4");
});

test("バッチ実行ログは管理APIの入力エラーを表示して読み込みを解除する", async ({ apiRequest }) => {
  apiRequest.mockRejectedValueOnce({
    response: { status: 400, data: { result: "1", errors: [{ message: "page is positive" }] } },
  });
  const wrapper = await mountLogList(jobLogs);

  expect(wrapper.get('[role="alert"]').text()).toBe("page is positive");
  expect(wrapper.getComponent(VDataTable).props("loading")).toBe(false);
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

test("絞り込み結果が0件でも次ページへ進めて、再試行後にもジョブ名と状態で絞り込む", async ({ apiRequest }) => {
  apiRequest
    .mockResolvedValueOnce(listResponse(jobLogs, [
      jobLogs.row(1, "日次集計", "COMPLETED"),
      jobLogs.row(2, "通知処理", "FAILED"),
    ], 0, 2))
    .mockRejectedValueOnce(new Error("network error"))
    .mockResolvedValueOnce(listResponse(jobLogs, [
      jobLogs.row(3, "月次集計", "FAILED"),
      jobLogs.row(4, "日次集計", "COMPLETED"),
      jobLogs.row(5, "連携処理", "FAILED"),
    ], 1, 2));

  const wrapper = await mountLogList(jobLogs);
  await inputByLabel(wrapper, "ジョブ名").setValue("集計");
  wrapper.getComponent(VSelect).vm.$emit("update:modelValue", "FAILED");
  await flushPromises();
  expect(wrapper.get("tbody").text()).not.toContain("日次集計");
  expect(wrapper.get("tbody").text()).not.toContain("通知処理");
  expect(wrapper.get("tbody").text()).toContain("検索条件に一致するデータはありません。");
  await clickButton(wrapper, "2");
  expect(wrapper.get('[role="alert"]').text()).toContain("バッチ実行ログを取得できませんでした");
  await clickButton(wrapper, "再試行");
  expect(wrapper.find('[role="alert"]').exists()).toBe(false);
  expect(wrapper.findAll("tbody tr")).toHaveLength(1);
  expect(wrapper.get("tbody").text()).toContain("月次集計");
  expect(inputByLabel(wrapper, "ジョブ名").element.value).toBe("集計");
  await clickButton(wrapper, "クリア");
  expect(wrapper.findAll("tbody tr")).toHaveLength(3);
  expect(apiRequest.mock.calls.map(([request]) => request.url)).toEqual([
    "job?page=0", "job?page=1", "job?page=1",
  ]);
});

test.for([apiLogs, jobLogs])("$label は先頭ページの30件と最終ページの残りを漏れなく表示する", async (log, { apiRequest }) => {
  const status = log === jobLogs ? "COMPLETED" : 200;
  const firstPage = Array.from({ length: 30 }, (_, index) =>
    log.row(index + 1, `集計処理${index + 1}`, status),
  );
  apiRequest
    .mockResolvedValueOnce(listResponse(log, firstPage, 0, 2))
    .mockResolvedValueOnce(listResponse(log, [log.row(31, "最終処理", status)], 1, 2));

  const wrapper = await mountLogList(log);
  const rows = wrapper.get("tbody").findAll("tr");
  expect(rows).toHaveLength(30);
  expect(rows[29].text()).toContain("集計処理30");

  await clickButton(wrapper, "2");
  await flushPromises();
  expect(apiRequest.mock.lastCall[0].url).toBe(`${log.resource}?page=1`);
  expect(wrapper.get("tbody").findAll("tr")).toHaveLength(1);
  expect(wrapper.get("tbody").text()).toContain("最終処理");
});

test("バッチ実行ログは同一履歴の起動引数を名前と値の組で表示する", async ({ apiRequest }) => {
  apiRequest.mockResolvedValueOnce(listResponse(jobLogs, [
    {
      ...jobLogs.row(1, "日次集計", "COMPLETED"),
      parameter_list: [
        { name: "day", value: "01" },
        { name: "area", value: "A" },
        { name: "count", value: "10" },
      ],
    },
    jobLogs.row(2, "引数なし", "FAILED"),
  ]));

  const wrapper = await mountLogList(jobLogs);
  const rows = wrapper.get("tbody").findAll("tr");
  expect(rows[0].text()).toContain("day=01");
  expect(rows[0].text()).toContain("area=A");
  expect(rows[0].text()).toContain("ほか1件");
  expect(rows[1].findAll("td").at(-2).text()).toBe("");
  await clickButton(wrapper, "日次集計");
  const drawer = wrapper.get('[role="dialog"]');
  expect(drawer.text()).toContain("day=01");
  expect(drawer.text()).toContain("area=A");
  expect(drawer.text()).toContain("count=10");
  expect(drawer.text()).not.toContain("引数なし");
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
  expect(rows[0].getComponent(VChip).props("color")).toBe("success");
  expect(rows[1].getComponent(VChip).text()).toBe("FAILED");
  expect(rows[1].getComponent(VChip).props("color")).toBe("error");
  expect(rows[2].text()).toContain("2028/02/29 01:00:00");
  expect(rows[2].text()).not.toContain("2028/02/29 01:00:10");
  expect(rows[2].getComponent(VChip).text()).toBe("STARTED");
  expect(rows[2].getComponent(VChip).props("color")).toBe("info");
});
