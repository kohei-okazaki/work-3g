# Issue #1338 の検証記録

[受入条件](spec.md) と [呼び出し元・移行先の一覧](plan.md) に基づく。

- [x] AC-01 Java の呼び出し、XML の namespace と SQL ID、Batch の queryId を照合した。Example 引数の21メソッドを廃止し、[MapperContractTest](../../../../ha-db/src/test/java/jp/co/ha/db/mapper/MapperContractTest.java) で19個の Mapper の公開メソッドと SQL ID が一致することを検証した。
- [x] AC-02 [MapperMySqlTest](../../../../ha-db/src/test/java/jp/co/ha/db/mapper/MapperMySqlTest.java) で論理削除、本人・別人・ID 不足の健康情報取得、問い合わせの有効条件と送信要求の状態を確認した。業務層の MySqlPersistenceIntegrationTest と AccountRecoveryPersistenceTest は期限切れ・削除済みアカウント、回復先の変更、同時実行、消費失敗時のロールバックを検証する。
- [x] AC-03 専用 MySQL で同順位のページ境界、実行履歴と起動引数のまとめ方、一覧と総件数を確認した。MapperContractTest と ActiveRecordMapperSqlTest は不正な並び順の拒否とページ指定のバインドを検証する。
- [x] AC-04 DataPurgeMapperTest と DataPurgeTaskletTest で対象テーブルと保存期限、対象外キーの拒否を確認した。MapperMySqlTest では主キー更新・削除が他の行に影響しないことも検証した。
- [x] AC-05 全 Java モジュールの JUnit が成功した。専用 MySQL を使用する結合テストを含む。

## 実行方法

リポジトリのルートで次のコマンドを実行する。MySQL は Testcontainers がテスト専用に起動する。

~~~powershell
mvn -B -ntp -f ha-pom/pom.xml -fae test -P local "-Dha.mysql.integration=true"
~~~

依頼に従い検証範囲を JUnit に限定した。Checkstyle、SpotBugs などの静的解析は対象外とした。


## 最終実行結果

| モジュール | 実行 | 失敗 | エラー | スキップ |
| --- | ---: | ---: | ---: | ---: |
| ha-common | 209 | 0 | 0 | 0 |
| ha-db | 66 | 0 | 0 | 0 |
| ha-business | 278 | 0 | 0 | 0 |
| ha-root | 146 | 0 | 0 | 0 |
| ha-api | 30 | 0 | 0 | 0 |
| ha-dashboard | 127 | 0 | 0 | 0 |
| ha-batch | 64 | 0 | 0 | 0 |
| 合計 | 920 | 0 | 0 | 0 |
