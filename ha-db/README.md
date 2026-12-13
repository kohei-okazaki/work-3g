# ha-db

## 概要
健康管理アプリのDBアクセスやEntityを管理するプロジェクト

## テーブル一覧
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
以下のJavaプロジェクトからの呼び出しを許容
- ha-api
- ha-batch
- ha-business
- ha-dashboard
- ha-root

## MyBatis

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
