# Checkstyle導入タスク

> 導入当時の記録。DB モデルと Mapper の除外は [Issue #1289](../1289/spec.md) で廃止し、現在は通常の Java ソースと同じ基準で解析する。

- [x] Mavenの親子構成、Java 25、コード規約、CodeBuild・Dockerの既存コマンドを確認した。
- [x] 通常のソースツリーに置かれたMyBatis Generator出力64件を識別し、同パッケージ付近の手動実装を確認した。
- [x] 共通設定を作成し、親POM、buildspec、AGENTS.mdから利用できるようにした（AC-01、AC-04、AC-05）。
- [x] Java 25で全モジュールの `verify` と、親・子ディレクトリからの実行を検証した（AC-01）。
- [x] 正常コード、意図的な違反、生成コード除外、テストコードの解析、違反による失敗判定を検証した（AC-02、AC-03）。
- [x] モジュール別の違反件数と、既存テスト・パッケージング・Dockerの実行経路への影響を記録した（AC-03、AC-04）。
- [x] 検証用のソースと一時ファイルを削除し、変更差分を確認した（AC-05）。

## 検証結果

- Corretto 25.0.2とMaven 3.9.11で `mvn -B -ntp -f ha-pom/pom.xml clean verify '-Dgroups=!integration'` が成功した。対象の単体テスト474件は、導入前の `test` と件数が一致し、失敗・エラー・スキップはいずれも0件だった。
- リポジトリルートから対象モジュールを指定した `checkstyle:check`、`ha-pom` ディレクトリからの実行、全7子モジュールのディレクトリからの実行が成功した。
- `javac --release 25` でコンパイルした正常なクラス・recordの2ファイルは、`-Dcheckstyle.failOnViolation=true` で違反0件だった。意図的な違反を含むテストファイルは18件を検出し終了コード1だった。MyBatis Generatorの64ファイルはレポートから除外され、`BaseExample.java`、手動Mapper、DBテストは解析された。
- Java用buildspecのYAMLとシェルコマンド、JUnit収集設定を検証した。Docker用の4モジュールを指定した `mvn -pl ':ha-api,:ha-batch,:ha-dashboard,:ha-root' -am package '-Dmaven.test.skip=true'` は成功し、Checkstyleは起動しなかった。Compose設定の検証も成功した。Docker Desktopのエンジン停止によりイメージのビルドは未実行。AWS上のCodeBuildも未実行。

| モジュール | 検査ファイル数 | 違反件数 |
| --- | ---: | ---: |
| ha-common | 170 | 67 |
| ha-db | 32 | 4 |
| ha-business | 214 | 18 |
| ha-root | 123 | 5 |
| ha-api | 13 | 2 |
| ha-dashboard | 53 | 3 |
| ha-batch | 53 | 7 |
| 合計 | 658 | 106 |

受入条件の詳細は [spec.md](spec.md)、変更内容は [plan.md](plan.md) を参照する。
