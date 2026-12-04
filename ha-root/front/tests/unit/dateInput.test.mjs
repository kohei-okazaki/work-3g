import { afterEach, expect, test, vi } from "vitest";
import { formatDateInput } from "../../utils/dateInput.mjs";

afterEach(() => vi.unstubAllEnvs());

test.each([
  ["null", null],
  ["undefined", undefined],
  ["空文字列", ""],
  ["無効な日付", new Date(NaN)],
])("%sは空の入力欄に変換する", (_label, value) => {
  expect(formatDateInput(value)).toBe("");
});

test.each(["2026-10-25", "2026/10/25"])("入力済みの文字列 %s は書式を維持する", (value) => {
  expect(formatDateInput(value)).toBe(value);
});

test("西暦が4桁未満でもHTMLの日付入力欄で使えるよう年をゼロ埋めする", () => {
  const date = new Date(2026, 0, 2);
  date.setFullYear(99);

  expect(formatDateInput(date)).toBe("0099-01-02");
});

test.each([
  ["Asia/Tokyo", -540],
  ["UTC", 0],
  ["America/Los_Angeles", 420],
])("%sでは現地の日付を維持し、年初と閏日もゼロ埋めする", (timezone, offset) => {
  vi.stubEnv("TZ", timezone);

  const ordinaryDay = new Date(2026, 9, 25);
  expect(ordinaryDay.getTimezoneOffset()).toBe(offset);
  expect(formatDateInput(ordinaryDay)).toBe("2026-10-25");
  expect(formatDateInput(new Date(2026, 0, 1, 23, 30))).toBe("2026-01-01");
  expect(formatDateInput(new Date(2028, 1, 29))).toBe("2028-02-29");
});
