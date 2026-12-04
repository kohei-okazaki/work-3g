import { useNuxtApp } from "#imports";
import axios from "axios";
import { test as base, vi } from "vitest";

export const test = base.extend({
  apiRequest: async ({}, use) => {
    const { $axios } = useNuxtApp();
    const originalAdapter = axios.defaults.adapter;
    const originalClientAdapter = $axios.defaults.adapter;
    const request = vi.fn((config) => {
      throw new Error(`未設定のAPIリクエスト: ${config.method} ${config.url}`);
    });
    axios.defaults.adapter = request;
    $axios.defaults.adapter = request;

    try {
      await use(request);
    } finally {
      axios.defaults.adapter = originalAdapter;
      $axios.defaults.adapter = originalClientAdapter;
    }
  },
});
