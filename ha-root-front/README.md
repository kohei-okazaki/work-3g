# ha-root-front

[ALB 停止中](../ha-infra/terraform/README.md#停止と再開)も CloudFront の画面は取得できますが、ログイン・更新はできません。再開後は [実機確認票 B1〜B4](../ha-docs/content/04_plans/1293/aws-checks.md#ブラウザー内部経路再開)に従い、再ログイン・直リンク・配布版を確認します。

[管理 API](../ha-root-api/README.md) を呼び出す Nuxt SPA です。Node.js 26.15.1 と npm 12.2.3 を用意し、このディレクトリで `npm ci` を実行してから、以下のコマンドを使用します。ローカル設定は [env.local.js](env.local.js) から読み込みます。dev のビルド・静的生成では [env.dev.js](env.dev.js) が読む `API_BASE_URL` に`https://<API ホスト>/api/root/` 形式の接続先を設定してください。配布対象は `.output/public/` です。

[一般利用者一覧](pages/dashboard-user/index.vue) は `/account` で開きます。管理者本人のログイン情報とは区別し、API の `user_list` を `dashboardUserList` に格納します。

## 認証と配布条件

[管理 API](../ha-root-api/README.md) と同一サイトの HTTPS 配下で配信し、管理 API の `FRONT_URL` をブラウザーが開く画面のオリジンに合わせます。ローカルでは画面と API の両方を `localhost` で開きます。静的配信では保護画面の直リンクも SPA を返す設定にします。

[共通クライアント](plugins/01.compat.client.js) が Cookie 付きで通信し、更新時に CSRF ヘッダーを設定します。画面の再読み込み時はサーバーでセッションを確認します。旧版の `vuex` 保存値は削除されるため、[切替時](../ha-docs/content/04_plans/1329/plan.md)には画面と API を同時に更新して再ログインしてください。ログイン後も画面に戻る場合は、同一サイト・HTTPS・CORS の設定と Cookie の送信可否を確認してください。Cookie やトークンの値は記録しないでください。

## 環境設定と同時切替

以下は架空の `environment_domain=dev.example.com` を使った例です。ブラウザーが画面の配信元と API の両方に直接接続します。

| 設定・経路 | local | dev |
| --- | --- | --- |
| 画面の Origin と管理 API の `FRONT_URL` | `http://localhost:8083` | `https://root.dev.example.com`（末尾に / なし） |
| 画面の `API_BASE_URL` | [env.local.js](env.local.js) の `http://localhost:8082/api/root/` | `https://root-api.dev.example.com/api/root/`（末尾に / あり） |
| API の受信 | HTTP 8082 | ALB 443 → HTTP 8082。Batch の内部監視は HTTP 80 |
| `ROOTSESSION` | HttpOnly、SameSite=Lax、Path=/api/root、Domain なし | 左記に Secure を追加 |

1. [共有 ALB の手順](../ha-infra/terraform/README.md#共有-alb-の切り替え)で配布保留の解消を確認してから、管理操作と配布を一時停止します。新旧の画面資材、API イメージ、タスク定義、ドメイン設定を対で記録します。セッションはタスク内にあるため、管理 API を 1 タスクで運用し、切替後の再ログインを案内します。
2. Terraform で `root_front_url` 入力を空にし、`environment_domain` から導出した同名の出力を ECS の `FRONT_URL` と照合します。管理者ブラウザーの出口 IPv4 CIDR を `alb_ingress_cidrs` の範囲内で `root_api_allowed_cidrs` に指定します。空なら管理 API は非公開です。CloudFront の送信元 IP は使用しません。
3. ECS のタスク定義を対応イメージと一緒に切り替えます。`APP_ALB_HOST` は `public_fqdns.root_api` の値（例 `root-api.dev.example.com`）、`APP_ALB_SUBNETS` は ALB 送信元のサブネット CIDR、`APP_ALB_PORT` は 8082、`SERVER_PORT` は 80 です。ALB の監視が 120 秒の猶予内に 200 となり、Batch からも liveness が 200、公開 URL の `/actuator/health/liveness` が 404 になることを確認します。
4. [画面 CD の設定と配布手順](../ha-infra/cd/README.md)に従い、生成・配布両方の CodeBuild に `API_BASE_URL=https://<public_fqdns.root_api>/api/root/` と `ROOT_FRONT_URL=<root_front_url>` を設定します。Alias 公開時は `public_endpoints.root_api` と照合します。再生成した画面を専用 S3 へ配布し、CloudFront の無効化完了を待ちます。同じ保守時間内に API と画面の DNS、生成物、CORS を揃え、下記を確認してから再開します。
5. 失敗時は配布を止め、旧 HTTPS 経路と対応する画面・API・設定を一式で戻します。安全な旧経路がなければ公開を止め、ECS の直接公開や S3 Website を復活させません。

### ブラウザー確認

許可元の新しいブラウザープロファイルと架空の検証用管理者を使います。開発者ツールで確認するのはステータス、ヘッダー名、Cookie 属性だけです。Cookie 値、トークン、パスワード、HAR は保存しません。

| 操作 | 期待結果 |
| --- | --- |
| 保護画面を開き、ログインして再読込 | `GET session` → `POST login` → `GET session` が 200。セッション ID と CSRF が更新され、再読込後も本人の画面を表示。Cookie は API ホスト限定。dev は Mixed Content なし、API の HSTS は `max-age=86400` のみ |
| 編集権限でテスト用データを更新 | 初回 OPTIONS が 200。許可 Origin だけに資格情報を許可。Cookie と `X-CSRF-TOKEN` 付き PUT が成功。ヘッダーを除いた検証用更新は 403、変更・自動再送なし |
| 同じ許可元から別 Origin で資格情報付きのセッション確認と preflight を行う | 403 で許可 Origin ヘッダーなし。ブラウザーは応答を読めない。許可 CIDR 外からの管理 API 要求は ALB で遮断 |
| 30 分無操作後に照会し、再ログインしてログアウト | 保護 API は 401。再ログイン後の `POST logout` は 204、Cookie が消え、戻る・再読込でも保護画面に入れない |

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

## 運用概要

ログイン後の [運用概要](../ha-docs/content/03_design/07_rootfront/設計書_7.3.管理画面のTop.md) では、照会権限（01）のある管理者が主要5指標、月別に選べる日別推移、最新の問い合わせ・バッチ実行・API エラーを確認できます。各カードから通常の一覧へ移動できます。月の選択はグラフごとに独立し、「更新」で選択月を維持したまま最新情報を取得します。

取得処理は [useOperations](composables/useOperations.js)、サイドバーと共有する未対応件数は [useInquiryNotice](composables/useInquiryNotice.js) が管理します。未対応件数は問い合わせの状態更新後にも再取得します。操作時に取得し、定期通信は行いません。

## 単体テスト

`ha-root-front` で `npm ci` を実行してから利用する。初回と Playwright 更新後は同じディレクトリで `npm exec -- playwright install chromium` を実行する。[Windows・WSL2 の導入手順](../ha-docs/content/04_plans/1439/migration.md)

| コマンド | 実行内容 |
| --- | --- |
| `npm run test:e2e` | Playwright とテスト用の API 応答で画面を検証 |
| [管理 API との HTTP 結合確認](../ha-root-api/README.md#運用概要の結合テスト) | `RootSessionPlaywrightIT` が 8083 と API の空きポートを使い、専用 MySQL 上の運用概要、認証・再読込・更新・ログアウトを検証 |
| `npm test` | 全単体テストを1回実行 |
| `npm run test:watch` | ファイル変更時に単体テストを再実行 |
| `npm run test:coverage` | 全単体テストを1回実行し、カバレッジを計測 |

通常の単体テストは `tests/unit`、Nuxtの自動インポートやプラグインが必要なテストは `tests/nuxt` に置く。個別に実行する場合は `npm test -- --project unit` または `npm test -- --project nuxt` を使う。

カバレッジはコンソール、`coverage/index.html`、`coverage/cobertura-coverage.xml` に出力する。CIではテスト結果も `reports/junit.xml` に出力する。
