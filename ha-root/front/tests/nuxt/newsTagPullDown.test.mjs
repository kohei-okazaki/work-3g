import { mountSuspended } from "@nuxt/test-utils/runtime";
import { expect, test } from "vitest";
import { VSelect } from "vuetify/components";
import NewsTagPullDown from "../../components/news/NewsTagPullDown.vue";

test("指定された既定色を初期表示し、色の変更とクリアを色コードで通知する", async () => {
  const wrapper = await mountSuspended(NewsTagPullDown, { route: false, props: { color: "yellow" } });
  const select = wrapper.getComponent(VSelect);
  expect(select.props("modelValue")).toEqual({ color: "yellow", label: "黄色" });
  expect(wrapper.emitted("update:modelValue")).toEqual([["yellow"]]);

  select.vm.$emit("update:modelValue", { color: "red", label: "赤色" });
  select.vm.$emit("update:modelValue", null);

  expect(wrapper.emitted("update:modelValue")).toEqual([["yellow"], ["red"], ["yellow"]]);
});

test("親の指定色を優先し、対応しない色コードの場合は青色を表示する", async () => {
  const wrapper = await mountSuspended(NewsTagPullDown, {
    route: false,
    props: { color: "blue", modelValue: "red" },
  });
  const select = wrapper.getComponent(VSelect);
  expect(select.props("modelValue")).toEqual({ color: "red", label: "赤色" });
  expect(wrapper.emitted("update:modelValue")).toBeUndefined();

  await wrapper.setProps({ modelValue: "unknown" });

  expect(select.props("modelValue")).toEqual({ color: "blue", label: "青色" });
  expect(wrapper.emitted("update:modelValue")).toBeUndefined();
});
