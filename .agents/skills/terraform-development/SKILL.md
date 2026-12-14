---
name: terraform-development
description: Terraformを使用したAWSリソースの実装、修正、レビュー、バージョンアップ、障害調査時に使用する。
---

# Terraform開発

## 事前調査

- 修正対象のTerraformモジュールを特定する。
- 作業に関連するファイルのみを調査する。
- Terraform本体とProviderのバージョンを確認する。
- 既存のリソース間の依存関係を確認する。

## 実装と検証

- [MCP 利用条件](../../guidelines/mcp.md) に従って Terraform と AWS の仕様を確認する。
- [Terraform 規約](../../guidelines/terraform.md) と [AWS 規約](../../guidelines/aws.md) に従い、リソースの再作成や削除の可能性を確認する。
- [code-change-verification](../code-change-verification/SKILL.md) に従って検証する。

## 完了報告

以下の内容を日本語で報告する。

- 修正内容
- 修正ファイル
- 検証結果
- AWSリソースへの影響
- 残作業
