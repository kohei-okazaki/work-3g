import { renderDiagram } from "../lib/mermaid.mjs";

export default defineNuxtPlugin(() => ({
  provide: {
    mermaid: { render: renderDiagram },
  },
}));
