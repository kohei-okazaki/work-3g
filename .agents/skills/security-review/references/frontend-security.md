# Vue・Nuxt

`ha-root-front/package.json` と `package-lock.json`、Node.js の Docker・CI 宣言を確認する。`nuxt.config.js` → `middleware/auth.global.js`、`plugins/01.compat.client.js` → `pages`・`components` → `ha-root-api` 側の対応操作をたどる。

- ユーザー入力、問い合わせ、メモ、API のエラー等が `v-html`、HTML や URL の属性、DOM 挿入、動的テンプレートに流れる経路を追う。HTML 表示が要件の場合は採用サニタイザー、許可属性・URL スキーム、適用位置を確認する。CSP は静的成果物の配信元やプロキシが返すヘッダーの定義まで追う。
- 管理画面では HttpOnly のセッション Cookie の送信先、CSRF トークンの取得・更新、期限切れ・通信エラー・ログアウト時の状態を確認する。認証情報を Web Storage に残さず、別タブでのログアウトや権限変更後にも API が再認証・認可を求めることを確認する。
- 遷移制御とボタンの表示条件を、管理 API のアクセス制御と照合する。ルートパラメーター、読み込んだ役割や対象 ID、API レスポンスを信頼する箇所を追い、拒否時に前の利用者の状態や健康情報が画面に残らないか確認する。
- `runtimeConfig.public`、ビルドに展開される環境変数、静的配布物・ソースマップ・クライアント初期状態に含まれる項目を確認する。静的 SPA の公開用設定と、API 側で保持する秘密を整理する。
- 解決済みの Vue、Nuxt、HTTP クライアント、UI ライブラリと推移依存を公式アドバイザリに照合する。サーバー専用機能の影響は、静的出力と稼働構成を確認して判断する。

公式資料は [Vue Security](https://vuejs.org/guide/best-practices/security.html)、[Nuxt 4 Runtime Config](https://nuxt.com/docs/4.x/guide/going-further/runtime-config)、[Vue リリース](https://github.com/vuejs/core/releases)、[Nuxt リリース](https://github.com/nuxt/nuxt/releases)を参照する。パッチ版固有の根拠には使用中のタグを照合する。
