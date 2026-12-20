# Vue.js / Nuxt

- 管理 SPA は独立した npm パッケージとして扱う。依存関係と実行可能なスクリプトは [package.json](../../ha-root-front/package.json) で確認する。
- 管理 API との契約は [OpenAPI](../../ha-docs/content/03_design/05_rootapi/openapi.yaml) と照合する。単体テストと契約変更時の検証範囲は [code-change-verification](../skills/code-change-verification/SKILL.md) に従う。
