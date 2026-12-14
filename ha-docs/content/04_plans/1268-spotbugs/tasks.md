# SpotBugs導入タスク

> 導入当時の記録。DB モデルと Mapper の除外は [Issue #1289](../1289/spec.md) で廃止し、現在は通常の Java ソースと同じ基準で解析する。

- [x] 親POMと既存のCheckstyle、CodeBuild、Docker Composeの構成を確認する。
- [x] Java 25に対応するMaven Pluginを選定し、親POMと共有フィルターを設定する（AC-01、AC-02）。
- [x] Composeの設定参照とAGENTS.mdの実行手順を更新する（AC-04）。
- [x] 全7モジュールで `clean verify` を実行し、解析結果と既存の検証結果を集計する（AC-01、AC-04）。
- [x] テストと生成コードの除外、厳格設定、解析処理エラーを検証する（AC-02、AC-03）。
- [x] Composeのマウント、WSLからのファイル参照、CodeBuild相当のコマンド、既存の `package` の経路を確認する（AC-04）。

## 初回計測結果

Corretto 25.0.2とMaven 3.9.11で `mvn -o -B -ntp -f ha-pom/pom.xml clean verify '-Dgroups=!integration'` が成功した。JUnit 474件はすべて成功し、Checkstyleは計測モードで67件を報告した。SpotBugsは全7モジュールでXMLを生成した。解析エラーと未解決クラスは0件だった。

| モジュール | Rank 1–4 | Rank 5–9 | Rank 10–14 | Rank 15–20 | 合計 |
| --- | ---: | ---: | ---: | ---: | ---: |
| ha-common | 0 | 0 | 1 | 13 | 14 |
| ha-db | 0 | 0 | 0 | 0 | 0 |
| ha-business | 0 | 0 | 0 | 32 | 32 |
| ha-root | 0 | 0 | 3 | 48 | 51 |
| ha-api | 0 | 0 | 0 | 0 | 0 |
| ha-dashboard | 0 | 0 | 1 | 4 | 5 |
| ha-batch | 0 | 0 | 2 | 34 | 36 |
| 合計 | 0 | 0 | 7 | 131 | 138 |

確信度はHighが2件、Mediumが136件。主な検出は `EI_EXPOSE_REP2` 59件、`EI_EXPOSE_REP` 58件、`NP_NULL_ON_SOME_PATH_FROM_RETURN_VALUE` 7件、`CT_CONSTRUCTOR_THROW` 3件だった。

フィルターの対象は 当時の生成マーカーがある64ファイルと一致した。手動実装の23ファイルは対象に含まれなかった。検証用クラスでは、フィルターの適用前は生成クラス・内部クラス・手動クラスで検出され、適用後は手動クラスの指摘だけが残った。テストクラスはレポートから除外された。計測時の終了コードは0、`-Dspotbugs.maxAllowedViolations=0` で検出時の終了コードは1、無効なJVMオプションによる解析プロセス異常時の終了コードは1だった。厳格設定と解析異常はMavenのエラー内容で区別できた。

`ha-common` から `mvn -o -B -ntp spotbugs:check '-Dspotbugs.maxAllowedViolations=0' '-Dspotbugs.failThreshold=High'` を実行した。XMLに全14件を記録し、確信度Highの2件を理由に終了コード1を返した。

## ビルド経路の検証

- `ha-pom` から `mvn -o -B -ntp -pl ../ha-api -am clean verify '-Dgroups=!integration'` を実行し、CodeBuild相当のモジュール選択で成功した。
- `mvn -o -B -ntp -f ha-pom/pom.xml -pl ':ha-api,:ha-batch,:ha-dashboard,:ha-root' -am package '-Dmaven.test.skip=true'` は成功した。SpotBugsとCheckstyleの実行は `verify` に結び付いている。
- `docker compose --project-directory . -f ha-build/docker/docker-compose.yml config --quiet` が成功した。Javaサービス4件の設定を展開し、共通設定ディレクトリを読み取り専用でマウントすることを確認した。Dockerエンジンが停止しているため、コンテナ内の実行は未確認。
- Ubuntu WSL2から共有フィルターを読み取れた。Linux用JDKが利用できないため、WSL内のMaven実行は未確認。AWS上のCodeBuild実ジョブも未確認。
- 既存の `ha-api`、`ha-dashboard`、`ha-root-api` では、Composeの `command` がMavenを呼び出す一方、Dockerfileの最終段がJREと `java -jar` のエントリーポイントを使う。コンテナ起動時のコマンドは別途整合を確認する。
