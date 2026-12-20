# Issue #1335 の検証記録

[受入条件](spec.md) と [利用調査](plan.md) に基づく。

- [x] AC-01 全24 Mapper の183メソッドを確認。直接利用76件と Batch の queryId 4件を維持した。
- [x] AC-02 103メソッドと対応 SQL を削除した。残した XML の79ステートメント、23 resultMap、29 sql は変更前と要素単位で同一。未参照・未解決の resultMap と sql は各0件。
- [x] AC-03 [MapperContractTest](../../../../ha-db/src/test/java/jp/co/ha/db/mapper/MapperContractTest.java) で16表の Java 宣言・XML ID を必要な操作と照合した。採番、主キー条件、Example の比較値、NULL を含む全列登録・更新と部分更新を検証した。
- [x] AC-03 [専用 MySQL](../../../../ha-db/coverage.md) で `mvn -f ha-pom/pom.xml -pl :ha-db -am clean test -P local -Dgroups=integration` を実行し8件成功。確認用の主キー検索を既存の条件検索または同じトランザクションの JDBC に、ユーザの物理削除を既存のパージに変更した。問い合わせテストは全列登録で値を明示し、種別マスタの準備は検証用 JDBC に限定した。
- [x] AC-04 2026-12-17、作業ツリーとソース・設定が一致する検証用ディレクトリで JDK 25 を使用し、`bash ha-tools/scripts/verification/java.sh --verbose --all` が約5分35秒で正常終了。全7モジュールで905件成功、失敗・スキップ各0件。Checkstyle は0件、SpotBugs は既知115件、新規0件。JaCoCo の下限を全モジュールで満たした。
- [x] `npm --prefix ha-docs test` は12件成功。関連文書6件の相対リンク45件の参照先を確認した。

削除対象専用のテストを整理した結果、検索経路で使っていた Example や Entity の一部が実行されなくなった。ha-db の行カバレッジは変更前の20.07%（981/4,887行）から初回検証で16.37%（800/4,887行）に低下し、下限16.4%を下回った。残す登録・更新の NULL とバインド順を確認するテストを2件追加し、最終結果は16.60%（811/4,887行）となった。下限・除外設定は変更していない。

## 変更前後

基点は `5329e4834fb5b956cdc23ca41d77dccbd666c7b6`。[#1345 の集計条件](../../../../ha-db/baseline-1345.md) に合わせ、ha-db/src の空行・コメントを含む物理行を集計した。Mapper Java と XML は本体行数の内数。SQL は mapper 直下の4種類のステートメントを数え、DataPurgeMapper の Provider 1件を別記した。

| 項目 | 変更前 | 変更後 | 増減 |
| --- | ---: | ---: | ---: |
| Mapper メソッド | 183 | 80 | −103 |
| XML ステートメント | 182 | 79 | −103 |
| SELECT / INSERT / UPDATE / DELETE | 88 / 35 / 37 / 22 | 43 / 15 / 14 / 7 | −45 / −20 / −23 / −15 |
| Provider 込みの SQL | 183 | 80 | −103 |
| resultMap / sql / include | 26 / 35 / 104 | 23 / 29 / 39 | −3 / −6 / −65 |
| Mapper Java 行 | 2,197 | 1,175 | −1,022 |
| Mapper XML 行 | 3,635 | 1,799 | −1,836 |
| 本体 Java 行 | 34,291 | 33,269 | −1,022 |
| 本体 XML 行 | 3,647 | 1,811 | −1,836 |
| 本体合計行 | 37,938 | 35,080 | −2,858 |
| テスト Java 行 | 1,559 | 1,645 | +86 |
| 合計行 | 39,497 | 36,725 | −2,772 |
