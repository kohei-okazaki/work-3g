import { mountSuspended } from "@nuxt/test-utils/runtime";
import DOMPurify from "dompurify";
import { expect, test, vi } from "vitest";
import News from "../../pages/news/index.vue";

vi.mock("dompurify", () => ({
  default: {
    get isSupported() { return true; },
    sanitize: vi.fn(),
  },
}));

test("お知らせ本文のサニタイズでは入力欄とスタイルを除去する設定を渡す", async () => {
  const wrapper = await mountSuspended(News, { route: false });
  const text = "<p>お知らせ本文</p>";
  DOMPurify.sanitize.mockReturnValueOnce(text);

  expect(wrapper.vm.sanitizeHtml(text)).toBe(text);
  expect(DOMPurify.sanitize).toHaveBeenLastCalledWith(text, expect.objectContaining({
    USE_PROFILES: { html: true },
    FORBID_TAGS: expect.arrayContaining(["style", "form", "input", "button"]),
    FORBID_ATTR: ["style"],
  }));
});

test("サニタイズ非対応環境ではHTMLを表示しない", async () => {
  const wrapper = await mountSuspended(News, { route: false });
  DOMPurify.sanitize.mockClear();
  vi.spyOn(DOMPurify, "isSupported", "get").mockReturnValue(false);

  expect(wrapper.vm.sanitizeHtml("<p>お知らせ本文</p>")).toBe("");
  expect(DOMPurify.sanitize).not.toHaveBeenCalled();
});
