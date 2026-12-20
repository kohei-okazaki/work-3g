# Issue #1333 の検証記録

[受入条件](spec.md) と [移行方針](plan.md) に基づく。

- [x] AC-01 全24 Mapper を調査。変更後の XML は UPDATE 37件、DELETE 22件。全59件で動的要素の外に WHERE 条件があることと、Java の宣言と SQL ID の対応を確認した。Provider 1件は既存の条件を維持した。
- [x] AC-01 [MapperContractTest](../../../../ha-db/src/test/java/jp/co/ha/db/mapper/MapperContractTest.java) に旧 SQL ID の登録禁止と主キー条件の検証を追加した。修正前は16表で失敗し、修正後は23件すべて成功した。
- [x] AC-02・03 [専用 MySQL](../../../../ha-db/coverage.md) で `mvn -f ha-pom/pom.xml -pl :ha-db -am clean test -P local -Dgroups=integration` を実行。MapperMySqlTest は8件すべて成功した。各テストの変更はロールバックした。
- [x] AC-02・03 UpdateServicesTest 12件と DeleteServicesTest 3件で、対象IDの受け渡しと未指定時に Mapper が呼ばれないことを確認した。
- [x] AC-04 Java 全7モジュールで887件成功、失敗・スキップ各0件。全モジュールが JaCoCo の行下限を満たし、ha-db は19.37%、ha-business は92.26%。Checkstyle 0件、SpotBugs は既知115件、新規0件。ドキュメントのテストも12件成功した。

2026-12-17、JDK 25、Maven 3.9.11、Git Bash で検証した。初回の `bash ha-tools/scripts/verification/java.sh --all` は ha-root の生成クラスに依存解決エラーが含まれ、133件失敗した。ha-root の再ビルド後は145件すべて成功した。全件の結果は、ビルド出力を分離し、追跡ファイルの内容が作業ツリーと一致することを確認した環境での `bash ha-tools/scripts/verification/java.sh --verbose --all` による。所要時間は6分31秒。
