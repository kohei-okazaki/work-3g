export async function renderDiagram(id, code, dark) {
  const { render } = await import("mermaid");
  return render(id, code, {
    config: {
      startOnLoad: false,
      securityLevel: "strict",
      suppressErrorRendering: true,
      // Mermaid 13 では旧 default / dark の配色を classic 系で指定する。
      theme: dark ? "classic-dark" : "classic",
    },
  });
}
