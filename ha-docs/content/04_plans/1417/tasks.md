# #1417 作業と検証

[仕様](spec.md) ・ [計画](plan.md)

- [x] AC-01・02　DB 移行、Mapper・業務・取込と専用 MySQL の試験
- [x] AC-03　出力と日次シェル、模擬 S3・分析読取・再実行の試験
- [x] AC-04　Terraform の起動・権限、モックと IaC 検査
- [x] AC-01〜04　要件・設計・運用更新と回帰検証
- [ ] AWS 実環境での定時起動・権限・通知確認（反映の承認後）

## 動作確認

- Java の全モジュールで通常テスト1,337件（失敗・スキップ0）。Spring Boot 4.2.0、Spring Batch 6.1.0、MyBatis 3.5.19、Flyway 12.11.0。既存のビルド成果物から分離した作業コピーを使用した。日次ジョブのメソッド順と試験用 S3 フィールド名の指摘をコードで修正し、バッチと依存先を再検査した。
- [MySQL 結合試験](../../../../ha-batch/src/test/java/jp/co/ha/batch/nutrition/NutritionImportMySqlTest.java) と関連モジュールの integration 計45件。専用 MySQL 9.7.4 で Flyway V1.0.16、同一原本の再登録、廃止食品、取込中と公開直前の障害、旧版復旧、過去の食事の保存値、転送中の公開先切替・並行出力を確認した。[食事の結合試験](../../../../ha-business/src/test/java/jp/co/ha/business/component/MealMySqlTest.java) では公開後の重量変更と、よく利用する食品の登録・参照も検証した。日次5ジョブは外部送信を模擬し、未更新日に先行4ファイル、食品4ファイルの順で出力された。
- [原本検算と JAR 試験](../../../../ha-batch/README.md#食品成分表の検算) と [食品 API の結合試験](../../../../ha-api/src/test/java/jp/co/ha/api/food/controller/NutritionWorkflowIT.java) 計3件。承認原本を2回投入し、各版で18分類、2,538食品、53成分、134,514明細を確認した。未配置でも現行版を保持し、別起動の出力を Python で読めた。同日再公開後に食品詳細とよく利用する食品が新版を参照すること、食事は保存時の版で重量を変更できること、本人以外の操作が拒否されることを確認した。
- WSL でシェルの構文と [起動試験](../../../../ha-batch/src/test/shell/test_nutrition_jobset.py) 6件、[分析読取](../../../../ha-infra/terraform/02_analytics/test_nutrition.py) 10件。Compose 設定を検証し、一時的な上書き設定で配布 JAR と試験用プロファイルをマウントして原本試験を再実行した。既存の開発 DB と AWS には接続していない。
- Terraform 1.17.3、AWS Provider 6.75.0 で 01_applications・02_analytics の fmt、validate、TFLint、01_applications のモック69件と [起動引数・権限検査](../../../../ha-infra/terraform/01_applications/modules/tests/nutrition.mjs) を実施。取込と日次を分け、取込ロールの出力許可を解除した。定時起動の無効・有効・停止、対象日の引渡し、食品キーの書込条件と障害監視を確認した。
- Ruff の検査と書式確認、HA Docs のテスト60件、静的サイトの生成および生成物のテスト6件を実施した。

## IaC 検査

2026-12-28、変更前（`692d81414`）との差分を対象に取込・日次分析の IAM と入出力を確認した。`python -B ha-tools/scripts/verification/security.py iac`（Trivy 0.77.0）の結果は変更前、変更後、再検査で一致した。実環境と他のシステムの運用状態は対象外。

| 対象とレポート（`target/security/`） | Critical | High | Medium | Low | 不明 | 終了値 |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| `01_applications.json` | 0 | 0 | 6 | 14 | 0 | 0 |
| `02_analytics.json` | 0 | 0 | 0 | 1 | 0 | 0 |
| `cloudformation.json` | 0 | 0 | 1 | 3 | 0 | 0 |

Medium は既存の DynamoDB（AWS-0024）、ネットワーク（AWS-0178）、RDS（AWS-0077・0176・0177）、S3（AWS-0090）、計算 API（AWS-0001）。Low はログ、DynamoDB、ECR、ECS、RDS、S3、計算 API に残る。変更箇所の新規指摘はない。共有基盤の設定変更には他サービスの影響調査が必要なため、[既存の配布保留](../1293/tasks.md)を継続する。例外承認・承認者・期限の設定はない。配布前に既存指摘の是正または正式な例外判断と再検査が必要。

## 反映後の確認

AWS への反映は行っていない。承認後に [運用手順](../../../food-import.md) に沿って予定時刻と対象日、RDS・S3・KMS の実効権限、通知、未配置日の出力、同日の再送を確認する。取込の長時間化で 03:00 の日次分析に間に合わない場合は、公開完了後に食品4表だけを対象日で再送する。
