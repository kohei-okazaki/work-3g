# #1372 作業記録

[受入条件](./spec.md) ・ [計画](./plan.md)

- [x] AC-02、03　ha-db の差分集計と ha-business の登録・公開
- [x] AC-01、04　ha-batch の起動、取得、解析、結果と終了判定
- [x] AC-01〜04　専用 MySQL での結合試験、全 Java の品質検証
- [x] AC-01〜04　要件・設計・起動手順の整合と表示の確認

## 受入確認

- AC-01　[起動引数と取得元の試験](../../../../ha-batch/src/test/java/jp/co/ha/batch/nutrition/NutritionImportFilesTest.java)で local と dev の混在、許可範囲外、日付の不正、S3 版の相違、サイズ未指定・超過、既存結果への上書きを拒否した。S3 は代替クライアントを使った。
- AC-02　[専用 MySQL でのジョブ試験](../../../../ha-batch/src/test/java/jp/co/ha/batch/nutrition/NutritionImportMySqlTest.java)で、合成した2食品・106明細の初回公開、別名の同一内容のスキップ、同日訂正（変更1・同一1）、公開済みの旧原本と未処理の遅着を区別した。同時起動は一方だけが公開し、追加1・廃止1、世代の増加は1だった。
- AC-03　0件・値の不正・未承認の原本を失敗として記録した。食品の確定後に明細の挿入を失敗させると未公開版に食品2件・明細0件、公開直前に成功履歴の更新を失敗させると食品2件・明細106件が残った。いずれも旧版を維持し、失敗した取込 ID を指定した再試行で新しい版を公開できた。
- AC-04　Spring Batch の実行 ID と取込 ID、履歴、結果 JSON を照合した。結果ファイルが既に存在する場合は上書きせずジョブが異常終了し、公開と成功履歴は維持された。[公開後の再開](../../03_design/03_batch/設計書_3.12.栄養情報取込バッチ.md#結果と再開)には成功時の取込 ID を使う。

## 実行結果

[起動・検算手順](../../../../ha-batch/README.md#栄養情報取込バッチ)に沿って実行した。リポジトリ外の承認済み原本（2026年3月27日訂正分）と配布用 JAR を使った [NutritionImportOriginalIT](../../../../ha-batch/src/test/java/jp/co/ha/batch/nutrition/NutritionImportOriginalIT.java) は1件成功した。公式サイトへの接続は行っていない。

| 操作 | 確認結果 | 終了値 |
| --- | --- | ---: |
| 配置日を2026年12月22日として取込 | `PUBLISHED`。18分類・2,538食品・53成分・134,514明細。除外13行、エラー0行。原表更新日は3月27日 | 0 |
| 同じ原本で別の実行 ID を指定 | `DUPLICATE`。公開世代は1のまま | 0 |
| 存在しないファイルを指定 | `FAILED`。初回公開版を維持し、実行中の処理権なし | 1 |

原本の SHA-256 が検算後も承認値と一致し、JAR に Excel や試験用クラスを含まないことを確認した。解析単独の `FoodTableOriginalIT` も1件成功。ヒープ上限128 MiB で代表値や特殊値を照合した。テスト JVM で観測した使用量の最大は115,067,816 bytes（約109.7 MiB）だった。

- WSL の Bash で[起動シェル](../../../../ha-batch/docker/nutrition_import.sh)の構文を確認し、Docker と Java のコマンドを置き換えて11ケース成功。入力の読取専用マウント、引数の受渡し、結果欠落、コマンド失敗、ロック競合の終了値50を含む。Compose のドライランはフォアグラウンド実行に対応していないため、確認時だけ `--detach --no-deps` を付けて起動定義とマウントを検証した。開発用 Compose の DB へは登録していない。
- `npm --prefix ha-docs test` は43件成功。`npm --prefix ha-docs run generate` で247経路を生成し、生成物のテスト5件が成功した。Playwright の Chromium で設計書3.12を直接開き、幅1,440 px と390 px で起動引数、結果、再開手順を確認した。ページの横方向のはみ出しと実行時エラーはなかった。

## Java の検証

`mvn -f ha-pom/pom.xml -pl :ha-batch -am test -P local -Dgroups=integration -Dha.mysql.integration=true` は専用の Docker MySQL 9.7.4 で43件成功（ha-db 24件、ha-business 17件、ha-batch 2件、失敗・スキップ0件、終了値0）。初回の同時起動試験で Spring Batch 管理表への登録時にデッドロックが発生した。取込ジョブを指定したプロセスに限り、管理表の作成処理で `READ_COMMITTED` を使用して解消した。版の公開は引き続き業務側の行ロックと世代で制御する。

初回は ha-business のテストコンパイルで例外が生じた。作業ツリーでのクリーンビルドと関連テスト37件が成功したため、全モジュールの検証はビルド先が他の作業と重ならない場所で実行した。ソース、テスト、設定、スクリプト、API 契約など1,175ファイルの SHA-256 を作業ツリーと照合した。SpotBugs が検出した新規10件には、起動引数の null 検査、ファイル名の確認、S3 クライアントなどの参照を内部に限定する修正を行った。

Windows の Git Bash で `bash ha-tools/scripts/verification/java.sh --verbose --all` を再実行し、終了値0。標準テスト1,232件が成功し、失敗・スキップは各0件。全7モジュールの `ArchitectureTest` を含む。Checkstyle 0件、SpotBugs 新規0件、既知99件。全モジュールで JaCoCo の下限を満たした。記録は検証用の `work/1372-v1/target/verification/java.TI3d5g` と各モジュールの `target` 内の Surefire、JaCoCo、Checkstyle、SpotBugs のレポートで確認した。

| モジュール | 成功 | 行 | 分岐 | SpotBugs 既知 |
| --- | ---: | ---: | ---: | ---: |
| ha-common | 226 | 90.77% | 85.79% | 8 |
| ha-db | 103 | 99.13% | 100.00% | 0 |
| ha-business | 325 | 90.27% | 95.72% | 24 |
| ha-root-api | 184 | 97.01% | 87.13% | 40 |
| ha-api | 62 | 100.00% | 100.00% | 0 |
| ha-dashboard | 243 | 97.85% | 88.56% | 1 |
| ha-batch | 89 | 93.44% | 91.72% | 26 |

標準検証に含まれる `npm --prefix ha-dashboard run audit` は終了値0。npm の監査結果は空で Critical、High、Medium、Low、重要度不明は各0件だった。実行記録は `work/1372-v1/target/verification/dashboard-audit.EgMOk3` と npm の監査ログで照合した。修正・例外なし。依存宣言、ロック、Dockerfile、IaC の変更はない。

## 参照と検証範囲

使用スキルは `specification-driven`、`spring-boot-development`、`code-change-verification`。GitHub MCP で #1124 と #1372〜1374 の範囲を、Docker MCP で Compose の MySQL 9.7.4 を確認した。

Springdocs はプロジェクト情報を取得できた。Spring Batch 6.1 と Framework 7.1 のリファレンス取得は HTTP への転送が許可されず Unavailable。Context7 で Batch 6.1.0 のジョブ引数・トランザクションと各ライブラリの API を参照した。Boot と AWS SDK は資料の版の一致を確認できず、MyBatis の資料は3.5.20。検証には実依存の Spring Boot 4.2.0、Spring Batch 6.1.0、MyBatis 3.5.19、AWS SDK 2.59.13、Apache POI 6.0.0 を使用した。

AWS Documentation MCP で [GetObject の版指定](https://docs.aws.amazon.com/AmazonS3/latest/API/API_GetObject.html)と [PutObject の条件付き書込](https://docs.aws.amazon.com/AmazonS3/latest/API/API_PutObject.html)を確認した。AWS 実環境は未接続。現行の Batch タスク定義には許可バケットの環境変数 `AWS_S3_BACKET` の受渡しがない。[#1373](https://github.com/kohei-okazaki/work-3g/issues/1373) でバケット、バージョニング、取得・結果保存の権限と自動起動を確認する。分析出力と JobSet の後続制御は [#1374](https://github.com/kohei-okazaki/work-3g/issues/1374) の範囲。
