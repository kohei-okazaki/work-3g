# ha-db

## 概要
健康管理アプリのDBアクセスやEntityを管理するプロジェクト

## テーブル別 Mapper があるテーブル一覧
詳細は [ha-docs/db/DB.xlsx](../ha-docs/db/DB.xlsx) を参照

- API_LOG
- BMI_RANGE_MT
- HEALTH_INFO
- HEALTH_INFO_FILE_SETTING
- INQUIRY_MANAGEMENT
- INQUIRY_STATUS_MT
- INQUIRY_TYPE_MT
- NEWS_INFO
- ROOT_LOGIN_INFO
- ROOT_ROLE_MT
- ROOT_USER_NOTE_INFO
- ROOT_USER_ROLE_DETAIL_MT
- ROOT_USER_ROLE_MNG_MT
- USER
- USER_HEALTH_GOAL
- USER_RECOVERY_TOKEN

## DB
- RDB
    - MySQL

- 開発・結合テスト用 MySQL
    - 9.7.4（[Compose](../ha-build/docker/docker-compose.yml) と同じイメージ）

## Mapper のテスト

[JUnit の実行方法とカバレッジの計測方針](coverage.md) に単体テストと専用 MySQL を使う結合テストの手順を記載する。

## 依存関係
以下の Java モジュールが ha-db に依存する。業務処理の呼び出し順序は [Spring 規約](../.agents/guidelines/spring.md#クラスの呼び出し順序) を参照する。

- ha-api
- ha-batch
- ha-business
- ha-dashboard
- ha-root

## MyBatis

[Flyway DDL](src/main/resources/db/migration/)、[既存の型](src/main/java/jp/co/ha/db/entity/)、[Mapper](src/main/java/jp/co/ha/db/mapper/) と [XML](src/main/resources/jp/co/ha/db/mapper/) を照合する。配置・SQL の判断は [DB 規約](../.agents/guidelines/database.md) に従う。

テーブルごとに利用中の操作だけを公開する。[#1335 の利用一覧](../ha-docs/content/04_plans/1335/plan.md) に各メソッドと呼び出し元を記載した。`custom` の移行候補は [#1345 の調査結果](baseline-1345.md) を参照する。

単一主キーは Entity に直接保持する。ファイル設定と複合ユーザの検索にはユーザ ID、お知らせの物理削除にはお知らせ ID を渡す。健康情報の詳細検索には [CompositeHealthInfoKey](src/main/java/jp/co/ha/db/entity/custom/CompositeHealthInfoKey.java) で健康情報 ID と所有者のユーザ ID を両方渡す。[主キーと利用箇所の一覧](../ha-docs/content/04_plans/1336/plan.md)

一覧は [ページング対象の12件](../ha-docs/content/04_plans/1339/plan.md) で MySQL の `LIMIT` に開始位置と件数をバインドする。画面・API は `Pageable`、Batch は Reader の `_skiprows` と `_pagesize` を使う。同順位の行は主キーで順序を確定する。実行履歴は実行単位でページを切ってから引数を結合する。

| 処理 | 担当する Mapper |
| --- | --- |
| 単一テーブルの CRUD・検索 | 各テーブルの Mapper。全列登録と全列更新は NULL も渡し、部分更新は設定された列を対象とする。Example による検索・件数取得では `createCriteria()` や `or()` で条件を追加する。 |
| バッチ明細 | `ApiLogMapper.selectByRegDate` と `HealthInfoMapper.selectByHealthInfoRegDate`。Reader が `from`、`to`、`_skiprows`、`_pagesize` を渡す。 |
| 月次グラフの日別件数 | `HealthInfoMapper.selectDailyHealthInfoCounts` と `UserMapper.selectUserByRegDate`。登録日順に `CompositeMonthlyRegData` を返す。 |
| 複数テーブルの結合 | `CompositeHealthInfoMapper`、`CompositeInquriyMapper`、`CompositeRootUserInfoMapper`、`CompositeUserMapper` |
| 運用・回復 | Spring Batch の管理テーブルは `CustomJobMapper`、削除先を USER と API_LOG から選ぶ処理は `DataPurgeMapper`（XML なしの `@DeleteProvider`）、回復権限と送信キューの排他制御はそれぞれ `AccountRecoveryMapper` と `RecoveryMailMapper`。 |

MyBatis Spring Boot Starter が、Spring Boot の JDBC トランザクション管理と同じ `DataSource` を使って `SqlSessionFactory` と `SqlSessionTemplate` を自動構成する。バッチの Reader もこの `SqlSessionFactory` を使用する。

`DbConfig` の `@MapperScan` が `jp.co.ha.db.mapper` 以下の Mapper を登録する。`mybatis.config-location` は [mybatis.properties](src/main/resources/mybatis.properties) で指定し、[mybatis-config.xml](src/main/resources/mybatis-config.xml) の `BIGINT` 型エイリアスを読み込む。

## トランザクション管理

Spring Boot の `TransactionAutoConfiguration` が JDBC トランザクションマネージャーを使って `@Transactional` を有効にする。利用者と管理者の登録・更新には、同じマネージャーを使う `DbConfig` の `userWriteTransactionTemplate` を使用する。既存トランザクションがあれば `REQUIRED` で参加し、新規開始時の分離レベルは `READ_COMMITTED` とする。

## マイグレーション

[V1.0.5](./src/main/resources/db/migration/V1.0.5__expand_password_columns.sql) は USER と ROOT_LOGIN_INFO の PASSWORD を VARCHAR(255) NOT NULL に拡張する。既存行の削除・変換は行わない。旧形式のパスワードは認証できないため、[リリース手順](../ha-docs/content/04_plans/1279/plan.md) を参照する。

適用元は [src/main/resources/db/migration](./src/main/resources/db/migration/) とし、Flywayは`classpath:/db/migration`からSQLを読み込む。

- 概要
    - 開発で変更になったDB定義について手でSQLを叩き、DDLを反映させずDocker上で　docker compose コマンドで反映。

- ツール
    - Flyway

- Flyway 実行時ライブラリ
    - 12.11.0（手動操作用の Maven プラグインは [pom.xml](pom.xml) で別途指定）
