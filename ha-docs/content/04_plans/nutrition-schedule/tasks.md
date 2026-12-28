# 定時取込の作業と検証

[受入条件](spec.md) ・ [実装計画](plan.md)

- [x] 既存の食品用イベント、Step Functions、タスク権限、結果 JSON の入出力と再送経路を確認した。
- [x] AC-01・02　起動時刻、対象日、未配置時の扱いを確定する。
- [x] AC-02〜04　Batch の取込・出力、シェル、API の原本試験を更新した。重複、取込失敗、出力失敗と再送を確認した。
- [x] AC-01・05　Terraform の定時起動、権限、通知とテストを更新し、静的検証・モック試験・IaC 脆弱性検査を行った。
- [x] AC-01〜05　構成図、要件、設計書と運用手順を更新し、Java・MySQL・シェル・文書の検証結果を記録した。
- [ ] dev の定時起動、実効権限、通知と再送を承認後に確認する。

## ローカルでの検証結果

[#1379 の結合確認](../1379/tasks.md)と #1412 の旧方式の記録は変更前の結果として残す。食品の起動とジョブ間の引き渡しは今回の仕様を適用する。再実行には[運用手順](../../../food-import.md)を使う。

| 対象 | 確認結果 |
| --- | --- |
| Java | `bash ha-tools/scripts/verification/java.sh ha-api ha-batch` は終了値 0。891 件成功、スキップなし。Checkstyle の指摘なし、SpotBugs の新規指摘なし（既知 58 件）。ha-batch の JaCoCo は行 93.77%、分岐 90.68%。 |
| 日付と取得 | 年越しとうるう日、定時と手動の引数の混在、対象外キー、未配置、S3 照会失敗を検証した。未配置の定時実行だけが `NO_INPUT` で正常終了する。 |
| 専用 MySQL と模擬 S3 | `NutritionImportMySqlTest` は 3 件成功。新規公開、重複抑止、公開後の出力失敗と再送、未配置時に取込履歴が増えないことを確認した。 |
| 原本 | `FoodTableOriginalIT`、`NutritionImportOriginalIT`、`NutritionWorkflowIT` は 3 件成功。18 群、食品 2,538 件、栄養素 53 件、明細 134,514 件、圧縮 CSV 4 表の Python 読込、API の利用者分離を確認した。 |
| シェル | `python3 -B ha-batch/src/test/shell/test_nutrition_jobset.py` は 7 件成功。運用手順の手動取込・再送例は AWS CLI と Terraform を模擬し、渡す引数を確認した。 |
| Terraform | `bash ha-tools/scripts/verification/terraform.sh 01_applications` は終了値 0。fmt、validate、TFLint に合格。モック 69 件成功。`tests/nutrition.mjs` でスケジュール、ECS 引数、IAM、S3 キーと監視を確認した。 |
| 設計書 | テスト 45 件、静的出力の検査 5 件成功。Chromium で運用手順の直アクセスと再読込（HTTP 200）、再送見出しへの移動を確認した。計画本文は配信データと検索索引に含まれない。 |

## IaC 脆弱性検査

`python3 -B ha-tools/scripts/verification/security.py iac`（Trivy 0.77.0）は終了値 0、警告あり。レポートは `target/security/` に保存した。

| レポート | Critical | High | Medium | Low | 重要度不明 |
| --- | ---: | ---: | ---: | ---: | ---: |
| `01_applications.json` | 0 | 0 | 6 | 14 | 0 |
| `02_analytics.json` | 0 | 0 | 0 | 1 | 0 |
| `cloudformation.json` | 0 | 0 | 1 | 3 | 0 |

前回と対象ファイル・指摘 ID・重要度別の件数が一致した。Medium は既存の DynamoDB 復旧、VPC フローログ、RDS バックアップ・認証・削除保護、共用 S3 のバージョニング、計算 API のログに関する指摘。復旧性や追跡性のリスクが残る。共用基盤の費用と運用に関わるため今回の変更には含めず、原本は別途保管し、dev 反映前に対応要否を再確認する。今回の修正・再検査、例外承認および例外期限の設定はない。

## dev での残作業

実 AWS への反映は未実施。承認後に旧受付を停止して処理中のタスクがないことを確認し、[切替計画](plan.md)に従って切り替える。01:00 の起動、前日分の取得、未配置、重複、出力だけの再送、配送失敗とタスク異常の通知を実環境で確認する。
