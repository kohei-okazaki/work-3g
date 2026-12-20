# MyBatis 関連の Maven 依存関係の最適化（Issue #1343）

[Issue #1343](https://github.com/kohei-okazaki/work-3g/issues/1343) の調査後、依頼者の指定により当初のバージョン維持方針を変更した。親 POM に依存宣言をまとめる元の構成を維持し、Spring Boot の BOM が管理するバージョンを優先する。管理対象外の MyBatis 本体と MyBatis-Spring は Starter の指定に従う。

- AC-01 全 POM と本番・テストの API 利用箇所を確認する。
- AC-02 親 POM の MyBatis 関連の宣言は Starter だけにまとめ、MyBatis 専用の BOM を追加しない。子 POM に重複宣言を残さない。
- AC-03 local・dev の依存ツリーを比較する。MyBatis 本体の変更を確認し、他のライブラリのバージョンとスコープを維持する。
- AC-04 全7モジュールをビルドし、品質ゲートと結合テストで自動構成、Mapper、Spring Batch、Flyway、JDBC の動作を確認する。
