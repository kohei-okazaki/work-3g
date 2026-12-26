# #1370 作業記録

[受入条件](./spec.md) ・ [計画](./plan.md)

- [x] AC-01、02　ha-db に Flyway、Entity、Mapper、同名 XML を追加する。
- [x] AC-03、04　ha-business に取込・公開と版別参照を追加する。
- [x] AC-01〜04　専用 MySQL、Mapper 契約、業務テストと全 Java の品質検証を行う。
- [x] AC-01〜04　ER 図、定義書、状態遷移と要件の追跡先を更新し、文書を検証する。

## 受入確認

- AC-01　[移行試験](../../../../ha-db/src/test/java/jp/co/ha/db/mapper/FoodMigrationTest.java) で V1.0.10 から V1.0.11 へ移行。既存の運動種目と Batch の実行履歴が残り、再適用は0件。空の DB では全マイグレーションと公開管理の初期行を確認した。
- AC-02　[Mapper 契約](../../../../ha-db/src/test/java/jp/co/ha/db/mapper/FoodMapperTest.java) と専用 MySQL で、先頭ゼロ、版内重複、版をまたぐ参照、未測定とゼロ、推定・微量・欠損、桁の上下限と成分追加を確認した。
- AC-03、04　[業務テスト](../../../../ha-business/src/test/java/jp/co/ha/business/food/service/impl/FoodImportServiceTest.java) と [MySQL 結合テスト](../../../../ha-business/src/test/java/jp/co/ha/business/component/FoodImportMySqlTest.java) で未公開版の非表示、訂正前後の値・取込元、重複・遅着と並行取込を検証した。公開先の更新後に最後の履歴更新を失敗させ、旧版と公開世代の維持、同じ内容・訂正順での再試行を確認した。

## 検証結果

JDK 25 と Maven 3.9.11 で `bash ha-tools/scripts/verification/java.sh --all` を実行した。作業ツリーで既存クラスの参照エラーとコンパイラの診断処理の例外が発生したため、標準検証と結合テストそれぞれの出力先を分けた。開始時に複製した1,543ファイルの SHA-256 を照合し、修正後の結合テストを含むビルド入力も作業ツリーと一致することを確認した。

全7モジュールの JAR を生成し、JUnit 1,209件が成功した。`DbArchitectureTest` 2件、`FoodMapperTest` 4件、`FoodImportServiceTest` 8件を含む。失敗・スキップは0件、終了コード0。Checkstyle の指摘は0件、SpotBugs は既知99件、新規0件。既存の解析基準とカバレッジ下限を満たした。

| モジュール | 成功 | 行 | 分岐 | SpotBugs 既知 |
| --- | ---: | ---: | ---: | ---: |
| ha-common | 226 | 90.78% | 85.79% | 8 |
| ha-db | 103 | 99.13% | 100.00% | 0 |
| ha-business | 323 | 90.45% | 95.93% | 24 |
| ha-root-api | 184 | 97.01% | 87.13% | 40 |
| ha-api | 62 | 100.00% | 100.00% | 0 |
| ha-dashboard | 243 | 97.85% | 88.56% | 1 |
| ha-batch | 68 | 91.27% | 87.38% | 26 |

- 標準検証内の Dashboard の `npm audit` は終了コード0。Critical・High・Moderate・Low・情報・不明はいずれも0件。
- 専用 MySQL 9.7.4 で [結合テスト手順](../../../../ha-db/coverage.md#実行方法) を実施。ha-db 24件、ha-business 17件が成功し、失敗・スキップ0件、終了コード0。公表年月の検証が他のテストの公開順に依存したため、テストデータの原表更新日を翌日にして失敗工程の確認を追加した。修正後に全41件を再実行し、テストを含む Checkstyle も指摘0件を確認した。
- [定義書](../../../db/DB.xlsx) の7表71列と初期行を [Flyway](../../../../ha-db/src/main/resources/db/migration/V1.0.11__food_master.sql) と照合した。複合キー等を維持するため、[テーブル別 DDL](../../../db/ddl/) を [文書のテスト](../../../tests/db-mod.test.mjs) でも照合する。
- HA Docs のテスト43件、静的生成と生成物テスト5件が成功。Chromium の幅1,366px と390px で ER 図と公開状態の遷移図を表示した。

## 後続の確認

架空データを使用し、稼働中の DB と AWS には反映していない。実ファイルの解析、S3 との連携、ジョブ起動と結果の受渡しは[後続 Issue](../../01_requirements/要件トレーサビリティ.md#食品と栄養管理) で検証する。
