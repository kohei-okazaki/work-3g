import { useNuxtApp } from "#imports";
import { mountSuspended } from "@nuxt/test-utils/runtime";
import { expect, test, vi } from "vitest";
import { nextTick } from "vue";
import AppScroll from "../../components/AppScroll.vue";
import AppTheme from "../../components/AppTheme.vue";

test("100ピクセルを超えると先頭に戻るボタンを表示し、クリックで先頭へスクロールする", async () => {
  const wrapper = await mountSuspended(AppScroll, { route: false, attachTo: document.body });
  const button = wrapper.get("button");
  const scroll = vi.spyOn(window, "scrollTo").mockImplementation(() => {});
  const offset = vi.spyOn(window, "pageYOffset", "get");

  offset.mockReturnValue(100);
  window.dispatchEvent(new Event("scroll"));
  await nextTick();
  expect(button.element.style.display).toBe("none");

  offset.mockReturnValue(101);
  window.dispatchEvent(new Event("scroll"));
  await nextTick();
  expect(button.element.style.display).not.toBe("none");

  await button.trigger("click");
  expect(scroll).toHaveBeenCalledExactlyOnceWith({ top: 0, behavior: "smooth" });

  offset.mockReturnValue(0);
  window.dispatchEvent(new Event("scroll"));
  await nextTick();
  expect(button.element.style.display).toBe("none");
});

test("保存済みのテーマを表示し、スイッチ操作でテーマとアイコンを切り替えて保存する", async () => {
  const { $isDarkTheme, $setDarkTheme } = useNuxtApp();
  const previousTheme = $isDarkTheme();
  $setDarkTheme(true);

  try {
    const wrapper = await mountSuspended(AppTheme, { route: false });
    const toggle = wrapper.get('input[type="checkbox"]');
    expect(toggle.element.checked).toBe(true);
    expect(wrapper.find(".mdi-weather-night").exists()).toBe(true);

    await toggle.setValue(false);
    expect(wrapper.find(".mdi-weather-sunny").exists()).toBe(true);
    expect($isDarkTheme()).toBe(false);
    expect(localStorage.getItem("themeDark")).toBe("false");

    await toggle.setValue(true);
    expect(wrapper.find(".mdi-weather-night").exists()).toBe(true);
    expect($isDarkTheme()).toBe(true);
    expect(localStorage.getItem("themeDark")).toBe("true");
  } finally {
    $setDarkTheme(previousTheme);
    await nextTick();
  }
});
