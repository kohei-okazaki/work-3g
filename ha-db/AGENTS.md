# DB 定義と MyBatis

- [Flyway DDL](src/main/resources/db/migration/) と対象テーブルの実装を起点に、型・Mapper・SQL は [DB 規約](../.agents/guidelines/database.md)、呼び出し元は [Spring 規約](../.agents/guidelines/spring.md)、全 Java ファイルは [Java 規約](../.agents/guidelines/java.md) に従う。
- SQL 変更時は列対応、採番、論理削除、ロック、並び順とバインド値を確認し、[品質検証](../.agents/skills/code-change-verification/SKILL.md) と [専用 MySQL のテスト](coverage.md) を行う。
