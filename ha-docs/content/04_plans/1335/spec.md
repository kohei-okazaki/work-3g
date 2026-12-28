# 未使用の MyBatis CRUD の削除

[#1335](https://github.com/kohei-okazaki/work-3g/issues/1335) は [DB 規約](../../../../.agents/guidelines/database.md) に従い、業務と Batch から使用する操作に Mapper を絞る。[共通データ検索仕様](../../03_design/00_共通仕様/共通データ検索仕様.md) と [バッチ要件](../../01_requirements/03_batch/要件定義書.md) の対象条件を維持する。

| 受入条件 | 判定方法 |
| --- | --- |
| AC-01 全 Mapper の使用経路を確認する | 本体の直接呼び出し、Batch の queryId、XML、設定、リフレクション、AOP とテストを区別する。 |
| AC-02 利用のない Java メソッドと対応 SQL、参照を失った定義を削除する | Java と XML の ID を照合し、変更前後で残した SQL の内容と依存先を比較する。 |
| AC-03 登録・更新時の NULL、採番、論理削除、所有者条件とページングを維持する | SQL 契約テストと Flyway 適用済みの専用 MySQL で検証する。 |
| AC-04 構造指標を比較し、既存の品質基準を満たす | Java 全件のテスト・静的解析・カバレッジを確認する。 |

業務 API、テーブル、既存の Flyway SQL は変更しない。Key、Example、共通の RowBounds 変換、custom の再配置は各後続 Issue で扱う。
