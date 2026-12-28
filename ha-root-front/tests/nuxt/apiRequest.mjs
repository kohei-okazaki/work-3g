import { useNuxtApp } from "#imports";
import axios from "axios";
import { test as base, expect, vi } from "vitest";

export function expectSessionRequest(request) {
  expect(request.baseURL).toBe("https://example.invalid/api/root/");
  expect(request.withCredentials).toBe(true);
  expect(request.headers.has("Authorization")).toBe(false);
  if (request.method === "get") {
    expect(request.headers.has("X-CSRF-TOKEN")).toBe(false);
  } else {
    expect(request.headers.get("X-CSRF-TOKEN")).toBe("masked-csrf");
  }
}

export const test = base.extend({
  sessionRequest: async ({}, use) => {
    const { $store } = useNuxtApp();
    await use(vi.fn(async () => ({
      data: { ...$store.state.auth, csrf_token: "masked-csrf" },
    })));
  },
  apiRequest: async ({ sessionRequest }, use) => {
    const { $axios } = useNuxtApp();
    const originalAdapter = axios.defaults.adapter;
    const originalClientAdapter = $axios.defaults.adapter;
    const request = vi.fn((config) => {
      throw new Error(`未設定のAPIリクエスト: ${config.method} ${config.url}`);
    });
    axios.defaults.adapter = request;
    $axios.defaults.adapter = (config) =>
      config.url === "session" ? sessionRequest(config) : request(config);

    try {
      await use(request);
    } finally {
      axios.defaults.adapter = originalAdapter;
      $axios.defaults.adapter = originalClientAdapter;
    }
  },
});
