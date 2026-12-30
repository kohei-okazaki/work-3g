# Vue.js / Nuxt

- [管理画面](../../ha-root-front/package.json)・[HA Docs](../../ha-docs/package.json) の `engines` と `packageManager` に Node.js と npm を合わせる。各ロックから同じ OS 上で `npm ci` を実行し、Playwright 更新時は対象のブラウザーも再取得する。[移行手順](../../ha-docs/content/04_plans/1439/migration.md)
- 管理 SPA は独立した npm パッケージとして扱う。依存関係と実行可能なスクリプトは [package.json](../../ha-root-front/package.json) で確認する。
- 管理 API との契約は [OpenAPI](../../ha-docs/content/03_design/05_rootapi/openapi.yaml) と照合する。単体テストと契約変更時の検証範囲は [code-change-verification](../skills/code-change-verification/SKILL.md) に従う。

## HA Docs の画面イメージ

- Dashboard・管理画面は[自動取得手順](../../ha-docs/README.md#画面キャプチャの自動取得)に従い、新規画面では対象設定と操作を追加する。表示変更時は影響のある画面を両幅で再取得し、差分を確認してから更新する。削除時は参照を検索し、対象設定と不要な操作を整理する。

- [設計書の画像管理](../../ha-docs/README.md#詳細設計書の画面イメージ)に従う。原本は設計書と同じ階層の `images/{機能番号}/{画面名}-{pc|sp}.{拡張子}` に置き、説明付きの Markdown 相対画像で参照する。画面名は英小文字のケバブケース、形式は PNG（標準）・JPEG・WebP。実データ・認証情報を含めない。
- 追加・差し替え・削除時は掲載原本と一緒に変更し、`static/` への複製や GitHub Raw URL の直書きを避ける。開発時と静的生成後に PC・スマートフォン幅で表示を確認し、[単体テストと生成物検査](../../ha-docs/README.md#build-setup)を行う。
