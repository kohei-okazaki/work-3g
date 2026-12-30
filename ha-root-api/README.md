# ha-root-api

[dev の停止と再開](../ha-infra/terraform/README.md#停止と再開)で ALB を外すと管理操作は停止します。Batch の内部監視は維持し、再開時は管理者ブラウザーの送信元制限、CORS、セッションと CSRF を再確認します。

## 概要
[管理画面](../ha-root-front/README.md) から利用する Spring Boot API。リポジトリルートで次を実行すると、依存モジュールとともにテストし、`ha-root-api/target/ha-root-api-1.0.0.jar` を生成します。

```bash
mvn -f ha-pom/pom.xml -pl :ha-root-api -am clean verify
```

[ローカル起動](../ha-tools/docker/README.md) ではポート 8082 を使用します。監視との互換性のため `spring.application.name` は `ha-root` を維持します。

## セッションと画面の接続設定

- [環境設定と同時切替](../ha-root-front/README.md#環境設定と同時切替)に従い、dev の `FRONT_URL` に管理画面の HTTPS オリジンだけを設定します。local は画面が `http://localhost:8083`、API が `http://localhost:8082` です。
- dev は [RootAlbConfig](src/main/java/jp/co/ha/root/config/RootAlbConfig.java) で ALB の 8082 と内部監視の 80 を分けます。両方で `GET /actuator/health/liveness` を認証なしで受け付けます。公開名の準備前は ECS が `APP_ALB_HOST` と `FRONT_URL` を明示的に空にして監視だけを有効にします。`FRONT_URL` の未指定、公開名設定時の空文字、HTTP や別環境の値では起動できません。
- まず `GET /api/root/session` を呼び、ブラウザーが保持する `ROOTSESSION` と組み合わせて `csrf_token` を更新要求の `X-CSRF-TOKEN` に指定します。ログイン後は再取得します。ログインと公開登録にも CSRF 検証を適用します。
- セッションは API の単一プロセスで管理します。無操作30分、ログインから8時間、再起動、ログアウトのいずれかで再ログインが必要です。権限とパスワード変更を毎回確認します。詳細は [認可表](../ha-docs/content/02_basic-design/05_root/管理API.md) と [OpenAPI](../ha-docs/content/03_design/05_rootapi/openapi.yaml) を参照してください。

## 実装とテストの入口

管理操作は [contents](src/main/java/jp/co/ha/root/contents/) の対象機能からたどる。`user` は管理者、`dashboarduser` は一般利用者の管理を担当する。認証は `contents.auth` と `config` を確認する。

たとえば [お知らせ](src/main/java/jp/co/ha/root/contents/news/) では一覧・登録・編集・削除の API ごとに Service があり、一覧と登録を `NewsPublicationService`、編集と削除を `NewsMaintenanceService` に依頼する。

配置と依存の検査は [RootArchitectureTest](src/test/java/jp/co/ha/root/RootArchitectureTest.java) で行う。[Java の検証手順](../ha-docs/verification.md) を参照する。

## 運用概要の結合テスト

[運用概要](../ha-docs/content/03_design/07_rootfront/設計書_7.3.管理画面のTop.md) は照会権限（01）を必要とします。管理 API の [OpenAPI](../ha-docs/content/03_design/05_rootapi/openapi.yaml) を直接使う契約テストと、実際に HTTP で接続するブラウザーテストを次のコマンドで実行できます。

```bash
npm --prefix ha-root-front ci
npm --prefix ha-root-front exec -- playwright install chromium
mvn -f ha-pom/pom.xml -pl :ha-root-api -am test -P local -Dgroups=integration -Dtest=TopOpenApiIntegrationTest,RootSessionPlaywrightIT -Dsurefire.failIfNoSpecifiedTests=false
```

ブラウザーテストには Docker、ルートで `docker build --pull -f Dockerfile.mysql -t mysql:9.7.4.1-work3g.1 .` を実行して作成したテスト用イメージ、Playwright の Chromium、画面用の空きポート 8083 が必要です。[RootSessionPlaywrightIT](src/test/java/jp/co/ha/root/config/RootSessionPlaywrightIT.java) はループバックの空きポートで API を起動し、子プロセスだけに接続先を渡します。運用概要と通知は Flyway 適用済みの専用 MySQL で照会します。管理者の検索、一般利用者の一覧・編集と外部通知にはテスト用の代替を使用します。管理者のパスワードは実行時に生成します。

## API一覧
- ヘルスチェックAPI：
    - 概要：管理者用APIサーバの起動状態を確認するAPI
    - URL：/actuator/health/liveness
    - Method：GET

- セッション確認 API
    - `GET /api/root/session` で認証状態・有効な権限・CSRF トークンを取得します。
- ログアウト API
    - `POST /api/root/logout` で現在のセッションと Cookie を無効化します。成功時は 204 を返します。

- ログインAPI：
    - 概要：管理サイトへのログインを行うAPI
    - URL：/api/root/login
    - Method：POST

- Top情報取得API：
    - 概要：管理サイトTop画面情報の取得を行うAPI
    - URL：/api/root/top
    - Method：GET

- Top情報(健康情報)取得API：
    - 概要：管理サイトTop画面情報の取得を行うAPI
    - URL：/api/root/top/healthinfo
    - Method：GET

- Top情報(一般利用者情報)取得API：
    - 概要：管理サイトTop画面情報の取得を行うAPI
    - URL：/api/root/top/dashboard_user
    - Method：GET

- 運用概要の追加 API
    - `GET /api/root/top/summary` で一般利用者総数と本日の健康情報登録数、API エラー数、バッチ異常終了数を取得します。
    - `GET /api/root/top/apidata?date=yyyyMM` で要求送信日別の通信件数を取得します。月の省略時は日本時間の当月です。
    - `GET /api/root/top/recent` で最新の問い合わせ、バッチ実行、API エラーを各5件まで取得します。本文・引数は含めません。

- 管理ユーザ取得API：
    - 概要：管理サイトユーザ情報の取得を行うAPI
    - URL：/api/root/user/{seq_login_id}
    - Method：GET

- 管理ユーザ作成API：
    - 概要：管理サイトユーザの作成を行うAPI
    - URL：/api/root/user
    - Method：POST

- 管理ユーザ編集API：
    - 概要：管理サイトユーザの編集を行うAPI
    - URL：/api/root/user/{seq_login_id}
    - Method：PUT

- 一般利用者情報一覧取得API：
    - 概要：健康管理アプリのユーザの一覧を取得するAPI
    - URL：/api/root/dashboard_user
    - Method：GET

- 一般利用者情報編集API：
    - 概要：指定した一般利用者のメールアドレスとパスワード有効期限を更新するAPI
    - URL：/api/root/dashboard_user/{seq_user_id}
    - Method：PUT

- API通信情報一覧API：
    - 概要：健康管理APIの実行履歴一覧を取得するAPI
    - URL：/api/root/apidata
    - Method：GET

- 健康情報一覧取得API：
    - 概要：健康管理アプリのユーザの健康情報一覧を取得するAPI
    - URL：/api/root/healthinfo
    - Method：GET

- 健康情報編集API：
    - 概要：健康管理アプリのユーザの健康情報を更新するAPI
    - URL：/api/root/healthinfo/{seq_health_info_id}
    - Method：PUT

- お知らせ情報一覧取得API：
    - 概要：健康管理アプリのお知らせ情報一覧を取得するAPI
    - URL：/api/root/news
    - Method：GET

- お知らせ情報登録API：
    - 概要：健康管理アプリのお知らせ情報を登録するAPI
    - URL：/api/root/news
    - Method：POST

- お知らせ情報編集API：
    - 概要：健康管理アプリのお知らせ情報を変更するAPI
    - URL：/api/root/news/{seq_news_info_id}
    - Method：PUT

- お知らせ情報削除API：
    - 概要：健康管理アプリのお知らせ情報を削除するAPI
    - URL：/api/root/news/{seq_news_info_id}
    - Method：DELETE

- メモ情報一覧取得API：
    - 概要：健康管理アプリのメモ情報一覧を取得するAPI
    - URL：/api/root/note
    - Method：GET

- メモ情報登録API：
    - 概要：健康管理アプリのメモ情報を登録するAPI
    - URL：/api/root/note
    - Method：POST

- メモ情報編集API：
    - 概要：健康管理アプリのメモ情報を変更するAPI
    - URL：/api/root/note/{seq_root_user_note_info_id}
    - Method：PUT

- メモ情報削除API：
    - 概要：健康管理アプリのメモ情報を削除するAPI
    - URL：/api/root/note/{seq_root_user_note_info_id}
    - Method：DELETE

- 権限マスタリスト取得API：
    - 概要：権限マスタの一覧を取得するAPI
    - URL：/api/root/roles
    - Method：GET

- 問い合わせ情報一覧取得API：
    - 概要：健康管理アプリのユーザの問い合わせ情報一覧を取得するAPI
    - URL：/api/root/inquiry
    - Method：GET

- 問い合わせ情報編集API：
    - 概要：健康管理アプリのユーザの問い合わせ情報を更新するAPI
    - URL：/api/root/inquiry/{seq_inquiry_mng_id}
    - Method：PUT

- 問い合わせ情報通知API：
    - 未削除の問い合わせを状態別に数えます。状態を省略すると全期間の未対応件数を返します。
    - URL：/api/root/inquiry/notice
    - Method：GET

## ログ
- 文字コード：UTF-8
- 配置先：
    - local環境：/var/app/log/
    - dev環境：/var/app/log/
    - ファイル名：root-api-${log_level}.log
