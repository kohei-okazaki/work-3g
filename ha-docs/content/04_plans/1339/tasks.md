# Issue #1339 の検証記録

[受入条件](spec.md) と [SQL 一覧](plan.md) に基づく。

- [x] AC-01 リポジトリを横断検索し、アプリケーション側の RowBounds 参照が0件であることを確認した。
- [x] AC-02 全12件のページ検索で LIMIT の開始位置・件数をバインドし、件数取得 SQL に LIMIT がないことを確認した。[共通オプション](../../../../ha-common/src/test/java/jp/co/ha/common/db/DatabaseSupportTest.java) で int 上限を超える位置、ページ指定なし、無効な件数・位置を検証した。
- [x] AC-03 [MapperMySqlTest](../../../../ha-db/src/test/java/jp/co/ha/db/mapper/custom/MapperMySqlTest.java) は専用 MySQL 9.7.4 で11件成功。同日時の有効な問い合わせ5件を2件ずつ取得し、先頭2件・中間2件・最終1件・範囲外0件、空データ、論理削除と総件数を照合した。JDBC による履歴準備後は取得済みの件数を再利用しないようテスト内でセッションキャッシュをクリアした。
- [x] AC-04 起動引数のない実行、複数引数の実行、同じ開始日時の別インスタンスを1件ずつ取得した。[RootPagedApiTest](../../../../ha-root/src/test/java/jp/co/ha/root/contents/RootPagedApiTest.java) で引数なしの実行に続いて同じインスタンスの引数を追加するときの NullPointerException を修正前に再現した。
- [x] AC-05 [HealthInfoReaderTest](../../../../ha-batch/src/test/java/jp/co/ha/batch/HealthInfoReaderTest.java) で同時刻のログを1件ずつ読み、期間・論理削除・再開位置も確認した。Batch 59件を含む Java 全7モジュールの単体テスト908件が成功した。

## 2026-12-18 の結果

JDK 25 で作業ツリーから検証用コピーを作成した。標準の Java 検証は ha-common のテスト209件成功後、既存の Checkstyle 指摘9件で停止した。下記の個別実行で全モジュールのテスト、JaCoCo、Checkstyle、SpotBugs を確認した。

- 単体テスト全件の実行後、主キーを明示するコンストラクタ引数と、検索オプション生成前の入力検証で静的解析の新規指摘を解消した。修正後の関連7クラス95件を再実行し、管理 API の引数集約と Batch 読み取りも成功した。
- 最終ソースで専用 MySQL の ha-db 11件、ha-business 11件と ha-api 契約テスト2件が成功した。上記の単体テストと別に計24件。管理画面の ESLint、型チェック、Vitest 148件も成功した。
- 全7モジュールの Checkstyle 指摘110件はすべてテストの AvoidStarImport。各行が基点の同じファイルに存在した。[Java 規約](../../../../.agents/guidelines/java.md) は JUnit の static import 集約を原則とするが、[Checkstyle](../../../../ha-tools/config/checkstyle/checkstyle.xml) は Assertions と Mockito の2クラスだけを許可する。標準ゲートの正常終了にはこの不一致の解消が必要。SpotBugs は115件すべて既知。検査ルール、既知一覧、下限は変更していない。
- [管理 API の OpenAPI](../../03_design/05_rootapi/openapi.yaml) には従来から 5.11 の操作定義がない。今回の変更は取得範囲と集約処理で、リクエスト・レスポンスの項目や型は変えていない。

## 再現手順

```bash
bash ha-tools/scripts/verification/java.sh --verbose --all
mvn -B -ntp -f ha-pom/pom.xml clean test jacoco:report jacoco:check@jacoco-check checkstyle:check spotbugs:spotbugs -P local,ci-quality '-Dgroups=!integration'
mvn -B -ntp -f ha-pom/pom.xml -pl :ha-api,:ha-business -am test -P local -Dgroups=integration -Dha.mysql.integration=true
mvn -B -ntp -f ha-pom/pom.xml -pl :ha-batch,:ha-root -am test -P local -Dtest=DatabaseSupportTest,MapperContractTest,ActiveRecordMapperSqlTest,HealthInfoActiveSqlTest,HealthInfoSearchServiceImplTest,RootPagedApiTest,HealthInfoReaderTest
bash ha-tools/scripts/verification/frontend.sh
npm --prefix ha-docs test
```
