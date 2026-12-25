import { queryCollectionNavigation } from "@nuxt/content/server";

// generate で静的 JSON にする。TOP・Vue ページでは本文や SQLite を読み込まない。
export default defineEventHandler(async event => {
  return await queryCollectionNavigation(event, "docs", ["icon"])
    .order("sortKey", "ASC");
});
