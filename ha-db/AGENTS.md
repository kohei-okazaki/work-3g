# DB 定義と MyBatis

- [実装例と設定](README.md#mybatis) から対象の型・Mapper・XML をたどり、[DB 規約](../.agents/guidelines/database.md) に従う。Java 全般は [Java 規約](../.agents/guidelines/java.md)、呼び出し順序と DI は [Spring 規約](../.agents/guidelines/spring.md) を参照する。
- Mapper の配置と上位モジュールへの依存は [DbArchitectureTest](src/test/java/jp/co/ha/db/DbArchitectureTest.java) で確認する。
- 変更後は [品質検証](../.agents/skills/code-change-verification/SKILL.md) で利用側を含む範囲を決め、[Mapper の契約と専用 MySQL の検証手順](coverage.md) を参照する。
