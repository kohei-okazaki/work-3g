# ha-pom

## 概要
健康管理アプリで共通で利用する外部ライブラリを管理するpomプロジェクト

## アーキテクチャの検証

ArchUnit は親 POM のテスト用依存で、各モジュールの `*ArchitectureTest` を既存の JUnit と同じ Maven フェーズで実行する。[全件検証と結果の確認](../ha-docs/verification.md) を参照する。

親 POM の `default-testCompile` は、各モジュールのテストソースに `ha-common/shared/src/test/java` を加える。[ExceptionArchitectureTest](../ha-common/shared/src/test/java/jp/co/ha/architecture/ExceptionArchitectureTest.java) は実行中のモジュールの `target/classes` だけを読み込み、自作例外の継承を検査する。`ha-common/src/test/java` の単体テストは `ha-common` だけで実行する。

## ビルド環境

[Windows・WSL2 と IDE の設定手順](../ha-docs/content/04_plans/1439/migration.md)に従い、JDK 25 と Maven 3.10.3 を使用する。手動実行用の Flyway Maven Plugin 13.15.0 には Maven 3.10.1 以上が必要。検証スクリプトは PATH の `mvn` を使うため、リポジトリルートで `mvn -v` を確認する。

API・Dashboard・Batch・管理 API の Maven Wrapper 3.4.0 は初回に Maven 3.10.3 を取得し、SHA-512 を照合する。各アプリのディレクトリで Bash は `bash mvnw -v`、Windows は `.\mvnw.cmd -v` を使う。専用 DB のテストを含む場合は、初回とイメージ定義変更時にルートで `docker build --pull -f Dockerfile.mysql -t mysql:9.7.4.1-work3g.1 .` を実行する。ルートから一括ビルドする場合は `bash ha-api/mvnw -f ha-pom/pom.xml clean verify -P local,ci-quality '-Dgroups=!integration'` でも実行できる。Dashboard の npm 監査を含む標準手順は[品質検証](../ha-docs/verification.md)を参照する。

## MyBatis の依存管理

Spring Boot と AWS SDK の BOM を[親 POM](pom.xml)で取り込む。両 BOM の管理外である MyBatis は Starter 4.1.0 から取得し、MyBatis-Spring も Starter に従う。Starter が要求する本体 3.5.19 には[修正前の OGNL](https://github.com/advisories/GHSA-crwc-vw2r-qr6m) が同梱されるため、`dependencyManagement` で本体を 3.5.20 に揃える。

Starter 更新時は[依存ツリー](../ha-docs/content/04_plans/1343/plan.md)と MyBatis JAR 内の `META-INF/maven/ognl/ognl/pom.properties` を確認する。修正版を取り込んだ Starter で[専用 MySQL のテスト](../ha-db/coverage.md#実行方法)が通れば、本体の個別指定を外す。
