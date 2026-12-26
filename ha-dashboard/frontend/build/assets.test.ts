import assert from 'node:assert/strict'
import test from 'node:test'
import type { Manifest } from 'vite'
import { renderAssets } from './assets.ts'

const manifest: Manifest = {
  main: {
    file: 'static/assets/main.js', isEntry: true, css: ['static/assets/main.css'],
    imports: ['shared'], dynamicImports: ['lazy'],
  },
  shared: {
    file: 'static/assets/shared.js', css: ['static/assets/shared.css', 'static/assets/main.css'],
    imports: ['main'],
  },
}
const files = new Set([
  'static/assets/main.js', 'static/assets/main.css',
  'static/assets/shared.js', 'static/assets/shared.css',
])

test('循環参照と CSS の重複を除き、静的依存の CSS と入口だけを出力する', () => {
  assert.equal(renderAssets(manifest, 'main', files), [
    '<link rel="stylesheet" th:href="@{/static/assets/main.css}">',
    '<link rel="stylesheet" th:href="@{/static/assets/shared.css}">',
    '<script type="module" blocking="render" th:src="@{/static/assets/main.js}"></script>',
  ].join('\n'))
})

test('入口・依存チャンク・生成ファイルの欠落でビルドを失敗させる', () => {
  assert.throws(() => renderAssets(manifest, 'missing', files), /Missing Vite entry/)
  assert.throws(() => renderAssets(manifest, 'shared', files), /Missing Vite entry/)
  assert.throws(() => renderAssets({ main: manifest.main! }, 'main', files), /Missing Vite chunk/)
  assert.throws(() => renderAssets(manifest, 'main', new Set()), /Missing Vite chunk/)
  const missingCss = new Set(files)
  missingCss.delete('static/assets/shared.css')
  assert.throws(() => renderAssets(manifest, 'main', missingCss), /Missing Vite stylesheet/)
})
