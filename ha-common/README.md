# ha-common

## 概要
健康管理アプリの共通ロジックを管理するプロジェクト

共通設定を読み込む Spring Boot アプリケーションでは、親 POM の `spring-boot-starter-aspectj` を使い、`AopAutoConfiguration` がクラスベースの AOP プロキシを構成する。

## 依存関係
以下のJavaプロジェクトからの呼び出しを許容
- ha-api
- ha-batch
- ha-business
- ha-dashboard
- ha-db
- ha-root
