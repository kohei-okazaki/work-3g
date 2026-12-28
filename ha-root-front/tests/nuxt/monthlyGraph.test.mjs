import { mountSuspended } from "@nuxt/test-utils/runtime";
import { expect, test } from "vitest";
import MonthlyGraph from "../../components/top/MonthlyGraph.vue";

function mountGraph(options = {}) {
  const graph = {
    title: "健康情報登録数", basis: "作成日", unit: "件", color: "success",
    data: [{ date: "2024/02/28", count: 2 }, { date: "2024/02/29", count: 1234 }],
    month: "2024-02", today: "2024/02/29", ...options,
  };
  return mountSuspended(MonthlyGraph, { route: false, props: { graph } });
}

test("うるう年の月末を含めて日別の棒と表を表示し、キーボードで件数を確認する", async () => {
  const wrapper = await mountGraph();
  expect(wrapper.get("h3").text()).toBe("健康情報登録数");
  expect(wrapper.text()).toContain("作成日基準");
  expect(wrapper.get(".reading").text()).toContain("1,236件");
  const svg = wrapper.get(".plot svg");
  expect(svg.findAll("clipPath rect")).toHaveLength(29);
  expect(wrapper.findAll("tbody tr")).toHaveLength(29);
  expect(wrapper.get("tbody tr").text()).toBe("2024/02/010件");
  expect(wrapper.get("tbody tr:last-child").text()).toBe("2024/02/291,234件");
  await svg.trigger("focus");
  expect(wrapper.get(".reading").text()).toContain("2024/02/29");
  expect(wrapper.get(".reading").text()).toContain("1,234件");
  await svg.trigger("keydown", { key: "ArrowLeft" });
  expect(wrapper.get(".reading").text()).toContain("2024/02/28");
  expect(wrapper.get(".reading").text()).toContain("2件");
  await svg.trigger("blur");
  expect(wrapper.get(".reading").text()).toContain("1,236件");
});

test("1日分でも描画し、本日までの0件と未到来日を区別する", async () => {
  const wrapper = await mountGraph({
    data: [{ date: "2024/02/01", count: 9 }], today: "2024/02/02",
  });
  expect(wrapper.get(".reading").text()).toContain("9件");
  expect(wrapper.get(".plot svg").exists()).toBe(true);
  expect(wrapper.get(".future").exists()).toBe(true);
  const rows = wrapper.findAll("tbody td");
  expect(rows.slice(0, 3).map(cell => cell.text())).toEqual(["9件", "0件", "未到来"]);
  await wrapper.get(".plot svg").trigger("focus");
  expect(wrapper.get(".reading strong").text()).toBe("未到来");
});

test("0件の月とまだ始まっていない月は別の案内を表示する", async () => {
  const past = await mountGraph({ data: [], month: "2023-02" });
  expect(past.text()).toContain("対象期間は0件です");
  expect(past.findAll("tbody tr")).toHaveLength(28);
  expect(past.find(".plot svg").exists()).toBe(false);
  const future = await mountGraph({ data: [], month: "2024-04" });
  expect(future.text()).toContain("未到来の月です");
  expect(future.text()).not.toContain("0件");
  expect(future.findAll("tbody tr")).toHaveLength(30);
});

test("前月と翌月は月末や年境界でも正しい対象月を即時通知する", async () => {
  const wrapper = await mountGraph({ data: [], month: "2026-01", today: "2026/01/31" });
  await wrapper.get('[aria-label="前月"]').trigger("click");
  await wrapper.get('[aria-label="翌月"]').trigger("click");
  await wrapper.get("input").setValue("2026-01");
  await wrapper.get("input").setValue("");
  expect(wrapper.get("input").element.value).toBe("2026-01");
  await wrapper.get("input").setValue("2025-06");
  expect(wrapper.emitted("get-graph")).toEqual([["2025-12"], ["2026-02"], ["2025-06"]]);
});
