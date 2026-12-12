# 実装計画

1. 共通の `jdbc.properties` を `spring.datasource.*` に移行する。4アプリの `spring.config.import` を維持し、接続情報には `SPRING_DATASOURCE_URL`、`SPRING_DATASOURCE_USERNAME`、`SPRING_DATASOURCE_PASSWORD` を利用する。
2. `DbConfig` のDataSourceとTransactionManagerのBeanを削除し、親POMのJDBC Starterに含まれるHikariCPを利用する。MyBatis、DB共通AOP、および明示的なトランザクション定義を維持する。不要になる `JdbcProperties` とDBCP2依存関係を削除する。
3. 接続とトランザクションの結合テストを追加し、4アプリを含むMavenリアクターでテスト・静的解析を実施する。
4. 設計書とライブラリ一覧を更新する。Docker、Terraform、CI/CDでは既存の変数とFlyway制御を引き継げることを確認する。AWSリソースへの変更は行わない。

設定の移行とアプリケーションの変更は同じ成果物で配布する。切り戻しが必要な場合は、旧成果物に戻すことで旧設定キーと旧プールの構成も復元される。
