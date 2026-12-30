# Java の親 POM

- [モジュール依存](../ARCHITECTURE.md#maven-モジュールの依存方向) と [親 POM](pom.xml) の依存スコープを照合する。ArchUnit の実行箇所は [各モジュールの JUnit](README.md#アーキテクチャの検証) にある。
- プロファイルや検証フェーズを変更するときは [Java 検証の入口](../ha-tools/scripts/verification/java.sh) と [品質判定](../ha-tools/ci/JavaQualityGate.java) を併せて確認する。
- 基本的に[ha-pom/pom.xml](pom.xml)にて、ライブラリの定義を行う。
