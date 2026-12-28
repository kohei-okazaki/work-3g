import { useNuxtApp, useRuntimeConfig } from "#imports";
import { mountSuspended } from "@nuxt/test-utils/runtime";
import { expect, test, vi } from "vitest";
import { nextTick } from "vue";
import { VBtn } from "vuetify/components";
import DefaultLayout from "../../layouts/default.vue";
import AppEnvironmentBadge from "../../components/AppEnvironmentBadge.vue";
import AppFooter from "../../components/AppFooter.vue";
import AppLoginUserMenu from "../../components/AppLoginUserMenu.vue";
import AppLoginUserEdit from "../../components/AppLoginUserEdit.vue";
import AppTitle from "../../components/AppTitle.vue";
import AppTop from "../../components/AppTop.vue";
import { dialogStub } from "./dialogStub.mjs";
import { clickButton } from "./form.mjs";

test("画面幅区分の変更時だけサイドバーを初期化し、ドロワー表示中は本文の操作を止める", async () => {
  const display = useNuxtApp().$vuetifyInstance.display;
  const width = vi.spyOn(window, "innerWidth", "get");
  async function resize(value) {
    width.mockReturnValue(value);
    display.update();
    await nextTick();
  }
  try {
    await resize(1280);
    const wrapper = await mountSuspended(DefaultLayout, { route: false, attachTo: document.body });
    const sidebar = wrapper.get("#sidebar");
    const toggle = wrapper.get('[aria-controls="sidebar"]');
    expect(sidebar.findAll("h2").map((item) => item.text())).toEqual(["概要", "運用管理", "データ管理", "システム"]);
    expect(sidebar.findAll("nav a")).toHaveLength(8);
    await toggle.trigger("click");
    await resize(1440);
    expect(sidebar.findAll("h2")).toHaveLength(0);
    expect(toggle.attributes("aria-label")).toBe("サイドバーを展開");
    await toggle.trigger("click");
    expect(toggle.attributes("aria-expanded")).toBe("true");
    await resize(1279);
    expect(toggle.attributes("aria-expanded")).toBe("false");
    expect(sidebar.get('a[aria-label="メモ"]').text()).toBe("");
    await resize(959);
    expect(toggle.attributes("aria-label")).toBe("メニューを開く");
    await toggle.trigger("click");
    expect(wrapper.get("main").attributes()).toHaveProperty("inert");
    await sidebar.get('button[aria-label="メニューを閉じる"]').trigger("click");
    expect(wrapper.get("main").attributes()).not.toHaveProperty("inert");
    expect(document.activeElement).toBe(toggle.element);
  } finally {
    width.mockRestore();
    display.update();
  }
});

test("フッターの案内ボタンで注意事項を開き、アプリの説明リンクを表示する", async () => {
  const wrapper = await mountSuspended(AppFooter, {
    route: false,
    global: {
      stubs: {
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

test("管理者メニューにセッションのIDと権限、本人の設定リンクとログアウトを表示する", async () => {
  const { $store } = useNuxtApp();
  $store.commit("auth/setSession", { seq_login_id: "42" });
  $store.commit("auth/setUserData", { roles: [{ label: "照会" }, { label: "登録" }] });
  const wrapper = await mountSuspended(AppLoginUserMenu, {
    route: false,
    global: {
      stubs: {
        VMenu: { template: '<div><slot name="activator" :props="{}" /><slot /></div>' },
      },
    },
  });

  expect(wrapper.get('[aria-label="管理者メニュー"]').text()).toBe("ログインID 42");
  expect(wrapper.get("strong").text()).toBe("ログインID 42");
  expect(wrapper.text()).toContain("権限　照会、登録");
  expect(wrapper.get("a").text()).toBe("管理者設定");
  const settings = wrapper.getComponent(AppLoginUserEdit).getComponent(VBtn);
  expect(settings.props("to")).toBe("/user/edit/42");
  expect(wrapper.text()).toContain("ログアウト");

  $store.commit("auth/setSession", { seq_login_id: "73" });
  await wrapper.vm.$nextTick();
  expect(settings.props("to")).toBe("/user/edit/73");
  expect(wrapper.text()).toContain("権限　なし");
});

test("ロゴは展開・縮小どちらでも運用概要へのリンクになる", async () => {
  const wrapper = await mountSuspended(AppTop, { route: false });
  const title = wrapper.get("a");
  expect(title.text()).toBe("HA Admin");
  expect(title.attributes("href")).toBe("/");
  await wrapper.setProps({ compact: true });
  expect(title.text()).toBe("");
  expect(title.attributes("aria-label")).toBe("HA Admin");
  expect(title.attributes("href")).toBe("/");
});

test.each([
  ["local", "LOCAL"],
  ["dev", "DEV"],
  ["prod", "PROD"],
  ["production", "UNKNOWN"],
  ["staging", "UNKNOWN"],
  [undefined, "UNKNOWN"],
])("公開された環境名 %s のバッジを表示する", async (name, label) => {
  const config = useRuntimeConfig().public;
  const original = config.env;
  try {
    config.env = name ? { name } : undefined;
    const wrapper = await mountSuspended(AppEnvironmentBadge, { route: false });
    expect(wrapper.text()).toBe(label);
    expect(wrapper.classes()).toContain("environment-" + label.toLowerCase());
  } finally {
    config.env = original;
  }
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
