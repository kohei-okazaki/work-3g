---
name: spring-boot-development
description: Java・Spring BootのAPI、画面、バッチ、業務ロジック、テストの実装・修正・レビューに使用する。
---

# Spring Boot開発

適用される `AGENTS.md` に従う。調査・レビューのみの依頼ではコードを変更しない。

## 作業手順

1. 対象Mavenモジュールと変更範囲を特定する。対象の `pom.xml`、親POM、関連する既存実装・テストから実際の依存関係とバージョンを確認する。
2. Spring固有の仕様は `springdocs` または `context7` で確認する。他ライブラリのAPI、AWS、Dockerが実質的に関係する場合は `AGENTS.md` のMCP利用ルールに従う。同じ確認を繰り返さない。
3. 既存のController、Service、Mapper/Repository、DTO等の責務・命名・例外処理を踏襲する。共通モジュールを変更する場合は呼び出し元への影響を確認する。不要な依存追加・バージョン更新・リファクタリングを避ける。
4. APIの変更では入力検証、認証・認可、HTTPステータス、レスポンス互換性を確認する。DB変更ではトランザクション、MyBatisのSQL・マッピング、Flywayの既存マイグレーションへの影響を確認する。適用済みのマイグレーションは原則変更しない。
5. 正常系と関連する異常系・境界値のテストを追加または更新する。[code-change-verification](../code-change-verification/SKILL.md) に従って検証する。
6. 差分を確認し、依頼外の変更や秘密情報の混入がないことを確認する。

## 完了報告

変更内容・ファイル、API/DB/他モジュールへの影響、MCPの確認内容、実行したテストと結果、未検証事項を簡潔に日本語で報告する。
