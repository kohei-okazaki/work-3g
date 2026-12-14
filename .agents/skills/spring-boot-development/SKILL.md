---
name: spring-boot-development
description: Java・Spring BootのAPI、画面、バッチ、業務ロジック、テストの実装・修正・レビューに使用する。
---

# Spring Boot開発

適用される `AGENTS.md` に従う。調査・レビューのみの依頼ではコードを変更しない。

## 作業手順

1. 対象 Maven モジュールと変更範囲を特定し、関連する既存実装・テストを確認する。
2. [MCP 利用条件](../../guidelines/mcp.md) の Java・Spring 向け確認項目に沿って依存関係とバージョンを調べ、対象技術の仕様を確認する。
3. [Java 規約](../../guidelines/java.md) に沿い、Spring・DI・Service には [Spring 規約](../../guidelines/spring.md) も適用する。共通モジュール変更時は呼び出し元への影響を確認し、不要なリファクタリングを避ける。
4. APIの変更では入力検証、認証・認可、HTTPステータス、レスポンス互換性を確認する。DB変更時は [DB 規約](../../guidelines/database.md) に従い、トランザクション、MyBatisのSQL・マッピング、Flywayの既存マイグレーションへの影響を確認する。
5. 正常系と関連する異常系・境界値のテストを追加または更新する。[code-change-verification](../code-change-verification/SKILL.md) に従って検証する。
6. 差分を確認し、依頼外の変更や秘密情報の混入がないことを確認する。

## 完了報告

変更内容・ファイル、API/DB/他モジュールへの影響、MCPの確認内容、実行したテストと結果、未検証事項を簡潔に日本語で報告する。
