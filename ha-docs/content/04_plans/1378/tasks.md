# 栄養管理画面の確認記録

[受入条件](spec.md) ・ [実装計画](plan.md)

- [x] AC-01・02　画面処理と入力検証、認証と CSRF の試験
- [x] AC-03　既存の食事入力・履歴と期間を保った復帰
- [x] AC-04　グラフと数値表、6画面のブラウザー試験
- [x] AC-01〜04　Java 標準検証、設計と追跡表の照合

## 受入条件ごとの確認

| 条件 | 確認した動作 | 試験 |
| --- | --- | --- |
| AC-01 | 未登録の今日、記録のある過去日、月曜始まりの週、うるう月で日別表と再集計を確認。成分欠損時の PFC、目標未設定、超過、取得失敗を区別する。 | [Web 試験](../../../../ha-dashboard/src/test/java/jp/co/ha/dashboard/config/DashboardCsrfWebTest.java) ・ [取得失敗と期間の検証](../../../../ha-dashboard/src/test/java/jp/co/ha/dashboard/food/service/NutritionDashboardServiceTest.java) |
| AC-02 | 未認証・CSRF 違反・再送を拒否する。4項目の誤入力、保存失敗時の入力保持と再送、空欄だけでの保存を止めて確認後に全解除する動作を確認。 | [目標の更新と本人確認](../../../../ha-dashboard/src/test/java/jp/co/ha/dashboard/config/DashboardCsrfWebTest.java) ・ [保存障害](../../../../ha-dashboard/src/test/java/jp/co/ha/dashboard/food/service/NutritionDashboardServiceTest.java) |
| AC-03 | 食品検索と食事登録の両方から重量を指定して記録する。確認から戻った時の重量、登録後の元の期間、編集・削除後の履歴と再集計を照合。 | [6画面の遷移](../../../../ha-dashboard/e2e/dashboard.spec.ts) ・ [月末日の登録](../../../../ha-dashboard/src/test/java/jp/co/ha/dashboard/config/DashboardCsrfWebTest.java) |
| AC-04 | 摂取量と目標の実測ゼロ・欠測を分け、日別の数値・単位と描画を確認。キーボードでメニューと表を開き、誤入力後のフォーカス・修正方法・横幅も確認。 | [グラフの入力](../../../../ha-dashboard/frontend/build/health-chart.test.ts) ・ [ブラウザー試験](../../../../ha-dashboard/e2e/dashboard.spec.ts) |

## 検証条件

- テスト専用の MySQL 9.7.4 と[架空の食品](../../../../ha-dashboard/src/test/resources/fixtures/dashboard-food.sql)を使用した。試験食品 200 g の 190 kcal は、目標 200 kcal で差分 −10 kcal・達成率 95.0 %、変更後の 150 kcal で +40 kcal・126.7 %。100 g に編集すると 95 kcal、削除後は未登録になる。
- 画面幅は 1440・820・390 px。Chromium の PC 試験では 320〜1920 px の境界でもページの横幅を確認する。実機固有の操作は対象外。[共通配色](../../../../ha-dashboard/frontend/styles/ui.css)の本文・補足・主色・強調色・エラー・グラフの青とカード・背景の組み合わせ、主ボタンの文字と背景の最小コントラスト比はライト 5.11、ダーク 7.51。
- 作業ツリーのビルド中に別のクラス出力が混在したため、ソース・設定・試験資材を `target` 配下に分け、作業ツリーと一致することを確認した。作業ツリーでも `test-compile` が成功した。

## 検証結果

- `ha-tools/scripts/verification/java.sh --verbose ha-dashboard` は下限日修正後も終了コード 0。全959件が成功し、失敗・スキップなし。レポートは `target/q1378/target/verification/java.VXdlYd` と各モジュールの `target/surefire-reports/`、`target/site/jacoco/`。Checkstyle の指摘と SpotBugs の新規指摘は全モジュールで0件。
- フロントの型検査、ESLint、Node テスト9件、Vite ビルドが成功。入力違反後の MockMvc 試験では、セッション内にあるフラッシュ属性を二重に設定していた箇所を修正し、Web 試験4件と画面処理3件が成功。
- 最初の週の履歴リンクが食事日の下限を外れるケースを[回帰試験](../../../../ha-dashboard/src/test/java/jp/co/ha/dashboard/config/DashboardCsrfWebTest.java)で再現した。日別表は7日分のまま、1001-01-01 以降の4日だけをリンクにし、期間検索の開始日も同日にした。作業ツリーで回帰試験を含む8件が成功。
- Playwright は全21シナリオを Chromium・Firefox・WebKit の3画面幅で実行し、189件すべて成功。WebKit では週から月への遷移完了後にグラフを操作するように修正した。レポートは `target/p1378/ha-dashboard/target/playwright-all.xml`。 下限日の修正後は栄養管理のシナリオを同じ9条件で再実行し、すべて成功。追加分は重複計上しない。レポートは `target/p1378/ha-dashboard/target/playwright.xml`。
- `npm --prefix ha-docs test` は45件、静的生成は247ルート、生成物テストは5件成功。Nuxt のモジュール種別・非推奨の CSS 設定、Vite のバンドル・処理時間、Nitro の import に関する警告が出た。掲載範囲の変更はない。
- Dashboard の `npm audit` は終了コード 0。Critical・High・Moderate・Low・Info は各0件、重要度不明なし。レポートは `target/q1378/target/verification/dashboard-audit.json`。依存変更、要修正の検出、例外承認はない。

| モジュール | 成功件数 | うちアーキテクチャ試験 | 行カバレッジ | 分岐カバレッジ | SpotBugs 既知 |
| --- | ---: | ---: | ---: | ---: | ---: |
| ha-common | 227 | 2 | 90.75 % | 85.79 % | 8 |
| ha-db | 109 | 2 | 99.18 % | 100.00 % | 0 |
| ha-business | 362 | 3 | 89.32 % | 96.47 % | 24 |
| ha-dashboard | 261 | 4 | 97.66 % | 89.65 % | 1 |
