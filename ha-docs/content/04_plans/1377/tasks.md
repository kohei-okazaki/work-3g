# 期間集計と目標の確認記録

[受入条件](spec.md) ・ [実装順](plan.md)

## 受入条件ごとの検証

| 条件 | 確認内容 | 試験 |
| --- | --- | --- |
| AC-01 | 既存の食事テーブルから V1.0.14 を1回適用し、再実行時は追加なし。所有者、過去日の適用、同日変更、全解除、DB の制約を確認した。 | [移行](../../../../ha-db/src/test/java/jp/co/ha/db/mapper/FoodMigrationTest.java) ・ [SQL](../../../../ha-db/src/test/java/jp/co/ha/db/mapper/FoodMapperTest.java) ・ [MySQL](../../../../ha-business/src/test/java/jp/co/ha/business/component/MealMySqlTest.java) |
| AC-02 | 訂正前と訂正後の版、複数ページ分の食事、修正・削除、他人の食事の除外、未登録・欠損・推定ゼロ・実測ゼロを照合した。 | [食事と集計](../../../../ha-business/src/test/java/jp/co/ha/business/component/MealMySqlTest.java) ・ [成分の状態](../../../../ha-business/src/test/java/jp/co/ha/business/food/service/NutritionServiceTest.java) |
| AC-03 | 年をまたぐ週とうるう月で、日別の未丸め値の和と期間計が一致した。目標変更を含む比較、PFC の各比率と分母ゼロ、今日までの打ち切りを確認した。 | [期間と算式](../../../../ha-business/src/test/java/jp/co/ha/business/food/service/NutritionServiceTest.java) |
| AC-04 | 本人の許可、他人の参照・更新の拒否、異常通知の内容、3操作の項目を照合した。共通業務を呼び出し、1,500 kcal を目標 2,000 kcal と比較した結果は差分 −500 kcal、達成率 75.0 %。 | [OpenAPI](../../03_design/02_api/openapi.yaml) ・ [契約と共通業務](../../../../ha-api/src/test/java/jp/co/ha/api/food/controller/NutritionApiControllerTest.java) |

## 移行・設計書

- MySQL 9.7.4 の専用コンテナで DB 24件、業務18件、一般 API 3件の計45件が成功。失敗、スキップともに0件。結果は `target/i1377/target/verification/integration.xdTjtZ`。
- DB 定義書は既存269行を保持し、摂取目標の8行を追加した。[テーブル一覧の検査](../../../tests/db-mod.test.mjs)で列と主キーを Flyway と照合した。設計サイトは単体45件、静的生成247ルート、生成物5件が成功。
- 生成時に Nuxt のモジュール種別、非推奨の CSS 設定、バンドルサイズ、処理時間、キャッシュドライバーの外部参照について警告が出た。Chromium で生成済みの一般 API 3記事、計算の共通仕様とデータ管理の計5記事を直接表示し、スクロール後の関連図にも摂取目標が表示されることを確認した。
- Dashboard の `npm audit` は Critical・High・Moderate・Low・Info の各0件で終了コード0。出力は `target/q1377/target/verification/dashboard-audit.json`。依存変更や検査の例外はない。
- 実環境の DB と AWS は変更していない。リリース時は [V1.0.14](../../../../ha-db/src/main/resources/db/migration/V1.0.14__nutrition_goal.sql) の適用と、栄養操作を許可済みの外部キーで目標の変更も可能になることを確認する。画面の実装と実画面での比較は [#1378](https://github.com/kohei-okazaki/work-3g/issues/1378) の対象。

## 検証中の修正

- 存在しない利用者に対するテストで、モックが数値を返していた。DB の検索結果と同じ NULL を返すようにし、本人を確認できなければ目標を検索しないことも検査した。
- 集計結果のリストを生成時に固定し、テストで変更が拒否されることを確認した。業務処理のコンストラクタは同一パッケージに限定し、テストのサービス名を既存規約に揃えた。
- 一般 API の入力違反で送出する例外の説明を補い、食品 API が使用する列挙値を個別にインポートした。静的解析ルールや既知指摘の一覧は変更していない。

## Java 全体の最終検証

Windows、Java 25、Spring Boot 4.2.0 で `bash ha-tools/scripts/verification/java.sh --all` を実行し、終了コード0。JUnit 1,296件（うち ArchUnit 21件）成功、失敗・スキップなし。Checkstyle の指摘0件、SpotBugs の新規指摘0件。JaCoCo は各モジュールの既存基準を満たした。

| モジュール | JUnit | うち ArchUnit | 行 | 分岐 | SpotBugs 既知 |
| --- | ---: | ---: | ---: | ---: | ---: |
| ha-common | 227 | 2 | 90.75 % | 85.79 % | 8 |
| ha-db | 109 | 2 | 99.18 % | 100.00 % | 0 |
| ha-business | 349 | 3 | 91.69 % | 96.65 % | 24 |
| ha-root-api | 184 | 4 | 97.01 % | 87.13 % | 40 |
| ha-api | 78 | 5 | 100.00 % | 100.00 % | 0 |
| ha-dashboard | 254 | 4 | 97.59 % | 89.66 % | 1 |
| ha-batch | 95 | 1 | 93.98 % | 91.68 % | 26 |

検証サマリーは `target/f1377/target/verification/java.ZQY8aw`。モジュールごとの結果は `target/f1377/<モジュール>/target/` の `surefire-reports/`、`site/jacoco/`、`checkstyle-result.xml`、`spotbugsXml.xml` で参照できる。
