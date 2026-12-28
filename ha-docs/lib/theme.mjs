const storageKey = "ha-docs.theme";

export function readTheme(browser) {
  try {
    const saved = browser.localStorage.getItem(storageKey);
    if (saved === "light" || saved === "dark") return saved;
  } catch {
    // ブラウザがストレージへのアクセスを拒否した場合は OS 設定を使う。
  }
  return browser.matchMedia("(prefers-color-scheme: dark)").matches ? "dark" : "light";
}

export function saveTheme(browser, name) {
  try {
    browser.localStorage.setItem(storageKey, name);
    return true;
  } catch {
    return false;
  }
}
