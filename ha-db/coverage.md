# ha-db のテストとカバレッジ

Entity、Key、Example とその内部クラスも含め、モジュール全体の行カバレッジに POM の下限 16.4% を適用する。[下限の算出根拠](../ha-docs/java-coverage.md)

[#1345 の最適化前の計測結果](baseline-1345.md) に全 Java モジュールの比較基準と専用 MySQL の結果を記録する。

## 実行方法

リポジトリルートで JDK 25、Maven、UTF-8 を使う。全利用先を含む標準検証は `bash ha-tools/scripts/verification/java.sh --all`。ha-db に絞った再計測では、同じソースの ha-common を使うため `-am` を指定する。

```bash
# 単体のみ。CI と同じタグ条件
mvn -f ha-pom/pom.xml -pl :ha-db -am clean test jacoco:report -P local '-Dgroups=!integration'

# 結合のみ
mvn -f ha-pom/pom.xml -pl :ha-db -am clean test -P local -Dgroups=integration

# 単体と結合を同時に計測
mvn -f ha-pom/pom.xml -pl :ha-db -am clean test jacoco:report -P local
```

各回の `clean` で前回の結果が消えるため、比較時は ha-db/target/site/jacoco の CSV と XML、ha-db/target/surefire-reports を先に退避する。結合を含む値は同時実行の結果を使い、別々に取得した実行行数を加算しない。

[MapperMySqlTest](src/test/java/jp/co/ha/db/mapper/custom/MapperMySqlTest.java) には Docker と `mysql:9.7.4` を取得・実行できる環境が必要。Testcontainers 2.0.5 が起動した専用 MySQL に Flyway 12.11.0 で [マイグレーション](src/main/resources/db/migration/) を適用する。各テストで自動コミットを切った SqlSession を開き、終了時にロールバックして閉じる。クラス終了時にコンテナを停止する。開発 DB や AWS の設定は不要。

## 現在の検証範囲

- [#1336 の検証](../ha-docs/content/04_plans/1336/tasks.md) では16テーブルの主キープロパティと直列化対象のフィールドを確認する。専用 MySQL では採番後の複合ユーザ検索、ファイル設定の検索・全列更新、お知らせの物理削除、健康情報の所有者条件も確認する。

- [MapperContractTest](src/test/java/jp/co/ha/db/mapper/MapperContractTest.java) は16テーブルの公開メソッドと SQL ID を [利用一覧](../ha-docs/content/04_plans/1335/plan.md) に合わせて検証する。登録時の採番と NULL、全列更新と部分更新、主キー条件、検索条件、ページ指定、条件一覧の読み取り専用ビューも確認する。
- [SQL 契約テスト](src/test/java/jp/co/ha/db/mapper/custom/) は結合・集計・明細の結果型、論理削除、ロック、バインド順を検証する。MapperMySqlTest は API ログと健康情報のページ境界、健康情報・ユーザの日別件数、問い合わせの結合、回復メールとロールバックを専用 MySQL で確認する。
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
