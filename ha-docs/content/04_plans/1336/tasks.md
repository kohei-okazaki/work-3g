# Issue #1336 の検証記録

[受入条件](spec.md) と [主キー一覧](plan.md) に基づく。比較基点は #1335 の `ade15e448`。

- [x] AC-01 Flyway 適用後の27表と Key 17型を照合した。単一列用の16型を削除し、テーブル別16型と結合結果3型に主キーを移した。移動前後で getter・setter の名前、型、処理、暗号化・マスク等の注釈が一致した。
- [x] AC-02 単一 ID を渡す検索2件と削除1件のサービス・Mapper・XML・テストを修正した。3つの XML は旧 Key の parameterType のみを削除した。主キー列、resultMap、採番処理、SQL 本文は同一。健康情報と所有者の ID を受け取る CompositeHealthInfoKey を維持した。
- [x] AC-03 [MapperMySqlTest](../../../../ha-db/src/test/java/jp/co/ha/db/mapper/custom/MapperMySqlTest.java) を専用 MySQL 9.7.4 で実行し9件成功。採番後の本人検索、論理削除後の非表示、設定の全列更新、別行を残す物理削除、他人の健康情報を取得できないことを確認した。
- [x] AC-04 [MapperContractTest](../../../../ha-db/src/test/java/jp/co/ha/db/mapper/MapperContractTest.java) で16表の主キーの宣言元、直列化フィールド、プロパティの読み書きを検証した。別途 JDK 25 で変更した19型にテスト用 ID を設定し、ObjectOutputStream と ObjectInputStream による往復で ID が一致した。旧版との互換性とキャッシュの扱いは [利用箇所の調査](plan.md) を参照。
- [x] AC-04 2026-12-18、JDK 25 で基点に #1336 の変更を反映した検証用コピーを使用し、全7モジュールの品質検証が正常終了した。905件成功、失敗・スキップ各0件。Checkstyle 0件、SpotBugs 既知115件、新規0件。ha-db の行カバレッジは変更前の811/4,887行（16.60%）から804/4,880行（16.48%）になり、下限16.4%を満たした。

## 同時に存在したテスト変更の影響

作業再開時の別のテスト変更を含むコピーでも全7モジュールのテスト905件が成功した。品質検証は ha-common の Checkstyle 9件で停止した。全モジュールで Checkstyle を個別に実行すると、指摘109件はすべてテストの AvoidStarImport だった。[Java 規約](../../../../.agents/guidelines/java.md) は JUnit の static import をクラスごとにまとめる一方、[Checkstyle](../../../../ha-tools/config/checkstyle/checkstyle.xml) の許可対象は JUnit Assertions と Mockito に限られる。静的解析設定、既知指摘一覧、カバレッジ下限は変更していない。

## 実行方法

リポジトリ直下で実行する。専用 MySQL は Testcontainers で起動する。

```bash
mvn -f ha-pom/pom.xml -pl :ha-db -am clean test -P local -Dgroups=integration
bash ha-tools/scripts/verification/java.sh --verbose --all
```
