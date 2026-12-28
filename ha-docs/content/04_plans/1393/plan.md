# HA Admin 共通画面の実装計画

[受入条件](spec.md) · [管理画面の基本設計](../../02_basic-design/05_root/管理画面.md) · [作業と検証](tasks.md)

## 変更方針

1. [共通レイアウト](../../../../ha-root-front/layouts/default.vue) の平坦なメニューと二つの開閉操作を、分類したメニューと画面幅に応じた一つの操作にまとめる。ページ本文はサイドバーを除く幅を使う。色は Vuetify のテーマと共通スタイルに集約する。
2. [Nuxt 設定](../../../../ha-root-front/nuxt.config.js) が公開する環境名を、ログイン前の共通レイアウトとログイン後のヘッダーで同じバッジに表示する。既存のテーマ設定を引き継ぐ。
3. ログイン・管理者登録のフォームを統一し、本人設定はログイン中の管理者メニューから開く。URL、セッション Cookie、CSRF ヘッダー、権限の判定元と [API 契約](../../03_design/05_rootapi/openapi.yaml) を維持する。

## 影響範囲と検証

実装とテストは [ha-root-front](../../../../ha-root-front/README.md) 内で完結する。Nuxt の静的生成と既存の依存関係を維持し、データ移行を伴わない。切り戻す場合は同じ環境向けの旧静的ファイル一式に戻す。

リポジトリ直下で `npm --prefix ha-root-front ci`、`bash ha-tools/scripts/verification/frontend.sh`、`npm --prefix ha-root-front run build:local`、`npm --prefix ha-root-front run generate:local`、`npm --prefix ha-root-front run test:e2e` を実行する。Playwright では架空の管理者とテスト用の API 応答を使い、変更前後の表示、幅ごとの操作、直接アクセスを確認する。設計書の相対リンクと要件追跡表も確認する。
