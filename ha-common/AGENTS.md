# Java 共通処理

- [共通処理の入口](README.md#実装とテストの入口) から対象のユーティリティ、形式、設定に絞って探索する。共有 Bean の変更では [CommonConfig](src/main/java/jp/co/ha/common/config/CommonConfig.java) と各アプリの起動テストを確認する。
- 機能固有の条件が増える場合は [業務側の利用箇所](../ha-business/README.md#実装とテストの入口) を確認する。
