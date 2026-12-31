# AI健康分析の作業と検証記録

[親 #1350](https://github.com/kohei-okazaki/work-3g/issues/1350) ・ [要件IDと受入条件](spec.md#受入条件) ・ [設計と差異](plan.md) ・ [追跡表](../../01_requirements/要件トレーサビリティ.md#ai健康分析)

## 実装順と依存関係

[設計 #1396](https://github.com/kohei-okazaki/work-3g/issues/1396) を基に、実装・試験・設計書更新が揃った担当分にチェックを付ける。#1397・#1398 の検証は通信部品と環境別の設定、#1399 は DB の移行と永続化、#1400 は両入口の集計と送信項目、#1401 は同意と回数・費用の判定、#1402 は許可後の単発生成と回答検証、#1403 は共通実行・履歴と退会・パージ、#1404 は Dashboard の手動実行・結果表示・履歴・設定、#1405 は週月共通 Job とローカル起動、#1406 は dev の Terraform 定義と静的検証が対象。AC-01〜13 の機能全体は #1407 で検証した。

- [x] #1396　親と後続11件、既存処理・設計・規約を照合。要件、基本設計、費用、担当範囲、検証計画を作成。
- [x] [#1397 通信](https://github.com/kohei-okazaki/work-3g/issues/1397)　同期 Converse と接続管理、上限設定、例外分類と再送防止を実装。[検証記録](#通信部品の検証記録)
- [x] [#1398 設定とスタブ](https://github.com/kohei-okazaki/work-3g/issues/1398)　Dashboard・Batch の3モード、環境別設定、スタブ、開発用の確認ツールと手順を実装。[検証記録](#設定とスタブの検証記録)
- [x] [#1399 永続化](https://github.com/kohei-okazaki/work-3g/issues/1399)　[DB操作](../../03_design/00_共通仕様/AI健康分析の永続化.md) と移行を実装。[検証記録](#永続化の検証記録)
- [x] [#1400 集計](https://github.com/kohei-okazaki/work-3g/issues/1400)　[共通集計](../../03_design/00_共通仕様/AI健康分析の集計.md)と送信 DTO を実装。[検証記録](#集計の検証記録)
- [x] [#1401 同意と利用制限](https://github.com/kohei-okazaki/work-3g/issues/1401)　[同意と利用制限](../../03_design/00_共通仕様/AI健康分析の同意と利用制限.md)の業務処理を実装。[検証記録](#同意と利用制限の検証記録)
- [x] [#1402 生成と回答検証](https://github.com/kohei-okazaki/work-3g/issues/1402)　[送信準備と回答検証](../../03_design/00_共通仕様/AI健康分析の生成と回答検証.md)を実装。[検証記録](#生成と回答検証の検証記録)
- [x] [#1403 実行と履歴](https://github.com/kohei-okazaki/work-3g/issues/1403)　[共通実行・本人照会・復旧と削除](../../03_design/00_共通仕様/AI健康分析の実行と履歴.md)を実装。[検証記録](#実行と履歴の検証記録)
- [x] [#1404 画面](https://github.com/kohei-okazaki/work-3g/issues/1404)　[TOP・手動実行・履歴・利用設定](../../03_design/機能一覧.md#ai健康分析の画面)を実装し、PC・スマートフォンの画像を更新。[検証記録](#dashboard-の検証記録)
- [x] [#1405 バッチ](https://github.com/kohei-okazaki/work-3g/issues/1405)　[定期分析の検証記録](#定期分析の検証記録)を参照。
- [x] [#1406 AWS 構成](https://github.com/kohei-okazaki/work-3g/issues/1406)　[定期起動・推論権限・監視を定義し、静的検証とモック試験を完了](#aws-構成の検証記録)。AWS への反映・疎通は未実施。
- [x] [#1407 総合検証](https://github.com/kohei-okazaki/work-3g/issues/1407)　[受入条件別の結果、性能・料金と安全性、未確認事項と親の判定](#総合検証と完了判定)を記録した。

## 担当別の変更と試験

以下は着手時の分担。実際の構成と検証結果は各担当の記録を参照する。Java は各モジュールの `src/main/java/jp/co/ha` 以下に置き、テストは同じパッケージ構成とする。契約を渡す順は[呼出しと環境設定](plan.md#呼出しと環境設定)を参照する。各担当の試験と要件は[追跡表](../../01_requirements/要件トレーサビリティ.md#ai健康分析)で確認できる。

### 共通基盤と集計

| Issue・AC | 予定箇所と受渡し | 検証項目・更新資料 |
| --- | --- | --- |
| #1396 全条件の定義 | ha-docs の [要件](../../01_requirements/00_system/AI健康分析.md)、[基本設計](../../02_basic-design/07_common/AI健康分析.md)、索引、[機能一覧](../../03_design/機能一覧.md#ai健康分析の計画)、本3資料 | 既存仕様、料金式、リンク、図、公開範囲、静的配信。下記に記録 |
| #1397 AC-06・09・11・12 | [ha-common の依存](../../../../ha-common/pom.xml)、[BedrockClient と実通信部品・DTO・設定](../../../../ha-common/src/main/java/jp/co/ha/common/aws/)、[共通エラー](../../../../ha-common/src/main/java/jp/co/ha/common/exception/CommonErrorCode.java)。#1398・#1402 に[通信契約](../../03_design/00_共通仕様/Bedrock通信.md)を渡す | [SDK・HTTP・起動設定の試験](../../../../ha-common/src/test/java/jp/co/ha/common/aws/)、[依存検査](../../../../ha-common/src/test/java/jp/co/ha/common/CommonArchitectureTest.java)と全アプリの起動。通信部品の検証記録を参照 |
| #1398 AC-06・10・12 | [BedrockConfig](../../../../ha-common/src/main/java/jp/co/ha/common/config/BedrockConfig.java)、[スタブ](../../../../ha-common/src/main/java/jp/co/ha/common/aws/impl/StubBedrockClient.java)、[共通](../../../../ha-common/src/main/resources/common.yml)・[local](../../../../ha-common/src/main/resources/common-local.yml)・[dev](../../../../ha-common/src/main/resources/common-dev.yml) の YAML、[Compose](../../../../ha-tools/docker/docker-compose.yml)、Dashboard・Batch の設定読込。#1401 と #1406 に[設定名・既定値](../../03_design/00_共通仕様/Bedrock通信.md#通信設定)を渡す | [設定試験](../../../../ha-common/src/test/java/jp/co/ha/common/aws/BedrockConfigurationTest.java)、[回答形式](../../../../ha-common/src/test/java/jp/co/ha/common/aws/impl/StubBedrockClientTest.java)、[異常応答](../../../../ha-common/src/test/java/jp/co/ha/common/aws/BedrockTransportTest.java)、[開発手順](../../../../ha-tools/bedrock/README.md) |
| #1399 AC-01・10・11・13 | [V1.0.18](../../../../ha-db/src/main/resources/db/migration/V1.0.18__ai_health_analysis.sql)、[Entity・条件・結果型・Mapper](../../../../ha-db/src/main/java/jp/co/ha/db/)、[XML](../../../../ha-db/src/main/resources/jp/co/ha/db/mapper/)、[共有の利用枠更新](../../../../ha-business/src/main/java/jp/co/ha/business/db/crud/AiHealthLedgerService.java)。#1400〜#1403 に本人・試行と予約更新の契約を渡す | BoundSql、MapperContractTest、専用 MySQL の新規・既存移行、外部キー、一意制約、排他、件数とページ、削除順。ha-docs/db/DB.xlsx、ddl、データ管理と ER を更新 |
| #1400 AC-02〜05・09 | ha-db の HealthInfoMapper・MealMapper・WorkoutMapper と XML、ha-business の aihealth 集計 Service・Calculator・送信 DTO、login・workout・food の共通計算、ha-common の SQL ログ設定。#1402 に集計だけ、#1403 に内部の入力識別値も渡す | 年月境界・閏日・同時刻・別所有者・削除・欠測・腹囲・増減、セット重複、日別目標、食数と明細、PFC、マスタ更新、TOP・既存 API 不変。集計の共通仕様を更新 |
| #1401 AC-01・10・11・13 | ha-business の AiHealthConsentService・AiHealthUsageService・AiHealthUsagePolicy・AiHealthSettlementService、ha-common の設定、ha-db の所有者・実行・定期・利用枠 Mapper。#1403 に最新判定、予約、送信許可、解放・保留・精算を提供 | 同意の世代競合、本人5回・全体100回の前後、料金改定、日替わりでの再予約、月越し、同時要求・二重精算、未課金と不明、スタブ。利用制限と料金管理手順を更新 |

### 業務処理と入口

| Issue・AC | 予定箇所と受渡し | 検証項目・更新資料 |
| --- | --- | --- |
| #1402 AC-06・09 | ha-business の AiHealthPromptBuilder・AiHealthGenerationService・AiHealthResponseValidator、resources の版付き指示と出力定義、ha-common の通信契約。#1403 に検証済み DTO または理由と使用量を返す | トークン上限前後、許可項目、命令混入、HTML、欠落、型・件数、空・途中終了、捏造、診断、極端な提案を検査。入出力仕様とモデル変更手順を更新 |
| #1403 AC-01・06〜08・10・11・13 | ha-business の AiHealthAnalysisService・確定用 Bean・履歴 Service、DashboardUserService と元記録変更経路、ha-db の分析 Mapper、ha-batch の DataPurgeTasklet。#1404・#1405 に実行と本人照会の窓口を提供 | 同一条件競合、入力変更・削除・撤回、期限切れ、送信後 DB 失敗、再起動、個別照会・ページ、退会とパージ。状態、復旧、退会・3.10 詳細設計を更新 |
| #1404 AC-01・07・09・12 | [TOP](../../../../ha-dashboard/src/main/java/jp/co/ha/dashboard/login/service/LoginService.java)、[画面処理](../../../../ha-dashboard/src/main/java/jp/co/ha/dashboard/aihealth/)、[画面部品](../../../../ha-dashboard/src/main/resources/templates/aihealth/)、[送信制御](../../../../ha-dashboard/frontend/components/forms.ts)、[本人照会と手動実行](../../../../ha-business/src/main/java/jp/co/ha/business/aihealth/service/) | [設定](../../../screenshots/config.mjs)と[シナリオ](../../../screenshots/dashboard.mjs)を更新。[画面設計](../../03_design/機能一覧.md#ai健康分析の画面)と[検証記録](#dashboard-の検証記録)を参照 |
| #1405 AC-02・08・11 | ha-batch の AiHealthAnalysisConfig・引数 Validator・Step、docker/ai_health_analysis.sh、ha-business 対象抽出・実行、ha-db の対象検索。#1406 に analysisType・d・scheduledTime・run.id と終了状態を渡す | 0人・複数人・上限、日跨ぎ、週月競合、手動競合、中断・新 run.id・部分失敗・全体停止、DB 接続と外部通信分離。Job 1本の詳細設計、シェル、README を更新 |
| #1406 AC-08〜10・12・13 | ha-infra/terraform/01_applications の modules/ai_health.tf・ai_health_monitoring.tf・locals.tf・ecs.tf・variables.tf、Scheduler・監視定義、environments/dev の変数と受渡し、関連 CI/CD。#1407 に権限・経路と費用前提を渡す | 隔離した terraform.sh で fmt・validate・TFLint・テスト、IaC 検査。国内 ARN、実行ロール分離、予定時刻、初期無効、ログ、通知、削除と再構築を検証。10・100人の定期と月100・1,000・10,000回の追加費用、AWS 構成と運用を更新 |
| #1407 AC-01〜13 | 全対象、関連する ha-api・ha-root-api、ha-tools/scripts/verification、ha-docs、ARCHITECTURE.md。各担当の結果と未検証を親へ集約 | [総合シナリオ](plan.md#テストと確認方法)、性能・費用、セキュリティレビュー、回帰、静的解析、設計と実装の一致を確認。停止・復旧、モデル変更、撮影結果、トレーサビリティを最終更新 |

## 残作業と判断

- [x] [実装前の判断事項](spec.md#実装前の判断事項)と [Issue 間の差異](plan.md#issue-間の差異と修正提案)を照合し、同意と停止、保存期限、既定の送信・料金上限を実装と設計書に反映した。
- [x] ローカルの品質・回帰試験、セキュリティレビュー、受入条件と残る確認事項を[総合検証](#総合検証と完了判定)に記録した。
- [ ] 実通信と dev の確認には明示許可が必要。採用モデルと入力上界、費用配分、承認と残る実機試験を確認するまで実通信を停止する。

## 総合検証と完了判定

2026-12-31 に [#1407](https://github.com/kohei-okazaki/work-3g/issues/1407) と [#1350](https://github.com/kohei-okazaki/work-3g/issues/1350) の本文、完了条件、#1396〜#1406 の各 Issue（11件とも Closed）を、上の担当別対応と照合した。`edbeb7675` を基準に、今回の変更を含めて判定した。試験には架空データ、専用 MySQL、スタブ・模擬応答を使った。

### 受入条件別の確認結果

[受入条件](spec.md#受入条件)と[要件追跡表](../../01_requirements/要件トレーサビリティ.md#ai健康分析)の順に示す。実装本体は [業務処理](../../../../ha-business/src/main/java/jp/co/ha/business/aihealth/)、[DB操作](../../../../ha-db/src/main/resources/jp/co/ha/db/mapper/)、[画面](../../../../ha-dashboard/src/main/java/jp/co/ha/dashboard/aihealth/)、[定期実行](../../../../ha-batch/src/main/java/jp/co/ha/batch/aihealth/) にある。各担当の検証記録から該当試験にたどれる。

| AC | 実装と主な試験 | 確認結果 |
| --- | --- | --- |
| 01 | AiHealthConsentService・AiHealthUsageService と同名の Test、AiHealthAnalysisMySqlTest | 同意なし・旧版・停止、定期の別設定、許可前撤回時の解放、許可後撤回時の回答破棄と精算、再同意を確認。 |
| 02 | AiHealthAnalysisPeriodTest、AiHealthJobParametersValidatorTest | 手動は当日、定期は指定末日を含む7・30日と直前同日数。JST の翌日境界、過去日、月年の境界、閏日、配送遅延を確認。 |
| 03 | AiHealthAggregationServiceTest、Dashboard の再分析 | 同日最新・同時刻のID順、体重・BMI・体脂肪率・筋肉量・腹囲、値のない日と単日、目標の増量・減量を確認。 |
| 04 | AiHealthAggregationServiceTest、Dashboard の再分析 | 種目時間をセット数で重複計上せず、自重と外部重量を区別。セット変更後のボリュームも照合。 |
| 05 | AiHealthAggregationServiceTest、MealMySqlTest の verifyAnalysisAcrossRefresh | 食事回数と明細数、カロリー・PFC、目標改定、未測定・微量・推定の扱いを照合。食品マスタ全件洗い替えの前後で保存値からの7・30日集計が一致。 |
| 06 | AiHealthGenerationServiceTest、AiHealthResponseValidatorTest | **一部確認**。データ不足時は送信せず、許可した8項目、空・途中終了・重複・矛盾・診断や指示を含む回答の棄却と再生成防止を確認。実モデルの日本語、JSON成功率、事実一致、安全性は未測定。 |
| 07 | AiHealthDashboardServiceTest、DashboardCsrfWebTest、[ブラウザー試験](../../../../ha-dashboard/e2e/dashboard.spec.ts) | TOP・検索・ページ移動・本人詳細の GET で生成なし。手動実行、サンプル表示、再利用、変更後の再分析、停止後の制限と本人照会を確認。 |
| 08 | AiHealthAnalysisStepTest、AiHealthAnalysisJobMySqlTest | 同意と定期設定を抽出・処理時に確認。0件、上限、週月同日、個別失敗の継続、全体停止、期限後引継ぎと再実行を確認。 |
| 09 | AiHealthPromptBuilder、BedrockTransportTest、DashboardCsrfWebTest、Terraform のモック | **一部確認**。送信項目、本人限定、ログ・通知経路、国内経路と最小権限の設定を下記の通り確認。実効ポリシー、ログの保存先・保持と通知内容は未確認。 |
| 10 | AiHealthUsagePolicyTest、AiHealthUsageMySqlTest、AiHealthLedgerMySqlTest、AiHealthSettlementServiceTest | 本人と全体の日次・定期件数・未精算を含む月間上限、残り1枠の競合、単価欠落、二重予約・精算の防止、月越しの元月計上、スタブ実費0を確認。 |
| 11 | AiHealthAnalysisServiceTest、業務と Job の MySQL 試験 | 手動・定期の再利用、入力・版・モードの区別、通信中の接続解放、タイムアウト、送信後の保存失敗と中断の模擬を確認。未確定分は保留し自動再送しない。 |
| 12 | BedrockConfigurationTest、StubBedrockClientTest、AiHealthAnalysisMySqlTest、Scheduler のモック | 無効・スタブ時の実クライアント生成抑止、接続設定の切替、無効時の新規生成拒否・既存結果の本人照会、週月の独立停止を確認。AWS への到達性は別途確認する。 |
| 13 | AiHealthInvalidationServiceTest、AiHealthRecoveryServiceTest、DataPurgeTaskletTest、MySQL 試験 | **一部確認**。元記録失効・退会、期限切れ本文と親行の削除、未精算保持、未照合月の開始拒否を確認。実環境再構築後の当月残額の復元は未実施。 |

### 親 Issue の完了条件

番号は親の各見出し内の上からの順。親の全49項目のうち、実機の確認が必要な事項と実装・ローカルの確認を分けた。

| 見出し | 対応した項目と判断材料 |
| --- | --- |
| 設計・共通基盤 | 1 は #1407 の取り込み後に判定。2 は #1396 と本資料。3〜7 は #1397・#1398、SDK v2 の同期 Converse、Spring AI 依存なし、既存認証、AwsBedrockComponent への集約と外部設定。送信先は模擬。 |
| ローカル・開発環境 | 1〜4 は #1398、AC-12。[IDE・Docker 手順](../../../../ha-tools/bedrock/README.md)、既定スタブ、Compose 構成、通常試験に実通信なし。IDE 操作・コンテナからの有料通信は未確認。 |
| AI健康分析 | 1〜3 は AC-02〜05・08、4〜6 は AC-06、7〜8 は #1399・#1403 と AC-11。実回答の品質評価を残す。 |
| 画面・バッチ | 1〜4 は AC-07 と PC・スマートフォンの表示確認。5〜7 は AC-08・11、両入口の AiHealthAnalysisService、Job の再実行と Scheduler 設定。 |
| セキュリティ・プライバシー | 1〜2 は AC-01、3〜5 は AC-07・09、6 は AC-13、7 は以下のレビュー。実環境のログは別途確認する。 |
| 利用料金・AWSインフラ | 1〜2 は AC-10、3〜6 は #1406 と[料金試算](plan.md#料金試算)、7 は[停止・復旧手順](../../../../ha-infra/terraform/REFERENCE.md#ai-健康分析の監視と復旧)と AC-13。作成・削除の実演はしていない。 |
| 品質・最終確認 | 1 は AC-12、2〜5 は下記の回帰・品質検証、6 は設計・運用資料、7〜9 は本節と実環境の確認手順。 |

### 試験と品質検証

検証機は Windows の Corretto 25.0.2+10（[採用パッチ版](../../../../ARCHITECTURE.md#技術スタック)と差がある）、Maven 3.10.3、Node 26.15.1、npm 12.2.3、専用 MySQL 9.7.4.1-work3g.1。Terraform とシェルは WSL。自動ビルドとの競合を避けるため、Java・結合・ブラウザーはそれぞれの検証対象を反映した作業ツリーのコピーで実行した。結果は最終実行で集計し、重複実行・調査用試験を加算していない。

| 対象と実行方法 | 結果・確認範囲 |
| --- | --- |
| `bash ha-tools/scripts/verification/java.sh --all` | 終了0。JUnit 1,627件成功、失敗・スキップ0。Spring Boot 起動、アーキテクチャ検査39件（ArchUnit を含む）、MyBatis、Spring Batch と利用先のビルドに成功。下表の JaCoCo は全て下限を満たす。Checkstyle 0件、SpotBugs 既知97件のみ、新規0件。 |
| `mvn -f ha-pom/pom.xml -pl :ha-api,:ha-batch,:ha-business -am test -P local -Dgroups=integration -Dha.mysql.integration=true` | 専用 MySQL で68件（DB 32、業務20、API 3、Batch 13）成功、失敗・スキップ0。Flyway の検証済み上限9.4との差、既存の日付区切りの警告あり。 |
| `npm --prefix ha-dashboard run test:e2e` | 型検査・Lint・単体9件・Vite ビルド成功。Chromium・Firefox・WebKit の各 PC・タブレット・スマートフォンで23件ずつ計207件成功、失敗・スキップ0。2つの AI シナリオ計18件を含む。 |
| 画像・配信 | TOP 14枚・AI 10枚の PC・スマートフォン撮影24件成功。既定の差分確認は終了2。AI 10枚と TOP 10枚は完全一致。BMI と標準体重の説明を開いた背景の当日・最終登録日時のみ4枚に差分（PC 各764、スマートフォン各432ピクセル）。対象機能の表示差がないため原本を維持。 HA Docs の単体65件、静的生成263ルート、生成物6件成功。非掲載節の見出し・検証用の識別子・鍵形式は配信物から検出されなかった。 Chromium で15ページの直接表示、画像20点、PC・スマートフォン幅、テーマと拡大、検索と再読込を確認。Nuxt は SPA 設定で HTML の事前描画が無効と表示した。 構成図はライト・ダーク両方の SVG でラベルと新規の6経路を照合した。 |
| Java の追加検証 | 変更した7ファイルに `javadoc -private -Xdoclint:all` を実行し終了0。既存の公開テスト3クラスに暗黙の既定コンストラクタの警告3件。引数なしの BedrockCheck は `STUB`。 |
| シェルと構成 | `python3 -B -m unittest discover -s ha-batch/src/test/shell -p 'test_*.py'` は12件成功（AI 4件）、Compose の config も成功。 |
| `bash ha-tools/scripts/verification/terraform.sh 01_applications` | 終了0。Terraform 1.17.3、AWS Provider 6.75.0、TFLint 0.66.0。分離したモジュールで `terraform test` のモック89件（セキュリティ関連31件を含む）成功。AWS の plan・apply・destroy なし。 |
| 機械検査 | Dashboard の `npm audit --json` は終了0、Critical・High・Moderate・Low・Info と重要度不明は全て0件。`target/1407-audit.json`。依存の修正不要。 |

- ローカル一連操作1〜16・18〜19は Dashboard の登録・ログイン後、体組成と目標、運動、食事と栄養目標、同意、週月の実行、TOP・本人履歴と詳細、再利用、停止を確認。再分析のシナリオでは、健康情報の再登録、食事の量と筋トレの回数の編集ごとに、直前の詳細が見えず新しい履歴が1件だけになること、体重、目標比、負荷量を照合する。17 は実際の Spring Batch Job、20 は生成無効での本人照会と他人の拒否を業務層と MySQL で試験した。全工程を単一のブラウザーで実行した件数ではない。
- 異常系は AwsBedrockComponentTest・BedrockTransportTest で認証失敗、権限・モデル設定、ネットワーク、期限超過、スロットリングとサービス障害を模擬。AiHealthGenerationServiceTest と AC-06・10・11 で入出力上限、空・不正・不適切な回答、使用量のある棄却の課金、保存失敗と撤回、二重送信と再精算の防止を確認。既定の試行は1回。上限を増やした場合も明示的なスロットリング拒否に限定する。プロセス停止は中断時の状態と期限切れを専用 DB に再現した。実 ECS の強制停止は未実施。
- 回帰は登録・編集・退会、認証、TOP・グラフ・期間・体組成・目標、運動、食品検索・食事・栄養、ファイル登録、既存 API、管理 API、バッチの取込・集計・日次出力・パージを各モジュールの試験で確認。S3・SES・SQS・SSM は既存の自動試験範囲で、AWS と実際に送受信していない。
- 全体検証の初期の失敗は、編集と重なった新規 DTO のクラス欠落、管理 API の計測中に一部のクラスが再生成されたことによるカバレッジ不足。以降は検証用コピーで実行。DB の行カバレッジが98.85%となったため表示用変換とログ非表示の試験を追加し、業務層のテスト用メソッドの並びも直した。判定、除外設定、既知指摘一覧、下限は維持した。
- ブラウザーの初回は205/207件成功。WebKit の PC・タブレットで、食事の確認画面に保存後と同じ値が出るため、保存 POST の前に次の画面に進み得た。完了通知を待ち、保存後の履歴行で値を照合するよう修正した。調査用クラスの残った再試行は6件のみで、分析の完了表示1件が失敗した。最終版では同意・実行の POST とリダイレクトも検査。WebKit の対象2条件を各3回反復して6件成功。別の新しいコピーで標準の207件に成功した。

| Java モジュール | 成功 | 行カバレッジ | 分岐カバレッジ | 既知の SpotBugs |
| --- | ---: | ---: | ---: | ---: |
| ha-common | 305 | 91.71% | 87.48% | 8 |
| ha-db | 125 | 99.23% | 100% | 0 |
| ha-business | 474 | 91.49% | 94.33% | 24 |
| ha-root-api | 186 | 97.01% | 87.13% | 40 |
| ha-api | 92 | 100% | 100% | 0 |
| ha-dashboard | 285 | 97.65% | 88.97% | 1 |
| ha-batch | 160 | 94.37% | 90.79% | 24 |

集計は検証用コピーの `target/verification`、各モジュールの `target/surefire-reports`、`target/site/jacoco/jacoco.xml`、`target/checkstyle-result.xml`、`target/spotbugsXml.xml` と、Dashboard の `target/playwright.xml` による。

### 性能とSQL

専用 MySQL 上の AiHealthAnalysisJobMySqlTest に検証用の計測を加えた。架空100人に各60日分（健康情報6,000行）を登録し、ローカルスタブで手動7日、同条件再利用、月間 Job 100人、同一入力でプロンプト版の異なる20件の履歴を順に実行した。各試行で新しい DB を使用。計測は `System.nanoTime`、MyBatis の `StatementHandler.prepare`、JVM の MemoryMXBean、Hikari の接続数を使用した。Spring Batch のメタデータや準備用の JDBC、HTTP、実モデルの時間はこの表の対象外。ほかの検証も走る端末での2試行の実測で、性能保証値や分位値ではない。

| 操作 | 1回目 | 2回目 | MyBatis の SQL 準備回数（各回） |
| --- | ---: | ---: | ---: |
| 手動分析の業務処理 | 2,014 ms | 1,078 ms | 56 |
| 同条件の再利用 | 495 ms | 190 ms | 28 |
| 月間 Job 100人 | 51,185 ms | 35,721 ms | 5,908 |
| 週間の履歴20件 | 100 ms | 68 ms | 13 |

- 各試行の生成は手動1＋定期100。再利用・履歴の追加呼出し、スタブの実費明細はいずれも0。全101回の呼出し時点でアクティブ接続0・業務取引なし。Job 直前・通信時の最大標本・終了時のヒープ使用量は100 / 130 / 113 MiB、68 / 128 / 91 MiB。瞬間的な最大値や長時間運転時の増加は未測定。
- 変更前の `edbeb7675` に同じ試験を1回実施。履歴20件は121 ms、SQL 33回。修正後は同じ20件で13回になり、行ごとの照合 SQL 20回を削減した。手動、再利用、定期の SQL 数は変わっていない。異なる入力を含む3行・2期間の試験で集計3回を再現。現在は本人の1ページ内で2回、追加の照合 SQL は0回。期間が異なる最大20件はそれぞれ再集計が必要。初回の入れ子のマッピングで同一入力20件が1件になる問題も計測で検出し、1行ずつ照合する AiHealthHistoryRow に変更した。SQL と MySQL で同じ入力の21件が20件・1件に分かれることを確認した。
- MyBatis の実際のバインドを使い `EXPLAIN FORMAT=TRADITIONAL` を確認。投入直後は履歴の推定1行で全件走査。2回目は専用 DB の統計を更新し、区分なしで `IDX_AI_LATEST`（推定21行）、週間で `UK_AI_INPUT`（同20行、並べ替えあり）。`findScheduled` は全員が同意済みの100人を走査して並べ替え、同意は主キー、健康記録は `IDX_HEALTH_INFO_USER_ACTIVE_DATE`、分析は `UK_AI_INPUT`。この分布では `IDX_AI_SCHEDULE` は未使用。実際の候補比率と件数で走査行数・ソートを再確認する。個別の再照合・状態遷移の費用も残るため、一律の索引強制や閾値変更は行っていない。
- 手動の画面応答は WebKit の調査時に、実行ボタンの操作開始から完了通知の表示確認までを測定した。全工程が成功した3シナリオの計12回は1,199〜2,964 ms。ローカルのスタブで画面遷移とブラウザーの待ち時間を含む。実通信の待ち時間と非同期化の要否はモデルごとに再評価する。

### セキュリティレビュー

`security-review` の機能単位のレビューと今回の差分確認。local と dev の定義、Spring Boot 4.2.1、Spring Security 7.2.1、AWS SDK v2 2.61.9、MyBatis 3.5.20 を対象とした。全社のログ保管先、運用中の権限や第三者のサービス設定は対象外。

| 経路と根拠 | 確認した制御 |
| --- | --- |
| 認証・本人性と表示 | DashboardConfig の CSRF、DashboardAuthInterceptor、AiHealthDashboardController の認証済み本人ID、AiHealthAnalysisMapper の本人・未退会・成功・モード・有効期限を照合。DashboardCsrfWebTest で CSRF 欠落、他人のID、参照での生成禁止を確認。Thymeleaf は回答をテキストとして展開する。 |
| 生成と回答 | AiHealthPromptBuilder は許可した集計値だけを使用。氏名・利用者ID・自由文を渡さない。AiHealthResponseValidator は集計から許す文と照合し、命令の混入、任意のHTML、診断・治療指示や数値の捏造を棄却。停止・撤回のタイミングは AC-01 を参照。 |
| 秘密情報・ログ・通知 | 資格情報は既存の AwsAuthComponent から取得。対象ソースと設定で直接記載を認めず。AwsBedrockComponent は SDK 例外を共通エラー化し、外部 REST API の API_LOG 登録経路を通らない。SQL のパラメーターと SDK の詳細ログを抑制。AiHealthAnalysisConfig に Slack 通知を行う BatchJobListener の登録なし。AiHealthAnalysisStep の集計ログは実行ID・区分・件数・状態。履歴行の総評・入力識別値はログ対象外にし、表示用には識別値を含めない。 |
| 保存と公開 | 本文の期限、元記録削除・退会と未精算明細の扱いは AC-13。HA Docs は公開本文・生成後のデータと配信経路を検査。検証の記録は非掲載の本ファイルで管理し、実データ・本文・認証値は残さない。 |
| 推論権限 | [ai_health.tf](../../../../ha-infra/terraform/01_applications/modules/ai_health.tf) の17〜39行、92〜105行とモック試験。実通信時に対象タスクロールだけに対象モデル・プロファイル等の `bedrock:InvokeModel` を許可。東京直接または東京・大阪の国内経路を設定で限定。 |

この範囲では、修正が必要なセキュリティ上の問題を確認しなかった。性能改善中に検出した同一入力の行の欠落は表示の不具合であり、本人の範囲を越える取得は確認していない。追加の防御と運用上の確認を以下に示す。

| 重要度・判定 | 対象と現状 | 利用開始前の確認と対処 |
| --- | --- | --- |
| Info・Needs verification | [監視定義](../../../../ha-infra/terraform/01_applications/modules/ai_health_monitoring.tf) 1〜22行では推論本文のログを設定しない。アカウント全体のログ設定・実効 IAM・通知経路は静的検査だけでは判定できない。 | dev で組織ポリシー、推論の国内経路・保存、CloudWatch、通知先と保持期限を確認。許可外の送信・保存があれば生成を無効のまま是正し再試験。脆弱性分類は未確定。 |

依存・Dockerfile・IaC の変更なし。[#1406 の機械検査](#aws-構成の検証記録)と[配布保留条件](../1293/security.md#機械検査とリリース条件)を引き継ぐ。今回 Trivy の再実行、既存指摘の例外承認・期限設定は行っていない。

### 実装・設計と運用の変更点

- #1399 で追加した8表は `AI_HEALTH_ANALYSIS` とその名前の末尾に `_CONSENT`、`_USAGE`、`_DAY`、`_USER_DAY`、`_MONTH`、`_SLOT`、`_JOB` を付けた表。[DB定義とER図](../../02_basic-design/08_database/データ管理.md) の列・関連を V1.0.18 と DDL に照合。8表93列の名称・順序・型・桁・初期値・NULL許可、外部キー9本が一致した。定義変更がないためブックと移行 SQL は維持した。
- #1406 は既存 Scheduler の週・月2設定、実通信時の Dashboard・Batch 向けポリシー、標準メトリクス4件と概算費用1件のアラーム、必要時のみ予算を作成する構成。既存の実行基盤と通知先を再利用し、AI 専用の常駐サービスやネットワークの固定費を追加しない。推論以外の監視・通知等は別途確認する。#1407 での新規テーブル・AWS リソースは0件。
- [構成](../../../../ARCHITECTURE.md)、[要件](../../01_requirements/00_system/AI健康分析.md)、[基本設計](../../02_basic-design/07_common/AI健康分析.md)、[機能一覧](../../03_design/機能一覧.md#ai健康分析の画面)、[履歴の再照合](../../03_design/00_共通仕様/AI健康分析の実行と履歴.md#履歴一覧の再照合)、[定期実行](../../03_design/03_batch/設計書_3.14.週間・月間AI健康分析バッチ.md)、[環境別の停止と復旧](../../../../ha-tools/bedrock/README.md)を現行動作と合わせた。モデル・モードを切り替える際は、過去に保存した履歴のモードと照会時のモードに注意する。

### 実通信・dev の未検証事項と確認手順

有料の推論と AWS 環境の操作は明示許可を得ていないため実施0件。#1407 の実通信11項目・dev 10項目は全て未検証。Terraform の検査やスタブの結果から稼働可否を推定しない。許可後は[試験条件](plan.md#テストと確認方法)に従う。

1. [ローカル設定とプロファイル](../../../../ha-tools/bedrock/README.md#実通信の準備と料金)で専用の短期認証を用意する。許可されたモデル・東京の送信経路、入力上界と予約額、試行予算、履歴の保持設定を確認してから疎通を試す。疎通用の固定文だけでは業務評価は完了しない。
2. 承認済みの環境で、同意した架空利用者について欠測・目標変更・比較可能な期間を含む固定ケースを複数回実行する。モデル・版・経路ごとに試行数、8キー適合率、日本語・事実一致、危険回答と見逃し、入力・出力トークン、待ち時間、見積額・請求差、DB保存と本人画面を突合する。本文や個人情報を記録しない。安全性・上界が保証できない場合は有効化を保留する。
3. [dev の構成](../../../../ha-infra/terraform/README.md#dev-の-ai-健康分析)で ECS の実効タスクロールと推論先、RDS の接続保護・保存を確認。Dashboard の手動分析、Batch の単独実行、週・月の個別起動と片方停止、重複配送を順に検証する。CloudWatch のログ・メトリクス、アラーム、Budgets の通知と機密情報の有無を確認する。
4. [停止と復旧](../../../../ha-infra/terraform/REFERENCE.md#ai-健康分析の監視と復旧)に従い、週・月と両アプリを停止し、保存結果と通常機能の継続を確認する。処理中と課金不明を突合してから段階的に復旧する。再構築試験は別途明示許可を得る。当月残額や未精算を復元できない場合は生成を再開しない。

### 判定と残るリスク

**#1407 のローカル総合検証は完了。** #1350 は本変更の取り込みと #1407 の完了後、未検証範囲を明記した上で実装分の完了を判断できる。親の完了条件は実通信・dev の結果または未検証事項の明示を求めている。実環境を含めた受入完了とサービスの有効化は保留する。

要件追跡表は実装済み10件、部分実装3件。AI-FR-006（モデルの品質と安全性）、AI-NFR-001（実効権限・国内経路・ログ）、AI-NFR-005（当月枠の復旧）が残る。実際の請求と予約の差、同時利用時の応答時間、実データ量での候補抽出も確認が必要。未確認のまま実通信を有効にしない。

`specification-driven`、`spring-boot-development`、`terraform-development`、`code-change-verification`、`security-review` を使用。GitHub MCP で親子13件、AWS Documentation で Converse と必要権限、Spring Docs で Spring Framework 7.1.1 の取引、Context7 で MyBatis 3.5.20 の結果マッピングと Playwright・Spring の照合箇所、Terraform MCP で AWS Provider 6.75.0 の Scheduler、Docker MCP でローカルの稼働状況を確認した。Context7 の版指定で現行資料を返した箇所はローカルの宣言とテスト、Spring の版別資料で補った。

## AWS 構成の検証記録

- #1406 の対象は [dev の設定と通信経路](../../../../ha-infra/terraform/README.md#dev-の-ai-健康分析)、[監視・停止・再作成](../../../../ha-infra/terraform/REFERENCE.md#ai-健康分析の監視と復旧)、[料金試算](plan.md#料金試算)。#1416 の共通 Scheduler と通常 Batch のロール、配送・停止監視を再利用した。既存の Dashboard 配布処理はイメージだけを更新するため変更は不要。
- WSL の Terraform 1.17.3、AWS Provider 6.75.0、TFLint 0.66.0 で `bash ha-tools/scripts/verification/terraform.sh 01_applications` に成功。[プロバイダーをモックにした試験](../../../../ha-infra/terraform/01_applications/modules/tests/security.tftest.hcl)は全89件成功。初期停止、週月別の起動と Job 引数、手動のみ、スタブ、国内の2経路、権限分離、不正設定、アラーム、予算の重複防止を確認した。dev 記入例・食品連携・ECS 配布試験も成功。
- 生成したタスク定義の `SPRING_APPLICATION_JSON` を Windows の Spring Boot 4.2.1 とアプリの設定クラスで読み込み、スタブ・JP プロファイル・東京の直接推論の3通りで接続設定・利用上限・料金を照合した。JDK は検証機の Corretto 25.0.2+10 を使用。
- `security.py iac` の Trivy 0.77.0 は終了コード0。Critical・High・重要度不明は全対象0。Medium / Low は 01_applications が6 / 14、02_analytics が0 / 1、計算 API の CloudFormation が1 / 3。`target/security/` の対象別 JSON は変更前と一致。新規指摘なし。復旧、監視、DB 保護、S3 ログ、計算 API の公開設定など既存指摘は[配布保留](../1293/security.md#機械検査とリリース条件)を維持する。配布前に是正または正式な例外承認と再検査が必要。今回の例外承認・期限設定はない。
- **実環境は未検証**。AWS に対する plan、apply、destroy、State 操作、推論を実行していない。#1407 では明示許可を得て、実効 IAM・組織ポリシー・国内経路・DNS と HTTPS、保持設定とログ、モデル別の入力上界と単価、既存予算・通知到達、配送から精算、停止と再構築時の当月残額を確認する。確認前は実通信を停止する。

## 定期分析の検証記録

#1405 で[3.14 週間・月間AI健康分析バッチ](../../03_design/03_batch/設計書_3.14.週間・月間AI健康分析バッチ.md)を #1403 の共通実行に接続した。[local 起動手順](../../../../ha-batch/README.md#週間月間ai健康分析)と障害復旧手順を追加した。

| 受入条件 | 検証内容と結果 |
| --- | --- |
| AC-02 | [引数検証](../../../../ha-batch/src/test/java/jp/co/ha/batch/base/AiHealthJobParametersValidatorTest.java)で末日、閏日・月境界、遅延配送時の日本日付、不正な区分・日付・併用・未来日時の拒否を確認した。 |
| AC-08 | [MySQL と local スタブ](../../../../ha-batch/src/test/java/jp/co/ha/batch/aihealth/AiHealthAnalysisJobMySqlTest.java)の4件で0人・複数人、未同意・停止・抽出後の設定変更、週月の同日実行、件数制限・再開、所有権の競合・期限切れ、設定不備と未確定を確認した。 |
| AC-08・11 | [Step の試験](../../../../ha-batch/src/test/java/jp/co/ha/batch/aihealth/AiHealthAnalysisStepTest.java)で個別失敗の継続、上限、連続拒否、割込みと進捗保存失敗を確認した。スタブ呼出中の DB 取引・使用中の接続はゼロ。実行 ID を変えても同一条件の成功・未確定は再送しなかった。 |
| 起動と終了 | [シェル試験](../../../../ha-batch/src/test/shell/test_ai_health_analysis.py)で引数、Job への受渡し、競合時の終了値50、Compose の終了値の伝播を確認した。 |

専用 MySQL で DB・共通業務・Batch の結合試験65件、WSL でシェル試験12件が成功した。さらに Java を別プロセスで起動し、`WEEKLY` の該当者0件で終了値0、`MONTHLY` の処理上限設定不備で終了値5を確認した。

専用 MySQL の合成データとスタブを使用した。AWS の定期起動と監視設定は #1406 で定義済み。実通信と総合確認は #1407 で扱う。

## Dashboard の検証記録

[TOP](../../03_design/01_dashboard/設計書_1.0.ログイン機能.md) と [1.14.1〜4 の画面](../../03_design/機能一覧.md#ai健康分析の画面)を #1403 の共通処理に接続した。利用の同意、定期分析の有効化、手動実行を別の操作にした。実行時には確認した期間末日と同意世代を照合する。設定の保存までが #1404 の対象で、定期起動は #1405 で扱う。

| 条件 | 確認箇所 |
| --- | --- |
| AC-01・07 | [MockMvc](../../../../ha-dashboard/src/test/java/jp/co/ha/dashboard/config/DashboardCsrfWebTest.java) で未確認の送信と二重送信を拒否し、本人の21件を20件と1件に分けて検索。ログイン・TOP・区分選択・一覧・詳細の照会で生成処理を呼ばないことと、停止後は TOP で非表示、履歴で参照可能なことを確認する。 |
| AC-03〜07 | [Playwright](../../../../ha-dashboard/e2e/dashboard.spec.ts) で週間・月間、栄養の集計と PFC、再利用、再読込、長文の折り返し、ダークモードと設定変更を検査する。 |
| AC-07・09・12 | CSRF、本人以外のID、スクリプトを含む架空の回答、TOP の照会失敗を検査。[画面用 Service](../../../../ha-dashboard/src/test/java/jp/co/ha/dashboard/aihealth/service/AiHealthDashboardServiceTest.java) で日次上限、月間予算、回答不正、通信失敗、未確定時の案内と生成停止中の操作を検証する。 |
| AC-10・11 | [実行試験](../../../../ha-business/src/test/java/jp/co/ha/business/aihealth/service/AiHealthAnalysisServiceTest.java) と [専用 MySQL](../../../../ha-business/src/test/java/jp/co/ha/business/component/AiHealthUsageMySqlTest.java) で期間・同意世代の変更、上限別の判定と予約拒否を確認する。 |

- Windows の Git Bash、Maven 3.10.3、Corretto 25.0.2+10 で `bash ha-tools/scripts/verification/java.sh --verbose --all` が終了コード0。ビルド成果物とブラウザー試験の競合を避け、ソースの一致を確認したコピーで実行した（`target/1404repo/target/verification/java.zsxf7s`）。実行 JDK は[検証版](../../../../ARCHITECTURE.md#技術スタック) 25.0.5.1+2 と異なる。
- 全7モジュールの JUnit 1,539件（ArchUnit 25件を含む）が成功し、失敗・スキップ0件。フィールド名、メソッド順、コンストラクターの公開範囲を修正し、Checkstyle 0件、SpotBugs は既知99件のみ。JaCoCo は全モジュールで基準を満たし、行・分岐は ha-dashboard 97.49%・88.67%、ha-business 91.32%・94.32%。
- Dashboard は型検査、ESLint、フロントの単体9件と Vite ビルドが成功。Chromium・Firefox・WebKit の PC・タブレット・スマートフォン各22件、計198件で失敗・スキップ0件（`ha-dashboard/target/playwright.xml`、`target/1404-e2e-verified.log`）。WebKit で食事の保存完了前に次画面へ進めたため、栄養管理で摂取量を確認した後に分析し、両画面の値を照合する手順にした。WebKit のスマートフォン幅で利用停止後の履歴表示を確認できないことがあり、TOP のグラフ描画、履歴への遷移、履歴件数を順に検証した。初回に失敗した登録フォーム試験は同じ検査のまま再実行で成功した。
- 専用 MySQL `9.7.4.1-work3g.1` の結合試験は ha-db 32件、ha-business 20件が成功し、失敗・スキップ0件（`target/1404-integration-verify.log`）。回復メールの競合試験で一度、送信候補を取得できなかった。同一ソースで全件を再実行した際は再現せず、原因は未特定。
- 架空の記録とスタブを使い PC・スマートフォンで24枚を撮影した。[撮影用の設定](../../../../ha-dashboard/src/test/java/jp/co/ha/dashboard/DashboardPlaywrightIT.java)で同意日時と分析日時を撮影当日の日本時間の正午にそろえ、画面変更を含む20枚（新規10枚、更新10枚）を設計書に反映した。同日中に同じ条件で再撮影し、20枚すべての一致を確認した。BMI・標準体重の説明は背景の日付のみの差分だったため4枚の原本を維持した。
- Node.js 26.15.1・npm 12.2.3 で HA Docs の単体64件、静的生成261経路、生成物検査6件が成功した。開発・静的配信とも Chromium で12ページの直接表示、検索、再読込、20枚の画像と拡大・復帰を確認した。PC幅1440pxはライト、スマートフォン幅390pxはダークで検査した。配信画像の内容は原本と一致し、各 PNG は画像データと必須のヘッダー・終端だけを含む。生成時に CSS の非推奨設定、プラグイン処理時間、Nitro の外部依存解決に関する警告がある。
- ブラウザー3種で実際の確認フォームと共通の送信制御を使い、処理中の操作抑止、45秒後の履歴案内と再送防止、履歴復帰後の操作再開を検証した（`target/1404-delay.log`）。
- 変更した Java 19ファイルの Javadoc は終了コード0。テストの暗黙のコンストラクターに関する警告10件を確認した（`target/1404-javadoc.log`）。Dashboard の npm 監査は全重要度0件、終了コード0（`target/1404-audit.json`）。
- [セッション設定試験](../../../../ha-dashboard/src/test/java/jp/co/ha/dashboard/config/DashboardConfigTest.java) が旧キーを参照していた。既存の設定と Spring Boot 4.2.1 の設定メタデータに合わせ、検査するキーを `server.request.header.forwarded.strategy` に修正した。3プロファイルすべてで期待値 `none` を維持した。

実機での操作、AWS への反映、Bedrock 実通信と料金・推論品質の実測は行っていない。国内経路と実効権限を含む構成・実環境の検証は #1406・#1407 で扱う。

## 実行と履歴の検証記録

2026-12-31、#1403。[共通実行と本人照会](../../03_design/00_共通仕様/AI健康分析の実行と履歴.md)を手動・定期から呼べるようにした。既存の8表と通信・集計・同意・精算を利用する。利用停止後はTOP表示を止め、期限内の履歴は本人のみ参照できる。保持日数・月数は設定値とし、運用開始前の判断事項に残す。

| 条件 | 実装と確認方法 |
| --- | --- |
| AC-01・06・07 | [実行試験](../../../../ha-business/src/test/java/jp/co/ha/business/aihealth/service/AiHealthAnalysisServiceTest.java)と[専用MySQL](../../../../ha-business/src/test/java/jp/co/ha/business/component/AiHealthAnalysisMySqlTest.java)で同意、別人・別モード、期間、ページ、最新と詳細、検証済み本文の限定、停止と再同意を確認。 |
| AC-08・10・11 | 同一条件の手動・定期を別接続で競合させ、予約・通信・精算は1件。外側の取引を拒否し、通信中の取引と接続の保持がないことを確認。予約前後の拒否、送信許可前後の中断、タイムアウト、回答不正、精算・保存の失敗と[復旧](../../../../ha-business/src/test/java/jp/co/ha/business/aihealth/service/AiHealthRecoveryServiceTest.java)を検証。 |
| AC-13 | [元記録の失効](../../../../ha-business/src/test/java/jp/co/ha/business/db/crud/AiHealthInvalidationServiceTest.java)、変更後の再分析、退会時の本文消去・保留、[パージ](../../03_design/03_batch/設計書_3.10.データパージバッチ.md)の順序と親行の削除条件を確認。 |

- 専用 MySQL `9.7.4.1-work3g.1` で `mvn -f ha-pom/pom.xml -pl :ha-business -am test -P local -Dgroups=integration -Dha.mysql.integration=true` が終了コード0。ha-db 32件と ha-business 20件が成功し、失敗・スキップは0件。記録は `target/1403-integration.log`。処理中断は予約直後・送信許可直後で処理を止め、時計を翌日にした別のアプリケーションから復旧した。保存障害は専用DBの検査制約で再現した。
- 所有者を指定しない測定日変更を専用MySQLで再検証。食事・運動の変更前後、栄養目標の適用日と登録失敗時の失効有無を検査し、業務・API・パージの関連46件に成功。記録は `target/1403-recheck.log`。この件数は全体試験と重複する。
- 変更したJava 43ファイルの Javadoc 検査は終了コード0。暗黙のコンストラクターに関する警告20件を `target/1403-javadoc.log` で確認した。
- Node.js 26.15.1・npm 12.2.3 で HA Docs の単体64件、静的生成257経路、生成物検査6件が成功。Chromiumで変更に関係する12ページの直接表示、検索からの遷移、幅390pxでの再読込と横幅を確認。生成時にCSSの非推奨設定、プラグインの処理時間とNitroの外部依存解決に関する警告がある。
- `bash -n ha-batch/docker/data_purge.sh` と Compose 定義の `config --quiet` が成功。引数と排他は従来どおり。パージは専用DBの業務処理とTaskletの試験で確認した。

- Windows の Git Bash、Maven 3.10.3、Corretto 25.0.2+10 で `bash ha-tools/scripts/verification/java.sh --verbose --all` が終了コード0。実行JDKは[検証版](../../../../ARCHITECTURE.md#技術スタック) 25.0.5.1+2 と異なる。7モジュールの JUnit 1,517件（ArchUnit 25件を含む）が成功し、失敗・スキップは0件。Checkstyle 0件、SpotBugs は既知99件のみ。JaCoCo はすべての下限を満たし、行・分岐は ha-business 91.51%・94.47%、ha-db 99.23%・100%、ha-batch 93.98%・90.65%。
- 循環依存は[測定値の統計と目標判定](../../../../ha-business/src/main/java/jp/co/ha/business/measurement/calculator/MeasurementCalculator.java)の共用で解消した。APIのテスト用依存と静的解析の指摘を修正した。検証中のクラス再生成と npm ci の競合があったため、作業ツリーと2,596ファイルの一致を確認したコピーで全体を再実行した。記録は `target/1403repo/target/verification/java.moxlzH`。元の作業ツリーでも Dashboard の依存を既存ロックから復元し、型検査、Lint、9件のテストとビルドが成功した。npm 監査は144パッケージで全重要度0件、終了コード0（`target/1403-dashboard-ci2.log`）。

Bedrock実通信、AWSへの反映、運用データの削除は未実施。画面と定期Jobは #1404・#1405、実環境での権限・料金・品質と総合確認は #1406・#1407 が担当する。

## 生成と回答検証の検証記録

2026-12-31、#1402。[生成と回答検証](../../03_design/00_共通仕様/AI健康分析の生成と回答検証.md)の対象は手動・定期に共通の業務処理。#1403 が受付と保存を担当する。DB の8項目の型に合わせ、体組成の分析文は必須とし、測定値がなければ送信前に止める。

| 条件 | 実装と確認方法 |
| --- | --- |
| AC-06 | [生成試験](../../../../ha-business/src/test/java/jp/co/ha/business/aihealth/service/AiHealthGenerationServiceTest.java)で週月、スタブ、上界、通信例外と再送防止を確認。[回答試験](../../../../ha-business/src/test/java/jp/co/ha/business/aihealth/service/AiHealthResponseValidatorTest.java)で複数の有効な文の選択、体組成・目標・筋トレ・食事・PFC、欠測、途中終了、形式と内容の不正を検査。 |
| AC-09 | [集計試験](../../../../ha-business/src/test/java/jp/co/ha/business/aihealth/service/AiHealthAggregationServiceTest.java)で個人識別情報、自由入力の命令、内部ID・日付と入力識別値が送信内容にないことを確認。受信本文を除いて停止理由と費用情報を渡す。 |

- Windows の Git Bash、Maven 3.10.3、Corretto 25.0.2+10 で `bash ha-tools/scripts/verification/java.sh --all` が終了コード0。7モジュールの JUnit 1,484件（ArchUnit 25件を含む）がすべて成功。実行 JDK は[検証版](../../../../ARCHITECTURE.md#技術スタック) 25.0.5.1+2 と異なる。記録は `target/verification/java.Qu56ij`。
- [通信結果の使用量](../../../../ha-common/src/test/java/jp/co/ha/common/aws/AwsBedrockComponentTest.java)と[スタブの欠測](../../../../ha-common/src/test/java/jp/co/ha/common/aws/impl/StubBedrockClientTest.java)の試験を2件追加し、`ha-common` を同じ品質プロファイルで再検証。終了コード0、303件成功。最新の7モジュールの合計は1,486件、失敗・スキップ0件。Checkstyle 0件、SpotBugs は既知99件のみ。JaCoCo の全下限を満たし、行・分岐は ha-common 91.43%・87.48%、ha-business 90.89%・94.92%。記録は `target/1402-common.log`。
- 初回の静的解析で見つかった設定値の null 判定3件と Javadoc の引数説明4件を修正し、未設定時の試験を追加。変更した Java 17ファイルの Javadoc 検査は終了コード0、暗黙のコンストラクターにコメントがない旨の警告8件。
- 専用 MySQL `9.7.4.1-work3g.1` で `mvn -f ha-pom/pom.xml -pl :ha-business -am test -P local -Dgroups=integration -Dha.mysql.integration=true` が終了コード0。ha-db 32件・ha-business 19件が成功、失敗・スキップ0件。[2タスクの競合試験](../../../../ha-business/src/test/java/jp/co/ha/business/component/AiHealthUsageMySqlTest.java)で送信許可は1件、取引内の通信は0件、取引外の通信は1件。形式不正の本文を破棄し、モックが返した使用量を一度だけ精算した。記録はローカルの `target/1402-integration.log`。
- Node.js 26.15.1・npm 12.2.3 で HA Docs の単体64件、静的生成256経路、生成物検査6件が成功。Chromium で公開記事10件の直接表示、本文検索から新設計書への遷移、幅390pxでの再読込と横幅を確認。生成時に CSS の非推奨設定と Nitro の外部依存解決に関する警告がある。
- Dashboard の npm audit は終了コード0、Critical・High・Moderate・Low・Info・重要度不明は各0件。修正・例外なし。記録はローカルの `target/1402-dashboard-audit.json`。

実通信、トークン上界のモデル別の実測、生成品質・棄却率と Guardrails の評価は未実施。入力上界の根拠が未設定のため実通信による健康分析は停止する。手動と定期の実行管理、画面と履歴、AWS 環境での照合は #1403〜#1407 の対象。

## 同意と利用制限の検証記録

2026-12-31、#1401。[同意と利用制限](../../03_design/00_共通仕様/AI健康分析の同意と利用制限.md)を手動・定期で共用する。既存8表を利用し、スキーマ、ライブラリ、API の変更はない。

| 条件 | 実装と試験 |
| --- | --- |
| AC-01 | [同意の試験](../../../../ha-business/src/test/java/jp/co/ha/business/aihealth/service/AiHealthConsentServiceTest.java)で未同意、旧版、再同意と定期の別世代を確認。停止・再同意後と定期の再有効化後に旧試行を取り消す。 |
| AC-08・10 | [利用枠の試験](../../../../ha-business/src/test/java/jp/co/ha/business/aihealth/service/AiHealthUsageServiceTest.java)で本人・全体・定期、入力・出力の境界、上限一致、月の未照合・予算不足、設定停止を確認。[料金の試験](../../../../ha-business/src/test/java/jp/co/ha/business/aihealth/service/AiHealthUsagePolicyTest.java)で2モデルの試算、料金改定、重複期間、追加額と小数精度を検証。 |
| AC-10・11・13 | [精算の試験](../../../../ha-business/src/test/java/jp/co/ha/business/aihealth/service/AiHealthSettlementServiceTest.java)で回答破棄、未課金、保留、最大額、スタブを分離。[専用 MySQL](../../../../ha-business/src/test/java/jp/co/ha/business/component/AiHealthUsageMySqlTest.java)で2タスクの同時同意・予約・送信許可・精算、本人5回／全体100回、定期の上限と世代、未送信の再予約、月越しの精算、超過後の受付停止を検証。 |

- Windows の Git Bash で `bash ha-tools/scripts/verification/java.sh --all` を実行し、終了コード0。全7モジュールの JUnit 1,456件（ArchUnit 25件を含む）が成功、失敗・スキップ0件。Checkstyle 0件、SpotBugs は既知99件のみ。JaCoCo は全下限を満たし、行・分岐は ha-common 91.35%・87.20%、ha-db 99.23%・100%、ha-business 90.26%・95.00%。記録はローカルの `target/verification/java.U5ayIw`。実行 JDK は Corretto 25.0.2+10 で、[技術スタック](../../../../ARCHITECTURE.md#技術スタック)の検証版 25.0.5.1+2 とは異なる。
- 初回の SpotBugs 指摘を受け、出力上限が未設定のときは数値変換前に受付を止めるよう修正し、試験を追加して再検証した。変更した Java 20ファイルの Javadoc 検査は終了コード0。テスト6クラスと BusinessConfig の暗黙のコンストラクターにコメントがない旨の警告7件。
- 専用 MySQL `9.7.4.1-work3g.1` で `mvn -f ha-pom/pom.xml -pl :ha-business -am test -P local -Dgroups=integration -Dha.mysql.integration=true` を実行し、終了コード0。ha-db 32件、ha-business 19件が成功、失敗・スキップ0件。全体上限到達の試験と定期の試験で利用日を分け、各条件を独立して確認した。Flyway の検証済み上限は MySQL 9.4 で、9.7 の使用と既存の日付区切り文字に警告がある。記録は `target/1401-integration.log`。
- HA Docs は単体64件、静的生成255経路、配信物の検査6件に成功。Chromium で公開記事10件を開き、本文検索から同意と利用制限への遷移、幅390pxでの再読み込みと横幅を確認した。
- Dashboard の npm audit（npm 12.2.3）は終了コード0。Critical・High・Moderate・Low・Info・重要度不明は各0件。修正と例外対応は不要。記録は `target/1401-dashboard-audit.json`。

通信、画面・定期 Job、退会時の呼び出し、通知、実際の請求照合は後続。#1401 は Bedrock を呼び出さない。

## 集計の検証記録

2026-12-31、#1400。[共通集計](../../03_design/00_共通仕様/AI健康分析の集計.md)は有効な健康情報が1日以上ある場合を対象にする。期間末より後に登録・更新した現在の目標で過去を評価しない。新たなテーブル、依存、外部 API、画面の変更はない。

| 条件 | 実装と試験 |
| --- | --- |
| AC-02 | [期間計算](../../../../ha-business/src/main/java/jp/co/ha/business/aihealth/dto/AiHealthAnalysisPeriod.java)と[時計を固定した試験](../../../../ha-business/src/test/java/jp/co/ha/business/aihealth/dto/AiHealthAnalysisPeriodTest.java)で日本の午前0時、月末・年越し・閏日、7日・30日と直前期間、予定日再実行、範囲外を検証。 |
| AC-03 | [日別最終値](../../../../ha-db/src/test/java/jp/co/ha/db/mapper/MapperMySqlTest.java)で本人・削除・翌日0時・同時刻の優先順、同じ行の腹囲を確認。[集計試験](../../../../ha-business/src/test/java/jp/co/ha/business/aihealth/service/AiHealthAggregationServiceTest.java)で前期間のみ、単日、任意指標の欠測、目標の時点・増減・基準なしを検証。 |
| AC-04 | [運動の計算試験](../../../../ha-business/src/test/java/jp/co/ha/business/workout/calculator/WorkoutCalculatorTest.java)と集計試験で時間の重複、同じ実績の筋トレ、同日複数実績、自重、負荷量と前期間差を検証。 |
| AC-05 | [期間指定](../../../../ha-business/src/test/java/jp/co/ha/business/food/service/NutritionServiceTest.java)と[主要6成分の試験](../../../../ha-business/src/test/java/jp/co/ha/business/aihealth/calculator/AiNutritionCalculatorTest.java)で未記録・特殊値・PFC・目標の変更と解除、丸めを検証。[専用 MySQL](../../../../ha-business/src/test/java/jp/co/ha/business/component/MealMySqlTest.java)で食数と明細数、別人・削除・期間外、食品の全件洗い替え前後の週間・月間の一致を確認。 |
| AC-09・11 の集計部分 | [送信候補](../../../../ha-business/src/main/java/jp/co/ha/business/aihealth/dto/AiHealthAnalysisInput.java)の JSON を照合。日付・識別子・自由入力・内部の入力識別値を除外し、同じ期間の手動と翌日の定期で入力が一致、食事の更新で識別値が変わることを確認。[SQL 契約](../../../../ha-db/src/test/java/jp/co/ha/db/mapper/AiHealthAnalysisSqlTest.java)でログ抑止と取得型の文字列化を検証。 |

- Windows の Git Bash から `bash ha-tools/scripts/verification/java.sh --all` を実行し、終了コード0。全7モジュールで JUnit 1,423件（ArchUnit 25件を含む）成功、失敗・スキップ0件。Checkstyle 0件、SpotBugs は既知99件のみ。JaCoCo は全下限を満たし、ha-db は行99.23%・分岐100%、ha-business は行89.73%・分岐95.25%。[検証手順](../../../verification.md)に沿った実行記録はローカルの `target/verification/java.7cRNxu` にある。
- 初回の ha-db の行カバレッジ不足に対し、取得型の文字列化で元データを表示しない試験を追加した。Checkstyle が指摘したメソッドの順序とテストの変数名を修正して全体を再検証した。変更した Java 28ファイルの Javadoc 検査は終了コード0。テストクラスの暗黙のコンストラクターにコメントがない旨の警告10件。
- 専用 MySQL `9.7.4.1-work3g.1` で `mvn -f ha-pom/pom.xml -pl :ha-business -am test -P local -Dgroups=integration -Dha.mysql.integration=true` を実行。ha-db 32件、ha-business 18件が成功し、失敗・スキップ0件。Flyway は MySQL 9.7 が検証済み上限9.4を超えると警告した。スキーマ変更はない。
- `npm --prefix ha-dashboard run test:e2e:prebuilt` は終了コード0。[既存画面の回帰試験](../../../../ha-dashboard/e2e/dashboard.spec.ts)は Chromium・Firefox・WebKit の各ブラウザーで PC・タブレット・スマートフォンの3幅を確認。`ha-dashboard/target/playwright.xml` で各21件、計189件の成功と、TOP・期間分析、体組成と目標、運動、食事、栄養のシナリオが全9通りで実行されたことを確認した。
- HA Docs は単体64件、静的生成254経路、配信物の検査6件に成功。Chromium で更新した8記事を直接開き、本文検索から集計仕様への遷移、幅390pxでの再読み込みと横幅を確認した。
- Dashboard の npm audit（npm 12.2.3）は終了コード0。Critical・High・Moderate・Low・Info・重要度不明は各0件。修正と例外対応は不要。検査結果はローカルの `target/issue1400-dashboard-audit.json` にある。

分析画面、定期 Job、実際の送信と保存、料金、推論の品質・トークン上限は後続の検証対象。#1400 から Bedrock は呼び出さない。

## 永続化の検証記録

2026-12-31、#1399。料金・期限の具体値を固定せず、[要件](spec.md#受入条件)と[論理設計](../../02_basic-design/07_common/AI健康分析.md#db論理設計)にある8表を追加した。実通信の使用量・費用・送信段階は試行単位で保存する。本人の詳細は本体に現在の試行を結合する。スタブは実通信の台帳に含めない。

| 条件 | 実装と検証 |
| --- | --- |
| AC-01 | [同意と本人の試験](../../../../ha-db/src/test/java/jp/co/ha/db/mapper/AiHealthAnalysisMySqlTest.java)で行なし、初回の定期無効、設定世代、停止・再同意、旧文面、未削除の記録と終了日時の境界、再同意後の旧応答拒否を確認。 |
| AC-06・07・08・09 | [SQL 契約](../../../../ha-db/src/test/java/jp/co/ha/db/mapper/AiHealthAnalysisSqlTest.java)と専用 DB で8キーの形式、文字数、モード分離、他人の取得・更新拒否、同時刻21件のページ境界、定期所有権の回収、結果型の文字列化を確認。共通設定は新規8 Mapper のログを抑止する。 |
| AC-10・11 | [更新順](../../../../ha-business/src/test/java/jp/co/ha/business/db/crud/AiHealthLedgerServiceTest.java)と[専用 DB の取引](../../../../ha-business/src/test/java/jp/co/ha/business/component/AiHealthLedgerMySqlTest.java)で別接続の同時受付・最後の予算、失敗・無効化後の再試行、日・月境界、料金版切替、最小単位、枠競合時の全体取消、未送信の解放、送信後の保留と一度だけの精算を検証。 |
| AC-13 | [移行試験](../../../../ha-db/src/test/java/jp/co/ha/db/mapper/AiHealthAnalysisMigrationTest.java)で新規版追加前に対象版なしの失敗を確認。追加後は V1.0.17 の架空利用者を保持し、移行1本・再適用0本、同意と予算0件・初期枠1件。新規構築でも本文失効、親削除の拒否、子からの削除、匿名の月次合計の維持を確認。 |

- 専用 MySQL `9.7.4.1-work3g.1` で `mvn -f ha-pom/pom.xml -pl :ha-business -am test -P local -Dgroups=integration -Dha.mysql.integration=true` を実行。ha-db 31件、ha-business 18件が成功し、失敗・スキップは0件。
- `EXPLAIN ANALYZE` で本人の成功履歴900件、処理中1件を使い、他の100人の履歴と利用明細を各5,000件加えた場合も確認。明細が空だと最新1件のために900件を外部結合して並べ替えていたため、先に本人の最新IDを選ぶ SQL に変更した。修正後は最新IDと履歴で `IDX_AI_LATEST`、期限切れ検索で `IDX_AI_EXPIRY` を使用し、明細の有無を問わず並べ替えなし。
- 初回の単体試験でページ指定のバインド順の誤りを検出。SQL の `LIMIT`・`OFFSET` と照合してテストを修正し、専用 DB でも2ページ目を確認した。SpotBugs が指摘した依存オブジェクトの公開範囲4件はコンストラクターをパッケージ内に限定し、Spring の取引で動作を確認した。
- HA Docs は単体64件、静的生成253経路、配信物の検査6件に成功。Chromium で更新した8記事の直接表示、ER図2点、本文検索、幅390pxでの再読み込み、テーブル一覧の追加93列を確認した。
- 最新取得の SQL 修正後、DB の構成・Mapper 契約と SQL、専用 MySQL の再検証46件が成功。精算した実通信相当の最新結果が、料金・トークン数を含めて本人の詳細と一致した。Flyway は MySQL 9.7 が検証済み上限9.4を超えると警告した。dev 適用前には対象版で移行・復旧手順を確認する。
- 最終版で `bash ha-tools/scripts/verification/java.sh --verbose --all` が終了コード0。7モジュールの JUnit 1,411件が成功、失敗・スキップ0件。ArchUnit 25件に `DbArchitectureTest` 2件を含む。Checkstyle 0件、SpotBugs は既知99件のみ。JaCoCo は全下限を満たし、ha-db は行99.09%・分岐100%、ha-business は行89.33%・分岐95.34%。変更した Java 31ファイルの Javadoc 検査は終了コード0。テストの暗黙コンストラクターにコメントがない旨の警告5件。
- 同じ検証で Dashboard の npm audit（npm 12.2.3）は終了コード0。Critical・High・Moderate・Low・Info・重要度不明は各0件、修正・例外対応なし。実行時の記録はローカルの `target/verification/java.BRKFmD`、`target/ai1399-integration.log`、`target/ai1399-last.log`、`target/ai1399-dashboard-audit.log`。

実行経路の接続、利用上限・単価の判断、回答内容の安全性検証、退会とパージの業務連携は #1401〜#1403。保存日数、停止後の画面動作は [判断事項](spec.md#実装前の判断事項) のままとした。既存開発 DB と dev RDS への適用・復元、実通信、料金の実測は実施していない。

## 設定とスタブの検証記録

2026-12-30、#1398。[Dashboard](../../../../ha-dashboard/src/main/java/jp/co/ha/dashboard/Application.java) と [Batch](../../../../ha-batch/src/main/java/jp/co/ha/batch/Application.java) に限定して [BedrockConfig](../../../../ha-common/src/main/java/jp/co/ha/common/config/BedrockConfig.java) を取り込んだ。実通信を指定して数値の変換に失敗した場合も、既存のアプリを起動し、新規生成だけを停止する。

| 条件 | 確認した範囲 |
| --- | --- |
| AC-06 | スタブの8キー、型、文字数・配列件数、単一テキストと `end_turn` を検査。HTTP モックでデータ不足、不正 JSON、空回答、途中終了、タイムアウト、スロットリングを再現した。異常応答の選択はテスト内だけに置いた。 |
| AC-10 | スタブ応答は `stub=true`、入力・出力・合計トークン0、AWS リクエスト ID なし。認証取得・SDK 生成・実送信なし。実通信枠と費用台帳への計上制御は #1399・#1401 で検証する。 |
| AC-12 | 設定追加前に local と dev の既定値が未定義で2件失敗することを確認。追加後は local スタブ、dev 停止、両環境の明示的切り替え、モデル・温度・通信設定、JUnit・CI・CodeBuild の実通信拒否、設定不備時の起動を確認した。 |
| 設定の管理場所 | `aws.bedrock` の10項目を共通・環境別 YAML に集約。変更前はシェルに残った無効化指定で local が停止した。変更後は旧環境変数があってもスタブで起動し、必須の通信設定が欠けた場合は Java 側で補完せず実通信を停止することを確認した。 |
| 開発環境 | PowerShell から [確認ツール](../../../../ha-tools/bedrock/BedrockCheck.java) で YAML を切り替え、STUB・STOPPED・REAL（送信なし）、設定不備、CI、スタブ復帰を検査。Windows と WSL2 の Compose 5.8.1 で `config --quiet` に成功。Windows の解決結果で全サービスに旧環境変数がなく、Dashboard・Batch で `AWS_PROFILE`、local と読み取り専用マウントが維持されることを確認した。 |

Windows の Git Bash、JDK 25.0.2、Maven 3.10.3、Node.js 26.15.1、npm 12.2.3 を使用した。

- 初回の静的解析で Checkstyle 3件と SpotBugs 1件を検出。フィールド名・メソッド順・設定バインド結果の null 判定を修正した。YAML への集約後に `bash ha-tools/scripts/verification/java.sh --all` を再実行して終了コード0。7モジュールの JUnit 1,400件成功、失敗・スキップ0件。ArchUnit 25件、4アプリの起動試験を含む。Checkstyle 0件、SpotBugs は既知99件のみ。JaCoCo は全下限を満たし、ha-common は行91.52%、分岐87.45%。
- Dashboard と Batch の配布用 JAR で local・dev が `common.yml` を取り込み、同梱された共通・環境別 YAML 3ファイルがソースと一致することを確認した。
- Dashboard の npm audit は終了コード0、全重要度で検出0件。変更した Java 16ファイルの Javadoc 検査は終了コード0、暗黙のコンストラクターにコメントがない旨の警告14件。
- HA Docs の単体テスト63件、静的生成252ルート、配信物テスト6件が成功。Chromium で変更6記事の直接表示と、通信設計の検索・遷移・幅390pxの再読込を確認。生成時の警告は #1396 と同じ3種。

Eclipse・VS Code の実機起動と既存開発 DB を使う常駐サービスの再起動は行っていない。有料の `--invoke`、AWS の変更、IAM・推論品質・料金の実測は未実施。保存済み履歴の停止中の照会は #1403・#1404、AWS 上での確認は #1406・#1407 で実施する。

## 通信部品の検証記録

2026-12-30、#1397。[実装と設定](../../03_design/00_共通仕様/Bedrock通信.md)は [ha-common](../../../../ha-common/pom.xml) に限定した。Maven の実効 POM と依存ツリーで `bedrockruntime` と `apache5-client` が親 BOM の 2.61.9 に揃うことを確認した。

| 条件 | 確認できた範囲 |
| --- | --- |
| AC-06 | モデル ID と推論プロファイル ID、システム文、ユーザー発言、出力上限、温度の指定・省略を検査。空・複数・非テキスト・途中終了でも停止理由と取得できた使用量を保持し、欠測とゼロを区別した。AWS リクエスト ID は模擬応答のヘッダーと一致した。 |
| AC-09 | DTO の文字列化・共通ロガー、SDK 例外の原因と詳細、標準出力・標準エラー、SDK と HTTP のログ設定を検査。検査用の本文・認証値・例外文が出力されなかった。 |
| AC-11 | SDK の HTTP 層を差し替えて送信回数を計測。ThrottlingException は既定1回、上限2なら計2回。上限3でもソケットタイムアウト、408、500、503、ModelNotReady、権限拒否は各1回。通信部品は SDK の外で再試行しない。 |
| AC-12 | 無効・未指定・スタブ選択では実通信部品を登録しない。Spring での設定バインド、初回生成、再利用、終了処理、認証失敗、既存の local・dev 認証方式を検証した。 |

Windows の Git Bash、JDK 25.0.2、Maven 3.10.3、Node.js 26.15.1、npm 12.2.3 で検証した。

- `bash ha-tools/scripts/verification/java.sh --all` は終了コード0。JUnit 1,367件成功、失敗・スキップ0件。全7モジュールの ArchUnit 25件（CommonArchitectureTest 3件）、4アプリの起動と既存の AWS 連携の試験を含む。Checkstyle 0件、SpotBugs は既知99件のみ。JaCoCo は全モジュールの下限を満たし、ha-common は行91.30%、分岐87.24%。
- 変更した Java ファイルの Javadoc 検査は終了コード0。テストクラス4件の暗黙コンストラクターにコメントがない旨の警告。Dashboard の npm audit は終了コード0、検出0件。
- HA Docs は単体テスト63件、静的生成252ルート、配信物テスト6件が成功。Chromium で記事の直接表示・再読込・本文検索・目次・前後リンクと幅390pxでの表示を確認した。生成時の警告は #1396 と同じ3種。

Bedrock への接続、AWS の変更、課金や推論品質の実測は行っていない。スタブと環境別の設定は #1398、料金制御と回答検証は #1401・#1402、国内経路・AWS 側のログと権限は #1406・#1407 で確認する。

## 設計資料の検証記録

2026-12-30、#1396。公開範囲は要件・基本設計・詳細設計の原本。1350 の3資料は個別掲載リストに登録せず、リポジトリで管理する。機能の受入試験は未実施。

| 対象 | 実施内容と結果 |
| --- | --- |
| 要件と費用 | 13件の要件IDと AC、担当 Issue、変更予定箇所、検証項目を照合。完了は #1396 だけ。既存の集計表にあった Dashboard・API・Batch の件数差を明細から再集計し、個々の実装状況は維持した。東京の料金表から両モデルの標準・上限の4行を再計算した。 |
| HA Docs | WSL に Node.js がないため Windows 上で Node.js 26.15.1、npm 12.2.3 を一時使用。`npm --prefix ha-docs test` は相対リンク・Mermaid 検査を含む63件成功。`npm --prefix ha-docs run generate` は251ルート生成、`node --test ha-docs/tests/static/output.test.mjs` は6件成功。 |
| 配信と表示 | 配信用の本文・検索データ・メニューを調べ、要件・基本設計を収録し、計画3資料の本文と個別ルートを含めないことを確認。ローカルの Chromium で両記事の直接表示、再読込、検索、前後リンク、目次、図8点の描画、幅390pxでの横はみ出しなしを確認した。 |
| 生成時の警告 | Nuxt の css.devSourcemap の非推奨、バンドル時のプラグイン処理時間、cache-driver.mjs の外部依存扱い。生成・配信検査と対象記事の表示は成功。設定やバージョンは変更していない。 |

`specification-driven` を使用。GitHub MCP で親と子の計13件、AWS Documentation でモデル・推論・監視・権限、Spring Docs で Step とトランザクション、Context7 で AWS SDK v2 の試行数、Terraform で AWS Provider 6.75.0 の Scheduler、Docker でローカルの稼働状況を確認した。SDK の版と既存の利用方法はリポジトリでも照合した。モデル単価は公開料金表による試算で、AWS アカウントへの接続、推論、課金の実測は行っていない。
