---
name: python-development
description: Python・Django・Django REST Framework・Python製LambdaのAPI、業務処理、テストの実装・修正・レビューに使用する。
---

# Python開発

適用される `AGENTS.md` に従う。調査・レビューのみの依頼ではコードを変更しない。

## 作業手順

1. 対象が Track（`ha_track/`）、計算 API（`ha-calc-api/`）、その他の Python モジュールのどれかを特定する。
2. [MCP 利用条件](../../guidelines/mcp.md) の Python 向け確認項目に沿って実行環境と依存バージョンを調べ、必要なライブラリと関連サービスの仕様を確認する。
3. [Python 規約](../../guidelines/python.md) に沿って実装し、依頼外の大規模な整理を避ける。
4. DRFではserializerの入力検証、認証・認可、HTTPステータス、レスポンス互換性を確認する。日時・タイムゾーン・欠損値に注意する。Lambdaではイベント形式、タイムアウト、リトライ、冪等性、外部サービスの例外処理を必要に応じて確認する。DynamoDBではキー設計、条件付き更新、ページネーション、アクセス権限を必要に応じて確認する。
5. 正常系と関連する異常系・境界値のテストを追加または更新する。AWS連携テストはモック・既存のテスト環境を優先し、許可なく実AWSへの書き込みを行わない。
6. [code-change-verification](../code-change-verification/SKILL.md) に従って検証する。差分を確認し、依頼外の変更や個人情報・認証情報の混入がないことを確認する。

## 完了報告

変更内容・ファイル、APIやデータへの影響、MCPの確認内容、静的解析・テスト結果、未検証事項を簡潔に日本語で報告する。
