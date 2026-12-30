# AWS・インフラストラクチャ

- ランタイムを変更するときは [CodeBuild の外部設定](../../ha-infra/README.md) と buildspec を照合する。[計算 API](../../ha-calc-api/README.md#ランタイムとテスト) はテンプレートの FunctionRuntime、既存スタック向けのデプロイ引数、ローカル検証の Python 系列を揃える。
- AWSリソースの構築・変更は原則としてTerraformを使用すること。
- Terraform管理対象のAWSリソースをAWS CLI等で直接変更しないこと。
