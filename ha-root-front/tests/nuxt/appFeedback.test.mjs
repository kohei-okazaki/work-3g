import { mountSuspended } from "@nuxt/test-utils/runtime";
import { expect, test } from "vitest";
import { VAlert } from "vuetify/components";
import AppLoading from "../../components/AppLoading.vue";
import AppMessageError from "../../components/AppMessageError.vue";
import AppMessageSuccess from "../../components/AppMessageSuccess.vue";

test.each([
  ["エラー", AppMessageError, "hasError", "登録に失敗しました"],
  ["成功", AppMessageSuccess, "isSuccess", "登録が完了しました"],
])("%s通知は指定された文言を表示し、クリックで親の表示フラグを解除する", async (_label, component, flag, message) => {
  const data = { [flag]: true, message };
  const wrapper = await mountSuspended(component, { route: false, props: { data } });
  const alert = wrapper.getComponent(VAlert);

  expect(wrapper.get('[role="alert"]').text()).toBe(message);
  expect(alert.props("variant")).toBe("tonal");
  await alert.trigger("mouseover");
  expect(alert.props("variant")).toBe("outlined");
  await alert.trigger("mouseleave");
  expect(alert.props("variant")).toBe("tonal");

  expect(alert.get("button").attributes("aria-label")).toBe("閉じる");
  await wrapper.get('[role="alert"]').trigger("click");
  expect(data[flag]).toBe(false);
});

test("読み込み中だけ進捗インジケーターを表示する", async () => {
  const wrapper = await mountSuspended(AppLoading, {
    route: false,
    props: { loading: false },
    global: {
      stubs: {
        VOverlay: {
          props: { modelValue: Boolean },
          template: '<div v-if="modelValue"><slot /></div>',
        },
      },
    },
  });
  const selector = '[role="progressbar"]';
  expect(wrapper.find(selector).exists()).toBe(false);

  await wrapper.setProps({ loading: true });
  expect(wrapper.get(selector).attributes("aria-valuenow")).toBeUndefined();

  await wrapper.setProps({ loading: false });
  expect(wrapper.find(selector).exists()).toBe(false);
});
