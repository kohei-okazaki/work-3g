# Issue #1284 作業項目

- [x] AC-01・AC-04 Issue本文、Java各モジュールの利用箇所、Spring Framework 7.1.0のトランザクション仕様を調査する。
- [x] AC-01〜AC-04 利用者・管理者の4処理を移行し、旧Beanを削除した。
- [x] AC-01〜AC-03 単体・H2結合テストで正常処理、開始・コミット失敗、チェック例外、外側トランザクションへの参加を確認した。
- [x] AC-04・AC-05 Spring Batchのジョブ履歴・Stepを含むJavaテスト576件が成功し、Checkstyle・SpotBugsに新規指摘がないことを確認した。関連設計書と管理者APIのOpenAPI説明を更新した。

管理者APIのH2テストでは、ログイン情報の登録にある `@@IDENTITY` をJDBCの生成キー取得で代替した。Dockerデーモンが停止していたため、オプションのMySQL 9.7.4結合テストは未実行。
