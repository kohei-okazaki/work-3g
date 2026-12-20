# Java の機能別構成と責務の統一

[Issue #1346](https://github.com/kohei-okazaki/work-3g/issues/1346) の実施範囲は Java 7 モジュールと親 POM、開発規約、設計書。#1332 と #1333〜#1345 は完了済み。実装の判断は [Spring 規約](../../../../.agents/guidelines/spring.md) に従う。

- AC-01 全モジュールの依存、配置、重複と例外を調べ、[結果](results.md)に前後の指標を残す。
- AC-02 健康情報 API、Dashboard、管理 API の業務操作が同一モジュールの Service を通る。業務判断、共通の計算、更新順序を ha-business に置く。
- AC-03 既存の認証、所有者、論理削除、ロック、キャッシュ、ロールバック、Batch の処理単位を保つ。画面・API 契約、DB スキーマ、外部連携の順序は変更しない。
- AC-04 依存、配置、循環を ArchUnit で検証し、対象クラスが読み込まれないときも検出する。追加依存はテスト用 ArchUnit に限定する。
- AC-05 標準の全件検証と影響する結合テストを実行し、既存の品質基準を維持する。
- AC-06 各業務 Controller に同じアプリ・機能の対応する Service を 1 件注入する。フィールド名とメソッドの定義順は [Java の検査規則](../../../verification.md) に従う。健康情報の登録者 ID は `seqUserId`、健康情報 ID は `seqHealthInfoId` で表す。

[要件](../../01_requirements/README.md)に記載された既知差異の仕様判断は対象外。特に BMI の整数比較と小数比較、管理者と一般利用者の認可を一律にしない。
