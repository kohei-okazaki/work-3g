import { useNuxtApp } from "#imports";
import { mountSuspended } from "@nuxt/test-utils/runtime";
import { flushPromises } from "@vue/test-utils";
import { expect } from "vitest";
import Top from "../../pages/index.vue";
import { expectSessionRequest, test } from "./apiRequest.mjs";

async function mountTop(value) {
  useNuxtApp().$store.commit("auth/setSession", { seq_login_id: "42", roles: [{ value }] });
  const wrapper = await mountSuspended(Top, {
    route: false,
    global: { stubs: { TopMonthlyGraph: true } },
  });
  await flushPromises();
  return wrapper;
}

test("照会権限がない場合は統計と通知を取得しない", async ({ apiRequest }) => {
  const wrapper = await mountTop("02");
  expect(wrapper.text()).toContain("照会権限がありません");
  expect(apiRequest).not.toHaveBeenCalled();
});

test("照会権限がある場合はセッションを使って統計と通知を取得する", async ({ apiRequest }) => {
  apiRequest.mockResolvedValueOnce({
    data: { result: "0", health_info_reg_graph_list: [], user_reg_graph_list: [] },
  }).mockResolvedValueOnce({ data: { result: "0", count: 1 } });
  const wrapper = await mountTop("01");
  expect(wrapper.text()).toContain("問い合わせ通知があります");
  expect(apiRequest.mock.calls.map(([request]) => {
    expectSessionRequest(request);
    return request.url;
  })).toEqual(["top", "inquiry/notice"]);
});

test("一般利用者の対象月を変更すると登録数だけを再取得する", async ({ apiRequest }) => {
  apiRequest
    .mockResolvedValueOnce({
      data: { result: "0", health_info_reg_graph_list: [], user_reg_graph_list: [] },
    })
    .mockResolvedValueOnce({ data: { result: "0", count: 0 } })
    .mockResolvedValueOnce({
      data: { result: "0", user_reg_graph_list: [{ date: "2024/02/29", count: 3 }] },
    });
  const wrapper = await mountTop("01");
  const graph = wrapper.findAllComponents({ name: "TopMonthlyGraph" })[0];
  graph.vm.$emit("get-graph", "202402");
  await flushPromises();

  const [request] = apiRequest.mock.lastCall;
  expectSessionRequest(request);
  expect(request).toMatchObject({ method: "get", url: "top/dashboard_user?date=202402" });
  expect(graph.props("labels")).toEqual(["2024/02/29"]);
  expect(graph.props("values")).toEqual([3]);
});
