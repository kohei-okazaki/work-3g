import tailwindcss from '@tailwindcss/vite'
import { defineConfig, type Manifest } from 'vite'
import { renderAssets } from './frontend/build/assets.ts'

const entries = {
  common: 'frontend/entries/common.ts',
  ui: 'frontend/entries/ui.ts',
}
const manifestFile = 'META-INF/dashboard/manifest.json'

export default defineConfig(({ mode }) => ({
  base: './',
  publicDir: false,
  build: {
    outDir: 'target/generated-resources/dashboard',
    assetsDir: 'static/assets',
    manifest: manifestFile,
    minify: mode === 'production',
    rolldownOptions: { input: entries },
  },
  plugins: [tailwindcss(), {
    name: 'dashboard-thymeleaf-assets',
    generateBundle: {
      order: 'post',
      handler(_, bundle) {
        const asset = bundle[manifestFile]
        if (asset?.type !== 'asset') throw new Error('Missing Vite manifest')
        const manifest: Manifest = JSON.parse(Buffer.from(asset.source).toString())
        const files = new Set(Object.keys(bundle))
        const fragments = Object.entries(entries).map(([name, entry]) =>
          `<th:block th:fragment="${name}">\n${renderAssets(manifest, entry, files)}\n</th:block>`,
        )
        this.emitFile({
          type: 'asset',
          fileName: 'templates/layout/assets.html',
          source: fragments.join('\n'),
        })
      },
    },
  }],
}))
