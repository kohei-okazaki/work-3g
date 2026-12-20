# 管理 API

- [対象機能](README.md#実装とテストの入口) を選び、[管理 API の契約](../ha-docs/content/03_design/05_rootapi/openapi.yaml) に対応する Controller とテストを確認する。管理者の登録・権限変更では [RootUserTransactionTest](src/test/java/jp/co/ha/root/contents/user/RootUserTransactionTest.java) で失敗時の状態も確認する。
- [Java](../.agents/guidelines/java.md) と [Spring](../.agents/guidelines/spring.md) に従い、対象の JUnit と [品質検証](../ha-docs/verification.md) を実行する。
