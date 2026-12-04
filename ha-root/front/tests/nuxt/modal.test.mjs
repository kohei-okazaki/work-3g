import { mountSuspended } from "@nuxt/test-utils/runtime";
import { expect, test, vi } from "vitest";
import { nextTick } from "vue";
import { VCardText } from "vuetify/components";
import ConfirmModal from "../../components/modal/ConfirmModal.vue";
import ContentAlertModal from "../../components/modal/ContentAlertModal.vue";
import ProcessFinishModal from "../../components/modal/ProcessFinishModal.vue";
import { dialogStub } from "./dialogStub.mjs";
import { clickButton } from "./form.mjs";

const dialogSelector = '[role="dialog"]';

function mountModal(component) {
  return mountSuspended(component, {
    route: false,
    global: { stubs: { VDialog: dialogStub } },
  });
}

test("確認モーダルで指定の文言を表示し、Escで取り消すとfalseを返す", async () => {
  const wrapper = await mountModal(ConfirmModal);
  const completion = wrapper.vm.open("メモ削除", "メモを削除しますか？", {
    execMessage: "削除する",
    cancelMessage: "戻る",
  });
  await nextTick();

  const dialog = wrapper.get(dialogSelector);
  expect(dialog.text()).toContain("メモ削除");
  expect(dialog.text()).toContain("メモを削除しますか？");
  expect(dialog.findAll("button").map((button) => button.text())).toEqual(["削除する", "戻る"]);

  await dialog.trigger("keydown", { key: "Escape" });

  await expect(completion).resolves.toBe(false);
  expect(wrapper.find(dialogSelector).exists()).toBe(false);
});

test("注意事項を開くと推奨ブラウザと再ログインの案内が表示され、閉じるボタンで消える", async () => {
  const wrapper = await mountModal(ContentAlertModal);
  expect(wrapper.find(dialogSelector).exists()).toBe(false);

  void wrapper.vm.open();
  await nextTick();

  const dialog = wrapper.get(dialogSelector);
  expect(dialog.text()).toContain("管理者サイト注意事項");
  expect(dialog.get("td").text()).toBe("Chrome");
  expect(dialog.text()).toContain("一度ログアウトし、再度ログインすること");

  await clickButton(dialog, "閉じる");

  expect(wrapper.find(dialogSelector).exists()).toBe(false);
});

test("注意事項はEscキーによる閉じる通知で表示を閉じる", async () => {
  const wrapper = await mountModal(ContentAlertModal);
  void wrapper.vm.open();
  await nextTick();
  await wrapper.get(dialogSelector).trigger("keydown", { key: "Escape" });

  expect(wrapper.find(dialogSelector).exists()).toBe(false);
});

test("処理完了のタイトルと本文を表示し、完了ボタンを押すとtrueを返して閉じる", async () => {
  const wrapper = await mountModal(ProcessFinishModal);
  expect(wrapper.find(dialogSelector).exists()).toBe(false);

  const onComplete = vi.fn();
  const completion = wrapper.vm.open("メモ登録処理", "登録が完了しました");
  completion.then(onComplete);
  await nextTick();

  const dialog = wrapper.get(dialogSelector);
  const message = dialog.getComponent(VCardText);
  expect(dialog.text()).toContain("メモ登録処理");
  expect(message.text()).toBe("登録が完了しました");
  expect(message.element.style.display).not.toBe("none");
  expect(onComplete).not.toHaveBeenCalled();

  await clickButton(dialog, "完了");

  expect(onComplete).toHaveBeenCalledExactlyOnceWith(true);
  expect(wrapper.find(dialogSelector).exists()).toBe(false);
});

test("処理完了の本文が空なら非表示にし、指定されたボタン名で完了できる", async () => {
  const wrapper = await mountModal(ProcessFinishModal);
  const completion = wrapper.vm.open("メモ情報削除", "", { execMessage: "一覧へ戻る" });
  await nextTick();

  const dialog = wrapper.get(dialogSelector);
  expect(dialog.text()).toContain("メモ情報削除");
  expect(dialog.getComponent(VCardText).element.style.display).toBe("none");

  await clickButton(dialog, "一覧へ戻る");

  await expect(completion).resolves.toBe(true);
  expect(wrapper.find(dialogSelector).exists()).toBe(false);
});

test("処理完了モーダルはEscキーによる閉じる通知で表示を閉じる", async () => {
  const wrapper = await mountModal(ProcessFinishModal);
  void wrapper.vm.open("メモ情報削除", "");
  await nextTick();
  await wrapper.get(dialogSelector).trigger("keydown", { key: "Escape" });

  expect(wrapper.find(dialogSelector).exists()).toBe(false);
});
