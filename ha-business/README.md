# ha-business

## 概要
健康管理アプリの業務ロジックを管理するプロジェクト

## 実装とテストの入口

利用者、管理者、健康情報などの [機能別パッケージ](src/main/java/jp/co/ha/business/) で `service` から実装をたどる。複数機能向けのデータ操作は [db.crud](src/main/java/jp/co/ha/business/db/crud/)、通信契約は [api](src/main/java/jp/co/ha/business/api/) にある。

健康情報の照会は [HealthHistoryService](src/main/java/jp/co/ha/business/healthinfo/service/HealthHistoryService.java) の `seqHealthInfoId`（健康情報 ID）と `seqUserId`（登録した利用者の ID）を検索条件までたどる。

配置と依存の検査は [BusinessArchitectureTest](src/test/java/jp/co/ha/business/BusinessArchitectureTest.java) で行う。[Java の検証手順](../ha-docs/verification.md) を参照する。

## 依存関係
以下のJavaプロジェクトからの呼び出しを許容
- ha-api
- ha-batch
- ha-dashboard
- ha-root-api
