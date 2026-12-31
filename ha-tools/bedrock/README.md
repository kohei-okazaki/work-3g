# Amazon Bedrock のローカル動作確認

通常の開発は **スタブ** を使います。Dashboard と Batch の起動だけでは推論は始まりません。画面と定期分析ジョブは後続の実装です。現時点では [BedrockCheck.java](BedrockCheck.java) で両アプリと同じ [BedrockConfig](../../ha-common/src/main/java/jp/co/ha/common/config/BedrockConfig.java) を確認できます。確認ツールは DB、RDS、ECS、Lambda、API Gateway を使いません。

## 設定の選び方

Dashboard と Batch は `ha-common/src/main/resources` の `aws.bedrock` を共有します。IDE、Maven、Compose とも、次の YAML だけで管理します。

- [common.yml](../../ha-common/src/main/resources/common.yml) でタイムアウト、最大試行回数、最大出力トークン数、温度を設定します。`temperature: null` の場合は温度を送信しません。
- [common-local.yml](../../ha-common/src/main/resources/common-local.yml) と [common-dev.yml](../../ha-common/src/main/resources/common-dev.yml) で環境ごとに `enabled`、`stubflag`、`model-id` を設定します。

`common-local.yml` の初期設定は次のとおりです。

```yaml
aws:
  bedrock:
    enabled: true
    stubflag: true
    model-id: "amazon.nova-lite-v1:0"
```

| enabled | stubflag | 動作 |
| --- | --- | --- |
| `false` | 任意 | `STOPPED`。新規生成を停止 |
| `true` | `true` | `STUB`。固定の8項目の JSON を取得。Bedrock の認証・通信・料金は不要 |
| `true` | `false` | 設定が有効なら `REAL`。確認ツールは引数なしでは送信しない |

dev は初期停止で、明示的な有効化とモデル指定が必要です。単位、許可する推論先は[通信設定](../../ha-docs/content/03_design/00_共通仕様/Bedrock通信.md#通信設定)を参照してください。dev の ECS 設定は [Terraform の受渡し](../../ha-infra/terraform/README.md#dev-の-ai-健康分析)を使います。

### 保存結果を残して生成を止める

1. local で [専用 DB の画面試験](../../ha-dashboard/README.md#ブラウザー回帰テスト)を実行すると、架空の利用者で健康情報・体組成・運動・食事・目標を登録し、変更後に新しい集計で再分析できることを確認できます。初期値のままなら AWS プロファイルは不要です。
2. 生成を止める場合は Dashboard と Batch の `enabled` をともに `false` にし、保存時の `stubflag` を維持して設定を読み直します。サンプルと実通信の履歴は別々です。停止中に本人の履歴・詳細が開き、実行フォームがなく、通常の登録・照会を続けられることを確認します。本人が「AIの利用を停止」した場合は TOP の自動表示も止まります。
3. 復旧時は[未確定の処理と利用枠](../../ha-docs/content/03_design/00_共通仕様/AI健康分析の実行と履歴.md#障害時の確認と復旧)を先に確認します。モデル変更時は[入力上界と料金版](../../ha-docs/content/03_design/00_共通仕様/AI健康分析の生成と回答検証.md#トークン上限とモデル変更)を両入口で合わせます。実通信の承認がない場合は local の `enabled=true`、`stubflag=true` に戻し、引数なしの確認ツールで `STUB` を確認します。

## PowerShell と Maven

リポジトリルートで [JDK 25 と Maven 3.10.3](../../ha-pom/README.md#ビルド環境) を使います。確認ツールは `local` を選択します。YAML を変更するたびに、次のコマンドを先頭から実行してクラスパス上の設定を更新します。

```powershell
mvn -f ha-common/pom.xml compile dependency:build-classpath '-DincludeScope=runtime' '-Dmdep.outputFile=target/bedrock-classpath.txt'
if ($LASTEXITCODE -ne 0) { throw 'Maven build failed' }
$cp = 'ha-common/target/classes;' + (Get-Content -Raw ha-common/target/bedrock-classpath.txt).Trim()
java -cp $cp ha-tools/bedrock/BedrockCheck.java
```

初期設定なら `STUB` です。`common-local.yml` の `enabled` を `false` にして再実行すると `STOPPED` になります。確認後は `true` に戻します。

## 実通信の準備と料金

1. [AWS 共有プロファイル](https://docs.aws.amazon.com/sdk-for-java/latest/developer-guide/credentials-profiles.html)にローカル開発専用の名前付きプロファイルを用意します。Windows では `%USERPROFILE%\.aws`、WSL2 では Linux 側の `~/.aws` にある `config` と `credentials` を使います。組織の手順で短期認証情報を取得し、プロファイル名だけを `AWS_PROFILE` に指定してください。キーやトークンはリポジトリや `.env` に保存しません。
2. [Converse の必要権限](https://docs.aws.amazon.com/bedrock/latest/APIReference/API_runtime_Converse.html)は `bedrock:InvokeModel` です。東京の Nova Lite なら `arn:aws:bedrock:ap-northeast-1::foundation-model/amazon.nova-lite-v1:0` と利用するプロジェクト（省略時は既定）を確認します。JP 推論プロファイルを使う場合は、対象プロファイルと東京・大阪の対象モデルへの権限も確認します。実通信前に組織の制限、モデルアクセス、保持条件、呼び出しログの設定を確認してください。
3. 実通信は入出力トークンに応じて課金されます。[東京の料金試算](../../ha-docs/content/04_plans/1350/plan.md#料金試算)では Nova Lite の入力1,500・出力500トークンで1回 0.000252 USD（税別）です。実行前に [AWS の最新料金](https://aws.amazon.com/bedrock/pricing/) と予算を確認してください。ツールに月額予算の制御はありません。

`common-local.yml` で `enabled: true` のまま `stubflag: false` にします。疎通試験の出力を抑えるには、同じ `aws.bedrock` 配下に一時的に `max-tokens: 32` を追記します。`max-attempts` は共通設定の 1 回のままにします。

```powershell
$env:AWS_PROFILE = 'work3g-local'
```

[PowerShell と Maven](#powershell-と-maven) の手順を再実行し、`REAL (送信なし)` を確認します。この段階では認証や権限の有効性まで判定しません。

**有料の疎通試験が許可されたときだけ**、`java -cp $cp ha-tools/bedrock/BedrockCheck.java --invoke` を実行します。固定の短い確認文を送り、本文を表示せず通常終了と空でない回答を確認します。利用者の記録は渡しません。疎通成功は回答品質や業務上の利用許可を保証しません。

## Eclipse・VS Code とアプリの起動

- [Docker MySQL の準備](../docker/README.md#wsl2での起動)に従い、既存の開発 DB を使います。ホストからは `SPRING_DATASOURCE_URL` に `jdbc:mysql://127.0.0.1:3306/work3g?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Tokyo`、`SPRING_DATASOURCE_USERNAME` と `SPRING_DATASOURCE_PASSWORD` に開発 DB の接続情報を指定します。SSM、S3 等の既存機能に必要な権限は別途用意してください。`AWS_PROFILE` は同一プロセスの他の AWS 連携にも適用されます。
- Eclipse は「実行構成 → Java アプリケーション → 環境」に `SPRING_PROFILES_ACTIVE=local`、DB 設定、必要に応じて `AWS_PROFILE` を設定します。実通信の構成では[テストコードの除外](https://help.eclipse.org/latest/topic/org.eclipse.jdt.doc.isv/reference/api/org/eclipse/jdt/launching/IJavaLaunchConfigurationConstants.html#ATTR_EXCLUDE_TEST_CODE)を有効にします。
- [VS Code の Java 起動構成](https://code.visualstudio.com/docs/java/java-debugging)では `env` または Git 管理外の `envFile` に同じ変数を渡します。実通信の構成は `"classPaths": ["$Runtime"]` を指定します。どちらの IDE でもクラスパスに JUnit Jupiter があると実通信は停止します。
- Dashboard は [フロント資材と Maven 起動](../../ha-dashboard/README.md#maven-から起動する)を準備し、`jp.co.ha.dashboard.Application` を選択します。Batch は `jp.co.ha.batch.Application` を選び、起動確認だけならプログラム引数を `--spring.batch.job.enabled=false` にします。
- YAML 変更後は IDE で `ha-common` を再ビルドして対象アプリを再起動します。Maven からの起動では `mvn -f ha-pom/pom.xml -pl :ha-business -am '-Dmaven.test.skip=true' install` で共通モジュールを更新します。Batch の起動確認には `mvn -f ha-batch/pom.xml spring-boot:run '-Dspring-boot.run.arguments=--spring.batch.job.enabled=false'` を使います。

## WSL2 と Docker Compose

[ローカル環境の手順](../docker/README.md#wsl2での起動)でルートの `.env` に DB 設定を用意します。Dashboard と Batch の AWS 共有プロファイルを変更するときは `AWS_PROFILE` に名前を指定します。既定は `default`、`~/.aws:/root/.aws:ro` は読み取り専用です。Bedrock の設定を `.env` に書く必要はありません。

```bash
dc=(docker compose --project-directory . -f ha-tools/docker/docker-compose.yml)
"${dc[@]}" config --quiet
# 初回またはイメージ更新時
"${dc[@]}" build ha-dashboard ha-batch
# 開発 DB を使わずに Batch の開発用コンテナで選択モードを確認
"${dc[@]}" run --rm --no-deps --entrypoint sh -v ./ha-tools/bedrock:/work/ha-tools/bedrock:ro ha-batch -c '
  mvn -f ha-common/pom.xml compile dependency:build-classpath -DincludeScope=runtime -Dmdep.outputFile=target/bedrock-classpath.txt &&
  java -cp "ha-common/target/classes:$(cat ha-common/target/bedrock-classpath.txt)" ha-tools/bedrock/BedrockCheck.java
'
```

ホストの Maven とコンテナは `target` を共有します。ビルドを同時実行せず、OS を切り替えたらクラスパスを再生成します。通常起動は `"${dc[@]}" up -d ha-dashboard`、Batch の起動確認は `"${dc[@]}" run --rm ha-batch --spring.batch.job.enabled=false` です。Compose はローカル MySQL に接続し、通常起動時に Flyway が動きます。

YAML を変更したら、起動中の Dashboard は `"${dc[@]}" restart ha-dashboard` で共通モジュールを再ビルドします。`AWS_PROFILE` も変更した場合は `"${dc[@]}" up -d ha-dashboard` でコンテナを作り直します。Batch の通常起動はイメージ内の JAR を使うため、次の実行前に `"${dc[@]}" build ha-batch` が必要です。

## 切り戻しと調査

- 終了後は `common-local.yml` の `enabled` と `stubflag` をともに `true` に戻し、一時的なモデル・上限・プロファイル指定を解除します。各起動方法の手順で設定を反映し、確認ツールで `STUB` を確認します。実通信用の一時変更をコミットしないでください。
- `STOPPED` は無効化、設定不備、JUnit・CI の実通信拒否時に出ます。名前・プロファイル・東京リージョン・モデル ID・数値の範囲とタイムアウトの大小を確認します。dev のモデル ID は既定で空です。
- `CE0048` や認証失敗時は、実行環境から見えるプロファイル名・有効期限・マウント・モデル権限を確認します。`CW0049` はスロットリングです。`CE0050` やタイムアウトは受理・課金が不明なので再送せず利用状況を照合します。SDK や HTTP の詳細ログは有効にせず、`.env`、認証情報、本文を共有しないでください。
