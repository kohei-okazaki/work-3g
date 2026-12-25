import { defineCollection, defineContentConfig } from "@nuxt/content";
import { collectContentPages, docsRoot } from "./lib/content-inventory.mjs";
import { articleSchema } from "./lib/content-metadata.mjs";

export default defineContentConfig({
  collections: {
    docs: defineCollection({
      type: "page",
      schema: articleSchema,
      source: collectContentPages().map(page => ({
        include: page.file,
        cwd: "fromRoot" in page && page.fromRoot ? docsRoot : undefined,
      })),
    }),
  },
});
