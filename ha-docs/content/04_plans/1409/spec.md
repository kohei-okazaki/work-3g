# 1409 単一実装の Service 統合

[Issue 1409](https://github.com/kohei-okazaki/work-3g/issues/1409) の対象は Java 7 モジュールと参照資料。アプリ固有の入出力、機能用 Service の判断、共通 CRUD、Mapper の責務を維持する。API、画面、SQL、依存ライブラリの変更は含めない。

- AC-01　[分類表](plan.md)の単一実装を既存の公開名に統合し、契約の Javadoc、公開型、例外、処理、トランザクションを維持する。
- AC-02　各 Controller が同一機能の具象 Service を注入できる。汎用入出力、登録と照会の共通契約、Spring Security の契約は実装と照合できる。
- AC-03　規約、ArchUnit、現行の設計とリンクを一致させ、全モジュールの検証と関連する結合テストで確認する。
