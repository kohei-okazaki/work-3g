# AI健康分析の実装計画

[仕様と受入条件](spec.md) ・ [実装順と試験項目](tasks.md) ・ [基本設計](../../02_basic-design/07_common/AI健康分析.md) ・ [要件追跡](../../01_requirements/要件トレーサビリティ.md#ai健康分析)

**#1396 は設計まで。** 2026-12-30、基点 `48c4d3233`。#1397 で[共通通信](../../03_design/00_共通仕様/Bedrock通信.md)、#1398 で[スタブと実通信の切り替え](../../../../ha-tools/bedrock/README.md)を実装した。#1399 では [永続化と移行手順](../../03_design/00_共通仕様/AI健康分析の永続化.md) を追加した。#1400 で[共通集計](../../03_design/00_共通仕様/AI健康分析の集計.md)と送信用 DTO を追加した。#1401 で[同意と利用制限](../../03_design/00_共通仕様/AI健康分析の同意と利用制限.md)を実装した。#1402 で[生成と回答検証](../../03_design/00_共通仕様/AI健康分析の生成と回答検証.md)を追加した。#1403 で[実行と履歴](../../03_design/00_共通仕様/AI健康分析の実行と履歴.md)、失効・復旧とパージを接続した。AWS アカウントの設定、実際の推論、料金や品質の測定は後続で行う。

## 現行構成と変更点

#1404 の [Dashboard](../../03_design/機能一覧.md#ai健康分析の画面)、#1405 の [定期 Job](../../03_design/03_batch/設計書_3.14.週間・月間AI健康分析バッチ.md)、#1406 の [dev 構成](../../../../ha-infra/terraform/README.md#dev-の-ai-健康分析)まで接続した。#1407 は[総合検証と完了判定](tasks.md#総合検証と完了判定)を行い、履歴一覧で同一期間の再集計と分析IDごとの照合 SQL の重複を解消する。外部 API、テーブル、依存、AWS リソースの追加はない。

[構成と依存](../../../../ARCHITECTURE.md)・[親 POM](../../../../ha-pom/pom.xml)の Java 25、Spring Boot 4.2.1、Spring Framework 7.1.1、Spring Batch 6.1.1、AWS SDK for Java v2 BOM 2.61.9、Jackson 3、MyBatis と Flyway を維持する。Spring AI、SDK v1、外部の推論プロキシは導入しない。下表の「現行」はソースとテストの読合せ、「方針」は #1396 からの変更内容と計画を示す。

| 領域と確認先 | 現行 | 方針 |
| --- | --- | --- |
| [AWS 共通部](../../../../ha-common/src/main/java/jp/co/ha/common/aws/)・[クライアント試験](../../../../ha-common/src/test/java/jp/co/ha/common/aws/AwsClientConfigurationTest.java) | 親の AWS BOM と s3・ses・sqs・ssm 等。AwsProperties は `aws` の検証付き設定、AwsAuthComponent#getProvider は LOCAL でプロファイル、DEV で既定チェーン。AwsS3Component はクライアント再利用と終了処理、AwsSesComponent は試行制限、AwsSqsComponent 等は Apache5HttpClient の接続・ソケット設定を持つ。 | #1397 で [ha-common の POM](../../../../ha-common/pom.xml) に `software.amazon.awssdk:bedrockruntime` のみ追加。親の管理版と認証処理を維持し、通信設定を独立させた。 |
| [TOP 処理](../../../../ha-dashboard/src/main/java/jp/co/ha/dashboard/login/service/LoginService.java)・[集計業務](../../../../ha-business/src/main/java/jp/co/ha/business/login/)・[試験](../../../../ha-business/src/test/java/jp/co/ha/business/login/calculator/HealthAnalysisCalculatorTest.java) | LoginOverviewService は具象クラス。graph は直近10件、AnalysisPeriod は7・30・90日、年、任意期間。queryStart は移動平均用に最低29日前まで広げる。HealthAnalysisCalculator は体重・BMI の直前同日数との平均差と、最新日の前暦週・前暦月の最終体重差を別に算出する。 | [測定値の計算](../../../../ha-business/src/main/java/jp/co/ha/business/measurement/calculator/MeasurementCalculator.java)をTOPとAIで共用する。AI は対象内の最後と直前期間を使い、画面用の移動平均、全体の最新行、暦週月差を渡さない。HealthHistoryService の照会・ダウンロードも集計元にしない。 |
| [日次 SQL](../../../../ha-db/src/main/resources/jp/co/ha/db/mapper/HealthInfoMapper.xml)・[Mapper](../../../../ha-db/src/main/java/jp/co/ha/db/mapper/HealthInfoMapper.java)・[MySQL 試験](../../../../ha-db/src/test/java/jp/co/ha/db/mapper/MapperMySqlTest.java) | findDailyMeasurements は2区間の和集合から本人・未削除・同日最終を選び、体重、BMI、体脂肪率、筋肉量を返す。腹囲、元行の ID・更新情報がない。 | 同じ HealthInfoMapper に AI 用の部分取得と DTO を追加。順位・境界条件は同じ。腹囲と識別用の列を内部に限って取得し、既存 DailyMeasurement と利用側の結果を保つ。 |
| [体組成](../../../../ha-business/src/main/java/jp/co/ha/business/dto/BodyComposition.java)・[目標検索](../../../../ha-business/src/main/java/jp/co/ha/business/db/crud/UserHealthGoalSelectService.java)・[変更](../../../../ha-business/src/main/java/jp/co/ha/business/user/service/DashboardUserService.java) | BodyComposition は入力検証・体脂肪量等の算出を担当。健康目標は変更項目だけ基準を取り直し、旧行を無効化。findEnableById は現在の有効行。 | 既存の保存値、基準、achieved を使う。過去の有効目標を日別に復元できる前提を置かない。体脂肪量・除脂肪体重は今回送信しない。 |
| [運動](../../../../ha-business/src/main/java/jp/co/ha/business/workout/)・[試験](../../../../ha-business/src/test/java/jp/co/ha/business/workout/calculator/WorkoutCalculatorTest.java) | WorkoutService#analyze は今日までの任意の1〜366日を受け、WorkoutMapper#findLines と日次計測を読む。WorkoutCalculator は期間内を暦週・月に分け、種目別の最多回数・重量・ボリュームを算出。 | 日付指定 SQL、種目時間の重複除外と重量計算を再利用。週月ラベルの合算による重複を避け、期間全体の日数・実績数・総反復数を追加。画面用の種目名を送らない。 |
| [食事と栄養](../../../../ha-business/src/main/java/jp/co/ha/business/food/)・[保存試験](../../../../ha-business/src/test/java/jp/co/ha/business/food/service/MealServiceTest.java)・[集計試験](../../../../ha-business/src/test/java/jp/co/ha/business/food/service/NutritionServiceTest.java) | MealService は選択時の明細・成分を保存し、MealCalculator は1食分を計算。NutritionService#summary は日、月曜始まりの週、暦月を東京の今日までで切る。MealDetailMapper#countByDate は明細数。 | 期間の決定を分離して既存の countByDate、sumByDateAndStatus、findEffective、NutritionCalculator#summarize を再利用。MealMapper に食数取得を追加。過去の食事は [V1.0.17](../../../../ha-db/src/main/resources/db/migration/V1.0.17__meal_snapshot.sql) の保存値を使う。 |
| [認証設定](../../../../ha-dashboard/src/main/java/jp/co/ha/dashboard/config/DashboardConfig.java)・[TOP](../../../../ha-dashboard/src/main/resources/templates/login/top.html)・[CSRF 試験](../../../../ha-dashboard/src/test/java/jp/co/ha/dashboard/config/DashboardCsrfWebTest.java) | 保護画面はフォーム認証・セッション、全 POST で CSRF 検証。DashboardAuthInterceptor は確認トークンを扱う。 | TOP の AI 欄と本人用画面を追加。既存の登録・照会・期間分析と [一般 API 契約](../../03_design/02_api/openapi.yaml)は変更しない。 |
| [起動シェル](../../../../ha-batch/docker/nutrition_import.sh)・[既存 Job](../../../../ha-batch/src/main/java/jp/co/ha/batch/nutrition/)・[パージ](../../../../ha-batch/src/main/java/jp/co/ha/batch/datapurge/DataPurgeTasklet.java) | local は共通処理、flock、run.id、Compose。食品用の引数検査は d・scheduledTime・run.id とバケットに依存。[パージ](../../03_design/03_batch/設計書_3.10.データパージバッチ.md)はAI健康分析の復旧と子行の整理後に user と api_log を処理する。 | 起動方式と終了判定を再利用。定期分析Jobに専用引数検査、処理単位の再開、DB の多重起動防止を追加する。 |


## 呼出しと環境設定

[全体構成・依存方向](../../02_basic-design/07_common/AI健康分析.md#システム構成) ・ [手動と定期のシーケンス・分岐](../../02_basic-design/07_common/AI健康分析.md#実行と照会) ・ [論理 ER・トランザクション・状態遷移](../../02_basic-design/07_common/AI健康分析.md#db論理設計)

機能パッケージは `aihealth`。既存の [Spring 規約](../../../../.agents/guidelines/spring.md)に沿い、単一実装はコンストラクタ注入の具象 Service とする。責務を次の順に渡す。

1. #1403 の `AiHealthAnalysisService` が両入口の唯一の実行窓口。#1401 の同意確認、#1400 の期間と入力集計、既存結果の判定を順に呼ぶ。本人・内部識別値・同意世代を持つ実行情報と、識別子のない送信 DTO を分ける。
2. #1402 は `prepare` で DTO から版付き要求と上限検査結果を返す。#1403 が受付を確定するときに #1401 の `reserve` を、送信直前に `authorize` を呼ぶ。#1399 は SQL・ロックと、[利用枠と試行の共通書き込み](../../../../ha-business/src/main/java/jp/co/ha/business/db/crud/AiHealthLedgerService.java) を提供する。#1401 が上限・料金と許可の可否を決める。
3. 許可済みの要求に対し #1402 の `generate` が #1397・#1398 の通信契約を一度呼ぶ。回答、検証エラーと課金情報を独立に返す。#1402 は利用枠・実行状態を更新しない。#1403 の確定用 Bean が #1401 の `settle`、`release` または `hold` と、結果の保存または失敗記録を同時に確定する。
4. [TaskletStep](https://docs.spring.io/spring-batch/reference/step/tasklet.html) は通常 execute ごとにトランザクションを張るため、既存のチャンクや JDBC Tasklet をそのまま推論に使わない。#1405 は外側で業務 DB トランザクションを開始しない専用 Step を選び、JobRepository の進捗更新と業務の短いトランザクションを分ける。通信モック内でトランザクション非活性・接続返却を検査する。単なる自己呼出しや外側の接続を残す中断だけに頼らない。

[共通設定](../../../../ha-common/src/main/resources/common.yml)の `aws.region` は東京。既存のタイムアウトと SES の stubflag は別サービス用。[local](../../../../ha-common/src/main/resources/common-local.yml) と [dev](../../../../ha-common/src/main/resources/common-dev.yml) の上書き方式を保つ。`aws.bedrock` の設定型は他アプリの既存 AwsProperties に必須値を増やさない。明示的に Dashboard と Batch のみで推論を有効にする。

| enabled | stubflag | クライアントと認証 | 保存・料金 |
| --- | --- | --- | --- |
| false | 任意 | 生成停止。クライアントなし | 既存の有効な履歴は読める |
| true | true | 集計から各分野の先頭の事実を選択。AWS クライアント・認証取得・通信なし | STUB を表示。実費・実通信枠から除外 |
| true | false | 構成が有効なときだけ同期 Converse | REAL。試行別に予約・精算 |

- **local** は true／true。IDE・Maven・[Compose](../../../../ha-tools/docker/docker-compose.yml) とも Dashboard・Batch は `common.yml` と `common-local.yml` を読み込む。東京の Nova Lite を既定とし、実通信にはスタブの解除が必要。Compose は読み取り専用の `~/.aws` と `AWS_PROFILE`（既定 default）を使う。DB はローカル MySQL。SSM 等、既存機能の認証要件は変えない。
- **dev** は false／false。実通信には有効化と国内推論先の明示が必要。タスクロール以外の固定認証情報を注入しない。設定欠落・不正・未許可モデルは新規生成だけを止める。単価の有効性は #1401 で判定する。**JUnit・CI** は実通信設定を拒否し、スタブまたはモックで成功、不足、不正 JSON、空、途中終了、タイムアウト、スロットリングを再現する。
- 環境・モードで実装を選ぶ `BedrockClient` 契約だけに実通信・スタブの2実装を置く。実通信では BedrockRuntimeClient を再利用し Spring 終了時に閉じる。要求は model-id、system、user のテキスト、max-tokens、対応確認済みの推論パラメーターのみ。応答はブロックの数・種類・テキスト、停止理由、入出力・合計トークン、AWS リクエストID、モード。SDK 型・例外本文は外に出さない。
- #1397 の[通信設定](../../03_design/00_共通仕様/Bedrock通信.md#通信設定)は接続3秒、ソケット25秒、1試行30秒、全体35秒が既定。SDK 総試行は既定1回、アプリの自動再試行は0回。最大3回までの明示設定でも ThrottlingException だけを再試行する。権限・認証・Validation・モデル不在は設定確認まで停止。タイムアウト、503、SDK 通信断など未受理を証明できない場合は保留。設定修正後も送信履歴を照合する。
- 費用制御は利用者手動5回/日、全体100回/日、バッチ100人/回、全体同時実通信1件、月5 USD、入力3,000・出力1,000を初期値とする。同時実通信は共通の枠1番、残りの上限は外部設定で制御する。モデル、推論経路、通貨、単価、有効期間、料金版を一緒に検証する。旧単価の試行は元の料金版で精算し、実績が予約を超えたら差額も計上して該当月を未照合に戻す。月次の請求超過は AWS Budgets で通知する。


## モデルの比較

**AWS 公式資料の確認日 2026-12-30（JST）**。以下は Bedrock Runtime、テキストの Standard オンデマンド推論、送信元 ap-northeast-1。公開仕様に基づく候補であり、実測による優劣は未判定。

| 項目 | [Amazon Nova Lite](https://docs.aws.amazon.com/bedrock/latest/userguide/model-card-amazon-nova-lite.html) | [Amazon Nova 2 Lite](https://docs.aws.amazon.com/bedrock/latest/userguide/model-card-amazon-nova-2-lite.html) |
| --- | --- | --- |
| 基盤モデルID | `amazon.nova-lite-v1:0` | `amazon.nova-2-lite-v1:0` |
| 東京からの指定 | 東京でモデル ID を直接指定できる。東京内の推論を選択 | 東京での直接推論は対象外。`jp.amazon.nova-2-lite-v1:0` を指定 |
| 推論先 | 直接なら東京のみ。`apac.amazon.nova-lite-v1:0` は東京・大阪に加えソウル、ムンバイ、シンガポール、シドニーを含むため使用しない | JP は東京と大阪（ap-northeast-3）。`global.amazon.nova-2-lite-v1:0` は使わない |
| Converse / Structured Outputs / Guardrails | 対応 / 非対応 / 対応 | 対応 / 非対応 / 対応 |
| 日本語 | [サービスカード](https://docs.aws.amazon.com/pdfs/ai/responsible-ai/nova-micro-lite-pro/nova-micro-lite-pro.pdf)の一般提供言語 | [サービスカード](https://docs.aws.amazon.com/pdfs/ai/responsible-ai/nova-2-lite/nova-2-lite.pdf)の最適化対象言語 |
| 入力を含むコンテキスト窓 / 最大出力 | 300K / 10K トークン | 1M / 64K トークン |
| 東京の入力 / 出力（USD、100万トークン） | 0.072 / 0.288 | 0.396 / 3.311 |
| ライフサイクル | Active。EOL の最早時期は2025年12月、終了確定日は確認されず | Active。最早時期は2026-12-02、終了確定日は確認されず |

**推奨案**　local はスタブを常用し、実通信試験は単価が低く東京だけで完結する Nova Lite。dev の第一候補は日本語が最適化対象で国内2リージョンに限定できる Nova 2 Lite の JP プロファイル。価格差が大きいため、同じ架空ケースで両者を比較し、品質差が小さければ東京の Nova Lite も再検討する。暗黙の経路変更や国外へのフォールバックは行わない。

- [モデル寿命](https://docs.aws.amazon.com/bedrock/latest/userguide/model-lifecycle-legacy.html)の Legacy・EOL 表で両 ID の廃止日掲載なし。最早日は廃止日ではない。Legacy 期間は最低6か月。導入時、モデル変更時、定期点検時に提供状況・宛先・価格を再確認する。
- [モデルアクセス](https://docs.aws.amazon.com/bedrock/latest/userguide/model-access.html)上、Amazon は Marketplace の製品キーによる購読対象外。利用規約・リージョン・モデル利用可否・クォータ・IAM と組織の制限を確認し、タスクに購読権限を付けない。
- [データ保持](https://docs.aws.amazon.com/bedrock/latest/userguide/data-retention.html)と[不正利用検出](https://docs.aws.amazon.com/bedrock/latest/userguide/abuse-detection.html)を併読する。両モデルとも個別の長期保持例としては記載されていない。アカウントとプロジェクト、経路、対象地域で Runtime の実効モード `none` と利用可否を確認する案。このモードでは通常、入出力を永続保存・モデル提供元へ共有しない。規約上の例外があり、画像は扱わない。呼び出しログは別設定。未確認・ポリシー不適合なら生成停止。推論先が国内という事実だけで保存や監査の全経路を保証しない。
- 両モデルとも [Structured Outputs](https://docs.aws.amazon.com/bedrock/latest/userguide/structured-output.html) に依存せず、[JSON 指示と Java 検証](../../02_basic-design/07_common/AI健康分析.md#送信と回答の検証)を通す。コンテキスト窓は出力余地を含む。Nova 2 Lite のモデルカードでは [CountTokens](https://docs.aws.amazon.com/bedrock/latest/userguide/count-tokens.html) は非対応。両方で事前 API を前提にせず、テンプレートと DTO の最大長、モデル別トークン分割と付加分から上界を検証する。[算定方法とモデル変更](../../03_design/00_共通仕様/AI健康分析の生成と回答検証.md#トークン上限とモデル変更)に従って分割・付加分を確認し、#1407 で実際の usage との照合ができるまでは実データを送らない。必要なら入力項目を減らして再設計する。

## 料金試算

[Bedrock 料金](https://aws.amazon.com/bedrock/pricing/) ・ [AWS Price List 東京版](https://pricing.us-east-1.amazonaws.com/offers/v1.0/aws/AmazonBedrock/current/ap-northeast-1/index.json) ・ [クロスリージョンの課金元](https://docs.aws.amazon.com/bedrock/latest/userguide/cross-region-inference.html)

2026-12-31 再確認。[試算に使った東京版 20261229164034](https://pricing.us-east-1.amazonaws.com/offers/v1.0/aws/AmazonBedrock/20261229164034/ap-northeast-1/index.json)（2026-12-29 16:40:34 UTC）を参照。東京発の地理別推論は送信元単価、ルーティング追加料なし。USD、税別、キャッシュなし。定期 Job も1人ずつ同期 Converse を呼ぶため Batch 推論割引は使わない。Global、Flex、Priority の単価も除外した。

| 東京 Standard の使用タイプ（入力・出力） | 1,000トークン当たり USD | 入力 SKU / 出力 SKU |
| --- | --- | --- |
| `APN1-NovaLite-input-tokens` / `APN1-NovaLite-output-tokens` | 0.000072 / 0.000288 | P569N2VH2DAWEFWX / FGQ9PVC9YXM9YY52 |
| `APN1-Nova2.0Lite-input-tokens` / `APN1-Nova2.0Lite-output-tokens` | 0.000396 / 0.003311 | 6F8ZM9MBQZNJNGFN / 9Z5KZBA2AANN9UQS |

1回の見積は（入力数 × 入力単価 ＋ 出力数 × 出力単価）÷ 1,000。標準例は入力1,500・出力500、上限例は3,000・1,000。どちらも仮定。日額・月額は予算による停止前の需要額。月は30日、5 USD 欄は 5 ÷ 1回単価を切り捨てた理論回数。

| モデル・条件 | 1回 | 10回/日 | 300回/月 | 100回/日 | 3,000回/月 | 5 USD の回数 |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Lite 標準例 | 0.000252 | 0.00252 | 0.0756 | 0.0252 | 0.756 | 19,841 |
| Lite 上限例 | 0.000504 | 0.00504 | 0.1512 | 0.0504 | 1.512 | 9,920 |
| 2 Lite 標準例 | 0.0022495 | 0.022495 | 0.67485 | 0.22495 | 6.7485 | 2,222 |
| 2 Lite 上限例 | 0.004499 | 0.04499 | 1.3497 | 0.4499 | 13.497 | 1,111 |

### 月間利用規模と予算内の回数

2026-12-31 に上記 [AWS の東京料金表](https://pricing.us-east-1.amazonaws.com/offers/v1.0/aws/AmazonBedrock/20261229164034/ap-northeast-1/index.json) の4 SKU を照合した。1 USD = 150 円を試算用に固定する。為替の実勢値や請求時の換算は別途確認する。下表は入力1,500・出力500、追加額ゼロの場合の推論料のみ。表示は USD（円）で、10,000回は上限を適用する前の需要額。

| 東京 Standard | 1回 | 月100回 | 月1,000回 | 月10,000回 |
| --- | ---: | ---: | ---: | ---: |
| Nova Lite | 0.000252（0.0378） | 0.0252（3.78） | 0.252（37.80） | 2.52（378） |
| Nova 2 Lite | 0.0022495（0.337425） | 0.22495（33.7425） | 2.2495（337.425） | 22.495（3,374.25） |

残額が最大予約額を下回った時点で次を受け付けない。未精算・他用途なしで毎回上限分を予約し標準例で即時精算する場合、回数は `floor((5 − 最大予約額) / 標準額) + 1`。Lite は19,840回、2 Lite は2,221回。30日間の全体上限も考慮するとそれぞれ **3,000回、2,221回**。毎回最大量を消費する場合は **3,000回、1,111回** となる。手動だけの1人なら別途5回/日、30日で150回まで。予約額は[設定した入力・出力トークン上限と追加料金上限](../../03_design/00_共通仕様/AI健康分析の同意と利用制限.md#設定と概算料金)で決まる。個別の入力が短くても予約額は同じで、未精算の保留額は利用可能額から引く。

### 手動と定期の併用

同じ標準例で月曜4回・月初1回を想定する。定期は1人5回、月曜が5回ならさらに1人1回を加える。同一条件の再利用・対象外は請求回数から外す。

| 30日間の想定 | 回数 | Lite（USD） | 2 Lite（USD） |
| --- | ---: | ---: | ---: |
| 手動100回 | 100 | 0.0252 | 0.22495 |
| 手動1,000回 | 1,000 | 0.252 | 2.2495 |
| 手動10,000回の需要（上限外） | 10,000 | 2.52 | 22.495 |
| 定期10人 | 50 | 0.0126 | 0.112475 |
| 定期100人 | 500 | 0.126 | 1.12475 |
| 手動10回/日＋定期10人 | 350 | 0.0882 | 0.787325 |

併用で全件が最大トークンなら 0.1764 / 1.57465 USD。手動10回は複数人の合計。週月同日で定期100人なら需要は200回あり、全体100回/日で打ち切る。31日月の最大需要は3,100回で 1.5624 / 13.9469 USD。実際は日次上限と月の残額の両方で止める。例えば 2 Lite は最大条件で1,111回消費すると 4.998389 USD、次の最大予約は不可。標準例の理論回数も、残額が最大予約に足りなければ全件には達しない。

### Guardrails の場合

両候補とも対応。東京の Guardrails のテキスト用コンテンツフィルターと拒否トピックは各 0.15 USD、機密情報フィルターの有料部分は 0.10 USD / 1,000テキストユニット。各入出力を1,000文字ごとに切り上げる例で入力2,000文字・出力1,000文字なら3単位。コンテンツのみで +0.00045 USD/回、3種類で +0.0012 USD/回（350回で +0.42 USD）。トークンとは別に計算する。

初期試験は Java 検証を必須とし、Guardrails は日本語の検出・誤検出、国内での評価経路、追加権限・費用を検証後に採否を決める。採用時はポリシー版を固定し、最大文字数に基づく予約と実使用単位での精算を追加する。タスク起動・監視・通知の費用は [dev の追加費用](../../../../ha-infra/terraform/REFERENCE.md#追加費用の目安)を参照。上表は AWS 請求額の保証ではない。


## AWS 構成と権限

[アプリ基盤](../../../../ha-infra/terraform/01_applications/)の [dev](../../../../ha-infra/terraform/01_applications/environments/dev/versions.tf) と [子モジュール](../../../../ha-infra/terraform/01_applications/modules/variables.tf) は Terraform 1.17.3、AWS Provider 6.75.0。既存構成と [ECS 配布手順](../../../../ha-infra/cd/README.md)に合わせる。[dev の設定](../../../../ha-infra/terraform/README.md#dev-の-ai-健康分析)を #1406 で定義し、モックで確認した。実環境への適用や疎通は未確認。

[非機能要件 SYS-NFR-007](../../01_requirements/00_system/非機能要件.md#sys-nfr-007-データ保全バックアップ)に従い、dev に保存するのは破棄可能な架空のテストデータに限る。実通信の試験も同じ範囲とする。既存の RDS の保存時暗号化と DB 接続の TLS を維持し、復旧に必要な当月の合計額・保留額は個人に結び付けずに照合できるようにする。

### 認証とネットワーク

- [IAM](../../../../ha-infra/terraform/01_applications/modules/iam.tf)・[ECS](../../../../ha-infra/terraform/01_applications/modules/ecs.tf) の `dashboard_task_role` と `batch_task_role` のみを対象に、[タスクロール](https://docs.aws.amazon.com/AmazonECS/latest/developerguide/task-iam-roles.html)に [Converse](https://docs.aws.amazon.com/bedrock/latest/APIReference/API_runtime_Converse.html) 用の `bedrock:InvokeModel` を[実通信時に付与する](../../../../ha-infra/terraform/01_applications/modules/ai_health.tf)。ECS タスク実行ロール、一般・管理 API、食品用ロールには付与しない。Bedrock の全権限やストリーミング権限は不要。
- [プロファイルの前提](https://docs.aws.amazon.com/bedrock/latest/userguide/inference-profiles-prereq.html)に従い、東京のプロファイルと全推論先の基盤モデルを列挙する。基盤モデルの許可には `bedrock:InferenceProfileArn` で当該 JP 経路の条件を付ける。東京と大阪の組織ポリシーも照合する。さらに [プロジェクト](https://docs.aws.amazon.com/bedrock/latest/userguide/projects.html) に対する権限が必要。Converse のプロジェクト指定は省略するため、送信元の[既定プロジェクト](https://docs.aws.amazon.com/bedrock/latest/APIReference/API_GetProject.html)に限定する。

| 付与対象 | InvokeModel の対象 ARN（山括弧は置換） |
| --- | --- |
| local の実通信と dev で東京の直接推論を選択した場合 | `arn:aws:bedrock:ap-northeast-1::foundation-model/amazon.nova-lite-v1:0` |
| dev の JP プロファイル | `arn:aws:bedrock:ap-northeast-1:<account>:inference-profile/jp.amazon.nova-2-lite-v1:0` |
| dev の推論先 | `arn:aws:bedrock:ap-northeast-1::foundation-model/amazon.nova-2-lite-v1:0` と `arn:aws:bedrock:ap-northeast-3::foundation-model/amazon.nova-2-lite-v1:0` |
| 各環境の送信元 | `arn:aws:bedrock:ap-northeast-1:<account>:project/default` |

[既存ルート](../../../../ha-infra/terraform/01_applications/modules/network.tf)と [SG](../../../../ha-infra/terraform/01_applications/modules/security_groups.tf) を使う。公開サブネットの public IP 付きタスクから IGW 経由で `bedrock-runtime.ap-northeast-1.amazonaws.com` に TLS 443。`https_egress_cidrs` の ecs・java の許可先と DNS 解決先を確認する。全宛先許可で解消せず、到達不能なら必要 CIDR の管理か Interface Endpoint の料金を比較する。疎通可能なら NAT Gateway・専用 Endpoint の追加なし。接続先を任意入力させない。

### Scheduler

#1416 の[通常バッチの Scheduler](../../../../ha-infra/terraform/01_applications/modules/batch_scheduler.tf) と [実行ロール](../../../../ha-infra/terraform/01_applications/modules/batch_scheduler_iam.tf)を共用する。信頼条件は対象グループ・アカウント、`ecs:RunTask` は対象クラスタと通常 Batch のタスク定義、`iam:PassRole` は同タスクの実行・タスクロールと ECS Tasks に限定する。食品取込の権限と起動フラグは独立し、運用 SNS は共用できる。

[Provider の schedule](https://registry.terraform.io/providers/hashicorp/aws/6.75.0/docs/resources/scheduler_schedule) で月曜 `cron(0 6 ? * MON *)`、毎月1日 `cron(0 7 1 * ? *)`、Asia/Tokyo、可変時間枠なし。両方とも初期 DISABLED、個別に有効化。共通基盤に合わせて配送は最長1時間、再試行は最大2回。未達時は DLQ と起動状況を確認し、必要なら対象日を指定して手動再開する。

[コンテナ入口](../../../../Dockerfile.ha-batch) は Java JAR。command に `--spring.batch.job.name=aiHealthAnalysisBatchJob`、`analysisType=WEEKLY` または `analysisType=MONTHLY`、`run.id=scheduled` と [予定時刻](https://docs.aws.amazon.com/scheduler/latest/UserGuide/managing-schedule-context-attributes.html)の `scheduledTime=<aws.scheduler.scheduled-time>` を渡す。プレースホルダーが置換可能な形で残ることをテストする。dev で Compose シェルは起動しない。[環境設定](../../../../ha-infra/terraform/01_applications/modules/locals.tf) は両入口の同じ値を参照し、スケジュール・タスク定義・配布タグにずれがないことを確認する。

## 監視と復旧

- [CloudWatch 標準メトリクス](https://docs.aws.amazon.com/bedrock/latest/userguide/monitoring-runtime-metrics.html)の Invocations、InputTokenCount、OutputTokenCount、InvocationLatency、InvocationThrottles、InvocationClientErrors、InvocationServerErrors をモデル別に監視する。受理数とアプリの成功件数を分ける。[実通信時のアラーム](../../../../ha-infra/terraform/01_applications/modules/ai_health_monitoring.tf)は5分間のエラー、スロットリング、応答遅延、概算額の急増を検知する。配送失敗、ECS 異常停止、部分失敗を含む非0終了、時間超過は既存の監視を使う。完了記録の欠落と未確定分は[運用手順](../../../../ha-infra/terraform/REFERENCE.md#配送から精算までの確認)に従い照合する。
- [ロググループ](../../../../ha-infra/terraform/01_applications/modules/cloudwatch_logs.tf)の保持は既定1日。Dashboard と通常 Batch は共通の `ai_health.log_retention_days` で指定する。許可するのは状態・固定エラー区分・時間・件数・モデル・トークン集計。AWS リクエストIDは照合が必要な場合だけアクセス制限した台帳に記録する。SDK wire、プロンプト・応答・識別子・認証情報、例外本文や SQL バインドを記録しない。DataBaseCommonAspect の debugBean、API_LOG への SQS、Slack、バッチ実行コンテキスト・終了説明、アラーム通知も検査する。[モデル呼び出しログ](https://docs.aws.amazon.com/bedrock/latest/userguide/model-invocation-logging.html)はアカウント・リージョンの有効設定を確認し、CloudWatch や S3 に本文が出る構成では開始しない。
- [AWS Budgets](https://docs.aws.amazon.com/cost-management/latest/userguide/budgets-managing-costs.html) は月次 Bedrock 実績の80%・100%超と予測100%超を既定の通知条件とする。既存予算の利用と通知先を指定した新設は排他。遅延、アプリの JST 境界と請求期間の差、他用途分があるため即時制限は MySQL で行う。個人データを含まない宛先を外部設定し、通知経路を試験する。
- **移行**は [DB 規約](../../../../.agents/guidelines/database.md)に沿い、既存 SQL を変更せず [V1.0.18](../../../../ha-db/src/main/resources/db/migration/V1.0.18__ai_health_analysis.sql) で8表を追加する。既存利用者は未同意、過去分の自動生成なし。スキーマ先行、機能無効の互換アプリ、スタブ、明示許可された架空データによる実通信、手動、週・月の順で段階的に有効化する。旧アプリへ戻すときは新規受付と Scheduler を止め、未確定と同意・削除処理を保護し、表は保持する。
- **障害・削除**では新規受付を閉じ、両スケジュールを止める。配送待ち、実行中タスク、予約と請求の照合、保持対象を確認する。既存の [dev RDS](../../../../ha-infra/terraform/01_applications/modules/rds.tf) はバックアップ保持0、最終スナップショット省略。削除すれば同意・履歴・予算も失う。必要なデータの退避可否・保護と復元試験、保持リソースと分析基盤の依存を確認できるまで全体削除を行わない。
- **再構築**は明示許可のある後続作業。Terraform 管理分の IAM・起動・監視を再作成し、タスク定義、宛先、料金版、ログ、残存スケジュールと重複を確認する。削除前の推論料金は取り消されない。当月残額と未精算分を復元・照合できなければ無効のままにする。同意を復元できない場合は再同意が必要。既存の証明書、共有データ、他用途の通知・予算に影響させない。


## Issue 間の差異と修正提案

GitHub 本文は未変更。以下は着手時に検討した差異。実装時に採用した扱いは[受入条件](spec.md#受入条件)と各詳細設計を参照。

| 関連 Issue | 確認した差異と提案 |
| --- | --- |
| #1350・#1400・#1402・#1404・#1407 | #1400 では食事・栄養も正式対象とし、基本設計の4成分に食物繊維と食塩相当量を追加した。健康情報が0日の場合は #1399 の定期候補と同じく対象外。[共通集計](../../03_design/00_共通仕様/AI健康分析の集計.md)を参照する。 |
| #1400・#1402 | LoginOverviewServiceImpl は存在せず、単一の ServiceImpl を置く例も現行規約と合わない。具象 Service とし、日次の腹囲、食数、期間指定、健康目標の時点を明記する。 |
| #1397・#1398 | #1397 の通信設定と登録条件に #1398 でスタブ、環境別の既定値、モデル・温度の設定、事前検査を追加。追加要望により `aws.bedrock` の10項目は共通・環境別 YAML のみで管理し、`.env` からの連携は行わない。総試行は既定1回、タイムアウト後の再送は行わない。 |
| #1399・#1401・#1402・#1403 | 3表の候補に共有予算・日次枠・実行枠・Job 管理を加える。#1399 の予約は永続化、#1401 は同意・金額の判断、#1402 の一連の手順から受付と精算を外し #1403 が呼ぶ。結果に使用量を重複保存せず試行から取得する。 |
| #1403・#1405 | 退会・パージだけでなく、元記録の更新・削除経路と失効、処理中断時の復旧、予約済みと送信済みの区別を含める。#1405 は状態と費用を二重更新しない。チャンクの自動再送を禁止する。 |
| #1404・#1406 | 画面の栄養評価、停止後の表示、撮影対象を明記。#1406 は国内プロファイル全宛先と既定プロジェクトの権限、設定の有効範囲、既存 JAR への引数、削除後の費用引継ぎを定義し、実環境での検証は #1407 に引き継ぐ。 |
| #1407 | 通信成否に加えて有害回答の棄却率、欠測時の矛盾、JSON 成功率、二重課金と処理中撤回を評価。実通信なしではこれらを合格にしない。 |

## テストと確認方法

[担当ごとの受入条件](tasks.md)を基準に、[通常の品質検証](../../../verification.md)と [DB の専用 MySQL テスト](../../../../ha-db/coverage.md)を使う。実施範囲と実通信待ちの項目は[総合検証と完了判定](tasks.md#総合検証と完了判定)を参照。

1. 固定 Clock と架空の行で、各期間の取得範囲、未丸め値、前期間差、所有者と無効行、更新によるキー変化を期待値と照合する。BoundSql、Flyway、MySQL の別接続と同時開始で初回行の競合、ロールバック、枠の上限、送信段階と精算を試験する。
2. SDK モックとスタブでリクエストのキー集合、認証取得回数、呼出し回数、回答の型・意味・安全性、障害時の全出力先を検査する。通常 CI から AWS 実通信を行わず、生成文の完全一致を合格条件にしない。
3. 通信直前、直後、確定失敗、DB 応答消失、月境界で停止を挿入し、別タスク・別 run.id から再実行する。進捗・ロック・請求を照合する。100件時の SQL 数、N+1、接続占有、手動の待ち時間とバッチ所要時間を記録する。
4. スタブでログイン、健康・目標・運動・食事登録、同意、週月の実行、表示、履歴、再利用、再分析、停止、退会まで通す。Playwright と [撮影手順](../../../README.md#画面キャプチャの自動取得)で TOP と対象4画面の PC・スマートフォンを確認する。
5. 明示許可された手動試験だけで、local のプロファイル、dev のタスクロールを分ける。匿名の架空ケース（単日、十分な両期間、欠測、目標変更、食事・運動なし）を同じ版・設定で各候補に複数回送る。送信前に試行予算を確保する。日本語の分かりやすさ・安定性、8キー適合数/全応答、危険・矛盾の発生数と検出漏れ、入力上限、使用量、応答時間、概算と請求を比較する。不適切な表示を1件でも確認したら利用開始を保留。本文を証跡に残さず、評価基準・件数と未実施理由を記録する。
