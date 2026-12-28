import type { Manifest } from 'vite'

// 静的 import の順に CSS を集める。遅延ロード分は Vite が必要時に読み込む。
export function renderAssets(manifest: Manifest, entry: string, files: Set<string>): string {
  const root = manifest[entry]
  if (!root?.isEntry) {
    throw new Error(`Missing Vite entry: ${entry}`)
  }

  const visited = new Set<string>()
  const styles = new Set<string>()
  function visit(key: string) {
    if (visited.has(key)) return
    visited.add(key)
    const chunk = manifest[key]
    if (!chunk || !files.has(chunk.file)) {
      throw new Error(`Missing Vite chunk: ${key}`)
    }
    for (const css of chunk.css ?? []) {
      if (!files.has(css)) throw new Error(`Missing Vite stylesheet: ${css}`)
      styles.add(css)
    }
    for (const dependency of chunk.imports ?? []) visit(dependency)
  }
  visit(entry)

  const tags = Array.from(styles, css => `<link rel="stylesheet" th:href="@{/${css}}">`)
  // 保存した表示モードを初回描画に反映する。
  tags.push(`<script type="module" blocking="render" th:src="@{/${root.file}}"></script>`)
  return tags.join('\n')
}
