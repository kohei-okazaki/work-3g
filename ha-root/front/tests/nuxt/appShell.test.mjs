import { useNuxtApp, useRouter } from "#imports";
import { mountSuspended } from "@nuxt/test-utils/runtime";
import { expect, test, vi } from "vitest";
import AppFooter from "../../components/AppFooter.vue";
import AppLoginUserMenu from "../../components/AppLoginUserMenu.vue";
import AppTitle from "../../components/AppTitle.vue";
import AppTop from "../../components/AppTop.vue";
import { dialogStub } from "./dialogStub.mjs";
import { clickButton } from "./form.mjs";

test("フッターの案内ボタンで注意事項を開き、アプリの説明リンクを表示する", async () => {
  const wrapper = await mountSuspended(AppFooter, {
    route: false,
    global: {
      stubs: {
        VFooter: { template: "<footer><slot /></footer>" },
        VDialog: dialogStub,
      },
    },
  });
  expect(wrapper.find('[role="dialog"]').exists()).toBe(false);
  const docsLink = wrapper.get("footer a");
  expect(docsLink.text()).toBe("健康管理アプリについて");
  expect(docsLink.attributes("href")).toBe("http://healthinfo-app-docs.s3-website-ap-northeast-1.amazonaws.com/");
  expect(docsLink.attributes("target")).toBe("_blank");

  await clickButton(wrapper, "管理者サイトについて");

  expect(wrapper.get('[role="dialog"]').text()).toContain("管理者サイト注意事項");
});

test("ログイン情報メニューは保存済みのIDと権限を表示し、変更ボタンで本人の編集画面を開く", async () => {
  const { $store } = useNuxtApp();
  $store.commit("auth/setToken", { seq_login_id: "42", token: "Bearer unit-test-token" });
  $store.commit("auth/setUserData", { roles: [{ label: "照会" }, { label: "登録" }] });
  const push = vi.spyOn(useRouter(), "push").mockResolvedValue(undefined);
  const wrapper = await mountSuspended(AppLoginUserMenu, {
    route: false,
    global: {
      stubs: {
        VMenu: { template: '<div><slot name="activator" :props="{}" /><slot /></div>' },
      },
    },
  });

  expect(wrapper.get("button").text()).toBe("ログインID：42");
  expect(wrapper.text()).toContain("ログインID=42");
  expect(wrapper.text()).toContain("権限=照会, 登録");

  await clickButton(wrapper, "変更");

  expect(push).toHaveBeenCalledExactlyOnceWith("/user/edit/42");
});

test("管理者サイトの見出しをクリックするとトップページに遷移する", async () => {
  const push = vi.spyOn(useRouter(), "push").mockResolvedValue(undefined);
  const wrapper = await mountSuspended(AppTop, { route: false });

  const title = wrapper.get(".app-title");
  expect(title.text()).toBe("管理者サイト");
  await title.trigger("click");

  expect(push).toHaveBeenCalledExactlyOnceWith("/");
});

test("指定された画面タイトルを見出しに表示し、タイトルとアイコンの変更を反映する", async () => {
  const wrapper = await mountSuspended(AppTitle, {
    route: false,
    props: { title: "メモ一覧", icon: "mdi-note" },
  });

  expect(wrapper.get("h1").text()).toBe("メモ一覧");
  expect(wrapper.get("h1 .mdi-note").exists()).toBe(true);

  await wrapper.setProps({ title: "お知らせ一覧", icon: "mdi-newspaper" });

  expect(wrapper.get("h1").text()).toBe("お知らせ一覧");
  expect(wrapper.get("h1 .mdi-newspaper").exists()).toBe(true);
});
