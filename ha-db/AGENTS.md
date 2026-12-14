# DB 定義と MyBatis

- [Flyway DDL](src/main/resources/db/migration/) を正とし、[DB 規約](../.agents/guidelines/database.md) の配置基準に従って既存の Entity、Key、Example、Mapper、Mapper XML を直接保守する。全 Java ファイルに [Java 規約](../.agents/guidelines/java.md) を適用する。
- SQL 変更時は列対応、採番、論理削除、ロック、並び順とバインド値を確認し、[品質検証](../.agents/skills/code-change-verification/SKILL.md) と [専用 MySQL のテスト](coverage.md) を行う。
