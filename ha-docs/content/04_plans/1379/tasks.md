# 食品・栄養管理の結合確認と残作業

[受入条件](spec.md) ・ [計画](plan.md) ・ [運用手順](../../../food-import.md) ・ [親 #1124](https://github.com/kohei-okazaki/work-3g/issues/1124) ・ [子 #1379](https://github.com/kohei-okazaki/work-3g/issues/1379)

> この記録は #1379 の初回検証時点のもの。追加要望で食品の起動を毎日 01:00（日本時間）に変更し、結果 JSON を廃止した。[現行の検証結果と dev の確認事項](../nutrition-schedule/tasks.md)を優先する。以下の配置イベント関連は旧方式の記録である。

## 確認範囲

- [x] AC-01　本表・正誤表、[要件と機能の対応](../../01_requirements/要件トレーサビリティ.md#食品と栄養管理)、[6画面・17操作・JobSet と2ジョブ](../../03_design/機能一覧.md#栄養情報の取込と連携)、[DB 定義](../../../db/DB.xlsx)と AWS 構成を照合し、取得・配置・復旧手順を作成。
- [x] AC-02　原本を公開した専用 DB で、認可済みの架空の2名による API の結合確認。
- [x] AC-03　合成ブックによる訂正・異常・再開、旧版復旧、実ファイルの分析側読取。
- [x] AC-04　自動テスト、静的解析、PC・タッチ画面、Terraform、文書生成と親条件の照合。
- [ ] AC-05　承認された dev で実行・通知・復旧を確認。

## 再実行

リポジトリルートで [Java・Docker の前提](../../../verification.md#準備)を用意する。JDK 25、Maven、Docker、Python 3.11 以上を同じ実行環境で使う。原本だけ[取得・ハッシュ照合](../../../food-import.md#原本を特定する)し、リポジトリ外に置く。既存の DB・実バケット・AWS 認証情報は使わない。各試験は独立した専用 MySQL 9.7.4 を使用する。同じ作業ツリーで Maven を並列起動しない。

```bash
book="$HOME/Downloads/20260327-mxt_kagsei-mext-000029402_02.xlsx"
mvn -B -ntp -f ha-pom/pom.xml -pl :ha-batch -am package -DskipTests
mvn -B -ntp -f ha-pom/pom.xml -pl :ha-batch -am test -P local \
  -Dtest=FoodTableOriginalIT,NutritionImportOriginalIT -Dsurefire.failIfNoSpecifiedTests=false \
  "-Dfood.table.path=$book" -Dfood.analysis.python=python3
mvn -B -ntp -f ha-pom/pom.xml -pl :ha-api -am test -P local \
  -Dtest=NutritionWorkflowIT -Dsurefire.failIfNoSpecifiedTests=false "-Dfood.table.path=$book"
mvn -B -ntp -f ha-pom/pom.xml -pl :ha-api,:ha-batch -am test -P local \
  -Dgroups=integration -Dha.mysql.integration=true
python3 -B ha-batch/src/test/shell/test_nutrition_jobset.py
python3 -B -m unittest discover -s ha-infra/terraform/02_analytics
bash ha-tools/scripts/verification/terraform.sh --all
bash ha-tools/scripts/verification/java.sh ha-api ha-dashboard ha-batch
npm --prefix ha-dashboard run test:e2e
npm --prefix ha-docs test
npm --prefix ha-docs run generate
(cd ha-docs && node --test tests/static/output.test.mjs)
```

- `-Dtest` は指定クラスのあるモジュールだけを実行する。対象モジュールの Surefire で原本の2件、API の1件と成功・失敗数を必ず確認する。Python の実行名が異なる場合は `food.analysis.python` に指定する。[ブラウザーの事前導入](../../../../ha-dashboard/README.md#ブラウザー回帰テスト)も参照。
- Terraform の追加確認では [01_applications/modules](../../../../ha-infra/terraform/01_applications/modules/) の `*.tf` と `tests/*.tftest.hcl` を一時領域に複製し、そこで `terraform init -backend=false`、`terraform test` を実行する。`terraform test -filter=tests/security.tftest.hcl -verbose -json` の出力を [nutrition.mjs](../../../../ha-infra/terraform/01_applications/modules/tests/nutrition.mjs) の標準入力に渡す。現行の試験は定時起動と異常停止監視を検証する。モックの結果を実環境の状態と区別する。

## local の証跡

2026-12-28、変更元 `e95488411` と今回の差分。通常の local ジョブは [#1412](../1412/spec.md) 以降 S3 に接続する。ここでは S3・外部通知を試験用に差し替え、承認原本と合成ブックを別に検証した。下記の略号を親条件の証跡に使用する。

| 証跡 | 試験と照合点 |
| --- | --- |
| 原表 | [取得仕様と正誤表](../../03_design/00_共通仕様/食品成分表の取込仕様.md#正誤表との照合)・[FoodTableOriginalIT](../../../../ha-batch/src/test/java/jp/co/ha/batch/nutrition/FoodTableOriginalIT.java)。取得済み原本のハッシュ、シート、先頭ゼロ、調理状態、記号・単位と代表セル。正誤表の66/67は先行調査。備考1件の表記差を保持する。 |
| 取込 | [NutritionImportOriginalIT](../../../../ha-batch/src/test/java/jp/co/ha/batch/nutrition/NutritionImportOriginalIT.java)。ローカル原本 → 模擬 S3 → Batch JAR → MySQL → 圧縮 CSV → [load_releases](../../../../ha-infra/terraform/02_analytics/nutrition.py)。18分類・2,538食品・53成分・134,514明細、除外13、`01039` の食物繊維と単位、重複・未存在・終了値。 |
| 切替 | [NutritionImportMySqlTest](../../../../ha-batch/src/test/java/jp/co/ha/batch/nutrition/NutritionImportMySqlTest.java)。H11 の単位異常、明細登録途中・公開直前の失敗、再試行、訂正、遅着、同日転送の中断と再送、重複、競合、結果保存失敗。旧版復旧前後の公開世代・最大訂正順と履歴も照合。 |
| DB | [FoodMigrationTest](../../../../ha-db/src/test/java/jp/co/ha/db/mapper/FoodMigrationTest.java)・[FoodImportMySqlTest](../../../../ha-business/src/test/java/jp/co/ha/business/component/FoodImportMySqlTest.java)・[MealMySqlTest](../../../../ha-business/src/test/java/jp/co/ha/business/component/MealMySqlTest.java)。Flyway 移行、競合、別人の操作、廃止・訂正、再利用、ロールバック。 |
| API | [NutritionWorkflowIT](../../../../ha-api/src/test/java/jp/co/ha/api/food/controller/NutritionWorkflowIT.java)。別プロセスの取込 JAR と Spring MVC が同じ専用 MySQL を使用。[OpenAPI](../../03_design/02_api/openapi.yaml)と応答を照合し、2人目自身の集計成功、所有者のパスへのキー流用と他人の食事 ID の参照・更新・削除拒否、本人の修正・削除を確認。全操作の契約は[操作別試験](../../../../ha-api/src/test/java/jp/co/ha/api/food/controller/)で補う。 |
| 画面 | [DashboardPlaywrightIT](../../../../ha-dashboard/src/test/java/jp/co/ha/dashboard/DashboardPlaywrightIT.java)・[操作シナリオ](../../../../ha-dashboard/e2e/dashboard.spec.ts)。別の専用 DB と[合成食品](../../../../ha-dashboard/src/test/resources/fixtures/dashboard-food.sql)で検索、詳細、登録、編集、再利用、削除、目標、日・週・月を確認。画面は API と共通業務を使い、食品 API を経由しない。 |
| 起動 | [起動シェル](../../../../ha-batch/src/test/shell/test_nutrition_jobset.py)・[分析側](../../../../ha-infra/terraform/02_analytics/test_nutrition.py)・[IAM とイベント](../../../../ha-infra/terraform/01_applications/modules/tests/security.tftest.hcl)・[ワークフロー判定](../../../../ha-infra/terraform/01_applications/modules/tests/nutrition.mjs)。 |
| 設計 | [基本設計](../../02_basic-design/07_common/食品と栄養管理.md)・[要件追跡](../../01_requirements/要件トレーサビリティ.md#食品と栄養管理)・[公開先と履歴](../../02_basic-design/08_database/データ管理.md#食品成分表と食事履歴)・[AWS 構成](../../02_basic-design/09_infrastructure/実行環境と運用.md#食品成分表の配置と自動起動)。DB.xlsx の TABLE_LIST と[テーブル別 DDL](../../../db/ddl/)で食品7表、食事4表、目標、外部キー計13表117列の物理名・順序が一致。[定義の回帰試験](../../../tests/db-mod.test.mjs)で Flyway と照合する。 |

### 原表との比較

[手計算の根拠](../../03_design/00_共通仕様/栄養成分の換算と集計.md#ゆでうどんと糸引き納豆の1食)は文部科学省「日本食品標準成分表（八訂）増補2023年」の64・399行。目標2,000 kcal、記録1日、糸引き納豆50 g を固定。初回のエネルギーは 95 × 1.5 ＋ 184 × 0.5 で、PFC の分母は 252.8 kcal。修正後は 95 ＋ 92、分母は 202.6 kcal。日・週・月の各応答で次の期待値と一致した。

| ゆでうどん | 未丸め kcal | 差 kcal | 達成率 | P・F・C | 食物繊維 g |
| --- | ---: | ---: | ---: | --- | ---: |
| 150 g | 234.5 | −1,766 | 11.7 % | 19.2・19.9・60.8 % | 6.70 |
| 100 g | 187 | −1,813 | 9.4 % | 21.4・24.0・54.6 % | 6.05 |

### 検証結果

同時実行に伴う生成物の競合を防ぐため、リポジトリの `target/` 配下に用途別の作業コピーを用意した。下表は再実行を重複計上していない。各コピーの `<モジュール>/target/surefire-reports/TEST-*.xml` に件数と終了状態、`target/site/jacoco/` にカバレッジ、`target/checkstyle-result.xml` と `target/spotbugsXml.xml` に解析結果がある。生成物は配信・コミットしない。

| 検査 | 結果 | 証跡・補足 |
| --- | --- | --- |
| 原表・取込 | 2/2、終了0 | `o1379/ha-batch`。実際の出力4表を Python 3.15 で復元。 |
| 照会 SQL | 3本とも各1行を取得、終了0 | `o1379/ha-batch` の一時試験 `NutritionSqlProbeIT` で、取込直後に3.12の要求 ID、手順書の取込 ID を実行値に差し替えて照会。ジョブ完了・公開版一致・食品2,538件・明細134,514件・出力完了を確認。 |
| API | 1/1、終了0 | `i1379/ha-api`。2名の認可と手計算を照合。 |
| MySQL 結合 | 47/47、スキップ0、終了0 | `b1379` で DB 24、業務18、一般 API 3、バッチ2。修正後に全件再実行。 |
| Java 標準検証 | 6モジュールで1,152/1,152、スキップ0。うちアーキテクチャ20件 | `q1379/target/verification/java.JoFBLl` は最後のバッチの静的解析で終了1。修正後に `java.sh ha-batch` で依存を含め803/803、終了0（`java.LuQ2vN`）。API 88、Dashboard 261 は初回に成功。 |
| 静的解析・カバレッジ | Checkstyle 0件、SpotBugs 新規0件、既知59件。全モジュールで JaCoCo 基準達成 | 既知は common 8、business 24、Dashboard 1、batch 26。行カバレッジ89.32〜100 %、分岐85.51〜100 %。基準と除外設定の変更なし。 |
| Dashboard 画面 | 189/189、食品関連27/27、終了0 | `target/e1379/ha-dashboard/target/playwright.xml`。Chromium・Firefox・WebKit × PC 1440×900、タブレット 820×1180、スマートフォン 390×844。各21件、後二者はタッチ有効。 |
| 起動シェル・分析 | 7/7・9/9、終了0 | Python 3.12。再実行欄の2コマンド。 |
| Terraform | 両構成の fmt・validate・TFLint、モック69/69、JSONata 判定成功、終了0 | Terraform 1.17.3、AWS Provider 6.75.0、TFLint 0.66.0。`target/verification/` の 01_applications・02_analytics と各 modules、`target/tf1379/events.jsonl`。 |
| HA Docs | 単体45/45、静的生成248ルート、生成物5/5、終了0 | Chromium で [手順書](../../../food-import.md)を直接表示・再読込した際はともに HTTP 200。再送先の見出しに遷移。非掲載の計画・実施記録の本文はダンプと検索対象から除外。 |
| Dashboard の npm audit | 終了0。Critical・High・Moderate・Low・Info・不明が各0 | `target/q1379/target/verification/dashboard-audit.json`。修正・例外・再検査なし。依存、Dockerfile、IaC の変更なし。 |

#### 検証中に修正した点

- API での食品検索は該当食品を番号で特定する。配列に対する JSONPath の抽出で値が取得できなかったため、応答を解析して番号・調理状態と成分を照合した。
- 分析処理に渡す Python の式は Windows のプロセス起動時にも引用符が残る形に修正した。対象の4表と代表値は同じ条件で再確認した。
- 合成ブックのレイアウト異常は、公開直前の失敗を再現する試験の後に実行する。先に失敗版を採番すると、公開障害を発生させる対象版がずれるため。Checkstyle の指摘2件はサービスのフィールド名とメソッドの並びを修正した。
- 初回の画面試験は187/189。食品関連は27/27。全体が15分を超え、WebKit の2件でパスワード再設定の試験用権限が失効した。リンク照合時に試験ごとに発行し、15分の期限と本番処理は維持した。
- 再実行で WebKit の2件は成功。複数の Maven 検証と並行した際に Firefox で一括登録の確定操作が失敗し、食事操作が60秒を超過した。ビルド済みの同一資材で `test:e2e:prebuilt` を単独再実行し、それぞれ5.96秒と7.45秒で成功。除外やタイムアウトの変更はない。初回と並行時の結果は同じ出力先の `playwright-before.xml` と `playwright-concurrent.xml` に保存した。

#### 参照した規約と外部資料

- Skill は `specification-driven`、`code-change-verification`、`spring-boot-development`、`python-development`、`terraform-development` を使用。
- GitHub MCP で #1124 と #1379 の本文・コメント、Docker MCP でローカルの接続とサービス、Terraform MCP で S3 通知、AWS Documentation MCP で EventBridge の設定を確認。SpringDocs MCP はリダイレクトで取得できず、Context7 の Spring Batch 6.1・Testcontainers・Playwright の資料と実際の依存での試験で補った。Testcontainers の参照資料は2.0.3、実行は2.0.5。

## 親の完了条件別の判定

「成功」は記載した環境の試験結果、「確認済み」は文書・ソースの照合結果。実 AWS の動作まで必要な条件は「未完了」とした。担当欄は子 Issue 番号。入出力は後続の #1412 を反映した。D1〜D3 は[dev で必要な作業](#dev-の未確認事項)を示す。

| No. | 親 #1124 の条件 | 担当 | 環境 | 判定 | 証跡 | 未確認事項・残作業 |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | 公式Excelファイルのレイアウトおよび仕様が確認されている | #1369・#1371 | local 原本 | 成功 | 原表、解析試験 | 次回は正誤表の備考差も再確認 |
| 2 | 食品・栄養素マスタが構築されている | #1370・#1372 | local MySQL | 成功 | 取込、DB。4表の実件数 | なし |
| 3 | 食品成分表のバージョンを管理できる | #1370・#1372 | local MySQL | 成功 | 切替。世代と最大改訂順、旧版の参照 | 実原本は1版。別版は合成 |
| 4 | 欠損値、微量、推定値等を適切に管理できる | #1371・#1375 | local | 成功 | 原表、取込、換算試験。原表記・区分・単位 | なし |
| 5 | 食品成分表の取込履歴を確認できる | #1370・#1372 | local MySQL | 成功 | 取込、切替。要求・実行・取込 ID と件数 | dev のログ・通知は D2 |
| 6 | S3格納先がTerraformで管理されている | #1373 | local Terraform | 成功 | 起動。S3・鍵・ロール・通知の定義とモック | 実効権限は D1 |
| 7 | Excelファイルを手動でS3に配置できる | #1373・#1379 | dev | 未完了 | [単一 PUT の手順](../../../food-import.md#dev-に手動配置する)のみ | D1。配置と暗号化を実測 |
| 8 | S3へのファイル配置後にバッチが自動起動する | #1373 | local 模擬／dev | 未完了 | 起動。イベント条件・入力変換・結果判定 | D1・D2。配送、対象外抑止と ECS 起動 |
| 9 | Excelファイルを事前加工せずに取り込める | #1371・#1372 | local 原本 | 成功 | 原表、取込。再保存・変換なし | なし |
| 10 | 食品情報および栄養素情報が正常にDBへ登録される | #1370・#1372 | local MySQL | 成功 | 取込。2,538 × 53 ＝ 134,514 明細 | なし |
| 11 | 同一ファイルの重複取込が防止されている | #1372 | local MySQL | 成功 | 取込、切替。同一原本・別名の重複で公開世代不変 | 実イベントの重複は D2 |
| 12 | 食品成分表の改訂・訂正版を取り込める | #1371・#1372 | local 合成 | 成功 | 切替。訂正の採用、遅着拒否、旧版参照 | 次の実原本は承認後に D3 |
| 13 | 異常終了時に既存の公開中マスタが維持される | #1370・#1372 | local MySQL | 成功 | 切替。レイアウト異常・部分登録・公開直前の失敗 | 実環境の障害試験は D3 |
| 14 | バッチを安全に再実行できる | #1372・#1373・#1374 | local 模擬／dev | 未完了 | 切替、起動。失敗 ID から再取込、成功 ID で再送 | D3。実通知、新規実行、公開と同日出力 |
| 15 | 栄養情報ファイルを分析基盤へ連携できる | #1374 | local 模擬／dev | 未完了 | 取込、切替。圧縮4表を分析側で読取 | D2・D3。S3 からの読取・再送 |
| 16 | 公式サイトからの自動取得処理が実装されていない | #1371・#1372 | ソース | 確認済み | [設定](../../../../ha-batch/src/main/resources/application.yml)の公式 URL は出典。取込元は S3 の指定キー | なし |
| 17 | 食品検索および栄養情報照会ができる | #1375 | local | 成功 | API、画面。名称・分類・調理状態・版別の検索と詳細 | dev での通し確認は D2 |
| 18 | 指定重量に応じた栄養成分値を算出できる | #1375・#1376 | local | 成功 | API、画面。重量変更と[原表との比較](#原表との比較) | なし |
| 19 | 食事情報を登録・更新・削除できる | #1376 | local | 成功 | API、画面、DB。所有者の操作と再利用 | なし |
| 20 | 食品マスタ更新後も過去の食事記録が維持される | #1376・#1372 | local MySQL | 成功 | 切替、DB。訂正後も保存版は143 kcal、再利用は144 kcal。復旧後も保存値不変 | なし |
| 21 | 摂取カロリーおよびPFCバランスを確認できる | #1377・#1378 | local | 成功 | API、画面。初回と編集後の摂取量と PFC | なし |
| 22 | 栄養摂取目標を設定できる | #1377・#1378 | local | 成功 | API、画面。設定日、差と達成率 | なし |
| 23 | 日次・週間・月間の栄養情報を確認できる | #1377・#1378 | local | 成功 | API、画面。3期間の編集反映、削除後の記録日数 | なし |
| 24 | 食品成分表の出典が適切に表示されている | #1375〜#1378 | local | 成功 | 原表、API、画面。版、訂正日、出典と換算・集計の表示 | 次の実原本で出典を再照合 |
| 25 | 他ユーザの食事情報へアクセスできない | #1376・#1377 | local | 成功 | API、DB。2名のキーと食事 ID の所有者を区別 | なし |
| 26 | 必要な要件定義書および設計書が更新されている | #1369〜#1379 | 設計・local | 確認済み | 設計、OpenAPI 契約、文書生成とリンク検査 | dev の結果は追記予定 |
| 27 | ExcelファイルのダウンロードURLが運用手順書に記載されている | #1379 | 文書 | 確認済み | [公開ページ・本表・正誤表と識別方法](../../../food-import.md#原本を特定する) | なし |
| 28 | S3へのアップロード手順が明記されている | #1373・#1379 | 文書 | 確認済み | [配置前の確認](../../../food-import.md#配置前の確認)と配置手順 | 配置実績は D1 |
| 29 | 食品成分表の更新手順が明記されている | #1379 | 文書 | 確認済み | [訂正版と出典](../../../food-import.md#訂正版と出典を更新する) | なし |
| 30 | 異常終了時の復旧・再実行手順が明記されている | #1379 | 文書・local | 確認済み | [障害別判断](../../../food-import.md#障害時の判断)、[旧版復旧](../../../food-import.md#旧版に復旧する)、切替 | 実環境は D3 |
| 31 | 必要なテストおよび静的解析が成功している | #1369〜#1379 | local／dev | 未完了 | [検証結果](#検証結果) | 実 AWS の D1〜D3 が残る |

## 子 #1379 の完了条件

1. **一部確認**　原本の識別、取込・出力照会、再実行と旧版復旧を local で確認。手動配置からの実地確認は D1〜D3 が残る。
2. **未完了**　画面と API はそれぞれ共通の業務処理と結合した。dev の S3 配置から分析側までの一連の実行は未確認。
3. **照合済み**　親の31条件のうち、local での成功20件、文書・ソースの確認6件、実 AWS の検証が残る未完了5件。対象は No.7・8・14・15・31。

## dev の未確認事項

書込・実通知の許可がないため AWS への接続、State 参照、反映、配置、実行、復旧を行っていない。既存の環境やデータを変更しない。許可後に[運用手順](../../../food-import.md)で次を確認する。

- [ ] D1　対象アカウント・リージョン、使える時間、料金、既存データ保護、通知先、権限と対象キーを確認する。専用の検証先でロールと暗号化、手動配置と自動起動、対象外キーの抑止を確認する。
- [ ] D2　最初の配置から ECS 取込、RDS の公開、通知・履歴、4表の分析読取までを照合する。テスト利用者2名で画面・API・出典と手計算を照合する。重複時は世代不変・後続なしを確認する。
- [ ] D3　障害試験の許可範囲で未公開の失敗・通知、原因解消後の新規実行、出力単独の失敗・通知・成功 ID 指定再送を確認する。承認版が1種しかないときは、追加版や復旧先が必要な試験を未確認として残す。
- [ ] 実行日時、承認範囲、実行・取込・公開版の対応、件数、終了状態、通知到達、再送の結果を権限限定の記録に残す。ここには機密を含まない判定と残作業のみ反映する。
