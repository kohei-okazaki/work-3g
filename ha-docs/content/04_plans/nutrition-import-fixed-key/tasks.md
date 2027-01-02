# 栄養情報取込の実装・検証記録

[要件](spec.md) ・ [設計と実装計画](plan.md)

- [x] AC-01・06・08　ローカルで取込の起動引数・固定キー・UUID・排他・定期再配送を検証する。
- [x] AC-07　DB 移行、履歴・一意制約、Mapper と DB 定義書を検証する。
- [x] AC-02・03・05　専用 MySQL と模擬 S3 で原本再取込、異常終了、日次分析を検証する。
- [x] AC-03・04　Terraform の固定キーの権限と通知経路、IaC 検査を確認する。
- [x] 要件・設計・運用手順、標準の品質検証結果を照合する。
- [ ] 承認された dev での定時実行、権限の実試験と Slack への通知到達を確認する。

## 受入条件の確認

| 条件 | ローカルでの確認結果 | 実環境で残る確認 |
| --- | --- | --- |
| AC-01 | 専用 MySQL で日本時間の連続する2日分の予定時刻を与え、同じ S3 キー・同じ SHA-256 から異なる取込 ID と UUID で成功。 | dev で一度だけ配置し、連日の定時実行を照合する。 |
| AC-02 | 承認原本を配布用 JAR で2回取り込み、18分類・2,538食品・53成分・134,514明細を照合。合成原本の再取込と訂正後も保存した食事の内容・合計・出典は一致。 | なし |
| AC-03 | 原本未配置時は終了値1、ジョブは `FAILED`、ログは `NO_INPUT`。取込履歴を増やさず、直前のマスタを維持。取得失敗・未承認・登録途中と成功確定時の失敗も検査。Terraform モックで ECS 非ゼロ終了、EventBridge、CloudWatch、SNS、Amazon Q の Slack 設定を照合。 | 承認された dev の試験で通知の到達を確認する。 |
| AC-04 | 配置と取得の S3 リソース、一覧の `s3:prefix`、KMS の暗号化コンテキストが承認済みのキーに限定されることを確認。 | dev の配置・取込用ロールで対象キーの操作と対象外の拒否を確認する。 |
| AC-05 | 取込とは別の起動で未配置時にも直前の4表を出力し、Python 側で読込・件数・代表値を照合。マスタ未登録時の異常終了も確認。 | 既定 02:00 JST の独立起動と対象日の4ファイルを照合する。 |
| AC-06 | 引数なしでシェルを連続起動し、新しい `run.id`、旧日付引数の拒否、ロックと終了値の伝播を確認。外部通信を遮断した専用 Compose でも、シェルから配布用 JAR で実際の原本を同日2回取り込み、毎回異なる UUID がログと履歴で一致。3回目は未配置でシェルの終了値1、4表のチェックサムが実行前後で一致し、取込履歴は2件を維持。 | なし |
| AC-07 | V1.0.18 から V1.0.19 に移行し、列の削除、既存履歴と識別子の維持、再適用時の変更なし、新規登録と重複拒否を確認。 | 適用前に過去の配置日の保管要否を確認する。 |
| AC-08 | `EcsJobRunnerTest` で同じ予定時刻の完了済み実行を省略し、ロックを解放。MySQL の実行中履歴の一意制約とシェルの排他も確認。 | なし |

## 検証手順と結果

- [シェル](../../../../ha-batch/src/test/shell/test_nutrition_batch.py) 8件、DB 定義書と SQL の照合を含む `ha-tools/db/tests` 21件成功。運用手順の Bash は AWS CLI と Terraform を模擬し、配置・取込2回・日次分析の引数を確認した。
- Java の関連試験は専用 MySQL、承認原本の解析を含む76件と、[配布用 JAR](../../../../ha-batch/src/test/java/jp/co/ha/batch/nutrition/NutritionImportOriginalIT.java)・[食事 API](../../../../ha-api/src/test/java/jp/co/ha/api/food/controller/NutritionWorkflowIT.java) の結合試験2件が成功。以下はリポジトリルートでの再現例。標準検証と対象試験で重複する件数は合算しない。

```bash
file=/path/to/20260327-mxt_kagsei-mext-000029402_02.xlsx
mvn -B -ntp -f ha-pom/pom.xml -pl :ha-batch,:ha-api -am package -P local \
  -Dtest=FoodMapperTest,FoodMigrationTest,FoodImportServiceTest,FoodImportMySqlTest,NutritionImportFilesTest,NutritionImportTaskletTest,EcsJobRunnerTest,NutritionImportMySqlTest,FoodTableOriginalIT,FoodTableParserTest \
  -Dsurefire.failIfNoSpecifiedTests=false -Dha.mysql.integration=true "-Dfood.table.path=$file"
mvn -B -ntp -f ha-pom/pom.xml -pl :ha-batch,:ha-api -am test -P local \
  -Dtest=NutritionImportOriginalIT,NutritionWorkflowIT -Dsurefire.failIfNoSpecifiedTests=false \
  "-Dfood.table.path=$file" -Dfood.analysis.python=python3
```

- `bash ha-tools/scripts/verification/java.sh --all` は7モジュールで1,629件成功、失敗・スキップ0件。全モジュールの設計検査を確認した。Checkstyle・SpotBugs の新規指摘は0件、既知指摘97件。JaCoCo は全モジュールで下限を満たし、行・分岐は ha-db が99.23%・100%、ha-business が91.49%・94.33%、ha-batch が94.45%・91.03%。各モジュールの `target/surefire-reports`、`target/site/jacoco` と `target/verification` を参照。
- 標準検証と別の作業ディレクトリに同じソースを複製し、`mvn -B -ntp -f ha-pom/pom.xml -pl :ha-batch -am test -P local -Dgroups=integration -Dha.mysql.integration=true` を実行した。専用 MySQL で ha-db 32件、ha-business 20件、ha-batch 13件の計65件成功、失敗・スキップ0件。
- [HA Docs](../../../README.md) は Node.js 26.15.1 と npm 12.2.3 で単体65件、静的生成、配信物の検査6件が成功。Chromium で 3.12 の設計書と運用手順を直接開き、再読込後も処理フロー図、固定キー、未配置時の終了状態、再実行手順の表示を確認。
- Terraform 1.17.3、AWS Provider 6.75.0、TFLint 0.66.0 で `01_applications` の fmt、バックエンドなしの初期化、validate、TFLint が成功。[モック試験](../../../../ha-infra/terraform/REFERENCE.md)で既定の取込 01:00、日次分析 02:00 と時刻の個別変更を確認した。実 AWS の state や認証情報は使用していない。

## 検証環境と参照範囲

- Maven 3.10.3 と Windows の JDK 25.0.2 でビルド・試験した。起動シェルの結合確認には Java 25.0.5.1 のコンテナを使用した。アプリの依存関係やロックファイルの変更はない。
- Spring Docs でジョブパラメータ、タスクレットの異常終了、トランザクションを確認し、プロジェクトの Spring Batch 6.1.1 で検証した。Context7 で UUID、MyBatis、Python のプロセス終了値を確認した。Python の例は CPython の main を参照し、シェルの挙動は WSL で検証した。
- AWS Documentation と Terraform MCP で S3 の一覧条件、KMS、スケジュールと監視を確認した。Docker MCP で Compose とローカルイメージを確認し、専用 MySQL と模擬 S3 で試験した。

## 脆弱性検査

Dashboard の標準検証で npm 12.2.3 の監査を実行し、全重要度0件、終了コード0。結果は標準検証の `dashboard-audit` と npm のローカル実行ログで確認した。


`python3 ha-tools/scripts/verification/security.py iac`（Trivy 0.77.0）の終了コードは 0。レポートは `target/security/` の下の各対象名の JSON と XML。

| 対象 | Critical | High | Medium | Low | 不明 |
| --- | ---: | ---: | ---: | ---: | ---: |
| 01_applications | 0 | 0 | 6 | 14 | 0 |
| 02_analytics | 0 | 0 | 0 | 1 | 0 |
| cloudformation | 0 | 0 | 1 | 3 | 0 |

変更した `nutrition.tf` に指摘はない。Medium は既存の DynamoDB・RDS・S3 の復旧と削除保護（AWS-0024・0077・0177・0090）、RDS の IAM 認証（AWS-0176）、VPC と API Gateway のログ（AWS-0178・0001）。復旧目標、認証方式、保管費、記録範囲を含む[既存の対応判断](../1439/infra.md)を維持し、配布前に再確認する。Low はログ、DynamoDB、ECR、ECS、RDS、S3、Lambda に残る。共用資源の設定変更、指摘の修正に伴う再検査、例外申請・承認・期限設定は行っていない。

## 実環境への切替

AWS への反映、既存 DB の更新、実 Slack への通知は行っていない。[移行と復旧手順](../../../food-import.md#データ移行と切替)に従い、旧バッチの停止、退避、権限と配布物の切替、初回定時実行前の配置を確認する。
