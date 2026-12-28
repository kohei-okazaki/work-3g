# 共通業務処理

- [対象機能と DB 操作](README.md#実装とテストの入口) から利用側の機能へたどる。Bean の登録範囲は [BusinessConfig](src/main/java/jp/co/ha/business/config/BusinessConfig.java) で確認する。回復処理の登録元は Dashboard にある。
- 利用者の書き込みは [DashboardUserTransactionTest](src/test/java/jp/co/ha/business/component/DashboardUserTransactionTest.java)、管理者の書き込みは [RootUserTransactionTest](../ha-root-api/src/test/java/jp/co/ha/root/contents/user/RootUserTransactionTest.java) で複数テーブルのロールバックを確認する。
