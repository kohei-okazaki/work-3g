const apiBaseURL = process.env.API_BASE_URL;

// 正規化で消えるパスや空のクエリも拒否し、公開用の DNS 名だけを配布する。
const api = URL.canParse(apiBaseURL) ? new URL(apiBaseURL) : null;
if (
  api?.protocol !== "https:" ||
  !/^(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\.)+[a-z]{2,}$/.test(api.hostname) ||
  api.hostname.endsWith(".localhost") ||
  apiBaseURL !== `${api.origin}/api/root/`
) {
  throw new Error("API_BASE_URL must be an HTTPS URL ending in /api/root/.");
}

module.exports = {
  // 環境名
  name: "dev",
  // API基底URL
  api_base_url: api.href,
};
