# #1349 進捗と検証

[受入条件](spec.md) ・ [実装計画](plan.md)

- [x] 既存の体組成・利用判定・認証・期間分析と 1RM 推定の適用条件を確認
- [x] AC-01〜04・08　ha-db の Flyway、Mapper/XML、採番・所有者・ページ境界のテスト
- [x] AC-01〜05・08　ha-business の入力検証、記録・履歴・再利用、更新失敗時のロールバック
- [x] AC-05〜07　ha-business の種目別計算、週・月・部位ごとの集計、日別測定のテスト
- [x] AC-01〜04・08　ha-api の種目・実績と OpenAPI、権限付き外部キー・既発行キー・一時キー・所有者・不正入力のテスト
- [x] AC-01〜09　ha-dashboard の登録・履歴・詳細・分析、グラフ、CSRF とスマートフォン操作のテスト
- [x] AC-01〜09　要件、基本設計、詳細設計、追跡表、DB 資料と実装の照合
- [x] 全 Java の標準検証、専用 MySQL・OpenAPI、ブラウザー回帰と差分確認

## 受入条件ごとの検証

| 受入条件 | 確認内容と根拠 |
| --- | --- |
| AC-01・02・03 | [入力検証](../../../../ha-business/src/test/java/jp/co/ha/business/workout/validator/WorkoutValidatorTest.java) で種目・部位・記録方法、30 種目・50 セット、時間・重量・回数・距離・歩数・カロリーの境界、空行と不正な組み合わせを確認した。 |
| AC-04・08 | [専用 MySQL 結合テスト](../../../../ha-business/src/test/java/jp/co/ha/business/component/MySqlPersistenceIntegrationTest.java) で独自種目の所有者分離、登録・更新の途中で制約違反が起きた際のロールバック、削除済みの除外、20 件境界と長い種目名を確認した。 |
| AC-05・06 | [集計テスト](../../../../ha-business/src/test/java/jp/co/ha/business/workout/calculator/WorkoutCalculatorTest.java) で種目別の最大値、推定 1RM の適用範囲、ボリューム、自重、週・月境界、セットや同一部位の重複を確認した。 |
| AC-07 | 専用 MySQL で同日の別人の体脂肪率・筋肉量を除外することを確認した。[業務テスト](../../../../ha-business/src/test/java/jp/co/ha/business/workout/service/impl/WorkoutServiceImplTest.java) で期間境界、未登録時の結果と検索条件を確認した。 |
| AC-08 | [一般 API](../../../../ha-api/src/test/java/jp/co/ha/api/workout/controller/WorkoutApiControllerTest.java) は 7 操作を OpenAPI に照合し、権限不足、未提示、入力異常を検証した。[画面の認証・CSRF](../../../../ha-dashboard/src/test/java/jp/co/ha/dashboard/config/DashboardCsrfWebTest.java) ではキー発行時の明示許可、本人以外の参照・変更の拒否も検証した。 |
| AC-06・09 | [ブラウザー回帰](../../../../ha-dashboard/e2e/dashboard.spec.ts) は Chromium・Firefox・WebKit 各 3 サイズ、17 シナリオで **153 件成功**。登録・前回参照・コピー・編集・削除、グラフ描画と独自種目の追加を検証した。 |

## 再現した問題と修正

- 分析画面のグラフ描画前に幅 320 px で 17 px の横あふれを確認し、日付欄と描画領域を利用可能な幅に収めた。共通メニューは 10 件と運動履歴へのリンクを照合した。
- 日本語 60 文字の種目を 30 件連結した履歴の表示名が 1,829 文字中 341 文字で途切れた。[MySQL の設定範囲](https://dev.mysql.com/doc/refman/9.7/en/server-system-variables.html#sysvar_group_concat_max_len) に従って履歴の SELECT だけに 8,192 バイトを指定し、同じテストで全件の種目名と合計時間を確認した。
- 入力と集計結果のリスト・マップを変更不能にし、検証時に未入力の種目・セットを明示的に拒否した。API 契約のテストではリクエストを UTF-8 で読み取る。

## 検証結果

- 2026-12-24、[標準検証](../../../verification.md) の `java.sh --all` は終了コード 0。並行するビルドの出力を分離するため作業コピーで実行し、ソース・設定・契約等 1,096 ファイルの一致を確認した。Java は 1,165 件成功、失敗・スキップ 0 件。全モジュールでアーキテクチャテストを実行し、JaCoCo の基準を満たした。Checkstyle・SpotBugs の新規指摘は 0 件、既知の指摘は 99 件。
- 専用 MySQL 9.7.4 と OpenAPI の結合テストは 34 件、失敗・スキップ 0 件。Flyway の新規構築と既存スキーマからの移行、明細のロールバックを含む。履歴の修正後は運動関連の 14 件も合わせた 48 件で成功。Flyway は MySQL 9.4 まで検証済みとの警告を出す。
- Dashboard は型検査、ESLint、Node テスト 8 件、Vite ビルドとブラウザー回帰が成功。実機操作は未確認。開発・本番 DB の変更とデプロイは行っていない。
- ha-docs はテスト 15 件と本番ビルドが成功。DB.xlsx の既存 134 列を保持し、新規 30 列と分類 6 件・標準種目 14 件を確認した。

| モジュール | Java テスト | JaCoCo 行 | JaCoCo 分岐 | 静的解析の既知指摘 |
| --- | ---: | ---: | ---: | ---: |
| ha-common | 226 | 90.78% | 85.79% | 8 |
| ha-db | 93 | 99.04% | 100% | 0 |
| ha-business | 312 | 89.88% | 95.46% | 24 |
| ha-root-api | 161 | 96.96% | 85.71% | 40 |
| ha-api | 62 | 100% | 100% | 0 |
| ha-dashboard | 243 | 97.85% | 88.56% | 1 |
| ha-batch | 68 | 91.27% | 87.38% | 26 |

Dashboard の npm 監査は終了コード 0。ロック済み依存の復元時にも検出 0 件を確認した。検証時の出力は検証用ディレクトリ以下の `target/verification/`、各モジュールの `target/surefire-reports/` と `target/site/jacoco/`、Dashboard の `target/playwright.xml` に生成する。
