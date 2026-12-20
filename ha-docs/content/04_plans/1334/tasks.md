# Issue #1334 の検証記録

[受入条件](spec.md) と [調査結果](plan.md) に基づく。

- [x] AC-01 全23 XML の展開とアノテーション SQL を照合した。16表の addCriterion 呼び出し1,484か所の列と演算子を許可リストと照合した。表ごとの列数の合計は119、演算子は14種類。
- [x] AC-02・03 SQL 生成テストは修正前に4件失敗し、修正後は対象39件が成功した。比較値と上限のバインド順、条件式、複数キー、結合時の別名、通常検索・RowBounds 検索を回帰テストの対象とする。
- [x] AC-04 [専用 MySQL](../../../../ha-db/coverage.md) で `mvn -f ha-pom/pom.xml -pl :ha-db -am clean test -P local -Dgroups=integration` を実行し、8件すべて成功した。健康情報の有効行の並び順と0件・2件の上限、ページ優先を検証した。
- [x] AC-04 `bash ha-tools/scripts/verification/java.sh --all` は5分40秒で終了コード0。Java 全7モジュールで889件成功、失敗・スキップ各0件。JaCoCo 行カバレッジは ha-db 20.07%、全体64.80%で各モジュールの下限を達成。Checkstyle は0件、SpotBugs は既知115件、新規0件。
- [x] `npm --prefix ha-docs test` は12件すべて成功。変更した設計書と検証記録の相対リンクを確認した。

2026-12-17、Windows 11、Git Bash、JDK 25、MyBatis 3.6.0、専用 MySQL 9.7.4 で検証した。IDE との競合を避けるため標準検証と結合テストの出力先を分離し、両方の作業コピーで対象のソースと設定が作業ツリーに一致することを確認した。
