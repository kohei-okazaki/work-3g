# ha-infra

work-3gのAWSインフラとCI/CDの設定を管理する。

| 配置 | 内容 |
| --- | --- |
| [terraform](terraform/) | アプリケーション基盤と分析基盤のTerraform定義。[AWS反映手順](terraform/README.md)と[構成・設定の補足](terraform/REFERENCE.md)を参照する。 |
| [ci](ci/) | Java、Python、管理者フロントエンドのCodeBuild用ビルド仕様。 |
| [cd](cd/) | 開発環境向けビルド仕様とデプロイスクリプト。 |

CodeBuildとCodePipelineで設定する参照先は、[移行計画のAWS側確認項目](../ha-docs/content/04_plans/ha-infra-migration/plan.md#aws側外部運用で確認する設定)を参照する。

## 管理サイトの CI/CD

[Java CI](ci/buildspec-java-ci.yml) の管理 API 用ジョブは `TARGET_MODULE=ha-root-api` を指定する。[画面 CI](ci/buildspec-ha-root-front-ci.yml) は `ha-root-front/reports` と `ha-root-front/coverage` を収集する。[画面 CD](cd/buildspec-ha-root-front-cd-dev.yml) では CodeBuild に `API_BASE_URL` を設定し、`ha-root-front/.output/public` の内容を S3 配布アクションに渡す。外部の起動条件と上書き設定は [移行手順](../ha-docs/content/04_plans/1270/plan.md) を参照する。

## Python CIのカバレッジレポート

CodeBuildプロジェクト `ha-track-pr-ci` は [buildspec-python-ci.yml](ci/buildspec-python-ci.yml) を参照する。
レポート権限はIAMコンソールで管理し、サービスロール
`codebuild-ha-track-pr-ci-service-role` にインラインポリシー
`ha-track-coverage-reports-policy` を設定する。権限の対象は
`ha-track-pr-ci-ha-track-coverage` レポートグループとする。 [CodeBuildのレポート権限](https://docs.aws.amazon.com/codebuild/latest/userguide/test-permissions.html)

成功したPRビルドの「Reports」で、行・分岐カバレッジを確認できる。
同じビルドで計算API（`ha-calc-api`）のRuff、単体テスト、カバレッジ下限も確認する。計算APIのカバレッジはビルドログに表示する。

ローカル開発・ビルド手順は [ha-tools/docker](../ha-tools/docker/README.md)、計算APIの構成と配布手順は [ha-calc-api](../ha-calc-api/README.md) を参照する。ローカル検証資料は [Step Functions](../ha-docs/content/aws/local/step-functions/) と [Athena](../ha-docs/content/aws/local/athena/) にある。
