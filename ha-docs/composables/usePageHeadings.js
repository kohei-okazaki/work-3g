import { collectHeadings, currentHeading } from "~/lib/headings.mjs";

export function usePageHeadings(article) {
  const headings = shallowRef([]);
  const active = ref("");
  const route = useRoute();

  watch([article, () => route.path], ([root], _, onCleanup) => {
    headings.value = [];
    if (!root) return;
    let elements = [];
    let frame;
    function update() {
      frame = undefined;
      if (!elements.length) return;
      const offset = parseFloat(getComputedStyle(elements[0]).scrollMarginTop) + 2;
      const atEnd = window.scrollY > 0 &&
        window.scrollY + window.innerHeight >= document.documentElement.scrollHeight - 2;
      const index = atEnd ? elements.length - 1
        : currentHeading(elements.map(el => el.getBoundingClientRect().top), offset);
      active.value = elements[index]?.id;
    }
    function schedule() {
      frame ??= requestAnimationFrame(update);
    }
    function collect() {
      elements = [...root.querySelectorAll("h2, h3")].filter(el => el.textContent.trim());
      headings.value = collectHeadings(elements);
      schedule();
    }
    collect();
    const changes = new MutationObserver(records => {
      // 表の絞り込みや Mermaid の SVG 更新で目次を再生成しない。
      if (records.some(record => [...record.addedNodes, ...record.removedNodes]
        .some(node => node.matches?.("h2, h3") || node.querySelector?.("h2, h3")))) collect();
    });
    changes.observe(root, { childList: true, subtree: true });
    const resize = new ResizeObserver(schedule);
    resize.observe(root);
    window.addEventListener("scroll", schedule, { passive: true });
    onCleanup(() => {
      changes.disconnect();
      resize.disconnect();
      window.removeEventListener("scroll", schedule);
      cancelAnimationFrame(frame);
    });
  }, { flush: "post" });

  return { headings, active };
}
