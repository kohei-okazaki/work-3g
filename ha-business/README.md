# ha-business

## 概要
健康管理アプリの業務ロジックを管理するプロジェクト

## 実装とテストの入口

[AI健康分析の実行と履歴](../ha-docs/content/03_design/00_共通仕様/AI健康分析の実行と履歴.md) は [手動・定期の共通実行](src/main/java/jp/co/ha/business/aihealth/service/AiHealthAnalysisService.java) と [本人照会](src/main/java/jp/co/ha/business/aihealth/service/AiHealthAnalysisHistoryService.java) が入口。通信中は呼出元のトランザクションを禁止する。[専用MySQLの試験](src/test/java/jp/co/ha/business/component/AiHealthAnalysisMySqlTest.java)で受付・精算・復旧・削除を確認する。

[AI健康分析の生成と回答検証](../ha-docs/content/03_design/00_共通仕様/AI健康分析の生成と回答検証.md) は [生成サービス](src/main/java/jp/co/ha/business/aihealth/service/AiHealthGenerationService.java) の `prepare` で入力上界を確認し、送信許可後の `generate` で一度だけ通信する。[週月共通の指示](src/main/resources/aihealth/advice.json) ・ [許可と使用量の試験](src/test/java/jp/co/ha/business/aihealth/service/AiHealthGenerationServiceTest.java) ・ [回答の検証例](src/test/java/jp/co/ha/business/aihealth/service/AiHealthResponseValidatorTest.java)

[AI健康分析の同意と利用制限](../ha-docs/content/03_design/00_共通仕様/AI健康分析の同意と利用制限.md) は [同意](src/main/java/jp/co/ha/business/aihealth/service/AiHealthConsentService.java)、[利用枠の予約と送信許可](src/main/java/jp/co/ha/business/aihealth/service/AiHealthUsageService.java)、[精算と保留](src/main/java/jp/co/ha/business/aihealth/service/AiHealthSettlementService.java) に分けて扱う。[別タスクの競合試験](src/test/java/jp/co/ha/business/component/AiHealthUsageMySqlTest.java)

[AI健康分析の集計](src/main/java/jp/co/ha/business/aihealth/service/AiHealthAggregationService.java) は直近7日・30日と前期間の本人の記録から送信用統計と内部の入力識別値を作る。[共通設計](../ha-docs/content/03_design/00_共通仕様/AI健康分析の集計.md) ・ [期間・集計の試験](src/test/java/jp/co/ha/business/aihealth/) ・ [食品の洗い替え試験](src/test/java/jp/co/ha/business/component/MealMySqlTest.java)

[AI健康分析の利用枠](src/main/java/jp/co/ha/business/db/crud/AiHealthLedgerService.java) は受付・精算・取消の呼出元の取引に参加する。[専用MySQLの試験](src/test/java/jp/co/ha/business/component/AiHealthLedgerMySqlTest.java)で未送信と結果不明の区別、競合時のロールバック、退会時の削除順を検証する。[DBの契約と後続の担当範囲](../ha-docs/content/03_design/00_共通仕様/AI健康分析の永続化.md)

利用者、管理者、健康情報などの [機能別パッケージ](src/main/java/jp/co/ha/business/) で `service` から実装をたどる。複数機能向けのデータ操作は [db.crud](src/main/java/jp/co/ha/business/db/crud/)、通信契約は [api](src/main/java/jp/co/ha/business/api/) にある。

管理画面の[運用概要](../ha-docs/content/03_design/07_rootfront/設計書_7.3.管理画面のTop.md)では [RegistrationSummaryService](src/main/java/jp/co/ha/business/top/service/RegistrationSummaryService.java) で登録推移を、[OperationOverviewService](src/main/java/jp/co/ha/business/top/service/OperationOverviewService.java) で日本時間の集計範囲と最新5件の取得条件を扱う。[期間・集計のテスト](src/test/java/jp/co/ha/business/top/service/OperationOverviewServiceTest.java)を参照する。

[FoodImportService](src/main/java/jp/co/ha/business/food/service/FoodImportService.java) は食品成分表の取込履歴、同時取込の排他、原表検証と4表の全件洗い替えを管理する。[FoodReferenceService](src/main/java/jp/co/ha/business/food/service/FoodReferenceService.java) は食品検索・照会・重量換算を画面と一般 API に提供する。新規選択は現在のマスタを再照合し、履歴・重量変更は保存時の基準値と出典を使う。[換算と表示のテスト](src/test/java/jp/co/ha/business/food/service/FoodReferenceServiceTest.java) で単位、丸め、特殊値を確認する。[FoodExportService](src/main/java/jp/co/ha/business/food/service/FoodExportService.java) は呼出元のトランザクション内で先頭の履歴をロックして出力を直列化し、同じ時点の4表を返す。対象日は保存先に使う。[専用 MySQL の試験](src/test/java/jp/co/ha/business/component/FoodImportMySqlTest.java) で確定直前の障害と再試行を確認する。

[MealService](src/main/java/jp/co/ha/business/food/service/MealService.java) は本人の食事とよく利用する食品を管理する。[1食の計算](src/main/java/jp/co/ha/business/food/calculator/MealCalculator.java)には明細ごとの未丸め値を使い、訂正・廃止後も保存時の成分と出典を返す。[単体試験](src/test/java/jp/co/ha/business/food/service/MealServiceTest.java) と [MySQL 結合試験](src/test/java/jp/co/ha/business/component/MealMySqlTest.java) で全件洗い替え、再利用、所有者とロールバックを確認する。

[NutritionService](src/main/java/jp/co/ha/business/food/service/NutritionService.java) で本人の目標の取得・更新と日・週・月の集計を行う。[NutritionCalculator](src/main/java/jp/co/ha/business/food/calculator/NutritionCalculator.java) は登録時の値から日ごとの推移と期間全体を算出する。[期間・欠損・目標比較のテスト](src/test/java/jp/co/ha/business/food/service/NutritionServiceTest.java)

[WorkoutService](src/main/java/jp/co/ha/business/workout/service/WorkoutService.java) で Dashboard・一般 API の運動記録処理を共通化する。入力・所有者の検証と保存・更新は [運動記録登録API](../ha-docs/content/03_design/02_api/設計書_2.3.4.運動記録登録API.md)と[運動記録一覧取得API](../ha-docs/content/03_design/02_api/設計書_2.3.3.運動記録一覧取得API.md)、集計は [運動記録と分析機能](../ha-docs/content/03_design/01_dashboard/設計書_1.10.運動記録と分析機能.md)、検証例は [運動のテスト](src/test/java/jp/co/ha/business/workout/) を参照する。

ユーザを扱うサービスは操作対象で区別する。管理サイトから一般利用者を編集する場合も、対象は `DashboardUser` になる。

| 操作対象 | 処理 | 業務サービス |
| --- | --- | --- |
| ダッシュボード利用者 | 一般利用者の検索・登録・設定変更 | [DashboardUserService](src/main/java/jp/co/ha/business/user/service/DashboardUserService.java) |
| ダッシュボード利用者 | 管理サイトからの一覧取得・編集 | [DashboardUserListService](src/main/java/jp/co/ha/business/dashboarduser/service/DashboardUserListService.java)、[DashboardUserEditService](src/main/java/jp/co/ha/business/dashboarduser/service/DashboardUserEditService.java) |
| 管理サイトのユーザ | ログイン情報・権限の照会、登録、更新 | [RootUserQueryService](src/main/java/jp/co/ha/business/user/service/RootUserQueryService.java)、[RootUserRegistrationService](src/main/java/jp/co/ha/business/user/service/RootUserRegistrationService.java)、[RootUserUpdateService](src/main/java/jp/co/ha/business/user/service/RootUserUpdateService.java) |

健康情報の照会は [HealthHistoryService](src/main/java/jp/co/ha/business/healthinfo/service/HealthHistoryService.java) の `seqHealthInfoId`（健康情報 ID）と `seqUserId`（登録した利用者の ID）を検索条件までたどる。

配置と依存の検査は [BusinessArchitectureTest](src/test/java/jp/co/ha/business/BusinessArchitectureTest.java) で行う。[Java の検証手順](../ha-docs/verification.md) を参照する。

## 依存関係
以下のJavaプロジェクトからの呼び出しを許容
- ha-api
- ha-batch
- ha-dashboard
- ha-root-api
