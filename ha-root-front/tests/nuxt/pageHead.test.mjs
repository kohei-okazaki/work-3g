import { useNuxtApp, useRouter } from "#imports";
import { mountSuspended } from "@nuxt/test-utils/runtime";
import { expect, vi } from "vitest";
import App from "../../app.vue";
import { test } from "./apiRequest.mjs";

test("Nuxtのルート変更に合わせてタイトルを更新し、末尾スラッシュと未知のルートを処理する", async ({ apiRequest }) => {
  const { $store } = useNuxtApp();
  $store.commit("auth/setSession", { seq_login_id: "42" });
  const router = useRouter();
  const initialPath = router.currentRoute.value.fullPath;
  const removeRoute = router.addRoute({ path: "/unit-test-unknown", component: { render: () => null } });
  const wrapper = await mountSuspended(App, {
    route: false,
    global: { stubs: { NuxtLayout: true, NuxtPage: true } },
  });

  try {
    await router.push("/news/");
    await vi.waitFor(() => expect(document.title).toBe("HA Admin | お知らせ一覧"));

    await router.push("/user/edit/42/");
    await vi.waitFor(() => expect(document.title).toBe("HA Admin | 管理者設定"));

    await router.push("/unit-test-unknown");
    await vi.waitFor(() => expect(document.title).toBe("HA Admin | ページが見つかりません"));
    expect(apiRequest).not.toHaveBeenCalled();
  } finally {
    wrapper.unmount();
    await router.replace(initialPath);
    removeRoute();
  }
});
