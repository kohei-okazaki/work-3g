import { useNuxtApp } from "#imports";
import { enableAutoUnmount } from "@vue/test-utils";
import { afterAll, afterEach, vi } from "vitest";
import { nextTick } from "vue";

// VuetifyのオーバーレイはVisual Viewport APIがない環境ではフォールバックする。
vi.stubGlobal("visualViewport", window.visualViewport ?? null);
enableAutoUnmount(afterEach);

afterEach(async () => {
  const { $store } = useNuxtApp();
  $store.commit("auth/clearToken");
  $store.commit("auth/setUserData", { roles: [] });
  await nextTick();
  localStorage.clear();
  vi.restoreAllMocks();
});

afterAll(() => vi.unstubAllGlobals());
