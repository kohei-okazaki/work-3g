# ha-root-front

[管理 API](../ha-root-api/README.md) を呼び出す Nuxt SPA です。このディレクトリで `npm ci` を実行してから、以下のコマンドを使用します。ローカル設定は [env.local.js](env.local.js) から読み込みます。dev のビルド・静的生成では [env.dev.js](env.dev.js) が読む `API_BASE_URL` に`https://<API ホスト>/api/root/` 形式の接続先を設定してください。配布対象は `.output/public/` です。

[一般利用者一覧](pages/dashboard-user/index.vue) は `/account` で開きます。管理者本人のログイン情報とは区別し、API の `user_list` を `dashboardUserList` に格納します。

## 認証と配布条件

[管理 API](../ha-root-api/README.md) と同一サイトの HTTPS 配下で配信し、管理 API の `FRONT_URL` をブラウザーが開く画面のオリジンに合わせます。ローカルでは画面と API の両方を `localhost` で開きます。静的配信では保護画面の直リンクも SPA を返す設定にします。

[共通クライアント](plugins/01.compat.client.js) が Cookie 付きで通信し、更新時に CSRF ヘッダーを設定します。画面の再読み込み時はサーバーでセッションを確認します。旧版の `vuex` 保存値は削除されるため、[切替時](../ha-docs/content/04_plans/1329/plan.md)には画面と API を同時に更新して再ログインしてください。ログイン後も画面に戻る場合は、同一サイト・HTTPS・CORS の設定と Cookie の送信可否を確認してください。Cookie やトークンの値は記録しないでください。

## Build Setup

```bash
# ローカルサーバ起動
$ npm run dev

# ビルド(ローカル環境)
$ npm run build
$ npm run build:local
# ビルド(dev環境)
$ npm run build:dev

# ビルド済サーバ起動(ローカル環境)
$ npm run start
$ npm run start:local
# ビルド済サーバ起動(dev環境)
$ npm run start:dev

# 静的ファイル生成(ローカル環境)
$ npm run generate:local
# 静的ファイル生成(dev環境)
$ npm run generate
$ npm run generate:dev

# 静的解析・型チェック
$ npm run lint
$ npm run typecheck

```

## 単体テスト

`ha-root-front` で `npm ci` を実行してから利用する。

| コマンド | 実行内容 |
| --- | --- |
| `npm run test:e2e` | Playwright とテスト用の API 応答で画面を検証 |
| `npm test` | 全単体テストを1回実行 |
| `npm run test:watch` | ファイル変更時に単体テストを再実行 |
| `npm run test:coverage` | 全単体テストを1回実行し、カバレッジを計測 |

通常の単体テストは `tests/unit`、Nuxtの自動インポートやプラグインが必要なテストは `tests/nuxt` に置く。個別に実行する場合は `npm test -- --project unit` または `npm test -- --project nuxt` を使う。

カバレッジはコンソール、`coverage/index.html`、`coverage/cobertura-coverage.xml` に出力する。CIではテスト結果も `reports/junit.xml` に出力する。
