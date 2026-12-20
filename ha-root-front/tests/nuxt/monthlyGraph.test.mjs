import { mountSuspended } from "@nuxt/test-utils/runtime";
import { expect, test, vi } from "vitest";
import MonthlyGraph from "../../components/top/MonthlyGraph.vue";
import { clickButton } from "./form.mjs";

const graphSelector = '[aria-label="月次グラフ"]';

const sparklineStub = {
  props: { labels: Array, modelValue: Array },
  template: `
    <ul aria-label="月次グラフ">
      <li v-for="(label, index) in labels" :key="label"><slot name="label" :value="label" />: {{ modelValue[index] }}</li>
    </ul>
  `,
};

function mountGraph(props = {}) {
  return mountSuspended(MonthlyGraph, {
    route: false,
    props,
    global: { stubs: { VSparkline: sparklineStub } },
  });
}

test("日付が2件以上の場合にグラフが表示され、日付ラベルを月日表記にする", async () => {
  const wrapper = await mountGraph({ title: "登録件数", text: "月次の推移", labels: null });
  expect(wrapper.text()).toContain("登録件数");
  expect(wrapper.text()).toContain("月次の推移");
  expect(wrapper.find(graphSelector).exists()).toBe(false);

  await wrapper.setProps({ labels: ["2028-02-28T12:00:00"], values: [2] });
  expect(wrapper.find(graphSelector).exists()).toBe(false);

  await wrapper.setProps({ labels: ["2028-02-28T12:00:00", "2028-02-29T12:00:00"], values: [2, 5] });
  expect(wrapper.get(graphSelector).findAll("li").map((item) => item.text())).toEqual(["2/28: 2", "2/29: 5"]);
});

test("前月と翌月を年境界で切り替え、取得操作で選択中の年月を通知する", async () => {
  vi.setSystemTime(new Date(2026, 0, 15, 12));
  try {
    const wrapper = await mountGraph();
    expect(wrapper.get(".date").text()).toBe("2026/01");

    await clickButton(wrapper, "前月");
    expect(wrapper.get(".date").text()).toBe("2025/12");
    expect(wrapper.emitted("get-graph")).toBeUndefined();
    await wrapper.get(".pushable").trigger("click");

    await clickButton(wrapper, "翌月");
    expect(wrapper.get(".date").text()).toBe("2026/01");
    await wrapper.get(".pushable").trigger("click");

    expect(wrapper.emitted("get-graph")).toEqual([["202512"], ["202601"]]);
  } finally {
    vi.useRealTimers();
  }
});
