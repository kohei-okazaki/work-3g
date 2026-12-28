# #1373 自動起動の進捗と検証

[受入条件](spec.md) ・ [実装計画](plan.md)

- [x] AC-01・02　対象判定と 3.12 の引数・終了判定をテストする。
- [x] AC-03　失敗通知、再試行と再実行手順を検証する。
- [x] AC-04　Terraform の権限・保存・既存通知を検証する。
- [x] AC-01〜04　設計と構成図を更新し、品質・脆弱性検査を記録する。
- [ ] #1379　AWS でイベント配信、ECS、DB、失敗通知、復旧を確認する。

## ローカル検証（2026-12-27）

変更前の `118605c5e` に対して、dev の食品取込と共用資源への影響を確認した。先に追加したモック試験で `aws_s3_bucket_versioning.app_data` 未定義による失敗を確認し、実装後に再検証した。

| 対象 | 結果 |
| --- | --- |
| Terraform 1.17.3、AWS Provider 6.75.0、TFLint 0.66.0 | `ha-tools/scripts/verification/terraform.sh --verbose --all` で 01・02 の dev と modules の fmt、初期化、validate、TFLint に成功 |
| Terraform モック | アプリ 69 件、分析 2 件、dev 設定例 9 件が成功。未構成・準備・開始・停止、配置権限の解除、版と復旧経路の維持、既存通知と分析への出力を確認 |
| [イベント試験](../../../../ha-infra/terraform/01_applications/modules/tests/nutrition.mjs) | [手順](../../../../ha-infra/terraform/REFERENCE.md#食品用イベントの検証)に沿い生成した定義を JSONata 2.0.6 で評価。対象、別バケット・拡張子、出力、削除、不正日、重複、上書き前の版、再実行引数、起動拒否、終了異常・不明、結果不整合、通知を確認。モックの定義取得に再実行した 11 件は 69 件の内数 |
| 3.12 | Maven の local プロファイルで NutritionImportFilesTest 4 件と NutritionImportTaskletTest 8 件が成功。失敗・スキップなし。既存の S3 引数と結果契約を使用し、Java・DB の変更なし |
| HA Docs | 単体 43 件、静的生成、生成後 5 件が成功。生成時に既存の ESM、CSS 設定、チャンクサイズの警告あり |

[復旧手順](../../../../ha-infra/terraform/README.md#食品取込の再実行)で配送・起動・ジョブ・結果の失敗を切り分ける。新規公開時の `CheckPublication` → `Published` が #1374 の接続箇所。重複時の出力と未実装ジョブの起動は行わない。

## セキュリティ確認

差分の IAM、KMS、S3、ログ、通知、外部入力と再試行を確認した。Trivy 0.77.0 を使用。表のレポートは `target/security/` 配下で、通常検査と食品取込を有効にした追加検査は別集計。

| 対象 | Critical | High | Medium | Low | 不明 | 終了コード | レポート |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 01_applications 既定 | 0 | 0 | 6 | 14 | 0 | 0 | `01_applications.json`・同名 XML |
| 02_analytics | 0 | 0 | 0 | 1 | 0 | 0 | `02_analytics.json`・同名 XML |
| 計算 API の CloudFormation | 0 | 0 | 1 | 3 | 0 | 0 | `cloudformation.json`・同名 XML |
| 01 食品取込有効・修正前 | 0 | 0 | 5 | 16 | 0 | 10 | `1373-before.json` |
| 01 食品取込有効・再検査 | 0 | 0 | 5 | 14 | 0 | 10 | `1373-enabled.json` |

- 通常検査の `security.py iac` は警告ありで正常終了。3 対象とも変更前と再検査後の JSON が一致した。追加検査はテスト値で `trivy config` を実行し、指摘があれば `--exit-code=10` とした。新しいロググループ 2 件の AWS-0017 を専用 KMS 鍵とロググループの暗号化コンテキスト制約で修正し、再検査で解消を確認した。
- 既存の Medium は DynamoDB の復旧、VPC フローログ、RDS のバックアップ・IAM 認証・削除保護、S3 の版管理、計算 API のログ。当時の食品取込に伴う S3 の版管理設定は [#1412](../1412/spec.md) で廃止した。Low は既存ログ、DynamoDB、ECR、ECS、RDS、S3、Lambda に残る。共用資源の保管・認証・費用への影響があるため、既存の設定変更は別途判断する。dev の確認はテストデータに限定し、AWS 反映前に保護・監視要件を再評価する。
- [既存の配布保留](../1293/tasks.md)を継続する。今回の例外承認・承認者・期限設定はない。実環境への反映には既存指摘への対応または正式な例外判断と再検査が必要。

## 残る実環境確認

AWS の State 参照、反映、実データの投入、外部通知は未実施。[#1379](https://github.com/kohei-okazaki/work-3g/issues/1379) で承認後に、共用バケットの過去版・削除動作と費用、配置ロール、実イベントの遅着・重複、ECS の起動と通信、DB 排他・公開、結果照合、DLQ・専用 Slack 通知、同じ版での復旧、月次通知との共存を確認する。ローカルでは AWS サービス間の実際の認可、配送、通知到達は確定できない。

## 参照と検証手段

`specification-driven`、`terraform-development`、`code-change-verification`、`security-review` を使用。GitHub MCP で親・前後の Issue、AWS Documentation で S3・完了待ち・通知と暗号化、Terraform MCP で AWS Provider 6.75.0、Context7 でモックと JSONata を確認。Terraform の版はローカルの CLI でも確認した。Spring Docs MCP はリダイレクト先を取得できず、同版の Spring Boot 4.2.0 のソースと 3.12 のテストで起動引数を照合した。
