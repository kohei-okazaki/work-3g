# Issue #1340 の検証記録

[受入条件](spec.md) と [型ごとの判断](plan.md) に基づく。

- [x] AC-01 旧 entity.custom の10型、既存の検索条件、単表 Entity を調査し、用途と変更前後の物理行数を記録した。Java と Mapper XML に旧パッケージの参照は残っていない。
- [x] AC-02 [CustomMapperContractTest](../../../../ha-db/src/test/java/jp/co/ha/db/mapper/CustomMapperContractTest.java) と [HealthInfoSearchServiceImplTest](https://github.com/kohei-okazaki/work-3g/blob/1a4742c7fb001459f95af76c49e02a09ed373777/ha-business/src/test/java/jp/co/ha/business/db/crud/read/impl/HealthInfoSearchServiceImplTest.java) で必須条件の検証と、条件不足時に検索範囲を広げないことを確認した。
- [x] AC-03 [MapperMySqlTest](../../../../ha-db/src/test/java/jp/co/ha/db/mapper/MapperMySqlTest.java) は専用 MySQL で13件成功。管理者 ID・権限管理 ID・権限明細 ID の対応、役割コードと名称、登録・更新日時、外部結合の null、日別集計、起動パラメータの有無を確認した。日次分析の5引数コンストラクタは引数名での解決に失敗したため、型と順番を指定して再検証した。
- [x] AC-04 [DataBaseCommonAspectTest](../../../../ha-db/src/test/java/jp/co/ha/db/aspect/DataBaseCommonAspectTest.java) は4件成功。復号後の書き戻し、record の不変性、機微情報のマスクを検証した。RootReadApiTest の JSON 比較、RootPagedApiTest と RootUserApiTest の応答項目、HealthInfoDashboardServiceTest の画面表示用の値を確認した。
- [x] AC-05 全7モジュールの JUnit 927件が成功した。

## 検証方法

削除したクラスや Mapper XML が残らないよう、ビルド成果物を除いた作業ツリーのコピーで実行した。Testcontainers で起動するテスト専用 MySQL へ Flyway を適用した。

~~~powershell
mvn -B -ntp -f ha-pom/pom.xml -fae test -P local "-Dha.mysql.integration=true"
~~~

直前の #1337 と同じく JUnit のみを実行し、Checkstyle、SpotBugs などの静的解析は実施していない。

## JUnit 実行結果

| モジュール | 実行 | 失敗 | エラー | スキップ |
| --- | ---: | ---: | ---: | ---: |
| ha-common | 209 | 0 | 0 | 0 |
| ha-db | 71 | 0 | 0 | 0 |
| ha-business | 280 | 0 | 0 | 0 |
| ha-root | 146 | 0 | 0 | 0 |
| ha-api | 30 | 0 | 0 | 0 |
| ha-dashboard | 127 | 0 | 0 | 0 |
| ha-batch | 64 | 0 | 0 | 0 |
| 合計 | 927 | 0 | 0 | 0 |
