# SpotBugs導入計画

> 導入当時の記録。DB モデルと Mapper の除外は [Issue #1289](../1289/spec.md) で廃止し、現在は通常の Java ソースと同じ基準で解析する。

親POM `ha-pom` に SpotBugs Maven Plugin 4.10.5.0を設定し、SpotBugs 4.10.5の `check` を `verify` で実行する。解析精度と時間のバランスを取るため、`effort` と `threshold` に `Default` を使う。各モジュールの `target/spotbugsXml.xml` に結果を出力する。

`ha-tools/config/spotbugs/exclude.xml` で、MyBatis Generatorの生成マーカーがある48個のモデル系ファイルと16個のMapperインターフェース、およびモデル系クラスの内部クラスの指摘を除外する。生成クラスは参照先の型解決に利用できる。テストは `includeTests` で対象外とする。

WSLとCodeBuildでは各モジュールの隣にある `ha-tools` を参照する。CodeBuildの既存の `verify` とJUnitレポート収集を利用する。Docker ComposeのJavaサービスには共通の `ha-tools/config` を読み取り専用でマウントする。

初回は `spotbugs.maxAllowedViolations` の上限値で検出件数を計測する。解析プロセスの異常終了はビルド失敗とする。重大度の高い指摘から対応し、確信度Highの指摘を解消した段階で、CIに `-Dspotbugs.maxAllowedViolations=0 -Dspotbugs.failThreshold=High` を指定する。確信度Mediumの指摘を解消した後は、失敗判定の範囲を広げる。

受入条件は [spec.md](spec.md)、検証状況は [tasks.md](tasks.md) を参照する。
