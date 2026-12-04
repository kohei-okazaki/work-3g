import { mountSuspended } from "@nuxt/test-utils/runtime";
import { expect, test } from "vitest";
import { VDatePicker } from "vuetify/components";
import AppDatePicker from "../../components/AppDatePicker.vue";

function mountDatePicker(props = {}) {
  return mountSuspended(AppDatePicker, {
    route: false,
    props,
    global: { stubs: { VDatePicker: true } },
  });
}

test("初期値を省略すると日付ピッカーは未選択になり、親への変更通知は発生しない", async () => {
  const wrapper = await mountDatePicker();

  expect(wrapper.getComponent(VDatePicker).props("modelValue")).toBeNull();
  expect(wrapper.emitted("update:modelValue")).toBeUndefined();
});

test("親がDateを設定すると日付ピッカーにそのまま渡し、親への変更通知は発生しない", async () => {
  const wrapper = await mountDatePicker({ modelValue: "2026-10-25" });
  const date = new Date(2028, 1, 29, 15, 30);

  await wrapper.setProps({ modelValue: date });

  expect(wrapper.getComponent(VDatePicker).props("modelValue")).toBe(date);
  expect(wrapper.emitted("update:modelValue")).toBeUndefined();
});

test("日付の選択とクリアを入力欄用の文字列として親へ通知する", async () => {
  const wrapper = await mountDatePicker({ modelValue: "2026-10-25" });
  const picker = wrapper.getComponent(VDatePicker);
  expect(picker.props("modelValue")).toBe("2026-10-25");

  picker.vm.$emit("update:modelValue", new Date(2028, 1, 29));
  picker.vm.$emit("update:modelValue", null);
  await wrapper.setProps({ modelValue: "" });

  expect(wrapper.emitted("update:modelValue")).toEqual([["2028-02-29"], [""]]);
  expect(picker.props("modelValue")).toBeNull();
});
