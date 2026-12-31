# #1416 実装・検証記録

[仕様](spec.md)・[計画](plan.md)

- [x] AC-01・02　01_applications の設定、既存アドレスと権限のモック検証
- [x] AC-03〜05　ha-batch の起動制御、終了判定、日次処理と専用 DB 試験
- [x] AC-06　監視・通知、費用と運用資料の照合
- [x] Java 品質検証、Terraform 検証、IaC 検査
- [ ] 実環境での状態差分、起動・停止、障害通知と手動復旧の確認（本作業の対象外）

## 確認結果

2026-12-31、`feature/version1.0.0` の `4e21646a7` を基準に確認した。[#1416](https://github.com/kohei-okazaki/work-3g/issues/1416) の参照先は食品 JobSet の分離前で、現在の食品取込は単独、日次は食品出力込みで5本。食品未構成の dev では4本に切り替え、構成済みの場合は既存の2つのスケジュールを保持した。旧日次の 03:00 を継続する場合は[明示設定](../../../../ha-infra/terraform/README.md#dev-バッチの定期実行)が必要。DB スキーマ、シェル、依存関係はこの対応の変更対象外。

| 対象 | 結果 |
| --- | --- |
| AC-01・02 | Terraform 1.17.3、AWS Provider 6.75.0。標準検証の fmt・validate・TFLint を dev と modules で通過。[モック試験](../../../../ha-infra/terraform/01_applications/modules/tests/)78件、設定例9件成功。うち security 20件を詳細出力でも再実行し、[食品用検査](../../../../ha-infra/terraform/01_applications/modules/tests/nutrition.mjs)で引数・権限・停止監視を確認。 |
| AC-03〜05 | Java 25、Spring Boot 4.2.1、Spring Batch 6.1.1。`java.sh ha-batch` は依存モジュール込みで1,025件成功、除外グループは標準の integration。Checkstyle・SpotBugs に新規指摘なし。ha-batch の JaCoCo は行94.17%、分岐89.60%。シェルの模擬試験は WSL で7件成功。 |
| AC-04・05 | Testcontainers の専用 MySQL で[起動と実行履歴](../../../../ha-batch/src/test/java/jp/co/ha/batch/BatchJobMySqlTest.java)と[食品取込](../../../../ha-batch/src/test/java/jp/co/ha/batch/nutrition/NutritionImportMySqlTest.java)の計9件成功。別接続の排他、完了済みの再配送、次回分の処理と転送失敗時の FAILED を確認。開発用 DB は使用していない。 |
| AC-06 | [運用・概算](../../../../ha-infra/terraform/README.md#東京での月額試算)と[障害対応](../../../../ha-infra/terraform/REFERENCE.md#定期実行の確認と障害対応)を更新。Windows の Node 26.15.1 と npm 12.2.3 で HA Docs 試験64件、Nuxt 静的生成と生成物試験6件が成功。 |

**修正時に検出した事象**　月次・日次の Writer が終了処理で転送例外を記録してもジョブが成功し得た。異常系試験で再現し、`afterStep` で失敗状態と原因を保存するようにした。異常試験の残存 CSV を別ジョブが読み込んだため、試験用入出力先を独立させた。手動の復旧で日付省略や末尾にオフセットのある日付が渡るケースも検査に追加した。

**検証の範囲**　AWS の実 State は参照していない。実環境の plan、適用・削除、タスク起動、配布済みタグと権限の実効性、通知・復旧は未確認。ECS の終了値はアプリの終了値取得と設定を検証した。[dev の確認手順](../../../../ha-infra/terraform/REFERENCE.md#dev-の反映後に確認する項目)で実タスクのリビジョン、開始前停止、時間超過、Slack 到達まで確認する必要がある。実行中断後の外部送信は履歴だけで再送を決めず、送信先も照合する。

## セキュリティ検査

Trivy 0.77.0 を `python -B ha-tools/scripts/verification/security.py iac` で実行。変更前と変更後で指摘のファイル・検査 ID・重要度を比較し、差分なし。終了コードは両方0。各レポートは `target/security/` の JSON と同名の XML、比較元は `target/1416/scan-before/target/security/` に生成した。

| 対象 | Critical | High | Medium | Low | 不明 | 終了値 |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| `01_applications.json` | 0 | 0 | 6 | 14 | 0 | 0 |
| `02_analytics.json` | 0 | 0 | 0 | 1 | 0 | 0 |
| `cloudformation.json` | 0 | 0 | 1 | 3 | 0 | 0 |

- 通常の起動ロールは対象グループ、クラスター、タスク定義、委譲先と DLQ に制限した。食品用の権限は分け、通知用 SNS・鍵の既存ポリシーでは共用時だけ通常系のアラームを許可した。再検査で新規指摘なし。
- 残る Medium は DynamoDB の復旧、VPC の監視、RDS 保護、S3 と計算 API（AWS-0024、0178、0077、0176、0177、0090、0001）。Low はログ、DynamoDB、ECR、ECS、RDS、S3、計算 API に残る。共用資源への影響評価が必要なため、この変更で既存設定は改めていない。[従来の配布保留](../1293/security.md#機械検査とリリース条件)を継続する。例外の承認・承認者・期限の設定はない。配布前に是正または正式な例外判断と再検査が必要。

## 変更ファイル一覧

本対応の 56 ファイルをリポジトリルートからの相対パスで示す。

```text
ARCHITECTURE.md
ha-batch/README.md
ha-batch/src/main/java/jp/co/ha/batch/Application.java
ha-batch/src/main/java/jp/co/ha/batch/analysis/BaseDailyAnalysisWriter.java
ha-batch/src/main/java/jp/co/ha/batch/analysis/DailyAnalysisJobSetConfig.java
ha-batch/src/main/java/jp/co/ha/batch/base/DailyJobParametersValidator.java
ha-batch/src/main/java/jp/co/ha/batch/base/EcsJobRunner.java
ha-batch/src/main/java/jp/co/ha/batch/healthcheck/HealthCheckNotifyTasklet.java
ha-batch/src/main/java/jp/co/ha/batch/listener/BatchJobListener.java
ha-batch/src/main/java/jp/co/ha/batch/monthlyHealthInfoSummary/MonthlyHealthInfoSummaryWriter.java
ha-batch/src/test/java/jp/co/ha/batch/BatchJobMySqlTest.java
ha-batch/src/test/java/jp/co/ha/batch/analysis/DailyAnalysisJobSetConfigTest.java
ha-batch/src/test/java/jp/co/ha/batch/analysis/DailyBatchLogWriterTest.java
ha-batch/src/test/java/jp/co/ha/batch/base/EcsJobRunnerTest.java
ha-batch/src/test/java/jp/co/ha/batch/healthcheck/HealthCheckBatchJobTest.java
ha-batch/src/test/java/jp/co/ha/batch/listener/BatchJobListenerTest.java
ha-batch/src/test/java/jp/co/ha/batch/monthlyHealthInfoSummary/MonthlyHealthInfoSummaryWriterTest.java
ha-docs/content/01_requirements/03_batch/要件定義書.md
ha-docs/content/01_requirements/要件トレーサビリティ.md
ha-docs/content/02_basic-design/03_batch/バッチ処理.md
ha-docs/content/02_basic-design/09_infrastructure/実行環境と運用.md
ha-docs/content/03_design/00_共通仕様/バッチ共通処理.md
ha-docs/content/03_design/03_batch/設計書_3.0.健康情報登録バッチ.md
ha-docs/content/03_design/03_batch/設計書_3.1.ヘルスチェックバッチ.md
ha-docs/content/03_design/03_batch/設計書_3.10.データパージバッチ.md
ha-docs/content/03_design/03_batch/設計書_3.12.栄養情報取込バッチ.md
ha-docs/content/03_design/03_batch/設計書_3.13.栄養情報ファイル連携バッチ.md
ha-docs/content/03_design/03_batch/設計書_3.2.月次健康情報集計バッチ.md
ha-docs/content/03_design/03_batch/設計書_3.3.健康情報連携バッチ.md
ha-docs/content/03_design/03_batch/設計書_3.4.AWS SQS取込バッチ.md
ha-docs/content/03_design/03_batch/設計書_3.5.日次データ分析連携JobSet.md
ha-docs/content/03_design/03_batch/設計書_3.6.日次健康情報データ分析連携バッチ.md
ha-docs/content/03_design/03_batch/設計書_3.7.日次ユーザ情報データ分析連携バッチ.md
ha-docs/content/03_design/03_batch/設計書_3.8.日次API通信ログデータ分析連携バッチ.md
ha-docs/content/03_design/03_batch/設計書_3.9.日次バッチ実行ログデータ分析連携バッチ.md
ha-docs/content/03_design/機能一覧.md
ha-docs/content/04_plans/1416/plan.md
ha-docs/content/04_plans/1416/spec.md
ha-docs/content/04_plans/1416/tasks.md
ha-docs/food-import.md
ha-infra/terraform/01_applications/environments/dev/main.tf
ha-infra/terraform/01_applications/environments/dev/outputs.tf
ha-infra/terraform/01_applications/environments/dev/terraform.tfvars.example
ha-infra/terraform/01_applications/environments/dev/variables.tf
ha-infra/terraform/01_applications/modules/batch_scheduler.tf
ha-infra/terraform/01_applications/modules/batch_scheduler_iam.tf
ha-infra/terraform/01_applications/modules/batch_scheduler_monitoring.tf
ha-infra/terraform/01_applications/modules/ecs.tf
ha-infra/terraform/01_applications/modules/nutrition_events.tf
ha-infra/terraform/01_applications/modules/outputs.tf
ha-infra/terraform/01_applications/modules/tests/dev_example.sh
ha-infra/terraform/01_applications/modules/tests/public_alb.tftest.hcl
ha-infra/terraform/01_applications/modules/tests/security.tftest.hcl
ha-infra/terraform/01_applications/modules/variables.tf
ha-infra/terraform/README.md
ha-infra/terraform/REFERENCE.md
```
