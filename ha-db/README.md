# ha-db

## 概要
健康管理アプリの DB アクセスと Flyway マイグレーションを管理する。開発時の参照先は [ha-db の作業手順](AGENTS.md) にまとめている。

[#1332 の最適化結果](../ha-docs/content/04_plans/1332/report.md) と [全 Mapper の SQL・呼び出し元一覧](../ha-docs/content/04_plans/1332/usage.tsv) は #1344 反映時点の記録。

## 実装とテストの入口

[Mapper](src/main/java/jp/co/ha/db/mapper/) と同名 XML から SQL を確認する。現在の呼び出し元は [機能用 Service と共通 CRUD](../ha-business/README.md) または Batch の `queryId` を検索する。

配置と依存の検査は [DbArchitectureTest](src/test/java/jp/co/ha/db/DbArchitectureTest.java) で行う。[Java の検証手順](../ha-docs/verification.md) を参照する。

## テーブル別 Mapper があるテーブル一覧
詳細は [ha-docs/db/DB.xlsx](../ha-docs/db/DB.xlsx) を参照

- AI_HEALTH_ANALYSIS
- AI_HEALTH_ANALYSIS_CONSENT
- AI_HEALTH_ANALYSIS_DAY
- AI_HEALTH_ANALYSIS_JOB
- AI_HEALTH_ANALYSIS_MONTH
- AI_HEALTH_ANALYSIS_SLOT
- AI_HEALTH_ANALYSIS_USAGE
- AI_HEALTH_ANALYSIS_USER_DAY
- API_LOG
- BATCH_JOB_EXECUTION
- BMI_RANGE_MT
- DASHBOARD_USER_INFO
- EXERCISE_MT（EXERCISE_CATEGORY_MT と結合）
- FOOD_CATEGORY_MT
- FOOD_IMPORT_HISTORY
- FOOD_MT
- FOOD_NUTRITION_MT
- FOOD_PUBLICATION
- FOOD_VERSION
- HEALTH_INFO
- HEALTH_INFO_FILE_SETTING
- INQUIRY_MANAGEMENT
- INQUIRY_STATUS_MT
- INQUIRY_TYPE_MT
- NEWS_INFO
- NUTRIENT_MT
- ROOT_LOGIN_INFO
- ROOT_ROLE_MT
- ROOT_USER_NOTE_INFO
- ROOT_USER_ROLE_DETAIL_MT
- ROOT_USER_ROLE_MNG_MT
- USER_HEALTH_GOAL
- USER_RECOVERY_MAIL_REQUEST
- USER_RECOVERY_THROTTLE
- USER_RECOVERY_TOKEN
- WORKOUT
- WORKOUT_EXERCISE
- WORKOUT_SET

## DB
- RDB
    - MySQL

- 開発・結合テスト用 MySQL
    - `mysql:9.7.4.1-work3g.1`（[Compose](../ha-tools/docker/docker-compose.yml) と同じイメージ）

## Mapper のテスト

[JUnit の実行方法とカバレッジの計測方針](coverage.md) に単体テストと専用 MySQL を使う結合テストの手順を記載する。

## 依存関係
以下の Java モジュールが ha-db に依存する。業務処理の呼び出し順序は [Spring 規約](../.agents/guidelines/spring.md#クラスの呼び出し順序) を参照する。

- ha-api
- ha-batch
- ha-business
- ha-dashboard
- ha-root-api

## MyBatis

[MyBatis 本体の管理](../ha-pom/README.md#mybatis-の依存管理) は親 POM の指定を優先し、MyBatis-Spring の版は Starter に従う。実効版は [技術スタック](../ARCHITECTURE.md#技術スタック) を参照する。

[Flyway DDL](src/main/resources/db/migration/) に対応する [Entity](src/main/java/jp/co/ha/db/entity/)、[Mapper](src/main/java/jp/co/ha/db/mapper/) と [XML](src/main/resources/jp/co/ha/db/mapper/) を管理する。型・SQL・テストの判断基準は [DB 規約](../.agents/guidelines/database.md) を参照する。

[AI健康分析の永続化](../ha-docs/content/03_design/00_共通仕様/AI健康分析の永続化.md) は [V1.0.18](src/main/resources/db/migration/V1.0.18__ai_health_analysis.sql) の8表に対応する。[本体](src/main/resources/jp/co/ha/db/mapper/AiHealthAnalysisMapper.xml)で本人の最新・履歴と再実行、[同意](src/main/resources/jp/co/ha/db/mapper/AiHealthAnalysisConsentMapper.xml)で本人の世代と定期候補、[利用明細](src/main/resources/jp/co/ha/db/mapper/AiHealthAnalysisUsageMapper.xml)で実通信の試行ごとの予約・精算を追える。[復旧・保持の手順](../ha-docs/content/03_design/00_共通仕様/AI健康分析の実行と履歴.md)と[利用者削除時の参照確認](src/main/resources/jp/co/ha/db/mapper/DashboardUserInfoMapper.xml)を併せて確認する。

健康情報の期間検索を追う場合は、[HealthInfoMapper](src/main/java/jp/co/ha/db/mapper/HealthInfoMapper.java) の `findActiveInPeriod` と `countActiveInPeriod` を [同名 XML](src/main/resources/jp/co/ha/db/mapper/HealthInfoMapper.xml) で照合する。どちらも期間と未削除条件を使う。ユーザ ID を省略すると、一覧は全利用者が対象になり、利用者別の件数は 0 件になる。[他の用途と呼び出し元](../ha-docs/content/04_plans/1338/plan.md)

複数の条件を組み合わせる健康情報の検索では [condition](src/main/java/jp/co/ha/db/condition/) の `HealthInfoPeriodCondition` と `HealthInfoCountCondition` を使う。単一の値や固定条件には専用の引数と SQL を使う。並び順は同パッケージの `SortColumns` で検証する。[全16テーブルの検索条件と削減量](../ha-docs/content/04_plans/1337/plan.md)

単一主キーは Entity に直接保持する。ファイル設定と複合ユーザの検索にはユーザ ID、お知らせの物理削除にはお知らせ ID を渡す。健康情報の詳細検索には [CompositeHealthInfoKey](src/main/java/jp/co/ha/db/condition/CompositeHealthInfoKey.java) で健康情報 ID と所有者のユーザ ID を両方渡す。[主キーと利用箇所の一覧](../ha-docs/content/04_plans/1336/plan.md)

結合・集計・部分取得の結果は [dto](src/main/java/jp/co/ha/db/dto/) に配置する。変更しない結果は record とし、MyBatis の constructor で列と引数を対応付ける。CompositeUser は検索後に EntityCrypter がメールアドレスを復号して書き戻すため setter を持つ。[型ごとの判断とコード量](../ha-docs/content/04_plans/1340/plan.md)

一覧は [ページング対象の12件](../ha-docs/content/04_plans/1339/plan.md) で MySQL の `LIMIT` に開始位置と件数をバインドする。画面・API は `Pageable`、Batch は Reader の `_skiprows` と `_pagesize` を使う。同順位の行は主キーで順序を確定する。実行履歴は実行単位でページを切ってから引数を結合する。

管理画面の運用概要では、[健康情報](src/main/resources/jp/co/ha/db/mapper/HealthInfoMapper.xml)の当日登録数を `REG_DATE`、既存の月別推移を `HEALTH_INFO_REG_DATE` で集計する。[API 通信](src/main/resources/jp/co/ha/db/mapper/ApiLogMapper.xml)は要求送信日時、[バッチ](src/main/resources/jp/co/ha/db/mapper/BatchJobExecutionMapper.xml)の異常終了は実行ごとの終了日時を使う。当日は日本時間の当日 0 時以上、翌日 0 時未満を指定する。[問い合わせ](src/main/resources/jp/co/ha/db/mapper/InquiryManagementMapper.xml)・バッチ・API エラーの概要は日時と ID の降順に最大 5 件だけを取得する。問い合わせ本文の保存先、起動引数、API の URL と本文は読み込まない。

| 処理 | 担当する Mapper |
| --- | --- |
| 単一テーブルの CRUD・検索 | 各テーブルの Mapper。全列登録と全列更新は NULL も渡し、部分更新は設定された列を対象とする。検索と件数取得では用途別のメソッドに必要な引数を渡す。論理削除条件は SQL に固定し、並び順は SortColumns で検証する。 |
| バッチ明細 | `ApiLogMapper.selectByRegDate` と `HealthInfoMapper.selectByHealthInfoRegDate`。Reader が `from`、`to`、`_skiprows`、`_pagesize` を渡す。 |
| 月次グラフの日別件数 | `HealthInfoMapper.selectDailyHealthInfoCounts` と `DashboardUserInfoMapper.selectUserByRegDate`。登録日順に `CompositeMonthlyRegData` を返す。 |
| 複数テーブルの結合 | 主テーブルに応じて `HealthInfoMapper`、`InquiryManagementMapper`、`RootLoginInfoMapper`、`DashboardUserInfoMapper` に配置する。 |
| 運用 | 実行履歴は `BatchJobExecutionMapper` で検索する。パージ対象は Tasklet が選び、`DashboardUserInfoMapper` と `ApiLogMapper` の `deleteExpired` で削除する。 |
| パスワード再設定 | `DashboardUserInfoMapper`、`UserRecoveryTokenMapper`、`UserRecoveryMailRequestMapper`、`UserRecoveryThrottleMapper` が一般利用者、トークン、送信要求、試行回数をそれぞれ扱う。試行回数のテーブルはログイン・登録確認と共用し、操作名で分離する。 |

MyBatis Spring Boot Starter が、Spring Boot の JDBC トランザクション管理と同じ `DataSource` を使って `SqlSessionFactory` と `SqlSessionTemplate` を自動構成する。バッチの Reader もこの `SqlSessionFactory` を使用する。

`DbConfig` の `@MapperScan` が `jp.co.ha.db.mapper` 以下の Mapper を登録する。インターフェースと同じクラスパス上に同名の [Mapper XML](src/main/resources/jp/co/ha/db/mapper/) を配置するため、`mapper-locations` の明示指定は不要。列とプロパティの対応には既存の resultMap を使い、`map-underscore-to-camel-case` は既定の無効のままにする。

`jdbcType=BIGINT` と Java の `Long` の変換には標準の `LongTypeHandler` を使う。現在は MyBatis の既定値を上書きする項目がない。共通の上書きが必要になった場合は [common.yml](../ha-common/src/main/resources/common.yml) に集約する。[設定の調査と判断](../ha-docs/content/04_plans/1342/plan.md)

登録後に主キーを使う Mapper は、insert に `useGeneratedKeys="true"` と `keyProperty` を指定し、JDBC 生成キーを引数の Entity に書き戻す。戻り値は登録件数を表す。[主キーと採番値の利用一覧](../ha-docs/content/04_plans/1341/plan.md)

## トランザクション管理

Spring Boot の `TransactionAutoConfiguration` が JDBC トランザクションマネージャーを使って `@Transactional` を有効にする。利用者と管理者の登録・更新には、同じマネージャーを使う `DbConfig` の `userWriteTransactionTemplate` を使用する。既存トランザクションがあれば `REQUIRED` で参加し、新規開始時の分離レベルは `READ_COMMITTED` とする。

## マイグレーション

| バージョン | 変更内容 |
| --- | --- |
| [V1.0.19](src/main/resources/db/migration/V1.0.19__food_import_fixed_key.sql) | `FOOD_IMPORT_HISTORY` の配置日 `TARGET_DATE` を削除し、既存履歴と `UK_FOOD_REQUEST` を保持する。旧バッチの停止と配置日の退避要否を確認してから[固定キーへ切り替える](../ha-docs/food-import.md#データ移行と切替)。 |
| [V1.0.18](src/main/resources/db/migration/V1.0.18__ai_health_analysis.sql) | [AI健康分析の永続化](../ha-docs/content/03_design/00_共通仕様/AI健康分析の永続化.md)に必要な同意・分析結果・利用枠・実行管理などの8表を追加する。既存利用者は未同意とし、料金の照合が済むまで月次枠は作成しない。 |
| [V1.0.17](src/main/resources/db/migration/V1.0.17__meal_snapshot.sql) | 全食事明細の基準重量・基準成分・当時の出典とお気に入りの登録名を補完し、摂取量と件数を照合する。食品群・食品・成分・食品別成分は現行分のみ残し、取込履歴は独立して保存する。旧構成とは同時稼働できない。[停止・退避・移行と復旧](../ha-docs/food-import.md#データ移行と切替) |
| [V1.0.16](src/main/resources/db/migration/V1.0.16__food_full_refresh.sql) | 食品成分表の旧構成で同じ原本の再取込を許可する。公開中の版は引き続き1件に限定する。 |
| [V1.0.15](src/main/resources/db/migration/V1.0.15__food_import_source.sql) | `FOOD_IMPORT_HISTORY` から S3 の旧版識別列を削除し、取得元の `CHECK` をバケットとキーの組に変更する。旧ローカル履歴では両方 `NULL` を許す。履歴行・食品版・チェックサム・索引は維持する。削除した値は復元できないため、必要な記録を退避し、旧バッチを停止してから移行する。[専用 MySQL の移行試験](src/test/java/jp/co/ha/db/mapper/FoodMigrationTest.java) |
| [V1.0.14](src/main/resources/db/migration/V1.0.14__nutrition_goal.sql) | [摂取目標の履歴](src/main/resources/jp/co/ha/db/mapper/NutritionGoalMapper.xml)を追加する。本人と適用開始日で日別設定を一意にし、全解除も保存する。食事の保存値は更新しない。[移行試験](src/test/java/jp/co/ha/db/mapper/FoodMigrationTest.java)・[食事変更と目標の適用試験](../ha-business/src/test/java/jp/co/ha/business/component/MealMySqlTest.java) |
| [V1.0.13](src/main/resources/db/migration/V1.0.13__meal.sql) | 食事・明細・成分・よく利用する食品の4表を追加する。所有者・未削除の親と明細 ID を照合する。現行では重量変更時に保存済みの基準値、追加時に現在のマスタを参照する。[移行試験](src/test/java/jp/co/ha/db/mapper/FoodMigrationTest.java)・[Mapper 試験](src/test/java/jp/co/ha/db/mapper/FoodMapperTest.java) |
| [V1.0.12](src/main/resources/db/migration/V1.0.12__nutrition_api_key.sql) | 外部キーに運動操作とは独立した栄養操作の許可を追加する。既存行と新規発行時の既定は `FALSE`。登録用一時キーには許可できない。[移行試験](src/test/java/jp/co/ha/db/mapper/DashboardUserInfoMigrationTest.java) |
| [V1.0.11](src/main/resources/db/migration/V1.0.11__food_master.sql) | 食品成分表の旧構成を追加する。ファイルや食品データは同梱しない。 |
| [V1.0.10](src/main/resources/db/migration/V1.0.10__workout.sql) | 運動の分類・種目・実績・実施種目・セットを追加する。既存の外部キーでは運動操作を許可しない。保存・検索条件は[運動記録登録API](../ha-docs/content/03_design/02_api/設計書_2.3.4.運動記録登録API.md)と[運動記録一覧取得API](../ha-docs/content/03_design/02_api/設計書_2.3.3.運動記録一覧取得API.md)、集計条件は[運動記録と分析機能](../ha-docs/content/03_design/01_dashboard/設計書_1.10.運動記録と分析機能.md)を参照する。 |
| [V1.0.9](src/main/resources/db/migration/V1.0.9__body_composition.sql) | 健康情報と健康目標に体脂肪率・筋肉量・腹囲を追加し、健康目標には各項目の基準値も追加する。 |
| [V1.0.8](src/main/resources/db/migration/V1.0.8__health_api_key.sql) | `HEALTH_API_KEY` を追加して旧キー列を廃止し、既存の外部キーをすべて失効させる。事前に[同時切替と再発行の手順](../ha-docs/content/04_plans/1301/plan.md)を確認する。 |
| [V1.0.7](src/main/resources/db/migration/V1.0.7__dashboard_analysis.sql) | 健康目標に設定時の基準体重を追加し、健康情報の検索用インデックスを作成する。移行前の目標の基準体重は `NULL` のままとする。 |
| [V1.0.6](src/main/resources/db/migration/V1.0.6__rename_user_to_dashboard_user_info.sql) | 一般利用者の `USER` を `DASHBOARD_USER_INFO` に改名する。旧版と新版を混在させないよう、[停止・移行・切り戻し手順](../ha-docs/content/04_plans/1363/plan.md)を参照する。 |
| [V1.0.5](src/main/resources/db/migration/V1.0.5__expand_password_columns.sql) | `USER` と `ROOT_LOGIN_INFO` の `PASSWORD` を `VARCHAR(255) NOT NULL` に拡張する。既存行の削除・変換は行わない。旧形式のパスワードでは認証できないため、[リリース手順](../ha-docs/content/04_plans/1279/plan.md)を参照する。 |
| [V1.0.4](src/main/resources/db/migration/V1.0.4__account_recovery.sql) | パスワード再設定の世代、トークンのダイジェスト・有効期限・使用日時を追加し、メール送信依頼と回数制限を管理するテーブルを作成する。 |
| [V1.0.3](src/main/resources/db/migration/V1.0.3__spring_batch_6_job_instance_sequence.sql) | Spring Batch 6 に合わせて `BATCH_JOB_SEQ` を `BATCH_JOB_INSTANCE_SEQ` に改名し、既存の採番値を引き継ぐ。 |
| [V1.0.2](src/main/resources/db/migration/V1.0.2__api_communication_data_drop.sql) | 旧 API 通信情報テーブル `API_COMMUNICATION_DATA` を削除する。 |
| [V1.0.1](src/main/resources/db/migration/V1.0.1__api_log_create.sql) | API 通信ログを保存する `API_LOG` を追加する。 |
| [V1.0.0](src/main/resources/db/migration/V1.0.0__init.sql) | 利用者、健康情報、目標、管理者、問い合わせ、Spring Batch の実行管理などに必要な初期テーブルを作成する。 |

Flyway は [src/main/resources/db/migration](src/main/resources/db/migration/) の SQL を `classpath:/db/migration` から読み込む。開発環境では `docker compose` で起動時に変更を反映し、DDL を手動で実行しない。

Flyway の実行時ライブラリは `12.11.0` を使用する。手動操作用の Maven プラグインのバージョンは [pom.xml](pom.xml) で別途指定する。
