# Issue #1337 の検証記録

[受入条件](spec.md) と [全16テーブルの調査結果](plan.md) に基づく。

- [x] AC-01 移行前の検索条件メソッド1,484件のうち31件が本番コードで使用されていた。16個の Example と BaseExample、48個の内部クラスはいずれも残存0件。クラスと行数は #1345、#1338 の前後、#1337 の4時点で比較した。
- [x] AC-02 本体の19件の Mapper XML に sql・include は残っていない。期間と任意の ID を [用途別の条件](../../../../ha-db/src/main/java/jp/co/ha/db/condition/) にまとめ、並び順の参照を8ファイルで更新した。旧 SQL ID へのテストからの呼び出しは全件更新・削除の拒否を確認するため維持した。
- [x] AC-03 [MapperMySqlTest](../../../../ha-db/src/test/java/jp/co/ha/db/mapper/MapperMySqlTest.java) で2ユーザの登録期間、同日時、逆転期間、ID の省略、論理削除、前回 ID の厳密な上限、複数・空・null の IN 条件を検証した。[HealthInfoSearchServiceImplTest](https://github.com/kohei-okazaki/work-3g/blob/e1af65376d2e6d336bafb9e15d6585d68dbddfe8/ha-business/src/test/java/jp/co/ha/business/db/crud/read/impl/HealthInfoSearchServiceImplTest.java) でサービスの呼び出しから生成 SQL とバインド値までの16件が成功した。
- [x] AC-04 MapperContractTest、ActiveRecordMapperSqlTest、MapperMySqlTest で並び順とページ境界、取得上限0、行ロックを確認した。AccountRecoveryPersistenceTest で同時実行時のパスワード変更と失敗時のロールバックを確認した。
- [x] AC-05 Java 全7モジュールの JUnit 921件が成功した。専用 MySQL を使う MapperMySqlTest 12件を含む。

## 検証条件

削除済みクラスが残らないよう、現在のソースとテストをビルド成果物のない作業ディレクトリに複製した。リポジトリルート相当のディレクトリで次のコマンドを実行し、Testcontainers の専用 MySQL を使用した。

~~~powershell
mvn -B -ntp -f ha-pom/pom.xml -fae test -P local "-Dha.mysql.integration=true"
~~~

依頼に従い Checkstyle、SpotBugs などの静的解析は実施対象外とした。

## JUnit 実行結果

| モジュール | 実行 | 失敗 | エラー | スキップ |
| --- | ---: | ---: | ---: | ---: |
| ha-common | 209 | 0 | 0 | 0 |
| ha-db | 67 | 0 | 0 | 0 |
| ha-business | 278 | 0 | 0 | 0 |
| ha-root | 146 | 0 | 0 | 0 |
| ha-api | 30 | 0 | 0 | 0 |
| ha-dashboard | 127 | 0 | 0 | 0 |
| ha-batch | 64 | 0 | 0 | 0 |
| 合計 | 921 | 0 | 0 | 0 |
