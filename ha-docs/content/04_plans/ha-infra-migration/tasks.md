# AWS関連資産の ha-infra 移行タスク

実装の進捗と検証結果を以下に記録する。実施手順と確認項目の詳細は [plan.md](plan.md)、受入条件は [spec.md](spec.md) を参照する。

## 計画作成

- [x] P-01 リポジトリのファイル一覧、旧パスと暗黙の参照、既存差分・未追跡・無視対象を調査した。対象は `ha-build/aws/`、ルート設定、関連文書・Skill・MCP設定。AC-01〜AC-04の確認箇所を記録した。
- [x] P-02 AWSとDockerのMCP結果、Terraform MCPの起動失敗と代替確認、旧ツリーの検証結果を記録した。AC-02〜AC-05のうち実環境と移行後の判定は実施待ち。

## リポジトリ移行と検証

- [x] T-01 比較基準を `1621ec974` と着手時の作業ツリーに確定した。既存の未追跡AWS資産14件は未追跡のまま保全し、無視対象4件もGit対象外のまま移動する方針とした。実装はローカルの作業ツリーまでとした（AC-01、AC-05）。
- [x] T-02 `git mv` で追跡済み60ファイルを移動した。相対ファイル一覧・内容・モードを照合し、Terraformの既存差分と未追跡資産を保全した（AC-01、AC-02）。
- [x] T-03 ECS向けCD buildspec 4件の `artifacts.files`、`.dockerignore`、`.gitattributes`、`.gitignore` を更新した。パス解決、除外・例外規則、LF指定を確認した（AC-03、AC-04）。
- [x] T-04 `ha-infra/README.md` を作成し、既存README、要件・設計、Wikiのプロジェクト一覧、仕様駆動Skill、IaCのZIP取得元を更新した。バッチ設計書の既存リンク切れを修正した（AC-01）。
- [ ] T-05 運用中のProviderバージョンを照合する（AC-02）。
  - [x] IaC全体の整形、隔離した両devルートの初期化・検証、PowerShell構文・既存モックテスト、backendとZIP内階層の照合を完了した。検証には制約を満たすAWS Provider `6.69.1` を使用した。
- [x] T-06 旧パス、文書リンク、YAML、Shell構文、成果物パス、Dockerコンテキストの宣言、Gitの無視・属性設定、対象外ディレクトリの差分をローカルで確認した（AC-01、AC-03、AC-04）。
- [x] T-07 T-05のローカル検証とT-06の結果を記録した。Git差分を確認し、無視対象の実tfvars・ZIP・検証時のロックやキャッシュはインデックスに含まれないことを確認した（AC-01〜AC-04）。

## 実装時の検証結果

| 受入条件 | 結果 |
| --- | --- |
| AC-01 配置・参照 | 達成。インデックス上の `R100` 60件と、未追跡14件の内容の一致を確認。リポジトリ内の旧パスは移行記録に限られ、関連する相対リンク95件とVueの構文を確認した。 |
| AC-02 Terraform | 達成。移行前後のTerraform定義、2件の `backend.hcl`、State・ロックキーを比較し、変更がないことを確認。Terraform `1.16.2` と AWS Provider `6.69.1` で、移行先IaC全体の `fmt -check -recursive` および各devルートの既存Skillスクリプトが成功した。実backendを使わず `init -backend=false` で初期化し、両 `validate` が成功した。PowerShell 2本の構文、分析入力のモックテスト、2つのZIP内階層を確認した。TFLintの設定・実行ファイルは確認されなかった。 |
| AC-03 CI/CD | リポジトリ内の検証は成功。CI 3件・CD 6件をDocker ComposeのYAMLパーサーで読み、4件の成果物パス以外は移行前と一致した。CI・Dockerfileの相対パスと6件のダミー成果物ZIPを照合した。実際のCodeBuild・CodePipelineの参照設定はT-08で確認する。 |
| AC-04 Git・Docker | リポジトリ内の検証は成功。Shell 4本とCD内のBashブロック16件が `bash -n` に合格。LF、Gitの除外とテンプレートの例外、Dockerルートの除外、対象外の既存差分を確認した。ローカルのDocker Desktopエンジンの接続先パイプが存在せず、コンテキストの確認は静的検証までとした。 |
| AC-05 AWS運用 | T-08〜T-10の実設定棚卸し・切替待ち。リポジトリ内の差分・成果物は実行トリガーを起動せず検証した。 |

`git diff --check` は既存のCRLFを許容する `core.whitespace=cr-at-eol` で成功した。60件の移動はインデックスにあり、参照修正、新規文書と既存の未コミット変更は作業ツリーにある。ローカルAWS資産について典型的なAWSアクセスキー、秘密鍵、GitHub・Slackトークンの形式を検査し、該当はなかった。実tfvarsやZIP内のデータは検査対象外とした。

## ディレクトリ再配置の検証結果

- 追跡済み60件、未追跡12件、Git除外対象4件を移動した。移動ファイルのうち内容を更新したのはCDのbuildspec 4件とTerraformのREADMEで、いずれもパスのみ。移動前のGitインデックスを維持した。
- Terraform 1.16.2で全体の `fmt -check -recursive` が成功した。隔離先で `init -backend=false` とAWS Provider 6.69.1を使用し、両devルートの `validate` が成功した。Terraform定義、backend設定、モジュール参照、分析入力のPowerShellテストを照合した。
- CI/CDのbuildspec 9件のYAMLを読み取り、CD成果物の4件のスクリプト参照を新パスで解決した。各スクリプトのBash構文とLF、Git除外設定を確認した。旧パスは前回の移行記録に残っている。
- 要件トレーサビリティの `https.tf` と `root_front_https.tf` のリンク先は移動前から存在していない。AWS上のCodeBuild、CodePipelineの実設定とTerraform Stateは未確認。

## AWS側・外部運用の切替準備

- [ ] T-08 AWS運用担当が読み取りで設定を棚卸しする（P-02の後に着手可、AC-05）。対象はCodeBuildプロジェクトのbuildspecと上書き、CodePipelineの入力・出力、Commands、トリガー、外部ジョブ。実設定と旧パスの有無を記録する。
- [ ] T-09 T-07とT-08の結果を照合し、旧コミットと旧設定の控え、未処理の実行、切替順序、復旧条件を確定する（AC-03、AC-05）。旧パスを指定している設定の対応先と、担当者・実施待ちの項目を記録する。
- [ ] T-10 別途承認された切替で、参照先のコミットとAWS・外部ジョブ側のパス設定をそろえる（T-09の後、AC-03、AC-05）。設定の照合をもって切替を確認する。AWSの実行・デプロイ検証が必要になった場合は別の運用手順で扱う。

T-08では、コンソールで各CodeBuildプロジェクトのビルド仕様と起動元の上書き、CodePipelineの入力成果物・Commandsとファイルパストリガーを確認する。旧パスが設定されている項目は、対応する `ha-infra/ci/...` または `ha-infra/cd/...` を切替値として記録する。ECS向けCommandsは `image-uri.txt` のある入力成果物の展開ルートから、新パスのスクリプトを解決することを確認する。 [AWS側設定の対応表](plan.md#aws側外部運用で確認する設定)

運用で選択されたProvider版は、運用環境の既存 `.terraform.lock.hcl` で確認する。`6.69.1` と異なる場合は、両devルートの `.tf` と子モジュールを隔離先にコピーし、対応する運用環境の依存ロックを配置する。各devルートを `terraform init -backend=false -input=false -lockfile=readonly` で初期化し、`.agents/skills/terraform-development/scripts/validate.sh` を各ルートに対して実行する。

Dockerエンジンを使って除外を再確認する場合は、ローカルのDocker Desktopが利用できる環境で一時ディレクトリにルートの `.dockerignore` をコピーし、`ha-build/` と `ha-infra/` の配下およびコンテキストの直下にダミーファイルを置く。`FROM scratch` と `COPY . /` だけのDockerfileを用意し、その一時ディレクトリで `docker buildx build --network=none --output type=local,dest=../context-check-output .` を実行して、3つのダミーのうち直下のファイルだけが出力されることを確認する。

実装時は `aws_documentation` でCodeBuild `ProjectSource.buildspec` のパス解決を参照し、`docker` の `docker_compose` でローカル `ha-api` のCompose設定を解決した。`terraform` MCPは `resources/list` が初期化時の接続切断で失敗したため **Unavailable**。計画時に参照したHashiCorp公式資料と、Terraform CLI・公式RegistryのProviderを使った上記の隔離検証で代替した。 [CodeBuild ProjectSource](https://docs.aws.amazon.com/codebuild/latest/APIReference/API_ProjectSource.html) [Terraform validate](https://developer.hashicorp.com/terraform/cli/commands/validate)
