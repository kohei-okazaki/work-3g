---
name: spring-boot-development
description: Java・Spring BootのAPI、画面、バッチ、業務ロジック、テストの実装・修正・レビューに使用する。
---

# Spring Boot開発

適用される `AGENTS.md` に従う。調査・レビューのみの依頼ではコードを変更しない。

## 作業手順

1. 対象 Maven モジュールを特定し、[探索方針](../../guidelines/spring.md#ソースコード探索方針)に沿って機能の入口から業務処理と対応するテストをたどる。
2. [MCP 利用条件](../../guidelines/mcp.md) の Java・Spring 向け確認項目に沿って依存関係とバージョンを調べ、対象技術の仕様を確認する。
3. [Java 規約](../../guidelines/java.md) に沿い、Spring・DI・Service には [Spring 規約](../../guidelines/spring.md) も適用する。共通モジュール変更時は呼び出し元への影響を確認し、不要なリファクタリングを避ける。
4. APIの変更では入力検証、認証・認可、HTTPステータス、レスポンス互換性を確認する。MyBatis・Flyway の変更は [ha-db の手順](../../../ha-db/AGENTS.md) に従い、呼び出し元のトランザクションへの影響も確認する。
5. 正常系と関連する異常系・境界値のテストを追加または更新する。[code-change-verification](../code-change-verification/SKILL.md) に従って検証する。
6. 差分を確認し、依頼外の変更や秘密情報の混入がないことを確認する。

- Dashboard のテンプレート、入力項目、画面遷移を変更したら[画面キャプチャの手順](../../../ha-docs/README.md#画面キャプチャの自動取得)で影響する表示を確認する。テスト専用のデータ・認証経路を使い、運用中のデータを操作しない。

## 完了報告

変更内容・ファイル、API/DB/他モジュールへの影響、MCPの確認内容、実行したテストと結果、未検証事項を簡潔に日本語で報告する。
