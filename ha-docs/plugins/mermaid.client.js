export default defineNuxtPlugin(() => {
  let theme;
  return {
    provide: {
      mermaid: {
        async render(id, code, dark) {
          const { default: mermaid } = await import("mermaid");
          const next = dark ? "dark" : "default";
          if (theme !== next) {
            mermaid.initialize({
              startOnLoad: false,
              securityLevel: "strict",
              suppressErrorRendering: true,
              layout: "dagre",
              theme: next,
              look: "classic",
            });
            theme = next;
          }
          return mermaid.render(id, code);
        },
      },
    },
  };
});
