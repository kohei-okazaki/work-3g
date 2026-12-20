const apiBaseURL = process.env.API_BASE_URL;

// セッション Cookie のパスと一致しない接続先や平文の接続先を配布しない。
const api = URL.canParse(apiBaseURL) ? new URL(apiBaseURL) : null;
if (
  api?.protocol !== "https:" ||
  api.pathname !== "/api/root/" ||
  api.username || api.password || api.search || api.hash
) {
  throw new Error("API_BASE_URL must be an HTTPS URL ending in /api/root/.");
}

module.exports = {
  // 環境名
  name: "dev",
  // API基底URL
  api_base_url: api.href,
};
