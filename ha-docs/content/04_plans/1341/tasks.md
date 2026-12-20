# Issue #1341 の検証記録

[受入条件](spec.md) に対する検証内容を記載する。

- [x] AC-01 [全27テーブルと19 Mapper の調査](plan.md) で、登録 SQL 15件と採番値を使用する6経路を特定した。
- [x] AC-02 [MapperContractTest](../../../../ha-db/src/test/java/jp/co/ha/db/mapper/MapperContractTest.java) で JDBC 生成キーと主キープロパティの組を確認し、SQL ID の照合対象に selectKey も含めた。変更前の XML では、6件中 RootLoginInfo の SelectKeyGenerator、NewsInfo と RootUserNoteInfo の NoKeyGenerator で計3件失敗した。変更後は6件とも成功した。
- [x] AC-03 [MapperMySqlTest](../../../../ha-db/src/test/java/jp/co/ha/db/mapper/MapperMySqlTest.java) で利用者・健康情報の採番値による検索と、お知らせ・メモの S3 キーの再取得を確認した。UserTransactionTest で利用者の関連登録、RootUserTransactionTest で実際の登録サービス・Mapper を使った管理者登録と権限の照合を確認した。NewsComponentTest と NoteMutationApiTest は外部送信をモックし、S3 本文 JSON と Slack 通知に渡す ID を検証した。
- [x] AC-04 専用 MySQL で、独立した2接続から権限管理と管理者を各2組登録した。ログイン ID 4件の一意性、各 ID で取得した識別文字列と権限管理 ID、ロールバック後に検索できないことを確認した。お知らせに明示した ID も保持された。API ログ取込は生成キーに依存しない。
- [x] AC-05 全7モジュールの JUnit 931件が成功した。専用 MySQL の15件を含む。

## 実行方法

ビルド成果物を含めずに作業ツリーを複製して実行した。MapperMySqlTest は Testcontainers の専用 MySQL に Flyway を適用する。

~~~powershell
mvn -B -ntp -f ha-pom/pom.xml -fae test -P local "-Dha.mysql.integration=true"
~~~

## JUnit 実行結果

| モジュール | 実行 | 失敗 | エラー | スキップ |
| --- | ---: | ---: | ---: | ---: |
| ha-common | 209 | 0 | 0 | 0 |
| ha-db | 75 | 0 | 0 | 0 |
| ha-business | 280 | 0 | 0 | 0 |
| ha-root | 146 | 0 | 0 | 0 |
| ha-api | 30 | 0 | 0 | 0 |
| ha-dashboard | 127 | 0 | 0 | 0 |
| ha-batch | 64 | 0 | 0 | 0 |
| 合計 | 931 | 0 | 0 | 0 |

## 静的解析結果（Checkstyle 設定変更前）

JUnit 実行後、同じソースで Checkstyle と SpotBugs を追加実行した。解析は完了したが、[既知指摘一覧](../../../../ha-tools/config/java-static-analysis-baseline.tsv) に含まれない指摘が123件あり、[JavaQualityGate](../../../../ha-tools/ci/JavaQualityGate.java) の判定は全7モジュールで不合格となった。

~~~powershell
mvn -B -ntp -f ha-pom/pom.xml -fae -P local,ci-quality test-compile checkstyle:check spotbugs:check jacoco:report
foreach ($module in 'ha-common','ha-db','ha-business','ha-root','ha-api','ha-dashboard','ha-batch') {
    java ha-tools/ci/JavaQualityGate.java check $module "$module/target" jar
}
~~~

| モジュール | Checkstyle 指摘数 | SpotBugs 指摘数 | うち SpotBugs 一覧外 |
| --- | ---: | ---: | ---: |
| ha-common | 9 | 8 | 0 |
| ha-db | 3 | 0 | 0 |
| ha-business | 19 | 32 | 0 |
| ha-root | 36 | 46 | 0 |
| ha-api | 17 | 0 | 0 |
| ha-dashboard | 18 | 1 | 0 |
| ha-batch | 18 | 29 | 3 |
| 合計 | 120 | 116 | 3 |

- Checkstyle の120件はすべてテストコードで、全件が一覧外。変更前の 1a4742c7f でも同じファイル・ルール・ソース行で同数の指摘を確認した。110件は static import のワイルドカードで、[Java 規約](../../../../.agents/guidelines/java.md) はテストでの使用を原則とする一方、[Checkstyle 設定](../../../../ha-tools/config/checkstyle/checkstyle.xml) は JUnit Assertions と Mockito のみを許可していた。残り10件は Javadoc、クラスの公開範囲、フィールド名に関する指摘。
- SpotBugs は113件が既知。残る3件は [DataPurgeTasklet](../../../../ha-batch/src/main/java/jp/co/ha/batch/datapurge/DataPurgeTasklet.java#L49) のコンストラクタで参照を保持する箇所の EI_EXPOSE_REP2。解析対象の本番 class ファイル638件を 1a4742c7f のビルド結果と比較し、すべてバイト単位で一致した。
- 既知指摘一覧のうち今回検出されなかったものは UserRecoveryController の1件と DataPurgeTasklet の旧ハッシュ2件。今回の確認では解析設定と既知指摘一覧を変更していない。

## Checkstyle 設定変更後の再検証

[Java 規約](../../../../.agents/guidelines/java.md) に合わせ、[Checkstyle 設定](../../../../ha-tools/config/checkstyle/checkstyle.xml) のクラス指定を廃止した。src/test/java 配下では宣言元に関係なく static import のワイルドカードを許可する。本番コードではすべてのワイルドカードを、テストでは通常の import のワイルドカードを検出することを検証用サンプルで確認した。

~~~powershell
mvn -B -ntp -f ha-pom/pom.xml -fae -P local,ci-quality test-compile checkstyle:check
~~~

全7モジュールで Checkstyle の指摘は120件から10件に減り、static import の指摘110件のみが解消した。残りは ha-db 1件、ha-business 3件、ha-batch 6件。直前の SpotBugs 結果を使って JavaQualityGate を再実行し、上記3モジュールで計13件が既知指摘一覧外となった。ほかの4モジュールは合格した。

## 指摘修正後の最終結果

全7モジュールが品質ゲートに合格した。Checkstyle の指摘は0件で、SpotBugs の指摘は全件が既知指摘一覧と一致した。JUnit の失敗・エラー・スキップはなく、JaCoCo の行カバレッジは全モジュールで各 POM の下限を満たした。

- MapperMySqlTest、MapperSql、DataPurgeTaskletTest の Javadoc とクラスの公開範囲を修正した。データパージのモックは各テスト内で生成する。
- DataPurgeTasklet のコンストラクタをパッケージ内に限定した。Spring のコンストラクタ注入と削除条件は維持した。別途、Spring のステップスコープで生成した Tasklet に空の対象リストを渡し、削除用 Mapper を呼び出さず正常終了することを確認した。
- [既知指摘一覧](../../../../ha-tools/config/java-static-analysis-baseline.tsv) から検出されなくなった DataPurgeTasklet の旧2件と UserRecoveryController の1件を削除した。新たな指摘や除外条件は追加していない。

標準検証と結合テストは別々の検証用コピーで実行した。行カバレッジは標準検証時の値を示す。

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
