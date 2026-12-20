# ha-pom

## 概要
健康管理アプリで共通で利用する外部ライブラリを管理するpomプロジェクト

## アーキテクチャの検証

ArchUnit は親 POM のテスト用依存で、各モジュールの `*ArchitectureTest` を既存の JUnit と同じ Maven フェーズで実行する。[全件検証と結果の確認](../ha-docs/verification.md) を参照する。

## サーバサイド言語
Java 25

## MyBatis の依存管理

Spring 関連の依存は Spring Boot の BOM で管理する。MyBatis は管理対象外のため、[親 POM](pom.xml) では MyBatis Spring Boot Starter だけを宣言し、MyBatis 本体と MyBatis-Spring は Starter の推移的依存で取得する。更新時は `mybatis-spring-boot-starter-version` を変更し、[依存ツリーの比較手順](../ha-docs/content/04_plans/1343/plan.md) で解決結果を確認する。
