import { queryCollectionSearchSections } from "@nuxt/content/server";

// 検索だけの利用では SQLite WASM や図・装飾を含む本文ダンプを取得しない。
export default defineEventHandler(async event => {
  const sections = await queryCollectionSearchSections(event, "docs", {
    minHeading: "h2", ignoredTags: ["style", "script"], extraFields: ["category", "icon", "tags"],
  }).where("search", "=", true);
  const json = new Blob([JSON.stringify(sections)]);
  return new Response(json.stream().pipeThrough(new CompressionStream("gzip")), {
    headers: { "Content-Type": "application/octet-stream" },
  });
});
