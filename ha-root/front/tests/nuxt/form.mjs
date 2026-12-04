import { flushPromises } from "@vue/test-utils";

export function buttonByText(wrapper, label) {
  const button = wrapper.findAll("button").find((element) => element.text() === label);
  if (!button) {
    throw new Error(`「${label}」ボタンが見つかりません`);
  }
  return button;
}

export function inputByLabel(wrapper, label) {
  const element = wrapper.findAll("label[for]").find((element) => element.text() === label);
  if (!element) {
    throw new Error(`「${label}」入力欄が見つかりません`);
  }
  const id = element.attributes("for");
  return wrapper.get(`input[id="${id}"], textarea[id="${id}"]`);
}

export async function clickButton(wrapper, label) {
  await buttonByText(wrapper, label).trigger("click");
  await flushPromises();
}
