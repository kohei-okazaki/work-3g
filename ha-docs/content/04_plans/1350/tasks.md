# AI健康分析の作業と検証記録

[親 #1350](https://github.com/kohei-okazaki/work-3g/issues/1350) ・ [要件IDと受入条件](spec.md#受入条件) ・ [設計と差異](plan.md) ・ [追跡表](../../01_requirements/要件トレーサビリティ.md#ai健康分析)

## 実装順と依存関係

[設計 #1396](https://github.com/kohei-okazaki/work-3g/issues/1396) だけが今回の対象。AC-01〜13 はすべて後続実装の受入条件で、現在は未検証。下記のチェックは実装と対応する試験・設計書更新が揃った時点で付ける。

- [x] #1396　親と後続11件、既存処理・設計・規約を照合。要件、基本設計、費用、担当範囲、検証計画を作成。
- [ ] [#1397 通信](https://github.com/kohei-okazaki/work-3g/issues/1397)　#1396 後。#1399 と並行可。
- [ ] [#1398 設定とスタブ](https://github.com/kohei-okazaki/work-3g/issues/1398)　#1397 後。DB・集計側と並行可。
- [ ] [#1399 永続化](https://github.com/kohei-okazaki/work-3g/issues/1399)　#1396 後。料金と保持の論理設計を先に合意する。
- [ ] [#1400 集計](https://github.com/kohei-okazaki/work-3g/issues/1400)　#1396・#1399 後。#1401 と並行可。
- [ ] [#1401 同意と利用制限](https://github.com/kohei-okazaki/work-3g/issues/1401)　#1399 後。#1398 と料金設定の境界を共有する。
- [ ] [#1402 生成と回答検証](https://github.com/kohei-okazaki/work-3g/issues/1402)　#1397・#1398・#1400・#1401 後。
- [ ] [#1403 実行と履歴](https://github.com/kohei-okazaki/work-3g/issues/1403)　#1399・#1401・#1402 後。
- [ ] [#1404 画面](https://github.com/kohei-okazaki/work-3g/issues/1404)　#1403 後。#1405 と並行可。
- [ ] [#1405 バッチ](https://github.com/kohei-okazaki/work-3g/issues/1405)　#1403 後。#1404 と入口別に検証する。
- [ ] [#1406 AWS 構成](https://github.com/kohei-okazaki/work-3g/issues/1406)　#1398・#1404・#1405 後。設定名、Job 引数と終了コードを受け取る。
- [ ] [#1407 総合検証](https://github.com/kohei-okazaki/work-3g/issues/1407)　#1396〜#1406 後。未実施を区別して親の完了可否を判定する。

## 担当別の変更と試験

新規名は案。Java は各モジュールの `src/main/java/jp/co/ha` 以下に置き、テストは同じパッケージ構成とする。契約を渡す順は[呼出しと環境設定](plan.md#呼出しと環境設定)を参照する。各担当は該当 AC の正常・境界・異常系を試験し、本表と追跡表に実装ファイルと結果を反映する。

### 共通基盤と集計

| Issue・AC | 予定箇所と受渡し | 検証項目・更新資料 |
| --- | --- | --- |
| #1396 全条件の定義 | ha-docs の [要件](../../01_requirements/00_system/AI健康分析.md)、[基本設計](../../02_basic-design/07_common/AI健康分析.md)、索引、[機能一覧](../../03_design/機能一覧.md#ai健康分析の計画)、本3資料 | 既存仕様、料金式、リンク、図、公開範囲、静的配信。下記に記録 |
| #1397 AC-06・09・11・12 | ha-pom/pom.xml の BOM を参照。ha-common/pom.xml、common/aws の BedrockClient、AwsBedrockComponent、BedrockRequest・Response、AwsClientConfigurationTest。SDK 型を閉じ、#1398・#1402 に通信契約を渡す | SDK モックで要求・停止理由・使用量、複数ブロック、例外分類、認証、タイムアウト、総試行1回、終了時 close、他アプリ起動。共通処理設計・依存表を更新 |
| #1398 AC-06・10・12 | ha-common の BedrockProperties、スタブ、common.yml・common-local.yml・common-dev.yml、ha-tools/docker/docker-compose.yml、ha-dashboard・ha-batch の設定読込。#1401 と #1406 に設定名・既定値を渡す | 3モード、dev 未指定、誤設定、CI の実通信拒否、認証・client 不要、課金0、異常応答、IDE・Compose の切替。各 README と local 手順を更新 |
| #1399 AC-01・10・11・13 | ha-db/src/main/resources/db/migration の次版、db/entity、condition、dto、mapper と同名 XML、共有時だけ ha-business の db/crud。#1400〜#1403 に所有者条件・重複判定と予約更新の SQL を渡す | BoundSql、MapperContractTest、専用 MySQL の新規・既存移行、外部キー、一意制約、排他、件数とページ、削除順。ha-docs/db/DB.xlsx、ddl、データ管理と ER を更新 |
| #1400 AC-02〜05・09 | ha-db の HealthInfoMapper・MealMapper と XML、ha-business の aihealth 集計 Service・Calculator・送信 DTO、workout・food の期間計算。#1402 に集計だけ、#1403 に内部の入力識別値も渡す | 年月境界・閏日・同時刻・別所有者・削除・欠測・腹囲・増減、セット重複、日別目標、食数と明細、PFC、マスタ更新、TOP・既存 API 不変。集計の共通仕様を更新 |
| #1401 AC-01・10・11・13 | ha-business の AiHealthConsentService・AiHealthUsageService、ha-common の設定、ha-db の同意・利用枠 Mapper。#1403 に最新判定、予約、送信許可、解放・保留・精算を提供 | 同意の世代競合、本人5回・全体100回の前後、料金改定、日替わりでの再予約、月越し、同時要求・二重精算、未課金と不明、スタブ。利用制限と料金管理手順を更新 |

### 業務処理と入口

| Issue・AC | 予定箇所と受渡し | 検証項目・更新資料 |
| --- | --- | --- |
| #1402 AC-06・09 | ha-business の AiHealthPromptBuilder・AiHealthGenerationService・AiHealthResponseValidator、resources の版付き指示と出力定義、ha-common の通信契約。#1403 に検証済み DTO または理由と使用量を返す | トークン上限前後、許可項目、命令混入、HTML、欠落、型・件数、空・途中終了、捏造、診断、極端な提案を検査。入出力仕様とモデル変更手順を更新 |
| #1403 AC-01・06〜08・10・11・13 | ha-business の AiHealthAnalysisService・確定用 Bean・履歴 Service、DashboardUserService と元記録変更経路、ha-db の分析 Mapper、ha-batch の DataPurgeTasklet。#1404・#1405 に実行と本人照会の窓口を提供 | 同一条件競合、入力変更・削除・撤回、期限切れ、送信後 DB 失敗、再起動、個別照会・ページ、退会とパージ。状態、復旧、退会・3.10 詳細設計を更新 |
| #1404 AC-01・07・09・12 | ha-dashboard の login/service/LoginService、templates/login/top.html、aihealth の Controller・Service・Form・テンプレート、frontend、ha-business 照会、ha-docs/screenshots/config.mjs と dashboard.mjs | MockMvc、DashboardCsrfWebTest、DashboardPlaywrightIT で本人限定・二重送信・処理中・再表示・縮退・XSS を検査。TOP、分析、履歴、詳細、設定の PC・スマートフォンを撮影し差分・機密を確認。[手順](../../../README.md#画面キャプチャの自動取得)に従い画面別設計・画像と索引を更新 |
| #1405 AC-02・08・11 | ha-batch の AiHealthAnalysisConfig・引数 Validator・Step、docker/ai_health_analysis.sh、ha-business 対象抽出・実行、ha-db の対象検索。#1406 に period・scheduledTime・run.id と終了状態を渡す | 0人・複数人・上限、日跨ぎ、週月競合、手動競合、中断・新 run.id・部分失敗・全体停止、DB 接続と外部通信分離。Job 1本の詳細設計、シェル、README を更新 |
| #1406 AC-08〜10・12・13 | ha-infra/terraform/01_applications の modules/iam.tf・locals.tf・ecs.tf・variables.tf、Scheduler・監視定義、environments/dev の変数と受渡し、関連 CI/CD。#1407 に権限・経路と費用前提を渡す | 隔離した terraform.sh で fmt・validate・TFLint・テスト、IaC 検査。国内 ARN、実行ロール分離、予定時刻、初期無効、ログ、通知、削除と再構築を検証。10・100人の定期と月100・1,000・10,000回の追加費用、AWS 構成と運用を更新 |
| #1407 AC-01〜13 | 全対象、関連する ha-api・ha-root-api、ha-tools/scripts/verification、ha-docs、ARCHITECTURE.md。各担当の結果と未検証を親へ集約 | [総合シナリオ](plan.md#テストと確認方法)、性能・費用、セキュリティレビュー、回帰、静的解析、設計と実装の一致を確認。停止・復旧、モデル変更、撮影結果、トレーサビリティを最終更新 |

## 残作業と判断

- [ ] [実装前の判断事項](spec.md#実装前の判断事項)と [Issue 修正案](plan.md#issue-間の差異と修正提案)を確認し、同意文面・停止後の扱い、期間と対象、保持、送信・料金上限を承認済みの仕様へ反映する。
- [ ] 変更時に code-change-verification を使用し、Maven ビルド、JUnit、起動、ArchUnit、Checkstyle、SpotBugs、Javadoc、カバレッジ、専用 MySQL、画面のビルド・E2E、Terraform と該当する脆弱性検査を実施する。#1407 は security-review も使う。
- [ ] ログイン・ログアウト、利用者登録・変更、健康情報登録・一括取込・照会・グラフ、目標・運動・栄養、既存 REST API とバッチ、S3・SES・SQS・SSM、共通モジュールを使う全アプリを回帰確認する。
- [ ] AWS への反映・削除と有料通信は明示許可のある後続検証に限定する。架空データでの日本語品質・安全性、応答時間、実使用量と料金、dev の実効権限・国内経路・ログ・通知を確認する。現時点では未測定。

## 設計資料の検証記録

2026-12-30、#1396。公開範囲は要件・基本設計・詳細設計の原本。1350 の3資料は個別掲載リストに登録せず、リポジトリで管理する。機能の受入試験は未実施。

| 対象 | 実施内容と結果 |
| --- | --- |
| 要件と費用 | 13件の要件IDと AC、担当 Issue、変更予定箇所、検証項目を照合。完了は #1396 だけ。既存の集計表にあった Dashboard・API・Batch の件数差を明細から再集計し、個々の実装状況は維持した。東京の料金表から両モデルの標準・上限の4行を再計算した。 |
| HA Docs | WSL に Node.js がないため Windows 上で Node.js 26.15.1、npm 12.2.3 を一時使用。`npm --prefix ha-docs test` は相対リンク・Mermaid 検査を含む63件成功。`npm --prefix ha-docs run generate` は251ルート生成、`node --test ha-docs/tests/static/output.test.mjs` は6件成功。 |
| 配信と表示 | 配信用の本文・検索データ・メニューを調べ、要件・基本設計を収録し、計画3資料の本文と個別ルートを含めないことを確認。ローカルの Chromium で両記事の直接表示、再読込、検索、前後リンク、目次、図8点の描画、幅390pxでの横はみ出しなしを確認した。 |
| 生成時の警告 | Nuxt の css.devSourcemap の非推奨、バンドル時のプラグイン処理時間、cache-driver.mjs の外部依存扱い。生成・配信検査と対象記事の表示は成功。設定やバージョンは変更していない。 |

`specification-driven` を使用。GitHub MCP で親と子の計13件、AWS Documentation でモデル・推論・監視・権限、Spring Docs で Step とトランザクション、Context7 で AWS SDK v2 の試行数、Terraform で AWS Provider 6.75.0 の Scheduler、Docker でローカルの稼働状況を確認した。SDK の版と既存の利用方法はリポジトリでも照合した。モデル単価は公開料金表による試算で、AWS アカウントへの接続、推論、課金の実測は行っていない。
