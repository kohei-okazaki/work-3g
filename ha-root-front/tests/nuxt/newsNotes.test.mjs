import { useNuxtApp } from "#imports";
import { mountSuspended } from "@nuxt/test-utils/runtime";
import { flushPromises } from "@vue/test-utils";
import { expect } from "vitest";
import { VSelect } from "vuetify/components";
import News from "../../pages/news/index.vue";
import Note from "../../pages/note/index.vue";
import { expectSessionRequest, test } from "./apiRequest.mjs";
import { dialogStub } from "./dialogStub.mjs";
import { clickButton, inputByLabel } from "./form.mjs";

const resources = [
  {
    page: News, label: "お知らせ", endpoint: "news",
    id: "seq_news_info_id", listUrl: "news?page=0",
  },
  {
    page: Note, label: "メモ", endpoint: "note",
    id: "seq_root_user_note_info_id", listUrl: "note?seq_login_id=42&page=0",
  },
];
const fullText = "一覧で省略された内容を詳細画面で確認";

function list(resource) {
  return {
    data: {
      result: "0",
      paging: { current_page_num: 0, total_page: 1 },
      [`${resource.endpoint}_list`]: [
        { [resource.id]: 23, title: "試験対象", detail: fullText, tag: { color: "red", name: "重要" } },
        { [resource.id]: 22, title: "別の行", detail: "別の本文", tag: { color: "blue", name: "通知" } },
      ],
    },
  };
}

async function mountPage(resource, permissions) {
  useNuxtApp().$store.commit("auth/setSession", {
    seq_login_id: 42, roles: permissions.map((value) => ({ value })),
  });
  const wrapper = await mountSuspended(resource.page, {
    route: false,
    global: { stubs: { VDialog: dialogStub } },
  });
  await flushPromises();
  return wrapper;
}

test.for(resources)("$label の照会権限だけでは登録・更新・削除できない", async (resource, { apiRequest }) => {
  apiRequest.mockResolvedValueOnce(list(resource));
  const wrapper = await mountPage(resource, ["01"]);
  expect(wrapper.get("tbody").text()).toContain("試験対象");
  expect(wrapper.find("tbody .mdi-pencil").exists()).toBe(false);
  expect(wrapper.find("tbody .mdi-delete").exists()).toBe(false);
  expect(wrapper.text()).not.toContain("新規登録");
  expect(apiRequest).toHaveBeenCalledTimes(1);
  const [request] = apiRequest.mock.lastCall;
  expect(request).toMatchObject({ method: "get", url: resource.listUrl });
  expectSessionRequest(request);
});

test.for(resources)("$label の削除が拒否されたら元の行を残し、自動再送しない", async (resource, { apiRequest }) => {
  const response = Promise.withResolvers();
  apiRequest.mockResolvedValueOnce(list(resource)).mockReturnValueOnce(response.promise);
  const wrapper = await mountPage(resource, ["01", "02"]);
  await wrapper.get("tbody .mdi-delete").trigger("click");
  await clickButton(wrapper.get('[role="dialog"]'), "確認");
  expect(wrapper.get('tbody button[aria-label$="を削除"]').element.disabled).toBe(true);
  const [request] = apiRequest.mock.lastCall;
  expect(request).toMatchObject({ method: "delete", url: `${resource.endpoint}/23` });
  expectSessionRequest(request);
  response.resolve({ data: { result: "1", errors: [{ message: "削除できません" }] } });
  await flushPromises();
  expect(wrapper.get('[role="alert"]').text()).toContain("削除できません");
  expect(wrapper.get("tbody").text()).toContain("試験対象");
  expect(wrapper.find('[role="dialog"]').exists()).toBe(false);
  expect(apiRequest).toHaveBeenCalledTimes(2);
});

test.for(resources)("$label の部分一致検索と全文確認、閉じた後の絞り込みを維持する", async (resource, { apiRequest }) => {
  apiRequest.mockResolvedValueOnce(list(resource));
  const wrapper = await mountPage(resource, ["01"]);
  const search = inputByLabel(wrapper, resource.endpoint === "news" ? "タイトル" : "件名");
  await search.setValue("験対");
  expect(wrapper.findAll("tbody tr")).toHaveLength(1);
  await clickButton(wrapper, "試験対象");
  const drawer = wrapper.get('[role="dialog"]');
  expect(drawer.text()).toContain(fullText);
  await clickButton(drawer, "閉じる");
  expect(search.element.value).toBe("験対");
  expect(wrapper.get("tbody").text()).not.toContain("別の行");
  await clickButton(wrapper, "クリア");
  expect(wrapper.findAll("tbody tr")).toHaveLength(2);
  await clickButton(wrapper, "別の行");
  expect(wrapper.get('[role="dialog"]').text()).toContain("別の本文");
  expect(wrapper.get('[role="dialog"]').text()).not.toContain(fullText);
  expect(apiRequest).toHaveBeenCalledTimes(1);
});

test("削除時に操作権限がなくなったら本人確認後も再送しない", async ({ apiRequest, sessionRequest }) => {
  const news = resources[0];
  apiRequest.mockResolvedValueOnce(list(news)).mockRejectedValueOnce({
    response: { status: 403 }, config: { url: "news/23" },
  });
  sessionRequest.mockResolvedValueOnce({
    data: { seq_login_id: 42, roles: [{ value: "01" }, { value: "02" }], csrf_token: "masked-csrf" },
  }).mockResolvedValueOnce({
    data: { seq_login_id: 42, roles: [{ value: "01" }], csrf_token: "masked-csrf" },
  });
  const wrapper = await mountPage(news, ["01", "02"]);
  await wrapper.get("tbody .mdi-delete").trigger("click");
  await clickButton(wrapper.get('[role="dialog"]'), "確認");
  expect(wrapper.get('[role="alert"]').text()).toContain("権限がありません");
  expect(wrapper.find("tbody .mdi-delete").exists()).toBe(false);
  expect(wrapper.get("tbody").text()).toContain("試験対象");
  expect(apiRequest).toHaveBeenCalledTimes(2);
});

test("お知らせのタイトルとタグを組み合わせ、条件解除で全行に戻る", async ({ apiRequest }) => {
  const news = resources[0];
  apiRequest.mockResolvedValueOnce(list(news));
  const wrapper = await mountPage(news, ["01"]);
  const tags = wrapper.getComponent(VSelect);
  expect(tags.props("items")).toEqual(["重要", "通知"]);
  tags.vm.$emit("update:modelValue", "重要");
  await flushPromises();
  expect(wrapper.get("tbody").text()).toContain("試験対象");
  expect(wrapper.get("tbody").text()).not.toContain("別の行");
  await inputByLabel(wrapper, "タイトル").setValue("別の行");
  expect(wrapper.get("tbody").text()).toContain("検索条件に一致するデータはありません");
  await clickButton(wrapper, "クリア");
  expect(wrapper.findAll("tbody tr")).toHaveLength(2);
  expect(apiRequest).toHaveBeenCalledTimes(1);
});

test.for(resources)("$label の最終ページの最後の行を削除すると前のページに戻る", async (resource, { apiRequest }) => {
  const first = list(resource);
  first.data.paging.total_page = 2;
  const last = list(resource);
  last.data.paging = { current_page_num: 1, total_page: 2 };
  last.data[`${resource.endpoint}_list`] = [{ [resource.id]: 21, title: "最後の行", detail: "末尾" }];
  apiRequest.mockResolvedValueOnce(first).mockResolvedValueOnce(last)
    .mockResolvedValueOnce({ data: { result: "0" } }).mockResolvedValueOnce(list(resource));
  const wrapper = await mountPage(resource, ["01", "02"]);
  await clickButton(wrapper, "2");
  expect(wrapper.get("tbody").text()).toContain("最後の行");
  await wrapper.get("tbody .mdi-delete").trigger("click");
  await clickButton(wrapper.get('[role="dialog"]'), "確認");
  expect(apiRequest.mock.calls.map(([request]) => request.url)).toEqual([
    resource.listUrl, resource.listUrl.replace("page=0", "page=1"),
    `${resource.endpoint}/21`, resource.listUrl,
  ]);
  expect(wrapper.get("tbody").text()).toContain("試験対象");
  expect(wrapper.get("tbody").text()).not.toContain("最後の行");
});
