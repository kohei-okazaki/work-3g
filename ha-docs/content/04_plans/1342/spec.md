# MyBatis の共通設定と自動構成（Issue #1342）

[Issue #1342](https://github.com/kohei-okazaki/work-3g/issues/1342) に従い、[自動構成への移行](https://github.com/kohei-okazaki/work-3g/issues/1276) と [ha-db の最適化](https://github.com/kohei-okazaki/work-3g/issues/1332) を継続する。アプリケーションごとの重複設定を避け、共通の上書きが必要な項目だけを ha-common の common.yml で管理する。

- AC-01 旧設定、BIGINT の用途、4アプリの local・dev およびテストの設定経路を調査する。
- AC-02 不要な型エイリアス、外部設定ファイルと読み込み処理を削除する。自動マッピング、既存の resultMap、SQL、DB 定義は変えない。
- AC-03 MyBatis Spring Boot Starter の自動構成、MapperScan と Mapper XML の読み込み、キャッシュ、トランザクション管理を維持する。
- AC-04 全7モジュールの品質ゲートと、専用 MySQL を含む結合テストの結果を確認する。
