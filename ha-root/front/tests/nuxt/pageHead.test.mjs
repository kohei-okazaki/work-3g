import { useNuxtApp, useRouter } from "#imports";
import { mountSuspended } from "@nuxt/test-utils/runtime";
import { expect, vi } from "vitest";
import App from "../../app.vue";
import { test } from "./apiRequest.mjs";

test("Nuxtのルート変更に合わせてタイトルを更新し、末尾スラッシュと未知のルートを処理する", async ({ apiRequest }) => {
  const { $store } = useNuxtApp();
  $store.commit("auth/setToken", { seq_login_id: "42", token: "Bearer unit-test-token" });
  const router = useRouter();
  const initialPath = router.currentRoute.value.fullPath;
  const removeRoute = router.addRoute({ path: "/unit-test-unknown", component: { render: () => null } });
  const wrapper = await mountSuspended(App, {
    route: false,
    global: { stubs: { NuxtLayout: true, NuxtPage: true } },
  });

  try {
    await router.push("/news/");
    await vi.waitFor(() => expect(document.title).toBe("健康管理サイト | お知らせ一覧"));

    await router.push("/user/edit/42/");
    await vi.waitFor(() => expect(document.title).toBe("健康管理サイト | ユーザ編集"));

    await router.push("/unit-test-unknown");
    await vi.waitFor(() => expect(document.title).toBe("健康管理サイト | Top"));
    expect(apiRequest).not.toHaveBeenCalled();
  } finally {
    wrapper.unmount();
    await router.replace(initialPath);
    removeRoute();
  }
});
