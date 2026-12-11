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

- Version
    - 8.4.0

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

Spring Boot の `TransactionAutoConfiguration` が JDBC トランザクションマネージャーを使って `@Transactional` を有効にする。明示的に開始するトランザクションは、`DbConfig` の `transactionDefinition` Bean が定める `PROPAGATION_REQUIRED` と `READ_COMMITTED` を使用する。

## マイグレーション

適用元は [src/main/resources/db/migration](./src/main/resources/db/migration/) とし、Flywayは`classpath:/db/migration`からSQLを読み込む。

- 概要
    - 開発で変更になったDB定義について手でSQLを叩き、DDLを反映させずDocker上で　docker compose コマンドで反映。

- ツール
    - Flyway

- Version
    - 11.18.0
