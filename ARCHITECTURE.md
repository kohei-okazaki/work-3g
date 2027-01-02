# work-3g アーキテクチャ

work-3g は、健康情報の登録・参照、健康指標の計算、一般利用者と管理者の画面、健康情報の蓄積・分析を提供する。アプリケーションの入口、依存方向、データの保存先を特定し、機能別の仕様や設定にたどり着くための文書である。[要件定義](ha-docs/content/01_requirements/README.md) · [機能一覧](ha-docs/content/03_design/機能一覧.md)

| 記述の区分 | 根拠 |
| --- | --- |
| 実装済み | ソース上で入口と処理の接続を確認できる。 |
| 構成定義 | Compose、Terraform、CloudFormation、ビルド仕様などに定義がある。AWS への適用、稼働状態、コンソール設定は環境ごとに確認する。 |
| 計画・検討 | 管理者登録の公開範囲や性能・可用性の目標は要件書の未確定事項を参照する。[非機能要件](ha-docs/content/01_requirements/00_system/非機能要件.md) · [作業計画](ha-docs/content/04_plans/) |

## システム全体

図の矢印は、主要な呼び出しとデータの流れを示す。Web アプリ・バッチの処理は実装を、クラウド上の連携は構成定義を根拠とする。

```mermaid
flowchart LR
    User[一般利用者のブラウザー] --> Dashboard[ha-dashboard]
    Client[外部 API クライアント] --> API[ha-api]
    Admin[管理者のブラウザー] --> Front[ha-root-front]
    Front --> Root[ha-root-api]
    Dashboard -->|健康情報の登録| API
    Batch[ha-batch] -->|ファイル取込・稼働確認| API
    Batch -->|稼働確認| Root
    API --> Calc[ha-calc-api]
    Root --> Calc
    Dashboard --> Calc
    Dashboard -->|本人の確認付き手動分析| Analysis[ha-business AI健康分析]
    Batch -->|週月共通 Job| Analysis
    Analysis -->|同意・集計・実行履歴・利用枠| MySQL
    Analysis -->|送信許可を確定後、取引外| ClientAI[ha-common BedrockClient]
    ClientAI -->|local 初期値| Stub[スタブ]
    ClientAI -->|有効化した国内経路のみ| Bedrock[Amazon Bedrock Converse]
    Dashboard --> MySQL[(MySQL)]
    API --> MySQL
    Root --> MySQL
    Batch --> MySQL
    Batch -->|健康情報の連携| Track[ha_track]
    Track --> Dynamo[(DynamoDB)]
    Batch --> S3[(環境別 S3)]
    Source[食品成分表] -->|手動配置| S3
    S3 -->|local・dev の現行原本| Import
    LocalImport[local の nutrition_import.sh] -->|Compose| Import[Batch 栄養情報取込]
    FoodSchedule[dev の EventBridge Scheduler] -->|既定 01:00 JST・ECS| Import
    Import -->|検証後に食品マスタ4表を更新| MySQL
    FoodSchedule -->|既定 02:00 JST・ECS| Daily[日次分析の既存4ジョブ]
    FoodSchedule -->|個別設定・単発 ECS| Scheduled[死活確認・月次集計・健康情報連携・SQS 取込・パージ]
    Scheduled -->|排他と実行履歴| MySQL
    Daily -->|食品構成時の5本目| Export[Batch 日次栄養情報データ分析連携]
    Retry[対象日で手動再送] --> Export
    Export -->|圧縮 CSV 4表| S3
    S3 -->|同一時点の圧縮 CSV 4表| FoodReader[分析用の読取処理]
    FoodSchedule -->|配送異常| FoodAlarm[CloudWatch]
    Import -->|取込タスクの異常停止| FoodAlarm
    Daily -->|日次タスクの異常停止| FoodAlarm
    FoodAlarm --> FoodSNS[食品用 SNS]
    S3 -->|月次健康情報ファイル| EventBridge --> SF[Step Functions]
    SF --> Athena[Athena / Glue]
    SF --> SNS[SNS から Slack に通知]
```

## ディレクトリとモジュールの責務

| 配置 | 責務と主な入口 |
| --- | --- |
| [`ha-dashboard`](ha-dashboard/) | 一般利用者向け Spring MVC / Thymeleaf サイト。ログイン、健康情報の登録・参照、運動の記録・分析、計算画面、パスワード再設定など。 |
| [`ha-api`](ha-api/) | 外部および他のアプリから利用する健康情報・運動記録・食品・食事・栄養管理の REST API と死活確認。 |
| [`ha-root-api`](ha-root-api/) | 管理 API。管理ユーザー、一般利用者、健康情報、お知らせ、問い合わせ、運用履歴などを扱う。Docker・AWS でのサービス名は `ha-root-api`。 |
| [`ha-root-front`](ha-root-front/) | 管理者向け Nuxt SPA。管理 API をブラウザーから呼び出す。独立した npm パッケージで、Maven のリアクターには含まれない。 |
| [`ha-batch`](ha-batch/) | Spring Batch のジョブと共通基盤。健康情報のファイル取込・集計・連携、SQS ログ取込、日次分析用データ出力、週間・月間 AI健康分析、死活確認、データ削除。 |
| [`ha-calc-api`](ha-calc-api/) | 基礎健康指標、カロリー、肺活量を計算する Lambda と API Gateway、独立した CloudFormation と配布手順。 |
| [`ha_track`](ha_track/) | 健康情報連携 API と DynamoDB への蓄積。Docker・AWS でのサービス名は `ha-track`。 |
| [`ha-business`](ha-business/) | Java アプリが共有する業務処理、DB 操作用サービス、HTTP クライアント、AWS や Slack への連携、業務 DTO。 |
| [`ha-db`](ha-db/) | テーブル別 Entity、検索条件、取得専用 DTO、用途別の操作を持つ Mapper と同名 XML、DB 設定、キャッシュ、Flyway マイグレーション。 |
| [`ha-common`](ha-common/) | 例外、入力検証、変換、ファイル入出力、AWS クライアントなどの Java 共通処理。[Bedrock 通信](ha-docs/content/03_design/00_共通仕様/Bedrock通信.md)は Dashboard と Batch が取り込み、local はスタブ、dev は生成停止が既定。[単独の動作確認](ha-tools/bedrock/README.md)ができ、[生成と回答検証](ha-docs/content/03_design/00_共通仕様/AI健康分析の生成と回答検証.md)から許可済みの要求だけを受け取る。 |
| [`ha-pom`](ha-pom/pom.xml) | Java モジュールの Maven 親 POM 兼集約 POM。共通の依存宣言・バージョン、環境プロファイルと品質チェックを管理。 |
| [`ha-tools/docker`](ha-tools/docker/) とルートの `Dockerfile.*` | ローカル開発の Compose、起動スクリプト、コンテナのビルド定義。 |
| [`ha-infra`](ha-infra/) | AWS の Terraform 構成、CodeBuild 用 CI/CD 定義、開発環境のデプロイスクリプト。 |
| [`ha-docs`](ha-docs/) | 要件・設計・開発計画・DB 資料、Nuxt のドキュメントサイト。[画面キャプチャ](ha-docs/README.md#画面キャプチャの自動取得)は手動実行時だけ Dashboard・管理画面の Playwright 結合試験を起動する。通常の配信ビルドは掲載済みの原本だけを使う。 |
| [`ha-tools`](ha-tools/) | 品質検証、SQL 生成、API テストなどの開発補助ツール。[SQL 生成ツール](ha-tools/README.md#自動生成)は DB 定義書の XML を defusedxml で検査し、openpyxl で読み込む。 |

## 技術スタック

[開発環境の移行手順](ha-docs/content/04_plans/1439/migration.md) · [ビルドと検証](ha-docs/verification.md)

範囲指定の npm 依存はロックの解決値、Java の推移依存は親 POM の BOM と実効依存を示す。Java 4アプリは ha-api、ha-dashboard、ha-batch、ha-root-api を指す。検証機の確認値と AWS 上の稼働版は区別する。HA Docs の Wiki はこの表の技術名と採用バージョンを参照する。

| 分類 | 技術・ライブラリ | 採用バージョン | 使用モジュール | バージョン管理元 |
| --- | --- | --- | --- | --- |
| Java | Java | 25（検証 JDK 25.0.5.1+2） | 全 Java | [親 POM](ha-pom/pom.xml) の release・[CI](ha-infra/ci/buildspec-java-ci.yml) の corretto25 |
| ビルド | Maven | 3.10.3 | 全 Java | [配布版と SHA-512](ha-api/.mvn/wrapper/maven-wrapper.properties)・[開発環境](ha-pom/README.md#ビルド環境) |
| ビルド | Maven Wrapper | 3.4.0 | Java 4アプリ | 各アプリの [.mvn/wrapper](ha-api/.mvn/wrapper/)（only-script） |
| Java | Spring Boot | 4.2.1 | 全 Java | [親 POM](ha-pom/pom.xml) の BOM・各アプリの Plugin |
| Java | Spring Framework / MVC | 7.1.1 | Java 4アプリ | Spring Boot BOM |
| Java | Spring Security | 7.2.1 | Java 4アプリ | Spring Boot BOM |
| Java | Spring Security OAuth2 Resource Server / JOSE | 7.2.1 | Java 4アプリ（親から継承） | Spring Boot BOM |
| Java | Spring Batch | 6.1.1 | ha-batch | Spring Boot BOM |
| Java | Spring Data Commons | 4.2.1 | ha-dashboard、ha-root-api | Spring Data BOM（Boot 経由） |
| Java | Tomcat | 11.0.30 | Java 4アプリ | Spring Boot BOM |
| Java | AWS SDK for Java | 2.61.9 | ha-common、Java 4アプリ | [親 POM](ha-pom/pom.xml) の AWS BOM。Bedrock Runtime は [ha-common](ha-common/pom.xml) で宣言 |
| Java | Jackson | 3.1.9（annotations 2.21） | Java 4アプリ、API 契約テスト | Jackson BOM（Boot 経由） |
| Java | Apache POI | 6.0.1 | ha-common、ha-business、ha-batch、ha-dashboard | [親 POM](ha-pom/pom.xml) |
| Java | Apache Commons CSV | 1.14.1 | ha-common、ha-business、ha-batch、ha-dashboard | [親 POM](ha-pom/pom.xml) |
| Java | Apache Commons Lang | 3.21.0 | Java 4アプリ | Spring Boot BOM |
| Java | OkHttp | 5.5.1 | ha-business | [親 POM](ha-pom/pom.xml) |
| Java | Logback | 1.6.8 | Java 4アプリ | Spring Boot BOM |
| 表示 | jsoup | 1.24.1 | ha-dashboard | [親 POM](ha-pom/pom.xml)・[Dashboard](ha-dashboard/pom.xml) |
| 表示 | Thymeleaf | 3.1.7.RELEASE | ha-dashboard | Spring Boot BOM |
| 表示 | FreeMarker | 2.3.35 | ha-common | Spring Boot BOM |
| DB | MyBatis | 3.5.20 | ha-db、Java 4アプリ | [親 POM](ha-pom/pom.xml) の dependencyManagement |
| DB | MyBatis Spring | 4.1.0 | ha-db | [Starter 4.1.0](ha-pom/README.md) の依存 |
| DB | MySQL Connector/J | 26.10.0 | ha-db、Java 4アプリ | Spring Boot BOM |
| DB | HikariCP | 7.1.0 | Java 4アプリ | Spring Boot BOM |
| DB | Flyway | 12.11.0（実行時） / 13.15.0（Maven Plugin） | ha-db、Java 4アプリ | Spring Boot BOM・[DB POM](ha-db/pom.xml) |
| DB | MySQL | 9.7.4.1-work3g.1（local・テスト） | ha-tools、Java テスト | [独自ビルド](Dockerfile.mysql)・[Compose](ha-tools/docker/docker-compose.yml)・[Testcontainers](ha-db/coverage.md) |
| DB | gosu | 1.20（Go 1.27.5、x/sys 0.51.0） | 開発・試験 MySQL の権限切替 | [Dockerfile.mysql](Dockerfile.mysql) |
| DB | RDS for MySQL | 9.7.4（dev 指定） | ha-infra | [入力変数](ha-infra/terraform/01_applications/environments/dev/variables.tf) |
| Python | Python | 3.14.11（Track） / 3.15.3（計算・ツール） | ha_track、ha-calc-api、ha-tools | [Python CI](ha-infra/ci/buildspec-python-ci.yml)・[Track](Dockerfile.ha-track) |
| Python | AWS Lambda Runtime | python3.15 | ha-calc-api の3関数 | [FunctionRuntime](ha-calc-api/template.yaml)・[配布引数](ha-calc-api/buildspec.yml) |
| Python | Django | 5.2.20 LTS | ha_track | [実行用 requirements](ha_track/requirements.txt) |
| Python | Django REST Framework | 3.18.3 | ha_track | [実行用 requirements](ha_track/requirements.txt) |
| Python | boto3 | 1.45.10 | ha_track | [実行用 requirements](ha_track/requirements.txt) |
| Python | Gunicorn | 27.0.1 | ha_track | [実行用 requirements](ha_track/requirements.txt) |
| 画面 | Node.js | 26.15.1 | ha-dashboard、ha-root-front、ha-docs | [Dashboard](ha-dashboard/package.json)・[管理](ha-root-front/package.json)・[Docs](ha-docs/package.json) の engines |
| 画面 | npm | 12.2.3 | ha-dashboard、ha-root-front、ha-docs | 各 package.json の engines・packageManager |
| 画面 | Vite / Tailwind CSS | 8.4.6 / 4.3.5 | ha-dashboard | [Dashboard ロック](ha-dashboard/package-lock.json) |
| 画面 | Alpine.js CSP / Chart.js / Lucide | 3.17.6 / 4.6.4 / 1.97.0 | ha-dashboard | Dashboard ロック |
| 画面 | TypeScript | 6.0.3 | ha-dashboard、ha-root-front | [Dashboard](ha-dashboard/package-lock.json)・[管理](ha-root-front/package-lock.json) |
| 画面 | Nuxt | 4.7.1 | ha-root-front、ha-docs | [管理ロック](ha-root-front/package-lock.json)・[Docs ロック](ha-docs/package-lock.json) |
| 画面 | Vue | 3.5.48 | ha-root-front、ha-docs | 管理・Docs ロック |
| 画面 | Vuetify | 4.4.2 | ha-root-front、ha-docs | 管理・Docs ロック |
| 画面 | Material Design Icons | 7.4.47 | ha-root-front、ha-docs | 管理・Docs ロック |
| 画面 | Sass | 1.109.0 | ha-root-front、ha-docs | 管理・Docs ロック |
| 画面 | Axios | 1.23.0 | ha-root-front | 管理ロック |
| 画面 | cross-env | 10.1.0 | ha-root-front | 管理ロック |
| 画面 | vue-tsc | 3.4.5 | ha-root-front | 管理ロック |
| 文書 | Nuxt Content | 3.17.1 | ha-docs | Docs ロック |
| 文書 | vuetify-nuxt-module | 0.19.5 | ha-docs | Docs ロック |
| 文書 | Mermaid | 13.0.0 | ha-docs | Docs ロック |
| 文書 | PostCSS | 8.5.35 | ha-docs | Docs ロック |
| 検証 | JUnit | 6.1.3（Jupiter） | 全 Java | Spring Boot BOM |
| 検証 | Testcontainers | 2.0.5 | Java DB テスト | Spring Boot BOM |
| 検証 | networknt JSON Schema Validator | 3.0.9 | ha-api、ha-root-api | [親 POM](ha-pom/pom.xml) |
| 検証 | Surefire / ArchUnit | 3.7.0 / 1.5.1 | 全 Java | [親 POM](ha-pom/pom.xml) |
| 検証 | Checkstyle / SpotBugs Maven Plugin / JaCoCo | 14.6.0 / 4.10.5.0 / 0.8.16 | 全 Java | [親 POM](ha-pom/pom.xml) の ci-quality |
| 検証 | Ruff | 0.17.8 | ha_track、ha-calc-api | [Track 開発用](ha_track/requirements-dev.txt)・[計算開発用](ha-calc-api/requirements-dev.txt) |
| 検証 | Coverage.py | 7.18.1 | ha_track、ha-calc-api | 両 API の requirements-dev.txt |
| 検証 | pytest | 9.2.0 | ha-tools | [API 試験](ha-tools/ha-api-test/requirements.txt) |
| 検証 | ESLint / Playwright | 10.17.0 / 1.66.1 | ha-dashboard、ha-root-front | Dashboard・管理ロック |
| 検証 | Vitest / coverage-v8 | 5.1.2 / 5.1.2 | ha-root-front | 管理ロック |
| 検証 | pip-audit / Trivy | 2.10.1 / 0.77.0 | ha-tools、CI/CD | [Python 監査](ha-tools/scripts/verification/audit-python.sh)・[Trivy 導入](ha-tools/scripts/verification/install-trivy.sh) |
| 基盤 | Docker Engine / Compose | 29.10.2 / 5.8.1（検証時） | ha-tools | [開発機での確認値](ha-docs/content/04_plans/1439/infra.md#docker-と-cicd) |
| 基盤 | Java ビルド / 配布 | maven:3.10.3-eclipse-temurin-25-alpine / eclipse-temurin:25-jre-alpine-3.24 | Java 4アプリ | [API](Dockerfile.ha-api)・[管理 API](Dockerfile.ha-root-api)・[Batch](Dockerfile.ha-batch)・[Dashboard](Dockerfile.ha-dashboard) |
| 基盤 | Node ビルド / 管理実行 | node:26.15.1-alpine3.25 / alpine:3.25.1 | ha-dashboard、ha-root-front（実行は管理のみ） | [Dashboard](Dockerfile.ha-dashboard)・[管理](Dockerfile.ha-root-front) |
| 基盤 | Track 実行 | python:3.14.11-alpine3.25 | ha_track | [Dockerfile](Dockerfile.ha-track) |
| 基盤 | Terraform / AWS Provider | 1.17.3 / 6.75.0 | ha-infra | [アプリ基盤](ha-infra/terraform/01_applications/environments/dev/versions.tf)・[分析基盤](ha-infra/terraform/02_analytics/environments/dev/versions.tf) と各 modules/variables.tf |
| 基盤 | TFLint | 0.66.0（検証時） | ha-infra | [反映前のチェック](ha-infra/terraform/README.md#反映前のチェック) |
| 基盤 | AWS CLI | v2 | ha-infra | [管理画面の配布前検査](ha-infra/cd/buildspec-ha-root-front-deploy-dev.yml) |

- **Dashboard** は共通 Thymeleaf レイアウトから Tailwind CSS と TypeScript の `ui` 入口を読み込み、Chart.js を遅延読込する。アイコンは使用分を同梱する。入力補助は HTML 標準機能と TypeScript を使う。[ビルド手順](ha-dashboard/README.md) · [共通 UI](ha-dashboard/UI.md)
- **Compose** の Batch と Dashboard は Maven を含む開発用ステージを使う。配布用の Java 4本は JRE と実行 JAR で動作する。管理画面と HA Docs は静的 SPA。Track は DynamoDB を使い、Batch は S3 と連携する。
- **HA Docs** は[公開一覧](ha-docs/lib/content-inventory.mjs)にある原本を Nuxt Content と Node.js 組み込み SQLite で解析し、記事の入口、[階層メニュー](ha-docs/server/routes/docs-navigation.json.get.ts)、[圧縮した検索データ](ha-docs/server/routes/docs-search.bin.get.ts)、配信用ダンプを生成する。掲載する詳細設計書が参照する[画面イメージ](ha-docs/lib/design-images.mjs)だけを Nitro の公開資材として `/images/design/` から配信する。[旧設計書の URL](ha-docs/lib/design-redirects.mjs) は Markdown の該当記事または見出しへ転送する。検索時は索引と開発用リンク・DB・Wiki の案内を統合し、記事の表示時にブラウザ内の SQLite（WebAssembly）で本文と前後の記事を取得する。アクセス制御は配信先で全資材に適用する。[掲載範囲](ha-docs/README.md#掲載可否とカテゴリの管理) · [配信手順](ha-docs/README.md#静的配信)

## Maven モジュールの依存方向

次の表は各 POM のプロジェクト内ライブラリへの直接依存を示す。親・集約の関係は [`ha-pom`](ha-pom/pom.xml) から表の全モジュールに及ぶ。アプリ間の通信は次節に示す。

| 依存元 | 直接依存先 |
| --- | --- |
| [`ha-api`](ha-api/pom.xml)、[`ha-dashboard`](ha-dashboard/pom.xml)、[`ha-root-api`](ha-root-api/pom.xml)、[`ha-batch`](ha-batch/pom.xml) | `ha-business`、`ha-db`、`ha-common` |
| [`ha-business`](ha-business/pom.xml) | `ha-db`、`ha-common` |
| [`ha-db`](ha-db/pom.xml) | `ha-common` |
| [`ha-common`](ha-common/pom.xml) | なし |

自作の検査例外は [BaseException](ha-common/src/main/java/jp/co/ha/common/exception/BaseException.java)、非検査例外は [BaseRuntimeException](ha-common/src/main/java/jp/co/ha/common/exception/BaseRuntimeException.java) を直接または間接的に継承する。両方とも `BaseAppError` を実装し、エラーコードと詳細を共通の例外処理に渡す。各モジュールは `ha-common` の共有テスト [ExceptionArchitectureTest](ha-common/shared/src/test/java/jp/co/ha/architecture/ExceptionArchitectureTest.java) を実行し、本番クラスが [Java 規約](.agents/guidelines/java.md#例外クラスの設計)の継承条件を満たすことを検査する。

## レイヤーとパッケージ

| 領域 | コードを読む順序 |
| --- | --- |
| 利用者向け Web | `jp.co.ha.dashboard` の機能別 `controller`、`form`、`validate` → 同じ機能の `service` → `ha-business` の機能用 Service。HTML は `src/main/resources/templates`、画像は `src/main/resources/static/image` に置く。外部ライブラリは npm で管理し、Vite が `frontend/entries` からハッシュ付き JS・CSS と参照用の Thymeleaf フラグメントを生成する。Maven で JAR に収録し、Spring Boot が同一オリジンの `/static/assets/` と `/static/image/` から配信する。[Java](ha-dashboard/src/main/java/jp/co/ha/dashboard/) · [リソース](ha-dashboard/src/main/resources/) · [Vite 設定](ha-dashboard/vite.config.ts) |
| 一般 API の入力検証 | 一般 API の業務操作ごとに Controller と同名の API Service を1組置く。各 Controller は操作別の要求型と応答型を指定して [BaseAppApiController](ha-api/src/main/java/jp/co/ha/api/common/BaseAppApiController.java) を直接継承し、[BeanValidator](ha-common/src/main/java/jp/co/ha/common/validator/BeanValidator.java) で入力を検証する。各 API Service は同じ型引数で [BaseAppApiService](ha-api/src/main/java/jp/co/ha/api/common/BaseAppApiService.java) を実装し、`checkRequest` で利用権限を確認する。 |
| 一般 API の応答 | 各 Controller と例外ハンドラーは `ResponseEntity<応答型>` を返す。各操作の [Request](ha-business/src/main/java/jp/co/ha/business/api/healthinfoapp/request/) と [Response](ha-business/src/main/java/jp/co/ha/business/api/healthinfoapp/response/) は `ha-business` に置く。Spring MVC が [OpenAPI](ha-docs/content/03_design/02_api/openapi.yaml) に沿った JSON に変換する。 |
| 健康情報 API | [healthinfo.controller](ha-api/src/main/java/jp/co/ha/api/healthinfo/controller/) → 同じ機能の `service` → [業務の利用判定、登録、照会](ha-business/src/main/java/jp/co/ha/business/healthinfo/service/)。共通の通信契約とクライアントは [api.healthinfoapp](ha-business/src/main/java/jp/co/ha/business/api/healthinfoapp/) に置く。 |
| 食品検索と重量換算 | [画面](ha-dashboard/src/main/java/jp/co/ha/dashboard/food/)はログイン、[一般 API](ha-api/src/main/java/jp/co/ha/api/food/)は本人が栄養操作を許可した外部キーで認証する。`FoodDashboardService` と食品の操作別 API Service から [FoodReferenceService](ha-business/src/main/java/jp/co/ha/business/food/service/FoodReferenceService.java) を呼び、検索と換算は現在の4表から、履歴は保存した明細から取得する。[API 契約](ha-docs/content/03_design/02_api/openapi.yaml) ・ [権限追加](ha-db/src/main/resources/db/migration/V1.0.12__nutrition_api_key.sql) |
| 食事の記録と再利用 | [画面](ha-dashboard/src/main/java/jp/co/ha/dashboard/food/service/MealDashboardService.java) はログイン本人の下書きを管理し、[一般 API](ha-api/src/main/java/jp/co/ha/api/food/service/) は栄養操作を許可した本人の入力を検証する。[MealService](ha-business/src/main/java/jp/co/ha/business/food/service/MealService.java) が所有者・更新世代・選択時の食品内容を照合し、食事・明細・成分を一括保存する。[V1.0.13 の4表](ha-db/src/main/resources/db/migration/V1.0.13__meal.sql) に保存した成分と出典で履歴を表示し、再利用・よく利用する食品の選択には現在のマスタを使う。 |
| 栄養集計と目標管理 | [栄養管理と目標設定の画面](ha-dashboard/src/main/java/jp/co/ha/dashboard/food/service/NutritionDashboardService.java) は認証本人の集計・目標を扱い、[一般 API](ha-api/src/main/java/jp/co/ha/api/food/controller/) は栄養操作を許可した本人に限定する。[NutritionService](ha-business/src/main/java/jp/co/ha/business/food/service/NutritionService.java) が食事明細の保存値と [適用開始日別の目標](ha-db/src/main/resources/db/migration/V1.0.14__nutrition_goal.sql) を同一トランザクションで取得し、日・週・月の集計と日別推移を返す。画面と API は処理を共有し、公開中の食品マスタに依存しない。 |
| 運動記録 | [画面](ha-dashboard/src/main/java/jp/co/ha/dashboard/workout/) と [一般 API](ha-api/src/main/java/jp/co/ha/api/workout/) はそれぞれログインと運動操作を許可した外部キーで認証し、`WorkoutDashboardService` と運動の操作別 API Service を経由して [ha-business の WorkoutService](ha-business/src/main/java/jp/co/ha/business/workout/service/WorkoutService.java) を呼ぶ。検証、所有者の確認、トランザクション、分析は共通業務が担う。[運動記録と分析機能](ha-docs/content/03_design/01_dashboard/設計書_1.10.運動記録と分析機能.md) ・ [運動記録API一覧](ha-docs/content/03_design/機能一覧.md#02_api) |
| 管理 API | `jp.co.ha.root` の `contents` 配下の機能別 Controller → 同一機能の `service` → `ha-business` の機能用 Service。`config` に認証・CORS を置く。[管理 API](ha-root-api/src/main/java/jp/co/ha/root/) |
| バッチ | `jp.co.ha.batch` の機能別ジョブ設定 → Reader / Processor / Writer、Tasklet または専用 Step。`base` は起動・ジョブ共通処理を扱う。[バッチ](ha-batch/src/main/java/jp/co/ha/batch/) |
| Java 共通層 | `jp.co.ha.business` の機能別 `service` が業務判断と更新順序を管理する。共有する DB 操作は [db.crud](ha-business/src/main/java/jp/co/ha/business/db/crud/)、外部通信は `api` に置く。`jp.co.ha.db` に `entity`、検索条件の `condition`、取得専用の `dto`、`mapper`、`jp.co.ha.common` に共通の `util`、`io`、`exception` などを置く。[業務](ha-business/src/main/java/jp/co/ha/business/) · [DB](ha-db/src/main/java/jp/co/ha/db/) · [共通](ha-common/src/main/java/jp/co/ha/common/) |
| 管理者 UI | `pages` に画面、`components` と `layouts` に共通 UI、[`composables`](ha-root-front/composables/) に管理一覧のページ取得と登録・更新・削除の共通処理、`middleware` と `plugins` に遷移制御、状態管理、HTTP クライアントなどを置く。[UI ソース](ha-root-front/) · [Nuxt 設定](ha-root-front/nuxt.config.js) |
| Track | 健康情報連携は Django の [URL 定義](ha_track/ha_track/urls.py) → [api.views](ha_track/api/views.py)（DRF）→ `api.serializers` と `api.util`（boto3 で DynamoDB に書き込み）。[疎通確認](ha_track/ha_track/middleware.py) は Host 検証前に `/healthz` だけを処理し、GET に固定テキストを返す。 |
| 計算 API | API Gateway の HTTP API → Lambda プロキシ統合 → `lambda/` の計算ハンドラー。リクエスト内の入力で計算を完結する。[テンプレート](ha-calc-api/template.yaml) · [ハンドラー](ha-calc-api/lambda/) |

業務を扱う `XXXController` は、同じアプリ・機能の `XXXService` を呼ぶ。画面・API ごとの入出力は 同じ機能の `@Service` 付き具象クラス が担当し、業務判断は `ha-business` の機能用 Service に委ねる。管理 API は `contents` の下に置く。例えば `healthinfo` の画面・API 入出力は各アプリが担当し、所有者確認や計算を `ha-business/healthinfo` に集める。共有しない検索は機能用 Service から Mapper を呼べる。[DI とトランザクション境界](ha-docs/content/03_design/00_共通仕様/Springの依存性注入.md) と [ArchUnit の検査範囲](ha-docs/verification.md) を参照する。

一般利用者（`DashboardUserInfo`）は管理サイトでの一覧・編集・登録数集計も含めて `DashboardUser` と呼ぶ。管理者本人のログイン情報（`RootLoginInfo`）には `RootLogin` を使う。[命名規約](.agents/guidelines/glossary.md) に従い、外部の JSON キーや URL と内部名を区別する。

## 通信と主要データフロー

| 起点と経路 | 通信と保存先 |
| --- | --- |
| 健康情報登録 | 外部クライアント、Dashboard の登録処理、Batch のファイル取込が `ha-api` に HTTP/JSON で送る。`ha-api` は計算 API で基礎指標を算出し、MySQL に登録する。Dashboard の照会画面は `HealthInfoReferenceService` から業務層の `HealthHistoryService` を呼び出す。TOP の期間分析は `LoginService` から業務層の `LoginOverviewService` を経由し、`HealthInfoMapper` が本人の日次値を抽出する。[体組成](ha-docs/content/03_design/00_共通仕様/体組成管理.md) の検証と算出は業務層の `BodyComposition` が担う。目標の新規設定・変更時は `DashboardUserService` が項目ごとに最新記録から基準値を取得し、`USER_HEALTH_GOAL` に保存する。[健康情報 API](ha-docs/content/03_design/02_api/openapi.yaml) · [登録処理](ha-business/src/main/java/jp/co/ha/business/healthinfo/service/HealthRegistrationService.java) |
| 管理操作 | 静的 SPA を読み込んだブラウザーが Axios で `ha-root-api` の REST API を呼び出す。管理 API は MySQL を利用し、健康情報編集時には基礎指標の計算 API を呼ぶ。[管理 API](ha-docs/content/03_design/05_rootapi/openapi.yaml) · [管理 API ソース](ha-root-api/src/main/java/jp/co/ha/root/contents/) |
| 計算画面 | Dashboard からカロリー・肺活量の計算 API を呼ぶ。Java 側の計算 API クライアントは共通層の `api.node` にある。[計算 API](ha-docs/content/03_design/04_calcapi/openapi.yaml) · [Java クライアント](ha-business/src/main/java/jp/co/ha/business/api/node/) |
| 健康情報蓄積 | Batch が対象日の健康情報を MySQL から取得し、Track に HTTP/JSON で送信する。Track が検証し、DynamoDB に書き込む。[バッチ](ha-batch/src/main/java/jp/co/ha/batch/healthInfoMigrate/) · [Track API](ha-docs/content/03_design/06_trackapi/openapi.yaml) |
| 運用監視 | Java の連携処理が API 通信ログを SQS に送信し、Batch が取り込んで MySQL の `API_LOG` に保存する。Batch は `ha-api` と `ha-root-api` の Actuator を HTTP で確認する。[ログ処理](ha-business/src/main/java/jp/co/ha/business/component/ApiLogComponent.java) · [取込ジョブ](ha-batch/src/main/java/jp/co/ha/batch/sqsImport/) · [死活確認ジョブ](ha-batch/src/main/java/jp/co/ha/batch/healthcheck/) |
| AI健康分析の永続化 | [V1.0.18](ha-db/src/main/resources/db/migration/V1.0.18__ai_health_analysis.sql) で同意・分析・試行と各利用枠を管理する。[AiHealthLedgerService](ha-business/src/main/java/jp/co/ha/business/db/crud/AiHealthLedgerService.java) は呼出元の取引に参加し、全体と本人の予約・精算をまとめる。[DB の契約](ha-docs/content/03_design/00_共通仕様/AI健康分析の永続化.md)を実装済み。Dashboard の手動実行と履歴、定期分析、退会処理・パージから使用する。 |
| AI健康分析の同意と利用制限 | [共通業務](ha-business/src/main/java/jp/co/ha/business/aihealth/service/)が文面・世代、JST の日次回数と月間予算を照合し、送信前に再確認する。[料金管理](ha-docs/content/03_design/00_共通仕様/AI健康分析の同意と利用制限.md)は予約時の単価で精算し、課金不明なら予約を保持する。 |
| AI健康分析の集計 | [AiHealthAggregationService](ha-business/src/main/java/jp/co/ha/business/aihealth/service/AiHealthAggregationService.java) が本人の健康情報・目標・運動・食事の保存値を7日または30日とその前期間で比較する。[送信用の統計](ha-docs/content/03_design/00_共通仕様/AI健康分析の集計.md)と内部の入力識別値を分離する。共通実行と保存済み結果の再照合で使用する。 |
| AI健康分析の実行と履歴 | [共通実行](ha-business/src/main/java/jp/co/ha/business/aihealth/service/AiHealthAnalysisService.java)は手動と定期で受付・予約を共有する。外部通信はトランザクション外で行い、精算と結果を同時に確定する。元記録の更新・退会とデータパージは[失効と復旧の手順](ha-docs/content/03_design/00_共通仕様/AI健康分析の実行と履歴.md)に従う。 |
| AI健康分析の画面 | [Dashboard](ha-dashboard/src/main/java/jp/co/ha/dashboard/aihealth/) は本人からの確認済み POST で共通実行を呼ぶ。[分析画面](ha-docs/content/03_design/01_dashboard/設計書_1.14.1.AI健康分析画面.md)・TOP・履歴の GET は保存結果と集計を照合する。定期設定は同意と分けて保存する。 |
| AI健康分析の定期実行 | [週月共通の Job](ha-batch/src/main/java/jp/co/ha/batch/aihealth/) は [AiHealthScheduleService](ha-business/src/main/java/jp/co/ha/business/aihealth/service/AiHealthScheduleService.java) で区分・基準日別の実行権と候補を取得する。専用 Step から1人ずつ共通実行を呼び、外部通信中は DB 接続を保持しない。[起動と復旧](ha-docs/content/03_design/03_batch/設計書_3.14.週間・月間AI健康分析バッチ.md)を参照。 |
| AI健康分析の生成 | [AiHealthGenerationService](ha-business/src/main/java/jp/co/ha/business/aihealth/service/AiHealthGenerationService.java) は送信する事実と[版付き指示](ha-business/src/main/resources/aihealth/advice.json)で入力上限を確認する。許可のコミット後、DB 取引の外で一度だけ通信し、検証済みの回答と使用量を分けて返す。 |
| 集計・分析 | Batch は月次集計と日次の分析用データを S3 に出力し、Slack にファイルを送信する。分析基盤では、対象の月次健康情報ファイルを契機に EventBridge が Step Functions を起動する。Athena が Glue カタログを使って集計し、結果の概要を SNS と Amazon Q Developer in chat applications 経由で Slack に通知する構成。[Batch ソース](ha-batch/src/main/java/jp/co/ha/batch/) · [分析モジュール](ha-infra/terraform/02_analytics/modules/) |
| 業務ファイル | 健康情報の一括登録ファイル、問い合わせ・管理メモの本文などは S3 に保存し、業務レコードは MySQL で管理する。[Dashboard の健康情報処理](ha-dashboard/src/main/java/jp/co/ha/dashboard/healthinfo/) · [問い合わせ処理](ha-business/src/main/java/jp/co/ha/business/inquiry/service/InquiryManagementService.java) · [管理メモ](ha-root-api/src/main/java/jp/co/ha/root/contents/note/) |
| メール | Dashboard の健康情報登録・パスワード再設定・問い合わせ通知、Batch の死活確認通知などに SES を使う。新規登録の確認コードは申請先だけに送る。パスワード再設定ではメール送信要求を MySQL に保持し、Dashboard のスケジューラーが配信する。[回復処理](ha-business/src/main/java/jp/co/ha/business/recovery/) · [Dashboard の利用者サービス](ha-dashboard/src/main/java/jp/co/ha/dashboard/user/service/) |

Java のアプリ間 HTTP 呼び出しには共通層の Spring `RestClient` を使う。ローカルでは Compose のサービス名、AWS の内部通信では Cloud Map 名を環境設定から解決する。[共通 API クライアント](ha-business/src/main/java/jp/co/ha/business/api/) · [Compose](ha-tools/docker/docker-compose.yml) · [ECS 環境設定](ha-infra/terraform/01_applications/modules/locals.tf)

## データベースとマイグレーション

AI健康分析の再照合は [履歴一覧](ha-docs/content/03_design/01_dashboard/設計書_1.14.2.AI分析履歴一覧画面.md)の取得時にも行う。照合情報は DB と業務層の間だけで扱い、同じ本人・同じページ内で期間ごとに集計を共有する。保存結果の参照には Bedrock の認証も通信も必要ない。

[Flyway の DDL](ha-db/src/main/resources/db/migration/) を DB 構造の正とする。業務 SQL は [テーブル別 Mapper と XML](ha-db/README.md#mybatis) で管理する。型と Mapper の選択は [DB 規約](.agents/guidelines/database.md)、有効データの範囲と並び順は [共通データ検索仕様](ha-docs/content/03_design/00_共通仕様/共通データ検索仕様.md)、検証方法は [ha-db のテスト手順](ha-db/coverage.md) を参照する。

- **MySQL** は Java の四つのアプリが共有する。健康情報、利用者・管理者、マスタ、問い合わせ、API ログ、Spring Batch メタデータを保持する。業務 SQL は MyBatis、バッチのジョブ管理は Spring Batch JDBC を使用する。[DB モジュール](ha-db/) · [バッチ設定](ha-batch/src/main/resources/application.yml)
- **食品成分表** は [V1.0.17](ha-db/src/main/resources/db/migration/V1.0.17__meal_snapshot.sql) から現行4表、取込履歴、食事のスナップショットを分離する。[栄養情報取込バッチ](ha-docs/content/03_design/03_batch/設計書_3.12.栄養情報取込バッチ.md) は local では [nutrition_import.sh](ha-batch/docker/nutrition_import.sh)、dev では EventBridge Scheduler から ECS で直接起動する。[V1.0.19](ha-db/src/main/resources/db/migration/V1.0.19__food_import_fixed_key.sql) で履歴の配置日を廃止する。`nutritionImportBatchJob` は毎回 UUID を発行し、S3 の固定キー `foods/import/{承認済みファイル名}` を確認する。未配置は異常終了し、dev では ECS の監視から Slack に通知する。承認原本の検証後、[FoodImportService](ha-business/src/main/java/jp/co/ha/business/food/service/FoodImportService.java) が実行中の一意制約で多重取込を防ぎ、単一トランザクションで全件を洗い替える。検索・新規食事・日次出力は各処理内で一貫したスナップショットを参照する。日次分析の5本目は [daily_analysis_nutrition.sh](ha-batch/docker/daily_analysis_nutrition.sh) または ECS の親ジョブから [dailyNutritionJob](ha-batch/src/main/java/jp/co/ha/batch/analysis/DailyNutritionConfig.java) を起動する。分析側は日付で圧縮 CSV 4種を特定し、件数・主キー・参照を検証する。[運用と移行](ha-docs/food-import.md)を参照。
- **MyBatis** は [親 POM](ha-pom/pom.xml) で全 Java モジュールに Starter を共通宣言し、MyBatis-Spring の版は Starter に従う。本体は親の `dependencyManagement` で明示的に指定する。[DbConfig](ha-db/src/main/java/jp/co/ha/db/config/DbConfig.java) の `@MapperScan` で Mapper を登録し、同じクラスパス位置の同名 XML を読み込む。共通の設定変更が必要な場合は [common.yml](ha-common/src/main/resources/common.yml) に集約する。
- **DashboardのテストDB** は[共通テスト設定](ha-dashboard/src/test/java/jp/co/ha/dashboard/DashboardMySqlTest.java)からTestcontainersで開発用Composeと同じバージョンのMySQLを起動し、`ha-db` のマイグレーションを適用する。開発DBのデータは共有しない。
- **Dashboard のブラウザー回帰テスト** は [DashboardPlaywrightIT](ha-dashboard/src/test/java/jp/co/ha/dashboard/DashboardPlaywrightIT.java) が専用 DB と組み込みサーバーを起動し、[Playwright](ha-dashboard/playwright.config.ts) から通常のフォーム認証で操作する。登録 API の通信はテスト内で ha-business の利用判定・登録処理につなぎ、計算 API と外部ストレージ・通知はテスト用に置き換える。Dashboard の Java CI では標準検証の後に実行する。[手順](ha-dashboard/README.md#ブラウザー回帰テスト)
- **スキーマ反映**は `ha-db` の Flyway SQL で行う。起動時の Flyway はローカル Compose では四つの Java サービスに、dev の ECS 定義では Dashboard に設定される。DB 資料側には定義書と生成された DDL/DML を置く。[マイグレーション](ha-db/src/main/resources/db/migration/) · [Compose](ha-tools/docker/docker-compose.yml) · [ECS 環境設定](ha-infra/terraform/01_applications/modules/locals.tf) · [DB 資料](ha-docs/db/)
- **DynamoDB** は Track の蓄積先で、利用者 ID と作成時刻（エポック秒）の複合キーを使う。Django の設定には SQLite の既定接続もある。健康情報の書き込み先は boto3 クライアントで指定される。[DynamoDB 定義](ha-infra/terraform/01_applications/modules/dynamodb.tf) · [書き込み処理](ha_track/api/util/dynamo_util.py)
- **Java アプリの共通設定**は `ha-common` の `common.yml` とプロファイル別 YAML に置く。DB パスワードはローカル Compose がルートの `.env` から、dev の ECS が Parameter Store の SecureString から `SPRING_DATASOURCE_PASSWORD` として注入する。[Spring の外部設定](ha-docs/content/03_design/00_共通仕様/Springの依存性注入.md#外部設定)
- **暗号設定**は Java アプリが Parameter Store から読み込む。Parameter Store のパスは `local`・`dev` の実行環境に応じて切り替わる。[Spring の外部設定](ha-docs/content/03_design/00_共通仕様/Springの依存性注入.md#外部設定)

## AWS、ローカル開発、デプロイ

| 配置・環境 | 構成定義 |
| --- | --- |
| AWS アプリ基盤 `01_applications` | `dev` は利用日に作成し、使い捨ての場合は終了時に削除する。管理中の公開証明書と検証 CNAME を保持する場合は全体を削除しない。VPC のパブリックサブネットに Dashboard、API、管理 API、Track の Fargate サービスを定義する。Batch は手動または [EventBridge Scheduler](ha-infra/terraform/README.md#dev-バッチの定期実行) から単発起動する。配送には再試行と DLQ を設け、異常停止と時間超過は CloudWatch で監視する。API・管理 API・Track の内部名前解決は Cloud Map。RDS MySQL は DB 用プライベートサブネットに置く。踏み台 EC2 は DB 初期設定・接続時だけ作成する。ECR、S3、SQS、DynamoDB、CloudWatch Logs、IAM も定義する。共用 S3 の中身は使い捨ての dev で明示的に許可した場合に限り自動削除する。[アプリ基盤](ha-infra/terraform/01_applications/) |
| AI 健康分析（dev） | [Terraform の設定](ha-infra/terraform/README.md#dev-の-ai-健康分析)で新規生成・週次・月次を個別に制御する。初期値はすべて停止。実通信時のみ Dashboard・通常 Batch のタスクロールに選択した国内経路と既定プロジェクトへの推論を許可する。CloudWatch と AWS Budgets で[異常と費用を監視](ha-infra/terraform/REFERENCE.md#ai-健康分析の監視と復旧)する。 |
| AWS 分析基盤 `02_analytics` | 月次分析を確認する日に別の `dev` ルートで作成し、アプリ基盤より先に削除する。共用 S3 と KMS キーは今回作成したアプリ基盤の出力から取得する。EventBridge、Step Functions、Athena、Glue Data Catalog、SNS、Slack 連携、配信失敗用 SQS キューを定義する。[分析基盤](ha-infra/terraform/02_analytics/) · [入力の引き渡し手順](ha-infra/terraform/README.md) |
| AWS の HTTPS 入口 | [共有 ALB](ha-infra/terraform/01_applications/modules/public_alb.tf) は既定で無効。有効時は東京の [ACM 証明書](ha-infra/terraform/README.md#公開証明書の準備)で TLS を終端し、Dashboard へ HTTP 80、許可元のある管理 API へ HTTP 8082、明示公開した一般 API へ HTTP 8081 で転送する。dev の Dashboard・一般 API・管理 API は [ALB 専用フィルター](ha-common/src/main/java/jp/co/ha/common/web/filter/AlbRequestFilter.java)で公開ホストと転送情報を検証する。一般 API の内部通信と[管理 API の内部監視](ha-root-api/src/main/java/jp/co/ha/root/config/RootAlbConfig.java)は HTTP 80 に分離する。タスクへの直接公開は常に無効。内部は Cloud Map を使い、[受信 SG](ha-infra/terraform/01_applications/modules/security_groups.tf)で Dashboard から一般 API、Batch から一般 API・管理 API・Track を許可する。[管理画面](ha-infra/terraform/01_applications/modules/root_front.tf)は ALB から独立し、CloudFront と OAC を経由して専用の非公開 S3 から配信する。[切替とアプリ側の前提](ha-infra/terraform/README.md#共有-alb-の切り替え) |
| AWS アプリ基盤からの送信 | ECS と踏み台は RDS・内部 API への通信を宛先グループとポートで制限する。S3・DynamoDB は AWS 管理プレフィックスリスト、その他の HTTPS は[環境別の送信先 CIDR](ha-infra/terraform/README.md#https送信先の設定)で制限する。 |
| ローカル | WSL2 と Docker Compose。Dashboard、API、管理 API、管理 UI、Track、Batch、MySQL が共通ネットワークを使う。起動スクリプトは Batch のイメージをビルドし、ジョブは必要に応じて実行する。[ローカル手順](ha-tools/docker/README.md) · [Compose](ha-tools/docker/docker-compose.yml) |
| CI | CodeBuild 用のビルド仕様で、Java の Maven テスト・静的解析、Track は Python 3.14.11、計算 API は 3.15.3 での Ruff・テスト、管理 UI の lint・型チェック・Vitest とカバレッジ、HA Docs の単体テスト・静的生成・配信物検査を扱う。Dashboard を含む Java 検証では npm 監査、型チェック、ESLint、Node テスト、Vite ビルドも実行する。[CI 定義](ha-infra/ci/) · [共通の品質検証手順](ha-docs/verification.md) |
| 脆弱性検査 | CodeBuild は管理 UI とドキュメントの npm 監査、Python 各モジュールの pip-audit、ECR への push 前の Trivy 検査を行う。[GitHub Actions](.github/workflows/security.yml) は IaC・開発 DB 変更時と週次・手動検査を担当し、[Dependabot](.github/dependabot.yml) は更新候補を管理する。[判定と運用](ha-docs/verification.md#脆弱性検査) |
| CD | CodeBuild が Java と Track のイメージにビルドごとの不変タグを付けて ECR へ配布する。常駐 4 サービスは CodePipeline の Commands がタスク定義を更新し、安定化後、希望数が正で ALB に登録されたサービスのターゲットを確認する。Terraform は配布済みのイメージを引き継ぎ、Batch のタグを個別に管理し、配布時に Scheduler の参照リビジョンを更新する。管理 UI は生成用 CodeBuild から配布専用 CodeBuild へ Nuxt の生成物を渡し、専用 S3 への配布成功後に CloudFront の無効化完了を待つ。既存配布先からの切替は[配布条件と手順](ha-infra/terraform/README.md#管理画面の-https-配信)を参照。計算 API は別の CodeBuild 定義で CloudFormation のパッケージ化・デプロイを行う。[CD 定義と外部設定](ha-infra/cd/README.md) · [計算 API の配布手順](ha-calc-api/README.md) · [CI/CD の外部設定](ha-docs/content/04_plans/ha-infra-migration/plan.md) |

## 認証・認可とデータ保護

Dashboard と管理 API は `ha-business` の [PasswordConfig](ha-business/src/main/java/jp/co/ha/business/config/PasswordConfig.java) を共有する。一般ユーザと管理者のパスワードは 共通ポリシーで検証し、Spring Security の `{pbkdf2-sha256}` 形式で保存する。既存の `{bcrypt}` は照合専用とし、旧 SHA-256 形式では認証しない。[保存と認証の基本設計](ha-docs/content/02_basic-design/パスワードの保存と認証.md)

| 境界 | 実装・構成 |
| --- | --- |
| Dashboard | Spring Security のフォームログインとセッションを使い、公開画面を含む全POSTでCSRFを検証する。ログインと登録コードの発行制限は全タスクの共有MySQLで集計し、[新規登録](ha-docs/content/03_design/01_dashboard/設計書_1.4.一般利用者登録・変更機能.md)にはメール本人確認を要求する。保護画面の操作対象は[認証Principal](ha-dashboard/src/main/java/jp/co/ha/dashboard/security/DashboardAuthInfo.java)から取得し、セッションの表示用ID・DBの認証世代との不一致や絶対期限超過時はログインへ戻す。[期限・同時ログインとECS運用](ha-docs/content/03_design/01_dashboard/設計書_1.0.ログイン機能.md)。ログアウトはPOSTのみ。パスワード再設定には専用チェーンを使う。通常画面の確認・確定時の多重送信制御はインターセプターで行う。[Dashboard 設定](ha-dashboard/src/main/java/jp/co/ha/dashboard/config/DashboardConfig.java) |
| 健康情報 API | `Api-Key` ヘッダーとパスの利用者 ID を受け取り、業務サービスが利用者の状態と HEALTH_API_KEY の所有者・認証世代・期限・ダイジェストを確認する。[外部キー](ha-docs/content/02_basic-design/02_api/健康情報API.md)は本人が発行し、Dashboard・Batch は登録専用の一時キーを明細ごとに発行する。[API 利用判定](ha-business/src/main/java/jp/co/ha/business/healthinfo/service/HealthApiAccessService.java) |
| 管理 API と UI | Spring Security のサーバーセッションを使う。管理画面は同一サイトの HTTPS 配下から HttpOnly Cookie と CSRF ヘッダーで通信し、認証情報を Web Storage に保存しない。API は認証から最大8時間、無操作30分で失効させ、現在の管理者情報・操作権限・所有者を確認する。セッションは API の単一プロセスで管理し、再起動時には再ログインが必要。[API セキュリティ設定](ha-root-api/src/main/java/jp/co/ha/root/config/WebSecurityConfig.java) · [管理機能の要件](ha-docs/content/01_requirements/05_root/要件定義書.md) |
| Track | Batch は抽出行の利用者 ID と明細を含む要求に HMAC-SHA256 で署名する。Track は許可ホスト、署名、時刻、Batch の登録権限を確認する。ECS では両タスクの実行ロールが環境別の専用鍵を Parameter Store から取得する。[署名](ha-business/src/main/java/jp/co/ha/business/api/track/HealthInfoMigrateApi.java) · [認証](ha_track/api/authentication.py) |
| 計算 API | CloudFormation は HTTP ルートを Lambda に統合する。入口にアプリ独自のリクエスト認証は定義されていない。[計算 API テンプレート](ha-calc-api/template.yaml) |
| AWS リソース | ECS タスクと Lambda には IAM ロールを設定する。ECS では Systems Manager Parameter Store の値を設定・シークレットとして利用する。RDS の非公開設定、S3 の公開ブロックなどはリソース定義で管理する。[ECS 定義](ha-infra/terraform/01_applications/modules/ecs.tf) · [IAM](ha-infra/terraform/01_applications/modules/iam.tf) · [RDS](ha-infra/terraform/01_applications/modules/rds.tf) · [S3](ha-infra/terraform/01_applications/modules/s3.tf) |

## ローカル開発時の検証記録

[Codex Hooks](ha-tools/scripts/codex/README.md) はターン開始時の差分、[検証入口](ha-tools/scripts/verification/) が記録した実行単位の結果、ツールの終了イベントを照合する。セッションごとの一時状態を Git 管理外の `target/codex-hooks-v1/` に置く。既存の品質判定と CI は Hook の記録に依存しない。

## アーキテクチャを変更するとき

- Maven の依存方向と業務処理の呼び出し順序を区別する。Controller、各 Service、Mapper の責務とトランザクション境界は [Spring 規約](.agents/guidelines/spring.md) に従う。
- API 契約を変更する際は該当の設計と OpenAPI を更新する。DB スキーマ変更は Flyway で管理する。AWS リソースの構成変更は原則 Terraform を用い、AWS への反映には明示的な許可を得る。[AGENTS.md](AGENTS.md) · [API・画面・バッチの機能一覧](ha-docs/content/03_design/機能一覧.md)
- 仕様や現行構成を確認する際は、次の入口から対象の文書とコードを確認する。モジュールの責務、依存関係、実行構成が変わる場合は、この文書を実装と併せて更新する。

| 調べたいこと | 参照先 |
| --- | --- |
| 要件、未確定事項、既存の仕様差異 | [要件定義](ha-docs/content/01_requirements/README.md) · [非機能要件](ha-docs/content/01_requirements/00_system/非機能要件.md) · [要件トレーサビリティ](ha-docs/content/01_requirements/要件トレーサビリティ.md) |
| 機能別設計と API 契約 | [詳細設計](ha-docs/content/03_design/) · [健康情報 API](ha-docs/content/03_design/02_api/openapi.yaml) · [計算 API](ha-docs/content/03_design/04_calcapi/openapi.yaml) · [管理 API](ha-docs/content/03_design/05_rootapi/openapi.yaml) · [Track API](ha-docs/content/03_design/06_trackapi/openapi.yaml) |
| Java の Bean 構成、DB 資料 | [Spring の依存性注入](ha-docs/content/03_design/00_共通仕様/Springの依存性注入.md) · [テーブル定義](ha-docs/db/DB.xlsx) · [マイグレーション](ha-db/src/main/resources/db/migration/) |
| 作業計画、開発手順、運用 | [作業計画](ha-docs/content/04_plans/) · [ローカル開発](ha-tools/docker/README.md) · [AWS と CI/CD](ha-infra/README.md) |

文書の構成は、概要からリポジトリ内の詳細資料へたどれるようにする考え方を参考にした。[OpenAI のハーネスエンジニアリング記事](https://openai.com/ja-JP/index/harness-engineering/)
