# ha-infra

work-3gのAWSインフラとCI/CDの設定を管理する。

| 配置 | 内容 |
| --- | --- |
| [aws/IaC](aws/IaC/) | アプリケーション基盤と分析基盤のTerraform定義。[AWS反映手順](aws/IaC/README.md)と[構成・設定の補足](aws/IaC/REFERENCE.md)を参照する。 |
| [aws/ci](aws/ci/) | Java、Python、管理者フロントエンドのCodeBuild用ビルド仕様。 |
| [aws/cd](aws/cd/) | 開発環境向けビルド仕様とデプロイスクリプト。 |

CodeBuildとCodePipelineで設定する参照先は、[移行計画のAWS側確認項目](../ha-docs/content/04_plans/ha-infra-migration/plan.md#aws側外部運用で確認する設定)を参照する。

ローカル開発・ビルド手順は [ha-build](../ha-build/README.md)、計算APIの構成と配布手順は [ha-calc-api](../ha-calc-api/README.md) を参照する。ローカル検証資料は [Step Functions](../ha-docs/content/aws/local/step-functions/) と [Athena](../ha-docs/content/aws/local/athena/) にある。
