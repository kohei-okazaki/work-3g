# ha-db のテストとカバレッジ

Entity・検索条件・取得専用 DTO も含め、モジュール全体に [POM](pom.xml) の下限（行 99%、分岐 86%）を適用する。[下限の算出根拠](../ha-docs/java-coverage.md)

[#1345 の比較基準](baseline-1345.md) と [#1332 の最終検証](../ha-docs/content/04_plans/1332/report.md#品質検証) で全 Java モジュールの品質指標と専用 MySQL の結果を比較できる。

## 実行方法

リポジトリルートで JDK 25、Maven、UTF-8 を使う。[DB 規約の検証項目](../.agents/guidelines/database.md#テスト品質検証) に沿って JUnit を更新したら、次の順で確認する。

1. `bash ha-tools/scripts/verification/java.sh --all` で全利用先の JUnit、JaCoCo、Checkstyle、SpotBugs と既知指摘の比較を実行する。標準検証は `integration` タグを除外する。
2. 下記の結合テストで SQL の実行結果を確認する。業務層の永続化・トランザクションにも影響する場合は、ha-db を含めて `mvn -f ha-pom/pom.xml -pl :ha-business -am test -P local -Dgroups=integration -Dha.mysql.integration=true` を実行する。API 契約も対象なら `:ha-business` を `:ha-api` に替える。
3. 各回の [レポート](../ha-docs/verification.md) で対象テストの実行件数・失敗・スキップと品質判定を確認する。SQL と XML の検証は行カバレッジだけでは判定できない。

### ha-db の個別実行

同じソースの ha-common を使うため、`-am` を指定する。

```bash
# 単体のみ。CI と同じタグ条件
mvn -f ha-pom/pom.xml -pl :ha-db -am clean test jacoco:report -P local '-Dgroups=!integration'

# 初回・イメージ変更時に準備
docker build --pull -f Dockerfile.mysql -t mysql:9.7.4.1-work3g.1 .

# 結合のみ。標準検証のレポートを消さずに実行する
mvn -f ha-pom/pom.xml -pl :ha-db -am test -P local -Dgroups=integration

# 単体と結合を同時に計測
mvn -f ha-pom/pom.xml -pl :ha-db -am clean test jacoco:report -P local
```

`clean` で前回の結果が消えるため、比較時は `ha-db/target/site/jacoco` の CSV と XML、`ha-db/target/surefire-reports` を先に退避する。`clean` なしで結合テストを追加すると以前のレポートも残るので、今回の実行件数は Maven の集計で確認する。結合を含むカバレッジは同時実行の結果を使い、別々に取得した実行行数を加算しない。

[MapperMySqlTest](src/test/java/jp/co/ha/db/mapper/MapperMySqlTest.java) には Docker と `mysql:9.7.4.1-work3g.1` をビルド・実行できる環境が必要。Testcontainers 2.0.5 が起動した専用 MySQL に Flyway 12.11.0 で [マイグレーション](src/main/resources/db/migration/) を適用する。各テストで自動コミットを切った SqlSession を開き、終了時にロールバックして閉じる。クラス終了時にコンテナを停止する。開発 DB や AWS の設定は不要。

## 現在の検証範囲

- AI健康分析は [Mapper と SQL ID](src/test/java/jp/co/ha/db/mapper/MapperContractTest.java)、[バインド値・結果型](src/test/java/jp/co/ha/db/mapper/AiHealthAnalysisSqlTest.java)、[V1.0.17 からの移行](src/test/java/jp/co/ha/db/mapper/AiHealthAnalysisMigrationTest.java)、[専用 MySQL の本人・同意・ページ境界・同時実行](src/test/java/jp/co/ha/db/mapper/AiHealthAnalysisMySqlTest.java)、[業務層の利用枠と削除順](../ha-business/src/test/java/jp/co/ha/business/component/AiHealthLedgerMySqlTest.java) を検証する。

- [食事の SQL 契約](src/test/java/jp/co/ha/db/mapper/FoodMapperTest.java) は食事・明細の採番、所有者・未削除条件、成分の一括登録とよく利用する食品の本人条件を確認する。[移行試験](src/test/java/jp/co/ha/db/mapper/FoodMigrationTest.java) と [食事の MySQL 結合試験](../ha-business/src/test/java/jp/co/ha/business/component/MealMySqlTest.java) は4表の作成、版の訂正・廃止、本人以外の拒否、再利用、登録・更新途中のロールバックを検証する。
- [食品の SQL 契約](src/test/java/jp/co/ha/db/mapper/FoodMapperTest.java) は採番、複数行のバインド、履歴による排他、取得列・並び順を確認する。[出力の結合試験](../ha-batch/src/test/java/jp/co/ha/batch/nutrition/NutritionImportMySqlTest.java)では同時再送、同一時点の出力と件数を確認する。専用 MySQL の [移行試験](src/test/java/jp/co/ha/db/mapper/FoodMigrationTest.java) は既存マスタ・Batch 実行履歴・既存キーの初期権限と一時キーへの許可禁止、[業務層の試験](../ha-business/src/test/java/jp/co/ha/business/component/FoodImportMySqlTest.java) は新規構築、マスタの外部キー制約、並行取込、切替失敗と再試行、20件単位の検索・廃止・重量換算を確認する。

- [OperationSummarySqlTest](src/test/java/jp/co/ha/db/mapper/OperationSummarySqlTest.java) は管理画面の運用概要で取得する列、期間、バインド順、最新情報の並び順と件数制限を検証する。専用 MySQL では論理削除、年末年始の境界、HTTP ステータス未確定と 400～599 の判定、同一ジョブの再実行、実行中の表示対象、同一日時の最新 5 件を確認する。
- [MapperRowContractTest](src/test/java/jp/co/ha/db/mapper/MapperRowContractTest.java) は Mapper XML から読み込んだ 14 種類の検索結果の列名・プロパティ・値の対応と、問い合わせ・権限明細の登録列とバインド値の順序を検証する。
- [HealthInfoActiveSqlTest](src/test/java/jp/co/ha/db/mapper/HealthInfoActiveSqlTest.java) は健康情報 ID と利用者 ID の指定有無、期間一覧と期間内件数で異なる利用者条件を検証する。[DataBaseCommonAspectTest](src/test/java/jp/co/ha/db/aspect/DataBaseCommonAspectTest.java) は日時設定失敗時の処理中断、復号対象、ログのマスクも確認する。

- [#1341 の検証](../ha-docs/content/04_plans/1341/tasks.md) では JDBC 生成キーの書き戻し先6件を確認する。専用 MySQL で管理者の並行登録・ロールバック、明示した主キーの維持、お知らせとメモの採番値による再取得を検証する。
- [#1336 の検証](../ha-docs/content/04_plans/1336/tasks.md) では16テーブルの主キープロパティと直列化対象のフィールドを確認する。専用 MySQL では採番後の複合ユーザ検索、ファイル設定の検索・全列更新、お知らせの物理削除、健康情報の所有者条件も確認する。

- [MapperContractTest](src/test/java/jp/co/ha/db/mapper/MapperContractTest.java) は19個の Mapper の公開メソッドと SQL ID を [利用一覧](../ha-docs/content/04_plans/1338/plan.md) に合わせて検証する。登録時の採番と NULL、全列更新と部分更新、主キー条件、検索条件、ページ指定、ソート列の許可リストも確認する。
- [SQL 契約テスト](src/test/java/jp/co/ha/db/mapper/) は結合・集計・明細の結果型、論理削除、ロック、バインド順を検証する。MapperMySqlTest は API ログと健康情報のページ境界、健康情報・ユーザの日別件数、問い合わせの結合、回復メールとロールバックを専用 MySQL で確認する。
- [#1333 の検証](../ha-docs/content/04_plans/1333/tasks.md) では、専用 MySQL で空条件からの書き込み防止、お知らせの部分更新、権限管理ID単位の明細削除を確認する。
- XML と抽象メソッドは JaCoCo の実行行に含まれない。SQL は BoundSql と実行結果、Spring のトランザクション境界は [業務層の結合テスト](../ha-business/src/test/java/jp/co/ha/business/) で確認する。

## Issue #1335 の計測履歴

[変更前後の指標と検証記録](../ha-docs/content/04_plans/1335/tasks.md)。未使用の検索を廃止したため、残した型のうち未実行のコードが増えた。単体の行カバレッジは 981/4,887（20.07%）から 811/4,887（16.60%）に変化した。XML と抽象メソッドの削除では計測対象行は減らない。

## [Issue #1289](../ha-docs/content/04_plans/1289/tasks.md) の変更前後

JDK 25、JaCoCo 0.8.14、`local`、`!integration` で同じ範囲を計測した。変更後は全件検証の `ci-quality` も有効にした。

| 条件 | JUnit | 行 | 分岐 |
| --- | ---: | ---: | ---: |
| 廃止前 | 63 | 894/4,918 (18.18%) | 112/271 (41.33%) |
| 廃止後 | 53 | 843/4,843 (17.41%) | 103/261 (39.46%) |

プラグイン4種の削除で計測対象が75行、実行済みの行が60行減った。残るコードの実行行数は834行から843行に増えた。専用テスト11件を削除し、条件一覧の変更を防ぐテスト1件を追加した。別途実行した専用 MySQL の6件はこの単体計測に含めていない。

## Issue #1319 の計測履歴（生成ツール廃止前）

以下は当時の16テーブルのモデル48ファイルと Mapper 16インターフェースを生成由来として分類した記録。独自実装には当時のプラグイン4種も含む。現在の品質判定にはこの分類を使用しない。

JaCoCo 0.8.14 の ha-db 単体モジュールの値。変更前は Issue の値と既存レポートを照合した。独自実装は CSV の PACKAGE が `jp.co.ha.db.entity` かつ CLASS が BaseExample 以外の96クラスを別集計した残り19クラス。内部クラスも含め、各指標の COVERED 合計を MISSED と COVERED の合計で割る。クラスは命令実行数が正の行を数える。

| 条件 | JUnit | 行 | 分岐 | 命令 | メソッド | クラス |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| 変更前・単体 | 48 | 833/4,918 (16.94%) | 105/271 (38.75%) | 14.98% | 17.07% | 97.39% |
| 変更後・単体 | 63 | 894/4,918 (18.18%) | 112/271 (41.33%) | 16.06% | 18.10% | 97.39% |
| 変更後・単体＋結合 | 66 | 947/4,918 (19.26%) | 112/271 (41.33%) | 16.83% | 19.57% | 98.26% |

| 集計範囲 | 計測行 | 変更前・単体（行 / 分岐） | 変更後・単体（行 / 分岐） | 変更後・単体＋結合（行 / 分岐） |
| --- | ---: | ---: | ---: | ---: |
| 独自実装 | 329 | 44.07% / 87.23% | 48.94% / 91.49% | 54.71% / 91.49% |
| 生成由来 | 4,589 | 14.99% / 28.57% | 15.97% / 30.80% | 16.71% / 30.80% |
| うち GeneratedCriteria 16クラス | 3,256 | 4.91% / 20.00% | 5.34% / 22.50% | 5.34% / 22.50% |
| GeneratedCriteria だけを除いた試算 | 1,662 | 40.49% / 65.77% | 43.32% / 68.47% | 46.51% / 68.47% |

生成由来は全行の93.31%を占める。変更前の未実行4,085行のうち3,901行が生成由来で、GeneratedCriteria だけで3,096行ある。特に ApiLog、User、HealthInfo、InquiryManagement、InquiryTypeMt、RootLoginInfo の順に344、288、272、264、212、208行が未実行だった。

### 当時の次期基準案（未適用）

- 単体 CI の全体下限を行18%、分岐40%とする案を別 Issue で検討する。単体の実測から切り下げ、結合テストの実行有無に左右されない基準にする。独自実装は行48%、分岐90%を目安に併記し、分岐が47件と少ないため未実行件数も確認する。
- 除外は行わず、全体と独自実装を並べて追跡する。生成由来をすべて除くと単体の行は48.94%になるが、条件の組み立てや主キーの受け渡しが集計から消える。
