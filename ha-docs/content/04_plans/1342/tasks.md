# Issue #1342 の検証記録

[受入条件](spec.md) に対する作業結果を示す。

- [x] AC-01 [調査結果](plan.md) に4アプリの設定経路、独自エイリアスと JDBC 型の用途を記録した。
- [x] AC-02 mybatis.properties、mybatis-config.xml、DbConfig の @PropertySource を削除した。ビルドした ha-db の JAR に旧ファイルがなく、19件の Mapper XML がソースと一致することを確認した。
- [x] AC-03 [DbConfigTest](../../../../ha-db/src/test/java/jp/co/ha/db/config/DbConfigTest.java) を更新した。変更前は local・dev とも旧 config-location を検出して失敗し、削除後は2件とも成功した。Factory と Template の生成元と参照関係、データソースの共有、標準の LongTypeHandler、すべての Mapper メソッドに対応する SQL、キャッシュとトランザクションを確認した。
- [x] AC-03 追加検証では、4アプリのリソースを個別にクラスパスに置き、共通 YAML の直接指定を外した DbConfigTest 相当の処理を実行した。アプリ別 YAML から common.yml とプロファイル別 YAML が読み込まれ、local と dev の計8通りすべてで19 Mapper が登録された。接続先は H2 に限定し、稼働中の dev 環境には接続していない。
- [x] AC-03 [MapperMySqlTest](../../../../ha-db/src/test/java/jp/co/ha/db/mapper/MapperMySqlTest.java) で専用 MySQL の HEALTH_INFO_FILE_SETTING に BIGINT の最大値を主キーとして登録し、Long.MAX_VALUE で検索して同じ値を取得できた。
- [x] AC-04 全7モジュールの品質ゲートに合格した。全テストで失敗・エラー・スキップは0件。SpotBugs の指摘はすべて既知指摘一覧と一致し、JaCoCo の行カバレッジは各 POM の下限を満たした。

## 実行方法

旧リソースの混入を防ぐため、ビルド成果物を含めない作業ツリーのコピーを2つ用意し、標準検証と結合テストを別々に実行した。行カバレッジは標準検証時の値を示す。

~~~powershell
mvn -B -ntp -f ha-pom/pom.xml -fae -T 2 clean verify -P local,ci-quality "-Dgroups=!integration"
mvn -B -ntp -f ha-pom/pom.xml -fae -pl :ha-api -am test -P local "-Dgroups=integration" "-Dha.mysql.integration=true"
~~~

| モジュール | 通常テスト | 結合テスト | Checkstyle | SpotBugs（既知） | 行カバレッジ |
| --- | ---: | ---: | ---: | ---: | ---: |
| ha-common | 209 | 0 | 0 | 8 | 90.91% |
| ha-db | 60 | 15 | 0 | 0 | 46.13% |
| ha-business | 269 | 11 | 0 | 32 | 91.70% |
| ha-root | 146 | 0 | 0 | 46 | 97.27% |
| ha-api | 28 | 2 | 0 | 0 | 100.00% |
| ha-dashboard | 127 | 0 | 0 | 1 | 97.57% |
| ha-batch | 64 | 0 | 0 | 26 | 91.00% |
| 合計 | 903 | 28 | 0 | 113 | — |
