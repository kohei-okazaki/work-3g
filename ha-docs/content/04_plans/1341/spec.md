# MyBatis の自動採番処理の標準化（Issue #1341）

[Issue #1341](https://github.com/kohei-okazaki/work-3g/issues/1341) に従い、登録後に必要な主キーを同じ INSERT の JDBC 生成キーから取得する。[#1332](https://github.com/kohei-okazaki/work-3g/issues/1332) の方針に沿って、DB の採番方式・主キー型・採番値とトランザクション境界を維持する。

- AC-01 Flyway 適用後の全テーブルの主キーと全 Mapper の登録 SQL、採番値の用途を調査する。
- AC-02 必要な採番値を useGeneratedKeys と keyProperty で Entity に書き戻し、重複設定と採番用の追加 SQL を削除する。
- AC-03 利用者・健康情報・管理者の登録後の処理、お知らせ本文の保存とメモ通知に正しい ID を渡す。HTTP 応答の項目は維持する。
- AC-04 単一接続での連続登録、複数接続での並行登録、明示した主キー、ロールバックとバッチ処理への影響を確認する。
- AC-05 全 Java モジュールの JUnit と、専用 MySQL を使う結合テストを実行する。
