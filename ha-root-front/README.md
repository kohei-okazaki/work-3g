# ha-root-front

[管理 API](../ha-root-api/README.md) を呼び出す Nuxt SPA です。このディレクトリで `npm ci` を実行してから、以下のコマンドを使用します。ローカル設定は [env.local.js](env.local.js) から読み込みます。dev のビルド・静的生成では [env.dev.js](env.dev.js) が読む `API_BASE_URL` に末尾が `/api/root/` の接続先を設定してください。配布対象は `.output/public/` です。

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
