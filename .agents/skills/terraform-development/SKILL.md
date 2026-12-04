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

## MCPサーバーの利用

- Terraformのリソース仕様はTerraform MCPで確認する。
- AWSサービスの仕様はAWS Documentation MCPで確認する。
- 使用中のProviderバージョンに対応する仕様を参照する。
- 同じ情報を複数のMCPで重複して調査しない。

## 実装ルール

- 既存の設計や命名規則に従う。
- 既存の変数、モジュール、localsを再利用する。
- 作業対象外のリファクタリングは行わない。
- リソースの再作成や削除の可能性を確認する。

## 検証

- terraform fmt -check を実行する。
- terraform validate を実行する。
- TFLintが設定済みの場合は実行する。
- 実行できなかった検証は明示する。

## 禁止事項

- 許可なくterraform applyを実行しない。
- 許可なくterraform destroyを実行しない。
- 許可なくStateを変更しない。
- 機密情報を出力しない。

## 完了報告

以下の内容を日本語で報告する。

- 修正内容
- 修正ファイル
- 検証結果
- AWSリソースへの影響
- 残作業
