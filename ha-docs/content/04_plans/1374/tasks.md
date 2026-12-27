# #1374 作業記録

[受入条件](spec.md) ・ [実装計画](plan.md)

- [x] AC-02・03　ha-db の Mapper と ha-business の版別抽出・排他
- [x] AC-01〜04　ha-batch の出力、完了判定、再送、local の JobSet
- [x] AC-01・04　ha-infra の起動・権限・通知とイベント試験
- [x] AC-01〜04　設計、手順、品質検証と検査記録
- [ ] #1379　許可された dev で配置から読取、再送、通知までを確認

## 実装と判断

比較元は `60859366d`。複数モジュールの計画と範囲について実装前に承認を受けた。対象はローカルの実装・試験と Terraform 定義まで。DB スキーマ・依存・日次・月次・個人の記録に変更はない。

- [日次 JobSet](../../../../ha-batch/docker/daily_analysis_jobset.sh)の逐次起動、終了値、配置日別の CSV.gz を踏襲。[3.11](../../03_design/03_batch/設計書_3.11.栄養情報JobSet.md) が新規公開だけを起動する。重複状態でも取込が正常終了するため、終了値と実行ごとの結果の両方を照合する。
- [3.13](../../03_design/03_batch/設計書_3.13.栄養情報ファイル連携バッチ.md)は成功履歴の行ロックから完了判定までを1ステップで実行。既存の公開確定処理とはトランザクションを分ける。出力先・版・件数・成否は各 Job 実行で追跡する。
- [#1412](../1412/spec.md) の変更後は圧縮 CSV 4表のみを出力する。月次 Glue テーブルの列と対象パスは別で、[Athena の CSV 読取](https://docs.aws.amazon.com/athena/latest/ug/csv-serde.html)では引用符内の改行が扱えない。[読取処理](../../../../ha-infra/terraform/02_analytics/nutrition.py)は Python 標準ライブラリで版別に検査し、同じ版の二重指定をまとめる。閲覧環境では対象の4キーへの読取権限が必要。

## ローカル検証

| 対象 | 結果 |
| --- | --- |
| Java 全体 | 標準の `java.sh --all` を最終差分で再実行し、Dashboard 監査と全7モジュールの検証が終了0。1,242件成功、失敗・スキップ0。配置・依存規則の19件を含む。新規静的解析指摘0、既知99件。Windows のクリーン処理で再発した競合に対し、最終実行では Maven の fast clean と2並列を使用。検査・除外設定の変更なし |
| Java レポート | `target/verification/java.PySh47`、各モジュールの `target/surefire-reports/` と `target/site/jacoco/jacoco.csv` を確認。行カバレッジは common 90.78%、DB 99.13%、business 90.37%、管理 API 97.01%、一般 API 100%、Dashboard 97.85%、Batch 93.98% |
| Java の変更箇所 | `java.sh ha-batch` は依存先を含めて753件成功。失敗・スキップなし。Checkstyle の命名・定義順、SpotBugs の null 判定と S3 クライアントの公開範囲を修正後、新規指摘なし |
| 専用 MySQL | `-pl :ha-batch -am clean package -P local -Dgroups=integration -Dha.mysql.integration=true` は DB 24件・業務17件・Batch 2件の計43件成功、失敗・スキップなし。MySQL 9.7.4 を使用。作業領域での Maven clean の競合を避けるため、同一内容のソースを `target/1374/it` に複製して試験した。各モジュールの `target/surefire-reports/` に記録 |
| 連携の復旧 | [合成原本の試験](../../../../ha-batch/src/test/java/jp/co/ha/batch/nutrition/NutritionImportMySqlTest.java)で重複・失敗時の出力拒否、3ファイル目の中断、同日訂正後に旧版だけを再送、日次ファイルの維持、起動競合時の `EXPORTED` と `VERIFIED` 各1回を確認 |
| 配布用 JAR | [原本試験](../../../../ha-batch/src/test/java/jp/co/ha/batch/nutrition/NutritionImportOriginalIT.java) 1件成功。手元の承認済み Excel を使い、DB と CSV.gz の18分類・2,538食品・53成分・134,514明細、`01039` の `FIB-` の推定値 1.3000 g とチェックサムを照合。テスト一時領域で同じ出力を分析用の `load_releases` に2回指定し、1版分の件数と値が一致した。原本や出力ファイルはリポジトリに含めない |
| 起動シェル | `bash -n` で2本を検査。`python3 -B ha-batch/src/test/shell/test_nutrition_jobset.py` 4件成功。実シェルと Compose の代替で不正・空の受渡し、取込終了異常、重複、引数と終了値を確認 |
| 分析入力 | `python3 -B -m unittest discover -s ha-infra/terraform/02_analytics` 6件成功。欠落、破損、異なる版、主キーの重複・参照、同じ版の二重指定、引用符内の改行を確認。標準の trace で読取処理の行カバレッジ100%。変更した Python 3ファイルの Ruff 0.15.12 check・format --check 成功 |
| Terraform | `terraform.sh --verbose --all` で両基盤の fmt・validate・TFLint が成功。Terraform 1.17.3、TFLint 0.66.0、AWS Provider 6.75.0。モック試験はアプリ69件、分析2件、dev 設定例9件成功。新しい IAM ポリシーのモックに有効な形式の ARN を指定した |
| Step Functions | [生成した定義の試験](../../../../ha-infra/terraform/REFERENCE.md#食品用イベントの検証)が成功。JSONata 2.0.6 で新規公開、重複、版・配置日と結果の不整合、再送、出力オブジェクトの除外、ECS 起動拒否・停止・異常・結果不明、通知内容を確認。AWS 固有関数は代替 |
| HA Docs | `npm --prefix ha-docs test` 43件、静的生成247経路と生成後の検査5件成功。ESM・CSS・チャンクサイズ・Nitro の依存解決などの警告あり。変更した Markdown の新規相対パスと `git diff HEAD --check` も確認 |

## セキュリティ確認

この節は #1374 完了時点の記録。現在の上書き条件と権限は [#1412 の追加対応](../1412/tasks.md#分析ファイルの出力先変更)を参照。

差分を対象に MyBatis のバインド、対象版の照合、取込単位の排他、ローカルの出力先、S3 の条件付き書込、IAM・KMS の範囲、再帰起動防止、通知・ログへの入力内容の混入を確認した。出力ロールの一覧対象は食品分析キーに限定する。原本・取込結果の操作権限や完了ファイルの更新権限は与えない。完了済みの不一致は自動修復しない。

2026-12-27 に Trivy 0.77.0 で IaC を変更前と変更後に検査した。レポートは `target/security/` 配下。全件検査の3ファイルは変更前後で JSON のハッシュが一致。食品有効の追加検査は別集計で、検出 ID・重要度・資源が変更前と一致し、今回の差分の新規指摘はない。

| 対象 | Critical | High | Medium | Low | 不明 | 終了コード | レポート |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 01_applications 既定 | 0 | 0 | 6 | 14 | 0 | 0 | `01_applications.json` と同名 XML |
| 02_analytics | 0 | 0 | 0 | 1 | 0 | 0 | `02_analytics.json` と同名 XML |
| 計算 API CloudFormation | 0 | 0 | 1 | 3 | 0 | 0 | `cloudformation.json` と同名 XML |
| 01 食品有効・変更前 | 0 | 0 | 5 | 14 | 0 | 10 | `1374-before.json` |
| 01 食品有効・変更後 | 0 | 0 | 5 | 14 | 0 | 10 | `1374-enabled.json` |

通常の `security.py iac` は終了0。追加検査は `trivy config --exit-code=10` で指摘がある場合に10を返す。食品有効時は S3 のバージョニングが有効になる。残る Medium は DynamoDB の復旧、VPC フローログ、RDS のバックアップ・認証・削除保護、計算 API のログ。Low は既存ログ、DynamoDB、ECR、ECS、RDS、S3、Lambda に残る。保管、認証、費用への影響が共用資源に及ぶため、本件での設定変更は行わない。テストデータに限定し、反映前に対策または正式な例外判断と再検査が必要。[既存の配布保留](../1293/tasks.md)を継続する。新たな例外承認、承認者、期限の設定はない。

## 検証の範囲と参照

AWS の State 参照、反映、実バケットへの配置、実通知は行っていない。実際の権限、配送・疎通、実行時間とメモリ、出力と通知の到達、配置から再送・分析読取までの通し確認を [#1379](https://github.com/kohei-okazaki/work-3g/issues/1379) で承認後に行う。

`specification-driven`、`spring-boot-development`、`terraform-development`、`python-development`、`code-change-verification`、`security-review` を使用した。

- GitHub MCP で親と #1372・#1373・#1374 の範囲、Docker MCP でローカルの状態を確認した。常設の MySQL は使わず Testcontainers で専用 DB を用意した。
- Spring Docs MCP は Batch のリファレンス取得時にリダイレクトで失敗。Context7 の Spring Batch ソースと実際の Spring Boot 4.2.0・Batch 6.1.0・Java 25 のビルドと試験で代替した。Context7 は MyBatis 3.5.20、Commons CSV、AWS SDK for Java v2 の資料も確認し、プロジェクトの 3.5.19、1.14.1、2.59.13 で検証した。Python 3.12 の CSV 引用・改行を確認し、WSL 3.12.3 で試験した。
- AWS Documentation MCP で [S3 の照合と条件付き書込](https://docs.aws.amazon.com/AmazonS3/latest/userguide/conditional-writes.html)、[ECS の完了待ち](https://docs.aws.amazon.com/step-functions/latest/dg/connect-ecs.html)、Athena の CSV 制約を確認。Terraform MCP で AWS Provider 6.75.0 のタスク定義とステートマシンを照合した。
