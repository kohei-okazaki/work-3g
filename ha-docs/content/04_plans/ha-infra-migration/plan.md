# AWS関連資産の ha-infra 移行計画

変更範囲と受入条件は [spec.md](spec.md)、実施順と検証結果は [tasks.md](tasks.md) を参照。移行前の配置は調査記録として記載し、リポジトリ内リンクは移行先を指す。

## ディレクトリの再配置

`ha-infra` 直下に `terraform/`、`ci/`、`cd/` を置き、従来の `aws/` を取り除く。移動対象は内部階層ごと移し、追跡済み・未追跡・無視対象の各ファイルを保持する。CD buildspec 4件の成果物指定、Gitの除外・改行規則、README・設計書・Skillの参照を新パスに合わせる。

移動前後のファイル内容を照合し、新パスで `terraform fmt -check -recursive` と、backendを無効にした隔離コピーで両devルートの `terraform validate` を実行する。AWS側設定の候補は下記の表を参照する。

## 前回の移行時の調査範囲と基準

- `rg --files --hidden` で構成を確認し、リポジトリ全体のテキストから旧パスの `/`・`\` 表記、`aws/IaC` 等の相対表記、buildspec・デプロイスクリプト名、Terraformルート名を検索した。`.git`、生成物、キャッシュは検索から外し、追跡・未追跡・無視対象の区別はGitのファイル一覧で確認した。
- `ha-build/aws/` は追跡60ファイル（IaC 47、ci 3、cd 10）。調査開始時点でアプリ基盤Terraformと `IaC/REFERENCE.md` に既存差分があり、HTTPS定義2ファイル、CD用IAMポリシー11ファイル、通知手順1ファイルが未追跡。既存差分を保持し、未追跡ファイルの採否を実装時の比較基準に記録する。無視対象のZIPと実 `terraform.tfvars` は内容を調査・記録せず、資産の追跡一覧から分離する。

## 前回のリポジトリ内の変更

| 対象 | 調査結果と移行時の変更 |
| --- | --- |
| `ha-build/aws/{IaC,ci,cd}/` | `ha-infra/aws/` に一括移動する。比較基準の相対ファイル一覧と内容を照合し、移動以外の差分を下記のパス修正に絞る。 |
| `cd/buildspec-ha-{api,dashboard,root-api,track}-cd-dev.yml` | 4件の `artifacts.files`（各39行目）が `ha-build/aws/cd/deploy-ha-*-dev.sh` を指定する。`ha-infra/aws/cd/deploy-ha-*-dev.sh` に変更し、`image-uri.txt` とその配置を維持する。対象は [CD buildspecとスクリプト](../../../../ha-infra/cd/) を参照。 |
| `ha-infra/README.md`、`ha-build/README.md`、ルート `README.md` | AWS側の新READMEからIaC反映手順、補足、CI/CDへ案内する。`ha-build` はbat・Dockerの説明とAWS側へのリンクを持つ。ルートのプロジェクト一覧に `ha-infra` を追加する。既存のRDS案内のリンクは新しいIaCの配置に合わせる。 [現行のビルドREADME](../../../../ha-tools/docker/README.md) [ルートREADME](../../../../README.md) |
| `ha-docs/README.md`、要件・設計 | AWS参照資料の案内、システム概要の構成表（34行目）、要件トレーサビリティ（31–42、106、123、170、172–173、176行目の該当リンク）のリンク先を更新する。バッチ共通処理設計（419行目）の `batch_run_command` リンクは現状1階層不足しているため、`../../../../ha-infra/terraform/01_applications/modules/outputs.tf` へ修正する。 [資料README](../../../README.md) [システム概要](../../01_requirements/00_system/システム概要.md) [トレーサビリティ](../../01_requirements/要件トレーサビリティ.md) [バッチ共通処理](../../03_design/03_batch/設計書_3.11.バッチ共通処理.md) |
| `ha-docs/pages/wiki/project/index.vue` | プロジェクト一覧に表示する `ha-build` の説明をローカル開発・ビルドに更新し、`ha-infra` を追加する。 [現行の一覧](../../../pages/wiki/project/index.vue) |
| `.gitignore`、移動先 `IaC/.gitignore` | ルートの `aws/IaC/` 指定はルート直下にしか一致せず、現行配置でも `.env.*` とnpm等のログを意図どおり除外できていない。`/ha-infra/aws/IaC/` に合わせ、`.env.example` の例外と移動する `IaC/.gitignore` の除外を確認する。 [ルートの規則](../../../../.gitignore) [IaCの規則](../../../../ha-infra/terraform/.gitignore) |
| `.gitattributes` | `/ha-build/**/*.sh` のLF指定を残し、`/ha-infra/aws/**/*.sh text eol=lf` を追加する。4本のデプロイスクリプトは現在LF、Gitモード `100644`。現行の実行方式をAWS側の設定と照合する。 [属性設定](../../../../.gitattributes) |
| `.dockerignore` | `ha-build/` の除外に `ha-infra/` を追加する。5件のコンテナCDはリポジトリルートがコンテキストで、Javaの4 Dockerfileは `COPY . .` を使用する。ローカルComposeも `--project-directory` でルートを指定するため、同じ除外でIaCやローカル変数ファイルの混入を防ぐ。 [除外設定](../../../../.dockerignore) [ローカル起動スクリプト](../../../../ha-tools/docker/docker.sh) [Dockerのコンテキスト](https://docs.docker.com/build/concepts/context/#dockerignore-files) |
| `.agents/skills/specification-driven/SKILL.md` | AWS作業の調査先 `ha-build/aws/IaC/` を新パスに更新する。現行の `AGENTS.md`、`terraform-development`、`.codex/config.toml` には旧パス参照がない。 [仕様駆動Skill](../../../../.agents/skills/specification-driven/SKILL.md) [MCP設定](../../../../.codex/config.toml) |

ローカルのbat・Compose、ルートのDockerfile、`.github/`、独立した `ha-calc-api` に移行元への参照は見つからなかった。`ha-calc-api/buildspec.yml` は独立した配布用パス。OpenAPIとAWSローカル検証用の参考資料は現行の用途を維持する。既存のDocker WikiにあるMySQL `8.4.8` と `MYSQL_UPGRADE.md` の案内はComposeの `9.7.4` および現在のファイル配置と不一致で、今回の移行差分には含めない。 [Calc APIの配布手順](../../../../ha-calc-api/README.md) [Docker Wiki](../../../pages/wiki/dockerEnv/index.vue) [Compose設定](../../../../ha-tools/docker/docker-compose.yml)

## Terraform・運用手順

- `01_applications/environments/dev` の `module.application` と `02_analytics/environments/dev` の `module.analytics` はどちらも `source = "../../modules"`。親ディレクトリの移動後も同じ相対関係を保つ。調査したTerraform定義には `file`、`filebase64`、`templatefile`、`fileset`、`path.*`、`terraform_remote_state` を使ったパス参照はなかった。各ルートの `main.tf`、`versions.tf`、リソース定義の内容を比較基準と照合する。 [アプリ基盤](../../../../ha-infra/terraform/01_applications/environments/dev/) [分析基盤](../../../../ha-infra/terraform/02_analytics/environments/dev/) [Terraformのモジュール参照](https://developer.hashicorp.com/terraform/language/modules/configuration)
- 両方の `backend.hcl` を内容ごと保持する。`default` workspace、東京リージョン、既存S3バケット、暗号化、`use_lockfile = true` と、`dev/application/terraform.tfstate`・`dev/analytics/terraform.tfstate` および対応する `.tflock` キーを維持する。既存のバックエンド用ポリシー例も同じキーを指す。リソースの作成・再作成やStateの移設を伴わないため、TerraformやIAMの反映手順は移行工程に含めない。 [バックエンド運用](../../../../ha-infra/terraform/README.md#事前準備初回のみ) [ポリシー例](../../../../ha-infra/terraform/state-backend-policy.example.json) [Terraform S3バックエンド](https://developer.hashicorp.com/terraform/language/backend/s3)
- 分析基盤への受け渡しはアプリ基盤の `analytics_inputs` 出力から分析基盤の `application.auto.tfvars.json` を生成する運用。PowerShellは `$PSScriptRoot` 基準のため、スクリプトとテストを階層ごと移す。検証に既存のTerraformモックを使う。実 `terraform.tfvars` は各運用者が従来の安全な保管元から必要な環境に配置する。`.terraform/`、State、バックアップ、plan、生成済みJSONは移行コミットや検証用コピーから除く。 [PowerShellスクリプト](https://github.com/kohei-okazaki/work-3g/blob/fc756b22136b3aa280f39c11a50e3fce68ec71c1/ha-infra/aws/IaC/scripts/Export-AnalyticsInputs.ps1) [既存テスト](https://github.com/kohei-okazaki/work-3g/blob/fc756b22136b3aa280f39c11a50e3fce68ec71c1/ha-infra/aws/IaC/scripts/tests/Export-AnalyticsInputs.Tests.ps1)
- CloudShell手順のローカルZIP取得元を新パスとして案内する。`01_applications.zip`、`02_analytics.zip` の最上位ディレクトリはそれぞれ同名の基盤名で、その下の `environments/dev` と `modules` を保持する。既存手順の展開先 `/home/cloudshell-user/` と展開後のコマンドは従来の相対関係で成立する。 [ZIP作成・展開手順](../../../../ha-infra/terraform/README.md#1-zipをアップロードして展開する)

## AWS側・外部運用で確認する設定

リポジトリに該当するCodeBuildプロジェクト・CodePipelineアクションの定義は見つからなかった。以下はAWSマネジメントコンソールまたは実際の設定管理元で担当者が確認する項目。確認は読み取り、切替は別途承認がある場合に旧パスを持つ設定のみを変更する。 [現行のAWS反映手順](../../../../ha-infra/terraform/README.md#5-codepipelineでビルド反映する)

| 設定箇所 | 確認内容と切替の条件 |
| --- | --- |
| CodeBuildのプロジェクト設定と起動時の上書き | CI 3ファイル（`java-ci`、`python-ci`、`ha-root-front-ci`）とCD 6ファイル（`ha-api`、`ha-batch`、`ha-dashboard`、`ha-root-api`、`ha-root-front`、`ha-track`）へのプロジェクト対応を棚卸しする。Java CIは `TARGET_MODULE` で対象を切り替えるため、利用プロジェクトを個別に確認する。`source.buildspec`、該当する入力ソースの設定、起動元の `buildspecOverride`、CodePipeline Buildアクションの `BuildspecOverride` が旧パスを持つ場合は `ha-infra/ci/...` または `ha-infra/cd/...` に切り替える。外部に置いたbuildspecやインライン定義は内容に旧参照がある場合のみ対象。 [buildspecの探索基準](https://docs.aws.amazon.com/codebuild/latest/userguide/build-spec-ref.html#build-spec-ref-name-storage) [プロジェクト設定](https://docs.aws.amazon.com/codebuild/latest/APIReference/API_UpdateProject.html) [CodeBuildアクション](https://docs.aws.amazon.com/codepipeline/latest/userguide/action-reference-CodeBuild.html) |
| CodePipelineの入力・出力成果物 | 入力が複数なら `PrimarySource` がモノレポのソース成果物を選ぶことを確認する。`CODEBUILD_SRC_DIR` がその展開ルートであることと、CIのアプリ相対パス、5件の `docker build -f Dockerfile.* .`、ECR のリポジトリ URI、成果物の論理名・格納先を維持する。ECS向け4件のCommandsが利用する入力成果物を特定し、ZIP展開後のルートに `image-uri.txt`、その配下に `ha-infra/cd/deploy-ha-*-dev.sh` と `ha-infra/cd/deploy_ecs.py` があることを確認する。実行コマンドが旧パスを指す場合はその部分を切り替え、`bash` 等の呼び出し方式、`image-uri.txt` を読む作業ディレクトリ、環境変数、実行ロールを[不変タグの配布手順](../../../../ha-infra/terraform/README.md#5-1-コンテナイメージをecrへ登録する)と照合する。 [buildspecのartifacts仕様](https://docs.aws.amazon.com/codebuild/latest/userguide/build-spec-ref.html#build-spec.artifacts) [Commandsアクション](https://docs.aws.amazon.com/codepipeline/latest/userguide/action-reference-Commands.html) |
| バッチ・静的サイト | バッチCDの公開ファイルは `image-uri.txt` のみ。フロントCDは `ha-root/front/.output/public` が `base-directory` で `discard-paths: no`。CodePipelineのS3デプロイは既存の入力成果物、バケット、展開設定、配信先を維持する。いずれもbuildspec指定の切替条件は他CDと同じ。 [フロントCD](../../../../ha-infra/cd/buildspec-ha-root-front-cd-dev.yml) [S3デプロイアクション](https://docs.aws.amazon.com/codepipeline/latest/userguide/action-reference-S3Deploy.html) |
| トリガー・外部スクリプト | CodeBuild WebhookとCodePipelineのトリガーについて、監視するブランチ・イベント、ファイルパスによる絞り込み、進行中・待機中の実行を確認する。パス条件、CloudShell外部スクリプトや手動ジョブが旧パスを保持していれば、新パスに変更する。通知とIAMポリシーの例は階層と内容を保持して移し、実際の通知先・権限は維持する。 [CodePipelineトリガー](https://docs.aws.amazon.com/codepipeline/latest/userguide/pipelines-triggers.html) |

CIの相対パスの比較基準は、Javaが `ha-pom` から `../${TARGET_MODULE}` を参照し、`**/target/surefire-reports/*.xml` と `**/target/failsafe-reports/*.xml` を収集する構成。Pythonは `ha_track/` 配下の依存定義と `manage.py`、フロントは `npm --prefix ha-root/front` を使う。 [CI buildspec](../../../../ha-infra/ci/)

## 切替と復旧

1. 実装承認後、未コミット差分と分離した比較基準を確定する。AWSが監視するブランチに反映する前に、別ブランチまたはローカルの作業ツリーでファイル移動、参照修正、静的検証を完了する。
2. 運用担当は旧コミットID、プロジェクトのbuildspec値、パイプラインの入力成果物・Commands・トリガー設定を保全する。移行コミットとAWS側の参照を同じ切替でそろえられるまで監視対象への反映を保留する。旧コミットに新buildspec、新コミットに旧buildspec、旧成果物に新Commandsの組み合わせはいずれもファイル解決に失敗し得る。AWS側の変更が必要な場合は別途承認のうえ、実行中・待機中の実行が旧構成から切り替わるタイミングと自動起動の扱いを確定する。
3. 切替に失敗した場合は、承認済みの運用手順で旧コミットと旧AWS設定を対で戻す。リバートのpush、実行の再試行、`Release change` もデプロイを開始し得るため、実行が起きない条件を先に確定する。既に ECS タスク定義や配信ファイルを更新した場合の復旧は、既存のデプロイ復旧手順で扱う。

配置変更によるAWSリソースの停止・再作成・追加料金・権限追加は見込まない。参照の不一致はCI/CDの失敗や誤起動につながり、実行されたビルドやCommandsには通常の料金が発生する。配置の切替可否は設定値と成果物の照合で判断する。 [Commandsの実行と料金](https://docs.aws.amazon.com/codepipeline/latest/userguide/action-reference-Commands.html)

## 検証方法と調査時点の結果

| 検証 | 実装時の判定方法 | 調査結果 |
| --- | --- | --- |
| Git・リンク・パス | 移行元と移行先のマニフェスト、内容、ファイルモードを比較する。旧パスを再検索し、計画書の履歴記載を除いた実行経路と現行案内で参照が解消し、各リンクが存在することを確認する。 | 旧パスの直接参照9ファイルと暗黙の参照を特定。既存の設計書リンク切れを確認した。 |
| Terraform | `terraform fmt -check -recursive ha-infra/terraform`。実運用と同じProviderバージョンを確認し、同じ依存ロックまたは同一バージョンに固定したProviderの供給元を使って、隔離コピーの各devルートで `terraform init -backend=false -input=false` と `terraform validate -no-color` を実施する。既存の依存ロックを使用できる場合は `-lockfile=readonly`。`validate` は構成の検証で、実環境やdriftの確認は別工程。 [Terraform validate](https://developer.hashicorp.com/terraform/cli/commands/validate) [Terraform init](https://developer.hashicorp.com/terraform/cli/commands/init) | Terraform 1.16.2で旧ツリーの `fmt` は成功。両devルートの `validate` はモジュール未初期化で未成立。S3バックエンドを無効にした隔離コピーではアプリ側のモジュールを解決したが、Provider Registryへのプロキシ接続拒否で初期化できなかった。TFLintの設定・実行ファイルは確認できなかった。 |
| Shell・PowerShell | `git check-attr`・`git ls-files --eol` でLF、`git ls-files -s` でモードを検証する。シェルは `bash -n`、PowerShellは既存のモックテストで検証する。 | 4件のスクリプトへの参照、LF、モードを確認。Git Bashはサンドボックス内で起動できず構文検証は未実施。移行先を模した隔離ディレクトリでPowerShellのモックテストが成功した。 |
| Git無視・Docker | `git check-ignore -v --no-index` で `.env.*`、ログ、実tfvars、State、依存ロック、生成ファイルの除外と `.env.example`・`terraform.tfvars.example` の追跡可否を検証する。Dockerではルートの除外規則と、両領域を除いたコンテキストを確認する。 | ルートのGit除外パターンと実パスの不一致、現行Docker除外規則とComposeの7サービスを確認した。 |
| CI/CD | 9 buildspecのYAML構文、ソースルートでのパス解決、CIの実行・レポート位置を照合する。ダミーの `image-uri.txt` とスクリプトで成果物の展開ツリーを比較し、AWSのビルド・デプロイを起動せずにCommandsの入力を確認する。 | 9 buildspec、5 Dockerfile、4スクリプトの存在とパスを静的に確認。YAML構文・実成果物・AWS実設定の検証は未実施。 |

## 参照したMCPと代替確認

- `aws_documentation` でCodeBuildのパス解決・artifacts・プロジェクト設定、CodePipelineのCodeBuild／Commands／S3アクションとトリガーの仕様を確認した。実アカウントの値は運用担当の確認待ち。参照先は上の各設定項目に記載した。
- `docker` の `docker_compose` の読み取り専用 `config` で現行 `ha-build/docker/docker-compose.yml` の7サービスを確認した。Dockerの除外は公式資料とルート設定で照合した。 [Dockerのコンテキスト](https://docs.docker.com/build/concepts/context/)
- `terraform` は **Unavailable**。設定済みサーバーへの `resources/list` が初期化中の接続切断で失敗し、Registry仕様の取得ツールを呼び出せなかった。Terraform CLI、リポジトリ上の宣言、HashiCorp公式資料でローカルモジュール、S3バックエンド、検証手順を確認した。AWS Providerの制約 `~> 6.69.1` と公式の6.69.1版資料を確認した。運用中のパッチバージョンは確認待ちで、実装時の隔離検証結果は [tasks.md](tasks.md#実装時の検証結果) に記録した。 [Terraform公式資料](https://developer.hashicorp.com/terraform/language/modules/configuration) [AWS Provider 6.69.1の公式資料](https://raw.githubusercontent.com/hashicorp/terraform-provider-aws/v6.69.1/website/docs/index.html.markdown)
