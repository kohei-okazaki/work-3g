import { defineComponent, h, withKeys } from "vue";

// ダイアログの表示状態を再現し、スロット内の実コンポーネントを操作できるようにする。
export const dialogStub = defineComponent({
  props: { modelValue: Boolean },
  emits: ["update:modelValue"],
  setup(props, { emit, slots }) {
    const onKeydown = withKeys(() => emit("update:modelValue", false), ["esc"]);
    return () => (props.modelValue ? h("div", { role: "dialog", onKeydown }, slots.default?.()) : null);
  },
});
