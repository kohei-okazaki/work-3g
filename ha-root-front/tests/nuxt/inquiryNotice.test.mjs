import { useNuxtApp } from "#imports";
import { expect } from "vitest";
import { test } from "./apiRequest.mjs";
import { useInquiryNotice } from "../../composables/useInquiryNotice.js";

const reader = { seq_login_id: "42", roles: [{ value: "01" }] };
const ok = count => ({ data: { result: "0", count } });

test("同時取得をまとめ、状態変更前に送信した応答は反映しない", async ({ apiRequest }) => {
  const { $store } = useNuxtApp();
  const notice = useInquiryNotice();
  $store.commit("auth/setSession", reader);
  const old = Promise.withResolvers();
  apiRequest.mockReturnValueOnce(old.promise).mockResolvedValueOnce(ok(0));
  const first = notice.load();
  expect(notice.loading).toBe(true);
  expect(useInquiryNotice().load()).toBe(first);
  await expect(notice.afterUpdate()).resolves.toBe(true);
  old.resolve(ok(8));
  await expect(first).resolves.toBe(false);
  expect(notice).toMatchObject({ count: 0, loading: false, failed: false });
  expect(apiRequest).toHaveBeenCalledTimes(2);
});

test("照会権限、ログアウトと再ログインの境界で件数と通信中の参照を破棄する", async ({ apiRequest }) => {
  const { $store } = useNuxtApp();
  const notice = useInquiryNotice();
  $store.commit("auth/setSession", { ...reader, roles: [] });
  await expect(notice.load()).resolves.toBe(false);
  expect(apiRequest).not.toHaveBeenCalled();
  $store.commit("auth/setSession", reader);
  const old = Promise.withResolvers();
  apiRequest.mockResolvedValueOnce(ok(12)).mockReturnValueOnce(old.promise).mockResolvedValueOnce(ok(3));
  await notice.load();
  expect(notice.count).toBe(12);
  const pending = notice.load();
  $store.commit("auth/clear");
  expect(notice).toMatchObject({ count: null, loading: false, failed: false });
  $store.commit("auth/setSession", { ...reader, seq_login_id: "43" });
  await notice.load();
  old.resolve(ok(9));
  await pending;
  expect(notice.count).toBe(3);
  $store.commit("auth/setUserData", { roles: [] });
  expect(notice.count).toBeNull();
});

test("通信失敗・業務エラー・不正な件数を0件と扱わず再試行する", async ({ apiRequest }) => {
  useNuxtApp().$store.commit("auth/setSession", reader);
  const notice = useInquiryNotice();
  apiRequest.mockRejectedValueOnce(new Error("offline"))
    .mockResolvedValueOnce({ data: { result: "1", count: 0 } })
    .mockResolvedValueOnce(ok(null)).mockResolvedValueOnce(ok(-1)).mockResolvedValueOnce(ok(1234));
  for (let i = 0; i < 4; i++) {
    await expect(notice.load()).resolves.toBe(false);
    expect(notice).toMatchObject({ count: null, failed: true, loading: false });
  }
  await expect(notice.load()).resolves.toBe(true);
  expect(notice).toMatchObject({ count: 1234, failed: false, loading: false });
});
