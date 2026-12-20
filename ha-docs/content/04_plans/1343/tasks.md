# Issue #1343 の検証記録

[受入条件](spec.md) と [依存関係の比較結果](plan.md) に基づく。

- [x] AC-01 全8件の POM、Starter の依存関係、Java コードとテストの利用箇所を確認した。
- [x] AC-02 Spring Boot BOM で管理されていない Starter だけを ha-pom で 4.1.0 と指定した。MyBatis 専用の BOM は取り込まず、本体と MyBatis-Spring の直接宣言・個別バージョン指定を削除した。
- [x] AC-03 local・dev の両方で Maven の依存ツリーを比較した。全モジュールで MyBatis だけが 3.6.0 から 3.5.19 に変わり、その他の解決バージョン・スコープに変更はなかった。
- [x] AC-04 3.5.19 に合わせて MapperSql では2引数の ParamNameResolver を使い、動的 SQL の追加パラメータを優先して値を取得する。MapperContractTest はパラメータのプロパティ名から実際の値を取得する。SQL の検証内容と期待値は維持した。
- [x] AC-04 4アプリの起動、DbConfigTest、MapperMySqlTest、HealthInfoReaderTest が成功した。4つの実行可能 JAR に MyBatis 3.5.19 が1件ずつ含まれ、変更前のビルドと比較して他の外部ライブラリ名と CRC は一致した。テスト専用ライブラリと MyBatis Generator は含まれない。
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
