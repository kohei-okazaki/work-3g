// dev では生成時に検証した API と同じ環境ドメインの別ホストからだけ通信する。
export function resolveApiBaseURL({ apiBaseURL, env }, location) {
  const base = new URL(apiBaseURL);
  if (env.name === "dev") {
    const domain = base.hostname.split(".").slice(1).join(".");
    if (
      apiBaseURL !== env.api_base_url ||
      base.protocol !== "https:" ||
      location.protocol !== "https:" ||
      location.hostname === base.hostname ||
      !domain.includes(".") ||
      !location.hostname.endsWith(`.${domain}`)
    ) {
      throw new Error("管理画面と管理 API の HTTPS 設定を確認してください。");
    }
  }
  return base;
}
