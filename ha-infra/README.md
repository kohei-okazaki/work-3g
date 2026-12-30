# ha-infra

work-3gのAWSインフラとCI/CDの設定を管理する。

## ツール更新時の確認

[採用版](../ARCHITECTURE.md#技術スタック)と[開発環境の移行手順](../ha-docs/content/04_plans/1439/migration.md)を参照する。CodeBuild の管理イメージと権限は外部設定。Java CI は Wrapper が取得した Maven を PATH に設定し、Dashboard の E2E でも同じ版を使う。画面・Docs のビルドでは Node.js 選択後に npm を指定版へ切り替える。Python は以下のとおり実行系を分ける。Dashboard・管理 API の Java CI は [開発・試験用 MySQL](../Dockerfile.mysql) をビルドする Docker 環境と外部取得先への接続が必要。

## dev の HTTPS 移行

**配布保留**。[#1388 の指摘と再検査条件](../ha-docs/content/04_plans/1293/security.md)を確認する。ローカルの HTTP ポートは維持する。AWS への反映と切替は利用者が行う。

1. [新旧構成と通信表](../ha-docs/content/04_plans/1293/plan.md)・[追加料金](../ha-docs/content/04_plans/1293/cost.md)で対象、停止範囲と保持費を確認する。
2. [実行順](terraform/README.md#https-移行の実行順)で新規構築か既存移行を選ぶ。[CloudShell のコマンド](terraform/QUICKSTART.md)と[管理外のジョブ・IAM](cd/README.md)を照合する。
3. [実機確認票](../ha-docs/content/04_plans/1293/aws-checks.md)で公開可否を判定し、利用後は [Alias と ALB を段階的に停止](terraform/README.md#停止と再開)する。

| 配置 | 内容 |
| --- | --- |
| [terraform](terraform/) | アプリケーション基盤と分析基盤のTerraform定義。[AWS反映手順](terraform/README.md)と[構成・設定の補足](terraform/REFERENCE.md)を参照する。 |
| [ci](ci/) | Java、Python、管理者フロントエンドのCodeBuild用ビルド仕様。 |
| [cd](cd/) | 開発環境向けビルド仕様とデプロイスクリプト。 |

CodeBuildとCodePipelineで設定する参照先は、[移行計画のAWS側確認項目](../ha-docs/content/04_plans/ha-infra-migration/plan.md#aws側外部運用で確認する設定)を参照する。

## 脆弱性検査の導入

[判定基準・例外手順](../ha-docs/verification.md#脆弱性検査)に従う。以下のプロジェクト設定・通知設定はリポジトリ外で確認する。

1. 管理 UI の CodeBuild は `ha-root-front` と `ha-docs`、Python CI は `ha_track`、`ha-calc-api`、`ha-tools/db`、`ha-tools/ha-api-test` の変更を起動対象にする。共通検証と各 buildspec も対象に含め、対象コミットの CI 成功をマージ・配布の条件にする。Python CI と週次・手動検査では Track を 3.14.11、計算 API と補助ツールを 3.15.3 で監査する。CI は Amazon Linux 2023 x86_64 standard:6.0 の pyenv に両版の定義が必要。未導入ならソース取得とビルドが発生する。
2. 既存のテストレポートに加え、両 CI の `<プロジェクト名>-security` に [JUnit レポートの権限](https://docs.aws.amazon.com/codebuild/latest/userguide/test-permissions.html)を設定する。JSON 保存用の非公開成果物出力を設定し、失敗時にもレポートと成果物を確認する。管理 UI の静的配布物には混ぜない。
3. ECR 配布 5 ジョブは Amazon Linux 2023 x86_64 standard:6.0、Python 3.15、AWS CLI v2、curl、sha256sum、tar、Docker を用意する。GitHub Releases と Trivy DB への通信を許可する。CodeBuild と週次・手動検査は `docker build --pull` で指定タグのベースイメージを毎回確認する。ビルド直後のローカルイメージを検査し、失敗時は post_build の成功状態チェックで push を止める。判定は `target/security/image.json` に残す。配布先での確認には失敗時のログも使用する。
4. [GitHub Actions](../.github/workflows/security.yml) は IaC・検証処理・Dockerfile.mysql・Compose の対象 PR で IaC と開発・試験用 MySQL を検査する。毎週月曜 06:17 JST の既定ブランチと手動実行では、全 npm・Python・IaC、Dockerfile 6 件の最終イメージ、Batch・Dashboard の開発用ステージ、Dockerfile.mysql からビルドしたイメージを検査する。結果を 30 日間保存する。イメージの公開や AWS への認証は行わない。
5. 担当者は GitHub の Actions 失敗通知と Dependabot のセキュリティ通知を購読し、警告は実行画面の注釈と成果物で確認する。CodeBuild の失敗・タイムアウトはプロジェクトの通知ルールから運用担当の SNS 宛てに配信し、導入時にテスト失敗で到達を確認する。機密や生の検査ログは通知に添付しない。
6. [Dependabot](../.github/dependabot.yml) の週次更新 PR と Alerts・Security Updates は別設定。リポジトリ設定の Code security で有効化状況を確認する。修正 PR の自動作成を推奨し、通常の CI とレビューを適用する。自動マージは設定しない。

## 管理サイトの CI/CD

[画面 CI](ci/buildspec-ha-root-front-ci.yml) は [HA Docs のテストと静的生成](../ha-docs/README.md#build-setup)も実行する。掲載記事の画像参照や生成物の過不足を検査し、HA Docs の生成物は管理画面の配布対象に含めない。

[Java CI](ci/buildspec-java-ci.yml) の管理 API 用ジョブは `TARGET_MODULE=ha-root-api` を指定する。[画面 CI](ci/buildspec-ha-root-front-ci.yml) は `ha-root-front/reports` と `ha-root-front/coverage` を収集する。[画面 CD](cd/buildspec-ha-root-front-cd-dev.yml) は `ha-root-front/.output/public` の中身を [配布用 CodeBuild](cd/buildspec-ha-root-front-deploy-dev.yml) へ渡す。S3 書込後に CloudFront の無効化完了を待つ。[画面・ECS の設定と復旧手順](cd/README.md)で、外部の起動条件、環境変数、IAM と配布判定を確認する。

## Python CIのカバレッジレポート

CodeBuildプロジェクト `ha-track-pr-ci` は [buildspec-python-ci.yml](ci/buildspec-python-ci.yml) を参照する。
レポート権限はIAMコンソールで管理し、サービスロール
`codebuild-ha-track-pr-ci-service-role` にインラインポリシー
`ha-track-coverage-reports-policy` を設定する。権限の対象は
`ha-track-pr-ci-ha-track-coverage` レポートグループとする。 [CodeBuildのレポート権限](https://docs.aws.amazon.com/codebuild/latest/userguide/test-permissions.html)

成功したPRビルドの「Reports」で、行・分岐カバレッジを確認できる。
同じビルドで計算API（`ha-calc-api`）のRuff、単体テスト、カバレッジ下限も確認する。計算APIのカバレッジはビルドログに表示する。

ローカル開発・ビルド手順は [ha-tools/docker](../ha-tools/docker/README.md)、計算APIの構成と配布手順は [ha-calc-api](../ha-calc-api/README.md) を参照する。ローカル検証資料は [Step Functions](../ha-docs/content/aws/local/step-functions/) と [Athena](../ha-docs/content/aws/local/athena/) にある。
