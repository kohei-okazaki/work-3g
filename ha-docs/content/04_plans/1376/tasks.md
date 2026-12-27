# 1376 確認記録

[対象と受入条件](./spec.md) ・ [実装と移行](./plan.md) ・ [要件トレーサビリティ](../../01_requirements/要件トレーサビリティ.md#食品と栄養管理)

## 受入条件と試験

| 条件 | 検証した内容 | 確認先 |
| --- | --- | --- |
| AC-01・03 | 4表の定義、採番、所有者条件、未削除条件、親のページングと更新世代を照合する。2件目の明細を制約違反にし、新規では行数が変わらず、更新では元の食事と成分がすべて残ることを確認する。 | [移行](../../../../ha-db/src/test/java/jp/co/ha/db/mapper/FoodMigrationTest.java) ・ [Mapper](../../../../ha-db/src/test/java/jp/co/ha/db/mapper/FoodMapperTest.java) ・ [MySQL](../../../../ha-business/src/test/java/jp/co/ha/business/component/MealMySqlTest.java) |
| AC-01・02 | 訂正前の 142.5 kcal を保持し、同じ重量の再利用で 144 kcal を別の食事に保存する。廃止後のメモ変更、元の版での重量変更、明細の追加・除去、複数の版の出典、微量・欠損とお気に入りの重複を確認する。 | [業務試験](../../../../ha-business/src/test/java/jp/co/ha/business/food/service/MealServiceTest.java) ・ [版切替と再利用](../../../../ha-business/src/test/java/jp/co/ha/business/component/MealMySqlTest.java) |
| AC-03・04 | 本人の栄養許可を確認し、別人の参照・更新・削除・再利用・お気に入り解除、明細 ID の差し替え、計算値の指定、古い版と更新世代を拒否する。9操作の応答と障害通知への例外本文の混入を検査する。 | [OpenAPI](../../03_design/02_api/openapi.yaml) ・ [API 試験](../../../../ha-api/src/test/java/jp/co/ha/api/food/controller/MealApiControllerTest.java) |
| AC-03・04 | 下書きと本人の照合、サーバーでの再計算、版変更時の再確認、廃止食品の除去、CSRF 不備、確定時の多重送信トークンの消費を確認する。 | [画面](../../../../ha-dashboard/src/test/java/jp/co/ha/dashboard/config/DashboardCsrfWebTest.java) ・ [下書き](../../../../ha-dashboard/src/test/java/jp/co/ha/dashboard/food/service/MealDashboardServiceTest.java) ・ [ブラウザー](../../../../ha-dashboard/e2e/dashboard.spec.ts) |

## 検証環境

- Windows、Java 25、MySQL 9.7.4 の専用コンテナ。テスト用の架空データを使用し、既存の DB や AWS への反映は行わない。
- 作業ディレクトリのビルド出力と干渉しないよう、同じソースを `target` 配下に分けて実行する。出力はローカルの確認用。テストの入力や認証情報は記録しない。
- [食事登録画面](../../03_design/01_dashboard/設計書_1.13.3.食事登録画面.md)の新規保存先は食事日の履歴。期間集計・目標・栄養管理画面とその遷移は後続の対象。

## 検証結果

- `mvn -f ha-pom/pom.xml -pl :ha-api,:ha-business -am test -P local -Dgroups=integration -Dha.mysql.integration=true` は終了コード 0。ha-db 24件、ha-business 18件、ha-api 3件の計45件が成功し、失敗・スキップなし。結合試験のレポートは `target/ic1376/<モジュール>/target/surefire-reports/`。
- 設計書のテスト44件、静的生成と出力テスト5件が成功。DB 定義書・テーブル別 DDL と Flyway の対応、API の詳細設計9件へのリンクを確認。
- Dashboard の npm 監査は終了コード 0。Critical・High・Moderate・Low・Info 各0件、重要度不明なし。レポートは `target/verify1376/target/verification/dashboard-audit.json`。依存変更・対処を要する検出・例外承認なし。
- `npm --prefix ha-dashboard run test:e2e` は終了コード 0。型検査・ESLint・Node テスト8件・Vite ビルドと Chromium・Firefox・WebKit の3ブラウザー × PC・タブレット・スマートフォンの3幅 × 20シナリオ、計180件が成功。レポートは `target/e2e1376c-previous.xml`。
- 食品詳細から下書きなしで入力を始める検査を追加し、該当する食品検索と食事操作の2シナリオを9条件で再実行。18件すべて成功。追加確認は180件に重複計上しない。レポートは `target/play1376/ha-dashboard/target/playwright.xml`。

### Java 全体

`bash ha-tools/scripts/verification/java.sh --all` は終了コード 0。7モジュールのクリーンビルドと JUnit 1,284件（うち ArchUnit 21件）が成功し、失敗・スキップなし。全モジュールで JaCoCo の既存基準を満たした。Checkstyle は指摘0件、SpotBugs は既知99件、新規0件。検査ルールと基準値の変更なし。

| モジュール | JUnit | うち ArchUnit | 行 | 分岐 | SpotBugs 既知 |
| --- | ---: | ---: | ---: | ---: | ---: |
| ha-common | 227 | 2 | 90.78% | 85.79% | 8 |
| ha-db | 108 | 2 | 99.18% | 100.00% | 0 |
| ha-business | 343 | 3 | 91.29% | 96.41% | 24 |
| ha-root-api | 184 | 4 | 97.01% | 87.13% | 40 |
| ha-api | 73 | 5 | 100.00% | 100.00% | 0 |
| ha-dashboard | 254 | 4 | 97.59% | 89.66% | 1 |
| ha-batch | 95 | 1 | 93.98% | 91.68% | 26 |

実行サマリーは `target/verify1376/target/verification/java.3Gg9pW`。モジュール別の `target/verify1376/<モジュール>/target/` に `surefire-reports/`、`site/jacoco/`、`checkstyle-result.xml`、`spotbugsXml.xml` を出力した。

## 検証中の修正

- エラー表示に使うマップで該当項目がない場合も描画できるようにした。食品詳細へ渡る空の `draft` を既存の下書きと誤認する事象を再現し、空なら新規入力とする。下書きのある場合と両方を確認した。
- 初回のブラウザー試験で合計カロリーと折りたたみ内の同じ値が検査対象になったため、合計の出力に名前を付け、320 kcal の期待値を維持して検査した。WebKit のスマートフォン幅でパスワード再設定にも1件失敗があった。既存の検査を変更せず全件再実行で成功し、この失敗は再現しなかった。
- 保存時に欠かせない更新世代と元明細がない場合は明示的に拒否する。下書きは確認済みの全明細を含めて直列化できるようにし、セッションの文字列表現には入力内容を含めない。例外本文が通知へ渡らないことをモックで検証した。

## 未実施の範囲

- 実機の操作性は未確認。PC・タブレット・スマートフォンの表示は Playwright の各画面幅で確認した。
- 実環境への適用は対象外。移行時は [V1.0.13](../../../../ha-db/src/main/resources/db/migration/V1.0.13__meal.sql) の適用結果と、栄養操作を許可済みの外部キーでも食事の登録・変更・削除が可能になることを確認する。
