# 管理 API

- [対象機能](README.md#実装とテストの入口) を選び、[管理 API の契約](../ha-docs/content/03_design/05_rootapi/openapi.yaml) に対応する Controller とテストを確認する。管理者の登録・権限変更では [RootUserTransactionTest](src/test/java/jp/co/ha/root/contents/user/RootUserTransactionTest.java) で失敗時の状態も確認する。
- 管理画面の実装は [front の指示](front/AGENTS.md) を参照する。
