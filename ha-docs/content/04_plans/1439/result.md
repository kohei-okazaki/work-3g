# 全14モジュールのバージョン更新と総合検証

[親 Issue #1439](https://github.com/kohei-okazaki/work-3g/issues/1439) · [総合検証 #1446](https://github.com/kohei-okazaki/work-3g/issues/1446) · [調査と更新前の実測](plan.md) · [進捗](tasks.md) · [開発環境の移行手順](migration.md)

**2026-12-30 JST の判定は条件付き完了（未検証・残課題あり）。** 開発・試験 DB の公式イメージで検出した Critical 2件、High 42件を含む94件は、同梱物を修正したローカルイメージの再検査で0件になった。設計書の保存画像との比較、IaC の既存警告、実環境と端末の確認が残る。[既存の配布保留](../1293/security.md)は解除していない。

更新前は `2bbd505af`、Phase 7 の開始点は `04294535e`。#1440〜#1445 の完了記録と各差分を、親 POM・実効依存、requirements・新規 venv、npm の3ロック、Dockerfile、Compose、CI/CD、Terraform と突き合わせた。版は同日の [Phase 1 の情報源](plan.md) と各 Phase の追跡結果に基づく。全14モジュールの対応先は [調査範囲](plan.md#調査範囲と再現方法)、現在の宣言元は [技術スタック](../../../../ARCHITECTURE.md#技術スタック) に記載した。

## 1. バージョン更新一覧

同じ行に複数の版がある場合は対象の記載順。最新安定版は調査した系列を明記し、単独でさらに新しい版があるものは次節にも記載する。

| 分類 | 対象 | 更新前 | 更新後 | 最新安定版 | 更新結果 |
| --- | --- | --- | --- | --- | --- |
| Java | Corretto / Temurin | 25.0.2+10 / 25 指定 | 25.0.5.1+2 | 25.0.5.1+2（LTS） | ローカル、コンテナ、release 25 を照合 |
| ビルド | Maven / Wrapper | 3.9.11・3.9.9 / Apache 3.3.2・Takari 0.5.6 | 3.10.3 / Apache 3.4.0 | 3.10.3 / 3.4.0 | 4アプリの Wrapper（Bash）で取得版を確認 |
| [Java](java.md) | Boot / Framework / Security | 4.2.0 / 7.1.0 / 7.2.0 | 4.2.1 / 7.1.1 / 7.2.1 | 4.2.1 / 7.1.1 / 7.2.1 | 親で全7子を更新 |
| Java | Batch / Data Commons / Micrometer | 6.1.0 / 4.2.0 / 1.18.0 | 6.1.1 / 4.2.1 / 1.18.1 | 6.1.1 / 4.2.1 / 1.18.1 | BOM 経由 |
| Java | Tomcat / Logback | 11.0.27 / 1.6.6 | 11.0.30 / 1.6.8 | 11.0.30 / 1.6.10 | 組み込み Tomcat を全 JAR で確認 |
| Java | AWS SDK v2 / Netty | 2.59.13 / 4.2.20.Final | 2.61.9 / 4.2.22.Final | 2.61.9 / 4.2.22.Final | 実効ツリーを照合 |
| DB | MyBatis / 同梱 OGNL | 3.5.19 / 3.4.4 | 3.5.20 / 3.4.18 | 3.6.0 / 3.4.19 | Starter 4.1.0、MyBatis-Spring 4.1.0 維持 |
| DB | Flyway 本体・MySQL / Maven Plugin | 12.11.0 / 13.13.0 | 12.11.0 / 13.15.0 | 13.15.0 | 手動実行用を更新 |
| Java | POI・OOXML / jsoup / JetBrains annotations | 6.0.0 / 1.23.2 / 13.0 | 6.0.1 / 1.24.1 / 26.1.0 | 6.0.1 / 1.24.1 / 26.1.0 | Commons IO 2.22.0 を含め競合解消 |
| 契約 | JSON Schema Validator / Jackson databind | 2.0.0 / 3.1.8・テスト用 2.21.8 | 3.0.9 / 3.1.9 | 3.0.9 / 3.3.1 | itu 1.14.0 → 1.17.0、テストも Jackson 3 に統一 |
| Maven | Compiler / Resources / Clean / Assembly / Exec | 3.11.0 / 3.3.1 / 3.3.1 / 3.7.1 / 3.5.0 | 3.16.0 / 3.5.0 / 3.5.0 / 3.8.0 / 3.8.0 | 3.16.0 / 3.5.0 / 3.5.0 / 3.8.0 / 3.8.0 | 一括ビルドで確認 |
| Maven | Surefire / JAR / Checkstyle 本体 / JaCoCo | 3.2.5 / 3.4.1 / 14.5.0 / 0.8.14 | 3.7.0 / 3.5.1 / 14.6.0 / 0.8.16 | 3.7.0 / 3.5.1 / 14.6.0 / 0.8.16 | タグと検出件数を確認 |
| Maven | Install / Deploy / Site / Dependency | 3.1.2 / 3.1.2 / 3.12.1 / 3.7.0 | 3.2.0 / 3.2.0 / 3.22.0 / 3.11.0 | 3.2.0 / 3.2.0 / 3.22.0 / 3.11.0 | 既定版・調査用。配布なし |
| [Python](python.md) | Track / Django / DRF | 3.14.11 / 5.2.20 / 3.18.3 | 3.14.11 / 5.2.20 / 3.18.3 | 3.15.3 / 6.1.4 / 3.18.3 | LTS 維持 |
| Track | boto3 / Gunicorn | 1.43.114 / 26.2.0 | 1.45.10 / 27.0.1 | 1.45.10 / 27.0.1 | botocore 1.45.10、dateutil 4.0.0、s3transfer 0.19.5 |
| 実行 | 計算 Lambda / ツールの Python | 3.14 / 3.15.0 | 3.15 / 3.15.3 | 3.15 / 3.15.3 | 3関数と2ツール。Lambda のパッチは AWS 管理 |
| 検証 | Coverage / Ruff / pytest / pip | 7.13.5 / 0.17.1 / 9.1.1 / 26.2.1・26.3 | 7.18.1 / 0.17.8 / 9.2.0 / 26.3.1 | 7.18.1 / 0.17.8 / 9.2.0 / 26.3.1 | 新規 venv で確認 |
| [画面](frontend.md) | Node.js / npm | 24.15.0・24 / 11.12.1 | 26.15.1 / 12.2.3 | 26.15.1 LTS / 12.2.3 | 3モジュール、CI/CD、Docker の指定を照合 |
| Dashboard | Vite / Chart.js / lucide | 8.4.4 / 4.6.3 / 1.94.0 | 8.4.6 / 4.6.4 / 1.97.0 | 8.4.6 / 4.6.4 / 1.97.0 | 実行 JAR を照合 |
| Dashboard | @types/node / typescript-eslint | 24.19.5 / 8.76.0 | 26.6.12 / 8.79.0 | 26.6.12 / 8.79.0 | 型・lint を確認 |
| Dashboard・管理 | Playwright | 1.65.2 | 1.66.1 | 1.66.1 | ブラウザーを揃えて比較 |
| 管理・Docs | Nuxt / Vue / Vuetify | 4.7.1 / 3.5.48 / 4.3.0 | 4.7.1 / 3.5.48 / 4.4.2 | 4.7.1 / 3.5.48 / 4.4.2 | Vuetify 更新、Vite 8.4.6 を解決 |
| 管理・Docs | DOMPurify / Sass | 3.5.0 / 管理 1.101.0・Docs 1.106.1 | 3.5.2 / 1.109.0 | 3.5.2 / 2.3.0 | Sass は互換系列 |
| 管理 | Axios / Vitest・coverage-v8 / Nuxt Test Utils | 1.22.0 / 5.0.5 / 4.3.4 | 1.23.0 / 5.1.2 / 4.5.0 | 1.23.0 / 5.1.2 / 4.5.0 | 通信・状態・回帰試験 |
| 管理 | ESLint / plugin-vue / globals / vue-tsc | 10.16.0 / 10.13.0 / 17.15.0 / 3.3.13 | 10.17.0 / 10.14.0 / 17.15.1 / 3.4.5 | 10.17.0 / 10.14.0 / 17.15.1 / 3.4.5 | 検査規則維持 |
| Docs | Mermaid / PostCSS / Commander / marked | 12.2.0 / 8.5.34 / 15.0.0 / 間接 | 13.0.0 / 8.5.35 / 15.1.0 / 18.4.5 | 13.0.0 / 8.5.35 / 15.1.0 / 18.4.5 | marked はテストで直接使用 |
| npm 間接 | minimatch / node-forge / tar | 11.0.10・11.0.19・11.0.23 / 1.4.5 / 8.0.2 | 11.0.31 / 1.6.0 / 8.2.3 | 11.0.31 / 1.6.0 / 8.2.3 | minimatch は全 UI、他2件は両 Nuxt |
| npm 間接 | readdir-glob / glob / Rolldown / Rollup | 4.0.0 / 14.0.7 / 1.3.4・1.5.1 / 4.69.3 | 4.0.1 / 14.0.9 / 1.3.4・1.6.0 / 4.71.1 | 4.0.1 / 15.0.20 / 1.6.0 / 5.2.1 | 親依存の範囲を照合 |
| [コンテナ](infra.md) | Maven / Node / 管理 UI 実行用 Alpine | 3.10 系 / 24 系 / 3.25 | 3.10.3 / 26.15.1 / 3.25.1 | 3.10.3 / 26.15.1 / 3.25.1 | Java は Alpine 3.24 系、Track は Python 3.14 系 |
| DB | Compose・Testcontainers / RDS | 9.7.4 / 9.7.4 | 9.7.4.1-work3g.1 / 9.7.4 | Community 9.7.4.1 / RDS 9.7.4 系 | ローカル限定の同梱物修正。RDS は別管理 |
| 開発 DB | gosu / 内蔵 Go / x/sys | 1.19 / 1.24.6 / 0.1.0（公式 9.7.4.1） | 1.20 / 1.27.5 / 0.51.0 | 1.20 / 1.27.5 / 0.51.0 | ソースからビルド |
| 基盤 | Terraform / AWS Provider / TFLint | 1.17.3 / 6.75.0 / 0.66.0 | 1.17.3 / 6.75.0 / 0.66.0 | 1.17.3 / 6.75.0 / 0.66.0 | 両基盤とも維持 |
| 検査 | Docker / Compose / Trivy / pip-audit | 29.10.2 / 5.8.1 / 0.77.0 / 2.10.1 | 29.10.2 / 5.8.1 / 0.77.0 / 2.10.1 | 29.10.2 / 5.8.1 / 0.77.0 / 2.10.1 | 検査対象を拡充 |

採用版を維持した直接依存は [Java の一覧](java.md#見送りと互換性)、[DB・API ツール](python.md)、[3画面の採用版](frontend.md#採用版)を参照。Actions は checkout 7.0.1、setup-node 7.2.0、setup-python 7.1.0、upload-artifact 7.0.2 のコミット指定を照合した。Java の公開座標は 233 → 232、版競合は2 → 0。更新前と共通の座標に降格なし。3つの `npm ls --all` は終了0。`npm outdated` は各終了1で、直接依存の差は TypeScript、Sass、RC のみ。Docs の vscode-jsonrpc は上位の @volar/language-service の要求で 10.0.2 → 8.2.0。vue-tsc 経由の @volar/typescript 2.5.0-alpha.3 も上位の完全指定。ロックで確認した意図的な差である。

## 2. 更新見送り一覧

| 対象 | 現行版 | 最新安定版 | 見送り理由 | 今後の対応方針 |
| --- | --- | --- | --- | --- |
| JDK・JRE | 25.0.5.1+2 | Temurin 27.0.1.1+4 | Java 25 LTS、CodeBuild、class 69 の互換性 | 25 の修正版を追跡し次期 LTS で再評価 |
| MyBatis / OGNL | 3.5.20 / 3.4.18 | 3.6.0 / 3.4.19 | Starter 4.1.0 の系列と JAR 内包版を使用 | Boot 4.2 対応と Starter 更新時に専用 DB で検証し個別指定を再評価 |
| Flyway 実行時 / Thymeleaf | 12.11.0 / 3.1.7.RELEASE | 13.15.0 / 3.1.8.RELEASE | Boot BOM の組合せを維持 | BOM 更新時に既存スキーマと画面を再試験 |
| Jackson 3 / annotations / Logback | 3.1.9 / 2.21 / 1.6.8 | 3.3.1 / 2.23 / 1.6.10 | 同 BOM の JSON・ログ契約 | BOM 更新時に OpenAPI とログを確認 |
| Commons Lang / HttpClient / Kotlin | 3.21.0 / 5.6.5 / 2.4.21 | 3.22.0 / 5.7 / 2.5.0 | 上位の管理範囲を優先 | 次回 BOM・SDK 更新時に tree を比較 |
| H2 / Mockito | 2.5.252 / 5.24.0 | 2.6.260 / 5.25.0 | テストも BOM を優先 | 次回 BOM 更新時に再実行 |
| Track の Python / Django | 3.14.11 / 5.2.20 | 3.15.3 / 6.1.4 | Django 5.2 LTS の対応上限と保守期限 | 次期 LTS と DRF の対応を確認 |
| TypeScript / Sass | 6.0.3 / 1.109.0 | 7.1.2 / 2.3.0 | typescript-eslint・Volar と Vite の peer 制約 | 対応後に型、lint、描画を再確認 |
| mailcheck / vuetify-nuxt-module | cbc33a6 / 0.19.5 | npm 1.1.1・Git タグ 1.1.2 / 0.19.5 | 固定コミットからの降格と RC 採用を回避 | 正式版と比較 |
| glob / Rollup / Rolldown / esbuild | 14.0.9 / 4.71.1 / 一部 1.3.4 / 一部 0.25.12 | 15.0.20 / 5.2.1 / 1.6.0 / 0.28.2 | Nuxt・Nitro 等の親依存と監査結果 | 上位更新後に [override 除去試験](frontend.md#ロックと脆弱性検査) を繰り返す |
| RDS | 9.7.4 | 東京の 9.7.4 系 | Community とパッチ体系が異なる | 実 DB の 9.7.4.R3 適用状況を確認 |
| 端末の Git / uv・MCP サーバー | Git 2.51.0、uv 0.13.8、MCP は latest 等 | Git 2.56.1、uv 0.14.0、各 MCP は [調査表](plan.md#コンテナiac開発ツール) | 端末や開発支援ツールは配布依存の外 | 管理者が OS・クライアント互換性とともに更新 |

未使用の Failsafe・Antrun・Release Plugin は導入しない。Docs の langium・lodash-es・uuid の上書きは参照経路が消えたため削除済み。tar、readdir-glob、管理の editorconfig・glob、Docs の zod は外すと指摘が戻るため維持した。

## 3. 非互換対応一覧

| 対象 | 非互換内容 | 影響範囲 | 修正内容 |
| --- | --- | --- | --- |
| Maven・Flyway | Plugin 13.15.0 の最小 Maven は 3.10.1 | 手動 DB 操作、IDE、CI | Maven 3.10.3 と Wrapper 統一、Java release 25 |
| Spring MVC | 転送処理の旧コンストラクタが廃止予定 | ALB 経由・内部・死活監視 | 転送ヘッダーの採否を維持し回帰試験を追加 |
| Jackson / networknt / Batch | YAML・参照・コピーと StepExecution の生成方法変更 | 一般・管理 API の契約試験、バッチ試験 | Jackson 3 と明示 ID。OpenAPI 原本・検査条件は維持 |
| Python | Django の対応上限と Lambda のランタイム差 | Track、計算 API、tools、CI | 実行系別に venv・Ruff・監査を分離 |
| npm 12 | リモート依存の制限、同梱 npm との版差 | Dashboard、両 Nuxt | Dashboard のみ直接 URL を許可。既存 integrity 維持。Nuxt は任意依存を使用 |
| Vuetify / Mermaid 13 | 文字色・ダイアログ、旧 look 設定、marked の推移依存消失 | 管理画面・Docs | CSS を補正。strict と両テーマを維持し、リンク試験用 marked を明示 |
| Alpine | コピーした Node が libatomic 不足で終了127 | 管理画面・開発 Dashboard | コピー先に libatomic と libstdc++ を導入し実行確認 |
| MySQL | 最新の公式タグにも重大な指摘が残る | Compose・Testcontainers・CI・直接 Maven 実行 | 同梱物を修正。イメージ作成を検証入口に追加し、タグずれ・ビルド失敗時の停止を検査 |

## 4. テスト結果

リポジトリルートから `bash ha-tools/scripts/verification/all.sh` を実行した。Java の段階で停止したため、[検証手順](../../../verification.md)に従い個別の入口で残りも検証した。表の「比較なし」は Phase 1 に同条件の測定がないもの。終了値 0 以外を明示した。ローカルの証跡は `target/1446/` 以下。標準テストの集計は結合・ブラウザーの実行前に保存した。

| 対象 | 検証内容 | 更新前 | 更新後 | 結果 | 備考 |
| --- | --- | --- | --- | --- | --- |
| 一括 | all.sh | 個別検証 | 1,237件成功後、Dashboard の JaCoCo で停止 | 初回失敗 | `all.log`。個別の再実行は下記 |
| Java 8プロジェクト | `java.sh --all`、clean verify、起動確認、JUnit、ArchUnit | 1,332件 | 1,334件、うち ArchUnit 24件 | 合格 | エラー・失敗・スキップ0。4アプリを再パッケージ。`java.log`、`java-summary.log` |
| Java 品質 | Checkstyle / SpotBugs / JaCoCo | 新規0、既知99 | 0 / 既知99のみ / 全7子で下限達成 | 合格 | 既知一覧・除外・基準の変更なし |
| Java 結合 | MySQL、Flyway、MyBatis、認証、OpenAPI、Batch | 比較なし、Phase 2 は55件 | DB 25、業務17、管理7、一般3、Batch 7の計59件 | 合格 | 新規4件を含む。`it.log` |
| 食品原本 | 実行 JAR、一般 API、Excel、模擬 S3・分析 | Phase 2 は2件 | 2件 | 合格 | `extra.log`。承認済み原本の SHA-256 を照合 |
| バッチ周辺 | 起動シェルと分析側の読取 | 比較なし | 7件と11件 | 合格 | WSL2、Python 3.15.3、Compose はモック |
| Python | 新規4 venv、pip check、`python.sh --all`、各 API の指定版で Ruff check・format、Django check | Track 33件 91%、計算12件 98% | 同件数・同率 | 合格 | `py/`。共用実行後、計算は 3.15.3 でも確認 |
| Track・計算 | DynamoDB Local、3関数の更新前後比較 | 比較なし | 結合4件、HTTP 1,440応答一致 | 合格 | `dynamo.log`、`comparison.log`。ステータス・ヘッダー・本文 |
| DB・API ツール | unittest、生成 SQL、登録 API | 21件、Phase 3 で SQL・API 比較 | 21件、40ファイル一致、API 旧新各1件 | 合格 | `sql.log`、`registration.log`。専用 DB の保存まで確認 |
| Dashboard | npm ci、型、ESLint、Node テスト、Vite、実行 JAR | ビルド成功 | 出力6点の内容が JAR と一致 | 合格 | manifest は META-INF、JS・CSS・HTML は BOOT-INF/classes |
| Dashboard | 3ブラウザー × 3幅 × 21シナリオ | Phase 4 は189件 | 189件、失敗0 | 合格 | `dashboard-e2e.xml`。1440 / 820 / 390 px |
| 管理画面 | npm ci、`frontend.sh`、ESLint・型・Vitest | 236件、行96.25%、分岐91.57% | 236件、同率 | 再実行合格 | `front.log`。関数93.81%、文95.32% |
| 管理画面 | local・dev ビルド、dev 生成、Chromium E2E | local 成功、Phase 4 は18件 | 全ビルドと18件成功 | 合格 | テスト用 URL、`admin-e2e.log` |
| Docs | npm ci、npm test、npm run generate、`node --test tests/static/output.test.mjs` | 61件、生成、6件 | 63件、生成、6件 | 合格 | `final-docs-*.log`。非掲載資料に result.md を含めて検査 |
| Docs | 静的 HTTP 配信、Chromium | 比較なし | 1440 / 390 px | 合格 | Markdown、階層メニュー、検索・遷移、画像と図の拡大、Mermaid、テーマ、Wiki・移行手順 |
| 設計書の画像 | `npm run screenshot:capture`、`npm run screenshot:check` | 同日更新前は保存原本と96枚差 | 250枚中153枚は許容内、97枚に差 | 原本比較は終了2 | 更新前との直接比較は250枚とも許容内。[比較内訳](#画面の比較) |
| Docker | --pull、linux/amd64、Compose config、隔離起動 | 構成検証 | 9ビルド・7サービス | 合格 | `final-images/status.txt`、`smoke-final.log`、`restore.log` |
| 基盤 | `terraform.sh --all`、fmt、init -backend=false、validate、TFLint | 両基盤合格 | 両基盤の dev と modules 合格 | 合格 | `terraform.log`。モック試験 69＋2＋9 件 |
| 計算 API | cfn-lint 1.64.0、東京リージョン | Phase 5 と同じ | 原本 W3002 × 3、パッケージ後0 | 終了4 → 0 | `cfn-*.log`。3つの Code がローカルパス。Phase 5 の模擬 S3 への package 入力4ファイルが同一と確認し出力を再検査 |
| CI/CD | ECS・管理 SPA の模擬配布、検証スクリプト | 15＋7件 | 15＋7件、監査テスト10件と実行経路 | 合格 | 実配布なし。変更したワークフローは actionlint で確認 |

### Java の測定値

| モジュール | JUnit 更新前 → 後 | ArchUnit 内数 | 行 / 分岐 | 既知 SpotBugs |
| --- | ---: | ---: | ---: | ---: |
| ha-common | 235 → 237 | 2 | 90.94% / 86.31% | 8 |
| ha-db | 108 → 108 | 2 | 99.15% / 100% | 0 |
| ha-business | 357 → 357 | 3 | 89.21% / 95.29% | 24 |
| ha-root-api | 184 → 184 | 4 | 97.01% / 87.13% | 40 |
| ha-api | 90 → 90 | 8 | 100% / 100% | 0 |
| ha-dashboard | 261 → 261 | 4 | 97.52% / 89.47% | 1 |
| ha-batch | 97 → 97 | 1 | 93.96% / 90.60% | 26 |

### 業務別の確認範囲

- **Dashboard**　[ブラウザーシナリオ](../../../../ha-dashboard/e2e/dashboard.spec.ts)と MVC・サービス試験で、ログイン・ログアウト、利用者登録、健康情報の単票・一括・照会、グラフ、計算、設定、再設定、問い合わせ、CSV 入出力を照合。認証・CSRF・本人判定・DB は実処理。[外部 API、S3、メール等](../../../../ha-dashboard/README.md) は代替。計算関数は別試験で検証した。
- **管理**　ログイン・ログアウト、認可・所有者、一覧・検索・ページング・詳細、登録・更新、エラーを API と UI で確認。#1446 の JWT 認証は現行仕様の対象外。[ROOT-NFR-001](../../01_requirements/05_root/要件定義書.md) に従う [管理 API](../../../../ha-root-api/src/test/java/jp/co/ha/root/config/WebSecurityConfigTest.java) は旧 Bearer だけの要求と未認証を拒否する。HttpOnly Cookie、CSRF、セッション更新・期限・失効、許可オリジンを検査。旧 JWT・JJWT と存在しない store/auth.js を参照したレビュー資料4本を訂正した。
- **一般 API**　登録・照会・Workout、入力検証、認可、HTTP ステータス、JSON、エラーコード・メッセージを Controller と OpenAPI 契約試験で照合。登録ツールはアプリの発行処理で試験用キーを用意し、ローカル計算と実 DB 保存を照合した。
- **Track・計算**　署名・時刻、異常要求、健康情報の蓄積と DynamoDB Local への登録、基礎健康情報・カロリー・肺活量の境界と丸めを比較。DynamoDB は専用のインメモリ環境を使用した。
- **Batch**　[単独ジョブ4試験](../../../../ha-batch/src/test/java/jp/co/ha/batch/BatchJobMySqlTest.java) でファイル登録・健康情報移行・月次集計・SQS 取込・パージを起動。空入力時の外部呼出し、ヘッダーのみの gzip CSV、キュー取得失敗時に ACK を送らないことと FAILED の DB 記録を検査した。[栄養情報の試験](../../../../ha-batch/src/test/java/jp/co/ha/batch/nutrition/NutritionImportMySqlTest.java) で Excel 取込と日次 JobSet（健康情報、利用者、API ログ、バッチログ、食品出力）、Compose で死活監視を起動。計12ジョブと JobSet を実行。模擬 S3、再送、未配置、異常終了、トランザクションのロールバックを確認した。正常・異常・0件の組合せは業務に応じた代表例で、全ジョブの全組合せは未検証。
- **ログ**　差分のログ出力箇所、診断用フィルター、LoggingContractTest、ApiLoggingTest、CalculationApiLoggingTest の機密項目のマスク・出力抑止を確認。対象差分に認証情報、個人情報、健康情報を新たに記録する処理は見つからなかった。実環境のログは取得していない。

### 失敗の切り分け

1. **Java**　標準検証は初回終了1。初回の JaCoCo 実行データにある Dashboard の84クラスのうち49件は元の作業ツリーのクラス ID と一致しなかった。試験中にクラスファイルの更新があり、同じソースを分離して Maven で生成したクラスは84件すべて一致した（`class-check.log`）。書き換え元は特定していない。IDE や別ビルドと出力先を共有せず、追跡ソースをコピーした `work/` で全件を clean verify し終了0。判定基準は維持した。
2. **管理画面**　初回の listEdits.test.mjs は並列負荷時に1件が既定の5秒を超えた。更新前にも発生した事象で、単独41件と全236件を同じ設定で再実行して成功。時間の上限は変更していない。
3. **実行環境**　計算用 venv で Track も実行すると Django がない。Track の環境で `python.sh --all` を完走し、計算用環境でも計算側を検証した。Dashboard のブラウザー導入は分離先の npm ci 完了後に実施。テストの無効化・基準緩和・基準画像の上書きは行っていない。
4. **キャプチャ**　起点の作業ツリーで `screenshot:check` を実行した時点では前回分162枚だけがあり、118枚許容内・44枚差で終了2。判定には今回の全件取得分を使用した。撮影時の DashboardPlaywrightIT と RootSessionPlaywrightIT が各1件成功し、250枚とも取得できた。

### 画面の比較

[既定の比較条件](../../../screenshots/config.mjs) は差分率 0.0015%、色チャンネル許容差1。PC 1440×900、スマートフォン 390×844。[Phase 4 の更新前](frontend.md#画面比較)は `b6a9da242` の同日撮影分を使用した。

| 比較した組合せ | Dashboard 許容内 / 差 | 管理画面 許容内 / 差 | 合計 許容内 / 差 | 終了値 |
| --- | --- | --- | --- | ---: |
| 保存原本と更新前 | 94 / 68 | 60 / 28 | 154 / 96 | 2 |
| 保存原本と今回 | 94 / 68 | 59 / 29 | 153 / 97 | 2 |
| 更新前（Chromium 159）と今回 | 162 / 0 | 88 / 0 | 250 / 0 | 0 |
| 更新前（Chromium 161）と今回（同版） | 162 / 0 | 88 / 0 | 250 / 0 | 0 |

97枚中96枚は更新前から差がある。判定が変わった `7.7/create-sp` は保存原本との差が4から5ピクセルになり、329,160ピクセルの 0.0015% を超えた。更新前と今回の直接比較では同画面は1ピクセル、全画面で最大2ピクセル。いずれも許容内だった。今回の原本比較に NEW・FAILED・SKIPPED はない。`target/1446/work/ha-docs/.screenshots/2a47e3f6-b76b-4939-bf6b-2621f284b244/check.md` と `target/1446/comparison.json` を参照。原本は変更していない。

## 5. 脆弱性検査結果

セキュリティレビューは `diff` モードで `2bbd505af` から Phase 7 までを対象とした。Java は `local,ci-quality` と専用 DB の `local`、UI は local と dev 向け生成、AWS 連携はテストダブルを使用した。更新差分と呼出先で認証・認可の弱体化、機密データの出力を招く新たな変更は確認しなかった。AWS の実設定と実ログ、実データは対象外。監査で検出した同梱物の問題と既存の設定警告は以下の通り。

各行は対象ごとの検出数。複数対象をまとめた行も各々の値。更新前の [npm の波及先を含む件数](plan.md#監査結果) とイメージ内の CVE は数え方が異なる。OSV と Trivy の重複を合算しない。

| 検査対象 | ツール | Critical | High | Medium | Low | 不明 | 結果 |
| --- | --- | ---: | ---: | ---: | ---: | ---: | --- |
| 公開 Maven 232座標 | OSV querybatch | 0 | 0 | 0 | 0 | 0 | 照会成功、検出0、終了0。更新前 Critical 1 |
| API・Batch・Dashboard・管理 API の実行 JAR | Trivy 0.77.0 rootfs | 0 | 0 | 0 | 0 | 0 | 各0。更新前は各 Critical 1、Medium 1 |
| Dashboard | npm audit 12.2.3 | 0 | 0 | 0 | 0 | 0 | 0。更新前 Medium 1 |
| 管理画面・Docs | npm audit 12.2.3 | 0 | 0 | 0 | 0 | 0 | 各0。更新前は各 High 2、Medium 1、Low 8 |
| Track・計算 API・DB・API テスト | pip-audit 2.10.1 | 0 | 0 | 0 | 0 | 0 | 各0。更新前と同じ |
| Terraform 01_applications | Trivy 0.77.0 config | 0 | 0 | 6 | 14 | 0 | 警告、終了0 |
| Terraform 02_analytics | 同上 | 0 | 0 | 0 | 1 | 0 | 警告、終了0 |
| 計算 API CloudFormation | 同上 | 0 | 0 | 1 | 3 | 0 | 警告、終了0 |
| 公式 mysql:9.7.4.1（修正前） | Trivy 0.77.0 image | 2 | 42 | 42 | 8 | 0 | 1、採用不可 |
| MySQL 同梱物の中間検証（公式 gosu バイナリ） | Trivy 0.77.0 image | 1 | 29 | 32 | 4 | 0 | 集計用の終了0。重大指摘のため不採用 |
| mysql:9.7.4.1-work3g.1 | Trivy 0.77.0 image | 0 | 0 | 0 | 0 | 0 | 0、Compose ビルドでも0 |
| API・Batch・Dashboard・管理 API・管理画面・Track | 同上 | 0 | 0 | 0 | 0 | 0 | 最終ステージ各0 |
| Batch・Dashboard の development | 同上 | 0 | 0 | 0 | 0 | 0 | 再検査各0 |

[検証手順](../../../verification.md#脆弱性検査)の `security.py npm`、`ha-dashboard`、`iac`、`image "$IMAGE"`、`audit-python.sh python` と `tools` を実施した。Python の一括監査に加え、計算 API は 3.15.3 でも再検査した。判定原本は `target/security/`。対象ごとに以下に退避した。生成物のため Git 管理外。

- `target/1446/osv.json`、`resolved.json`、`tree.log`、`effective.xml`、`rootfs-ha-*.json`、`jar-audit.log`。実行 JAR は各171〜172パッケージを識別。MyBatis 内の OGNL は入れ子の pom.properties でも確認。
- `target/1446/security/` は npm 3対象と IaC 3対象、`target/1446/py/` は Python 4対象の JSON・XML。検査結果を編集せず保存。
- `target/1446/images/` は初回、`target/1446/final-images/` は最終ビルドの ID・JSON・XML と `status.txt`。初回の Batch 開発用は Trivy が有効な JSON を返さず終了2。同じ ID を直接再検査し、規定入口でも `ha-batch-dev-retry.json` で終了0。発生原因は再現せず、再ビルド後にも再検査した。無効な出力を検出0件に数えていない。
- 更新前の個別 ID は [Phase 1 の監査](plan.md#修正の優先順位と再検査)と `target/1440/image-ha-root-front.json` に基づく。下表の修正版は検査結果の修正下限または全記載 ID を解消する採用版。

### アプリ・開発依存

| 対象 | 脆弱性ID | 重要度 | 影響バージョン | 修正版 | 対応結果 |
| --- | --- | --- | --- | --- | --- |
| 組み込み Tomcat | CVE-2026-118028 | Critical | 11.0.27 | 11.0.29 | Boot 経由で 11.0.30、全 JAR で再検査 |
| MyBatis 内 OGNL | CVE-2026-113730 | Medium | 3.4.4 | 3.4.13 | 3.4.18 を同梱 |
| 全 UI の minimatch | GHSA-p9q2-3w37-w9wr | Medium | 11.0.10、11.0.19、11.0.23 | 11.0.25 | 11.0.31 に統一 |
| node-forge | CVE-2026-161164 | High | 1.4.5 | 1.4.6 | 1.6.0 に更新 |
| node-forge | CVE-2026-159117 | High | 1.4.5 | 1.5.0 | 1.6.0 に更新 |
| tar | CVE-2026-162092 | High | 8.0.2 | 8.1.4 | 8.2.3 に更新 |
| tar | CVE-2026-162048 | High | 8.0.2 | 8.1.5 | 8.2.3 に更新 |
| node-forge | CVE-2026-159119 | Medium | 1.4.5 | 1.4.6 | 1.6.0 に更新 |
| node-forge | CVE-2026-159116 | Medium | 1.4.5 | 1.5.0 | 1.6.0 に更新 |
| tar | CVE-2026-162102 | Medium | 8.0.2 | 8.0.3 | 8.2.3 に更新 |
| tar | CVE-2026-162101 | Medium | 8.0.2 | 8.0.4 | 8.2.3 に更新 |
| tar | CVE-2026-162097、CVE-2026-162099、CVE-2026-162100 | Medium | 8.0.2 | 8.0.5 | 8.2.3 に更新 |
| tar | CVE-2026-162093 | Medium | 8.0.2 | 8.1.4 | 8.2.3 に更新 |
| tar | CVE-2026-162009 | Medium | 8.0.2 | 8.1.9 | 8.2.3 に更新 |
| node-forge | CVE-2026-159118 | Low | 1.4.5 | 1.4.6 | 1.6.0 に更新 |
| node-forge | CVE-2026-159084、CVE-2026-159115 | Low | 1.4.5 | 1.5.0 | 1.6.0 に更新 |
| tar | CVE-2026-162095 | Low | 8.0.2 | 8.1.1 | 8.2.3 に更新 |
| tar | CVE-2026-162094 | Low | 8.0.2 | 8.1.3 | 8.2.3 に更新 |
| tar | CVE-2026-162021 | Low | 8.0.2 | 8.1.6 | 8.2.3 に更新 |

npm の [node-forge](https://github.com/advisories/GHSA-4f24-j528-49r3) と [tar](https://github.com/advisories/GHSA-hjrx-998g-jwmr) は両 Nuxt のビルド依存で是正。Spring の別途の告知 CVE-2026-123896、CVE-2026-123889、CVE-2026-59402 も [Phase 2](java.md) で照合し、Framework 7.1.1 と Security 7.2.1 を採用した。

### 開発・試験用 MySQL

[公式イメージ](https://github.com/docker-library/official-images/blob/master/library/mysql) のサーバー系列とエントリーポイントを維持し、[Dockerfile.mysql](../../../../Dockerfile.mysql) で以下を修正した。公式 9.7.4.1 と修正後のタグは別に保持する。

1. [certifi の指摘](https://github.com/advisories/GHSA-6q48-6c7w-9gw2)を含む未使用の mysql-shell とその Python を除去した。サーバー、mysql、mysqladmin は残る。shadow-utils、sqlite-libs、gnutls は Oracle Linux の修正パッケージを導入した。
2. [gosu 1.20](https://github.com/tianon/gosu/releases/tag/1.20) の配布バイナリには旧 Go が残ったため、SHA-256 を固定した同版のソースを Go 1.27.5 で再ビルドした。[Go 標準ライブラリの指摘](https://pkg.go.dev/vuln/GO-2026-4337) と x/sys を含め、最終バイナリを Trivy で再確認した。`target/1446/candidate.json` と `target/1446/mysql-final.json` に中間検証と最終構成を保存した。
3. [Compose](../../../../ha-tools/docker/docker-compose.yml) とテスト14ファイルで同一タグを使用。検証スクリプトは標準テストで DB を起動する範囲にビルドを追加し、失敗時に Maven まで進めない。PR、週次、手動の [検査](../../../../.github/workflows/security.yml) でもこの Dockerfile から作成する。
4. 新しい隔離環境で MySQL の起動、API 2本・Track・Dashboard・管理画面の応答、死活監視ジョブの終了0を確認。公式イメージと修正版の mysql ユーザーはともに UID 999。ネットワークを切った一時 DB で旧版の架空2行をダンプし修正版へ復元、値と次の採番3を確認。既存ボリュームの直接移行や実データの復旧は未検証。
5. CloudShell で旧 mysql:9.7.4 を指定していた手順も更新。最終タグで mysql クライアントの起動、linux/amd64 の gzip 書出し、アーカイブ整合性とイメージ ID を確認した。実際の転送や CloudShell への取込は行っていない。

| 対象 | 脆弱性ID | 重要度 | 影響バージョン | 修正版 | 対応結果 |
| --- | --- | --- | --- | --- | --- |
| Shell 内 certifi | CVE-2026-144304 | Critical | 2026.2.25 | 2026.10.18 | Shell ごと除去 |
| gosu 内 Go 標準ライブラリ | CVE-2025-68121 | Critical | v1.24.6 | 1.27.5 | gosu を再ビルド |
| Shell 内 cryptography | GHSA-537c-gmf6-5ccf | High | 46.0.5 | 48.0.1 | Shell ごと除去 |
| Shell 内 cryptography | CVE-2026-69249 | High | 46.0.5 | 49.0.0 | Shell ごと除去 |
| Shell 内 cryptography | CVE-2026-69247 | High | 46.0.5 | 50.0.0 | Shell ごと除去 |
| Shell 内 pyOpenSSL | CVE-2026-27459 | High | 25.3.0 | 26.0.0 | Shell ごと除去 |
| Shell 内 urllib3 | CVE-2026-44431、CVE-2026-44432 | High | 2.6.3 | 2.7.0 | Shell ごと除去 |
| Shell 内 urllib3 | CVE-2026-97687、CVE-2026-97689 | High | 2.6.3 | 2.8.0 | Shell ごと除去 |
| gosu 内 Go 標準ライブラリ | CVE-2025-61726、CVE-2025-61729、CVE-2026-111943、CVE-2026-25679、CVE-2026-27145、CVE-2026-32280 | High | v1.24.6 | 1.27.5 | gosu を再ビルド |
| gosu 内 Go 標準ライブラリ | CVE-2026-32281、CVE-2026-32283、CVE-2026-33811、CVE-2026-33814、CVE-2026-33818、CVE-2026-39820 | High | v1.24.6 | 1.27.5 | gosu を再ビルド |
| gosu 内 Go 標準ライブラリ | CVE-2026-39821、CVE-2026-39822、CVE-2026-39836、CVE-2026-42499、CVE-2026-42504、CVE-2026-56853 | High | v1.24.6 | 1.27.5 | gosu を再ビルド |
| gosu 内 Go 標準ライブラリ | CVE-2026-56858、CVE-2026-56859、CVE-2026-56860、CVE-2026-56862、CVE-2026-78667、CVE-2026-78669 | High | v1.24.6 | 1.27.5 | gosu を再ビルド |
| gosu 内 Go 標準ライブラリ | CVE-2026-97031、CVE-2026-97044、CVE-2026-97048、CVE-2026-97049、CVE-2026-97053 | High | v1.24.6 | 1.27.5 | gosu を再ビルド |
| shadow-utils | CVE-2026-150246 | High | 2:4.9-17.el9 | 2:4.9-17.el9_9.1 | OS 更新 |
| sqlite-libs | CVE-2026-154739、CVE-2026-154740、CVE-2026-154741、CVE-2026-154742 | High | 3.34.1-12.el9_9 | 3.34.1-13.el9_9 | OS 更新 |
| Shell 内 cryptography | CVE-2026-39892 | Medium | 46.0.5 | 46.0.7 | Shell ごと除去 |
| Shell 内 cryptography | CVE-2026-69248 | Medium | 46.0.5 | 49.0.0 | Shell ごと除去 |
| Shell 内 pip | CVE-2026-3219、CVE-2026-6357 | Medium | 25.3 | 26.1 | Shell ごと除去 |
| Shell 内 pip | CVE-2026-8643 | Medium | 25.3 | 26.1.2 | Shell ごと除去 |
| Shell 内 pip | CVE-2026-13346 | Medium | 25.3 | 26.2.0 | Shell ごと除去 |
| Shell 内 urllib3 | CVE-2026-97688 | Medium | 2.6.3 | 2.8.0 | Shell ごと除去 |
| github.com/moby/sys/user | CVE-2026-61801 | Medium | v0.1.0 | 0.4.1 | gosu 1.20 経由 |
| gnutls | CVE-2026-127039、CVE-2026-127040 | Medium | 3.8.10-9.el9_8 | 3.8.10-10.el9_9 | OS 更新 |
| gosu 内 Go 標準ライブラリ | CVE-2025-47912、CVE-2025-58183、CVE-2025-58185、CVE-2025-58187、CVE-2025-58188、CVE-2025-58189 | Medium | v1.24.6 | 1.27.5 | gosu を再ビルド |
| gosu 内 Go 標準ライブラリ | CVE-2025-61723、CVE-2025-61724、CVE-2025-61725、CVE-2025-61727、CVE-2025-61728、CVE-2025-61730 | Medium | v1.24.6 | 1.27.5 | gosu を再ビルド |
| gosu 内 Go 標準ライブラリ | CVE-2026-27142、CVE-2026-32282、CVE-2026-32288、CVE-2026-32289、CVE-2026-39823、CVE-2026-39825 | Medium | v1.24.6 | 1.27.5 | gosu を再ビルド |
| gosu 内 Go 標準ライブラリ | CVE-2026-39826、CVE-2026-42505、CVE-2026-42507、CVE-2026-56866、CVE-2026-78659、CVE-2026-78660 | Medium | v1.24.6 | 1.27.5 | gosu を再ビルド |
| gosu 内 Go 標準ライブラリ | CVE-2026-78663、CVE-2026-94439、CVE-2026-94440、CVE-2026-94448、CVE-2026-97030、CVE-2026-97032 | Medium | v1.24.6 | 1.27.5 | gosu を再ビルド |
| gosu 内 Go 標準ライブラリ | CVE-2026-97047、CVE-2026-97054 | Medium | v1.24.6 | 1.27.5 | gosu を再ビルド |
| Shell 内 cryptography | CVE-2026-34073 | Low | 46.0.5 | 46.0.6 | Shell ごと除去 |
| Shell 内 paramiko | CVE-2026-44405 | Low | 4.0.0 | 5.0.0 | Shell ごと除去 |
| Shell 内 pip | CVE-2026-1703 | Low | 25.3 | 26.0 | Shell ごと除去 |
| Shell 内 pyOpenSSL | CVE-2026-27448 | Low | 25.3.0 | 26.0.0 | Shell ごと除去 |
| golang.org/x/sys | CVE-2026-39824 | Low | v0.1.0 | 0.44.0 | 0.51.0 採用 |
| gosu 内 Go 標準ライブラリ | CVE-2025-58186、CVE-2026-27139、CVE-2026-56857 | Low | v1.24.6 | 1.27.5 | gosu を再ビルド |

### IaC の既存警告

| 対象 | 脆弱性ID | 重要度 | 影響バージョン | 修正版 | 対応結果 |
| --- | --- | --- | --- | --- | --- |
| 01 の DynamoDB、RDS、S3 | AWS-0024、AWS-0077、AWS-0177、AWS-0090 | Medium | 現行 dev 定義 | 設定対応 | 時点復旧、保持期間、削除保護、版管理。実データ利用前に復旧要件と費用を決定 |
| 01 の RDS | AWS-0176 | Medium | 同上 | 設定対応 | SSM と TLS を維持。IAM 認証とプールの再接続を別途検証 |
| 01 の VPC、計算 API | AWS-0178、AWS-0001 | Medium | dev・template.yaml | 設定対応 | フロー・アクセスログ。個人・健康情報の除外と保持期間を先に設計 |
| 01 と 02 のログ、01 の DynamoDB・ECR | AWS-0017 × 6、AWS-0025、AWS-0033 × 5 | Low | 現行定義 | 設定対応 | 鍵ポリシー、置換影響、費用を評価 |
| 01 の ECS、S3、RDS、計算 Lambda | AWS-0034、AWS-0089、AWS-0133、AWS-0066 × 3 | Low | 現行定義 | 設定対応 | 監視・ログ・トレースの有効範囲を評価 |

合計 Medium 7件、Low 18件は [更新前から同じ](infra.md#iac-の既存指摘)。いずれもパッケージ更新で解決する項目ではない。運用・費用・データ保持への影響があるため、この変更では AWS の設定を変更せず、実データを使用しない隔離試験に限定した。未承認のまま例外として配布しない。追跡先は #1439・#1446。運用担当・承認者と正式な期限は未決定。次回週次検査（2027-01-04 JST）または配布判断の早い方で再確認する。

## 6. 開発者側の対応事項

[移行手順](migration.md) で準備・確認コマンドと戻し方を記載した。既定 PATH の書換えや、既存 DB・AWS への変更は実施していない。

| 環境 | 必要な作業 | 確認点 |
| --- | --- | --- |
| Windows 11 / WSL2 | OS ごとのツール、作業ツリー、venv、node_modules を分け、Docker Desktop の WSL Integration を確認 | [移行前の確認](migration.md#移行前の確認)。両 OS で出力先を共有しない |
| Eclipse / VS Code | JavaSE-25、Maven 3.10.3、ワークスペース・リモート側のランタイムを指定 | [IDE 設定](migration.md#eclipse-と-vs-code)。Maven と自動ビルドを同じ target で並行実行しない |
| JDK / Maven | JDK 25 の修正版、JAVA_HOME、PATH、4アプリの Wrapper を確認 | `javac -version`、`mvn -v`、Wrapper が同じ OS の JDK を参照 |
| Python | [4環境を新規作成](migration.md#python-の仮想環境)。Track 3.14.11、計算と2ツール 3.15.3 | requirements ごとに導入し pip check。旧 venv を流用しない |
| Node / npm | 26.15.1 と 12.2.3 を用意して3か所で npm ci | [画面資材](migration.md#nodejs-と画面資材)と Playwright の3ブラウザー |
| Docker | [7サービスをビルド](migration.md#docker-の再ビルド)。Maven 直接実行前も専用 DB を準備 | ルートで `docker build --pull -f Dockerfile.mysql -t mysql:9.7.4.1-work3g.1 .`。初期化・既存 DB 接続不要 |
| Terraform | 既定 PATH の 1.16.2 を避けて 1.17.3、AWS 6.75.0、TFLint 0.66.0 | [隔離した再初期化](migration.md#terraform-の再初期化)。実 state、apply・destroy は対象外 |
| AWS | [手動確認](migration.md#aws-側の手動確認)。管理イメージ、Docker 権限と外部取得先、Lambda、RDS、配布停止条件を照合 | [CloudShell 用クライアント](../../../../ha-infra/terraform/README.md#6-1-dbへ接続しdbとアプリ用ユーザを作成するrds-の再作成ごと)も検査済みイメージを使用。反映は別途承認後 |

## 7. 残課題と再実行方法

| 優先 | 未確認・残課題と影響 | 次に行う確認 |
| --- | --- | --- |
| 配布前 | AWS 実設定、既存の配布保留、IaC 25件。復旧、認証、ログ、暗号鍵の運用に影響 | 別 Issue で [既存の判定](../1293/security.md) と [基盤](infra.md#aws-側の確認と復旧) の条件を照合。管理者が是正・例外を判断し CI と `security.py iac` を再実行 |
| 配布前 | 実 CodeBuild・GitHub Actions、Lambda・RDS、CloudShell での利用、既存 DB のバックアップからの復旧は未実施 | 実環境反映禁止のため。許可後に隔離した復元先で新旧の件数、権限、TLS、Flyway validate、採番を照合。クライアントの転送・読込と CI のネットワーク・特権・版も確認 |
| 高 | 設計書の画像差。保存原本からの変更を業務上許容できるかは未決定 | [撮影手順](../../../README.md#画面キャプチャの自動取得)に沿って同じ日付・フォント・ブラウザーで全件撮影し `npm run screenshot:check`。個別の目視と原本更新要否を別 Issue で判定 |
| 高 | 端末をゼロから構築する GUI 作業、IDE 内の全経路は未検証。既定ツールとの競合があり得る | 新しい Windows 11 と WSL2 の作業ツリーで [移行手順](migration.md) を通し、IDE、Wrapper、通常 PATH を比較。キャッシュも空の CI で再実行 |
| 中 | 設計用の保存 SQL と生成物には更新前から24ファイルの差、別に2 DDL が生成対象外 | [DB ツールの差分](python.md) を別 Issue で確認。隔離した出力を比較し、保存資料の正本を判断。Flyway 適用済み SQL は変更しない |
| 中 | 全ジョブに対する正常・異常・0件の網羅、実ネットワーク越しの外部サービスの挙動 | 専用 DB と模擬 I/O で条件を追加し、下記の結合試験を再実行。外部サービスの実接続は許可後の別作業 |
| 継続 | 互換性による見送り、旧 SQL 日付形式の非推奨警告、ローカル DB の保守 | 次回 BOM・LTS・Starter の公開時と週次検査で再評価。上流だけで解消したら独自イメージの要否を復元試験とともに再判定 |

[品質検証の前提](../../../verification.md) を満たし、空の検証用作業ツリーで標準検証を実行する。複数の Java 検証を同じ出力先で並行実行しない。次は標準検証で除外される範囲の再実行例。一般・管理 API の契約と専用 MySQL を有効化する。

```bash
mvn -B -ntp -f ha-pom/pom.xml test -P local -Dgroups=integration -Dha.mysql.integration=true
npm --prefix ha-dashboard run test:e2e
npm --prefix ha-root-front run test:e2e
npm --prefix ha-docs run screenshot:capture
npm --prefix ha-docs run screenshot:check
```

原本の SHA-256 を確認する [栄養情報の試験](../../../../ha-batch/README.md#栄養情報の取込と分析出力) は別途実行する。外部連携は通常の開発 DB を使用せず、専用コンテナ・テストダブル・ループバックで確認する。

## 8. 総合判定

**条件付き完了（未検証・残課題あり）**。ローカルのビルド、単体・結合・E2E と修正後の脆弱性検査は完了した。原本差の評価、IaC 警告、実環境・端末の確認が必要で、配布保留を継続する。

### #1446 の完了条件

- [ ] Phase 1～6の対応漏れがないこと。　宣言と差分は照合済み。実 CI・IDE は照合待ち。
- [x] 全モジュールのビルドが成功すること。　Java、Python の実行環境、UI 3件、Docker、IaC を確認。
- [ ] 単体テスト・結合テスト・回帰テストが成功すること。　機能試験は成功。保存原本との画面比較は終了2。
- [x] 静的解析およびカバレッジ基準を満たしていること。　既知99件、新規0件。基準維持。
- [x] 脆弱性検査が完了していること。　第5節。検査異常は再検査済み。
- [ ] 既存業務機能にデグレードがないこと。　自動確認の範囲外と原本差の承認が残る。
- [ ] ローカル開発環境を再構築できること。　個別の再構築は成功。OS・IDE の新規導入は未確認。
- [ ] ドキュメントと実装が一致していること。　版と認証の記述は更新。保存 SQL と画面原本に既存差。
- [x] plan.md、tasks.md、migration.mdが最終状態になっていること。　移行と残作業を反映。
- [x] result.mdが作成されていること。　本書。
- [x] 親Issue #1439の各完了条件に対する判定結果が報告されていること。　以下に全14項目を記載。

### 親 #1439 の完了条件

- [x] 全モジュールのバージョン調査が完了していること。　14モジュールを調査。
- [x] 更新可能な対象が最新安定版または互換性のある最新バージョンに更新されていること。　第1・2節の採用範囲。
- [x] 更新を見送った対象および理由が明確になっていること。　互換条件と再検討時期を明記。
- [x] バージョンアップに伴う非互換対応が完了していること。　確認した非互換への対処は第3節のとおり。
- [ ] 各環境のバージョン指定に意図しない不整合がないこと。　宣言とローカルは照合。管理イメージの実版は未確認。
- [ ] クリーン環境から依存関係を再構築できること。　新規 venv・npm ci・クリーンビルドは成功。新規端末・空キャッシュの全経路は未確認。
- [x] 全モジュールのビルドが成功すること。　第4節。
- [x] 単体テスト・結合テスト・E2Eテストが成功すること。　第4節。設計書の保存原本との差は別途追跡。
- [x] 静的解析およびカバレッジ基準を満たしていること。　除外・下限の変更なし。
- [ ] 脆弱性検査が完了し、リポジトリのセキュリティ基準を満たしていること。　最終の重大指摘は0。未是正の IaC と既存配布保留は未承認。
- [ ] 既存機能にデグレードがないこと。　設計書の画像差・実環境の動作が未確定。
- [x] 関連ドキュメントが更新されていること。　技術スタック、検証・開発手順、認証のレビュー資料を更新。
- [x] 開発者側で必要な環境更新手順が整理されていること。　[移行手順](migration.md)に集約。
- [x] バージョン更新結果および検証結果が記録されていること。　各 Phase と本書に記録。

未チェックの理由・影響・再実行手順は第7節を参照。チェック状態はリポジトリ内での判定。GitHub の Issue 本文・状態は変更していない。

### 調査・検証の参照先

仕様・差分の整理には specification-driven、試験とレビューには code-change-verification、spring-boot-development、python-development、terraform-development、security-review を使用した。

- GitHub MCP で #1439〜#1446 の本文と経緯を照合。Docker MCP でローカルデーモンと Compose の状態を確認し、プロジェクトの自動解決ができない場合はリポジトリルートと Compose ファイルを指定した。
- Springdocs で Boot 4.2.1、Batch 6.1.1 の変更を確認。Testcontainers 参照先は HTTP への転送で取得できず、Context7 の版未固定の資料と採用版 2.0.5 の実行結果で補った。Context7 の Django 資料は 5.2.18 で、採用版 5.2.20 の挙動は実テストで確認。同じく npm・Playwright・Docker の実行方法を照合した。
- AWS Documentation MCP で Lambda Python 3.15 と Amazon Linux 2023、Terraform MCP で AWS Provider 6.75 系の db_instance 定義を確認。実 AWS の適用状況は確認していない。
