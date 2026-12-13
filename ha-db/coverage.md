# ha-db のテストとカバレッジ

[Issue #1319](https://github.com/kohei-okazaki/work-3g/issues/1319) の調査結果。計測対象と POM の行下限 16% は維持する。

## 実行方法

リポジトリルートで JDK 25、Maven、UTF-8 を使う。全利用先を含む標準検証は `bash ha-tools/scripts/verification/java.sh ha-db`。ha-db に絞った再計測では、同じソースの ha-common を使うため `-am` を指定する。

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

## 計測対象の分類

| 分類 | 判定と確認方法 |
| --- | --- |
| 生成された標準処理 | `@mbg.generated` がある16テーブル分の Entity、Key、Example 各16ファイルと Mapper 16インターフェース。主キーの対応、条件の組み立て、CRUD を代表ケースで確認する。 |
| 生成後に保守する処理 | 生成元 Mapper XML 16本のうち ApiLog、HealthInfo、NewsInfo、RootUserNoteInfo のページングと上限指定、User、HealthInfo、RootLoginInfo、RootUserRoleMngMt の採番値取得を含む。RootLoginInfo は明示した selectKey を優先する。独自変更はマーカーが残っていても契約テストの対象とする。 |
| 独自モデル・Mapper・SQL | BaseExample、entity/custom 10型、mapper/custom 11インターフェース。XML 10本と DataPurgeMapper.SqlProvider の SQL を、生成 SQL、バインド順、実行結果で確認する。 |
| 設定・拡張 | DbConfig、DbCacheConfig、DataBaseCommonAspect、[生成設定](src/main/resources/generatorConfig.xml) の独自プラグイン4種。生成処理は DB から再生成せず、メモリ上で Java と XML の要素を渡して検証する。 |

[生成対象名の一覧](../ha-tools/config/spotbugs/exclude.xml) とマーカー、Git 履歴を照合した。比較起点 `90d36482c` 以降、上記のモデル48本と Mapper インターフェース16本に差分はない。標準処理はこの範囲で未変更と分類した。生成直後の原本との完全一致は未確認で、クラスの説明などに手書きの箇所もある。生成設定で有効なテーブルだけでは過去の生成範囲を特定できない。

## 計測結果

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

## 次期基準の提案

- 単体 CI の全体下限を行18%、分岐40%とする案を別 Issue で検討する。単体の実測から切り下げ、結合テストの実行有無に左右されない基準にする。独自実装は行48%、分岐90%を目安に併記し、分岐が47件と少ないため未実行件数も確認する。
- 除外は行わず、全体と独自実装を並べて追跡する。生成由来をすべて除くと単体の行は48.94%になるが、条件の組み立てや主キーの受け渡しが集計から消える。直接保守する Java を追加した場合は生成マーカーだけで判断せず、独自実装の集計に含める。
- XML と抽象メソッドには JaCoCo の実行行がない。SQL の変更時は BoundSql で条件分岐・バインド順を、MySQL で JOIN、論理削除、ページ境界、状態遷移、制約違反とロールバックを検証する。今回の結合テストは MyBatis の JDBC トランザクションを対象とする。Spring のトランザクション境界はアプリ側で検証する。
