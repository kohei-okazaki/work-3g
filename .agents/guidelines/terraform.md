# Terraform

- [両基盤](../../ha-infra/terraform/README.md#反映前のチェック) の `environments/dev/versions.tf` と `modules/variables.tf` で CLI と Provider の制約を照合する。通常の検証は `terraform.sh` の隔離コピーで再初期化し、ローカルの backend・ロック・state を持ち込まない。
- 既存の設計や命名規則に従い、既存の変数、モジュール、locals を再利用する。
- 作業対象外のリファクタリングは行わない。
- 許可なく `terraform apply`、`terraform destroy`、State の変更を行わない。許可があっても実行環境の禁止設定を守る。
- 機密情報を出力しない。
