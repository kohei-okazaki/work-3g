# Checkstyle導入計画

親POM `ha-pom` が `ha-common`、`ha-db`、`ha-business`、`ha-root`、`ha-api`、`ha-dashboard`、`ha-batch` を集約している。各POMに対する相対パスで設定を共有する。

| 変更対象 | 実装方針 |
| --- | --- |
| [ha-pom/pom.xml](../../../../ha-pom/pom.xml) | Maven Checkstyle Plugin 3.6.0とCheckstyle 14.5.0を指定し、`check` を `verify` に結び付ける。メインとテストを対象とし、`checkstyle.failOnViolation` の初期値を `false` にする。 |
| [checkstyle.xml](../../../../ha-tools/config/checkstyle/checkstyle.xml) | Javadocの有無・位置・タグ、クラスの `public`、型・メソッド・フィールド・定数・recordコンポーネントの命名、型とファイル名の一致、import、タブ、ファイル末尾の改行を検査する。クラスの `@version` は `1.0.0` を要求する。 |
| [checkstyle.xml](../../../../ha-tools/config/checkstyle/checkstyle.xml)・[suppressions.xml](../../../../ha-tools/config/checkstyle/suppressions.xml) | `target/generated-sources`、`target/generated-test-sources` と、`ha-db` の `@mbg.generated` を持つ64ファイルに対応するパスを `checkstyle.xml` で解析前に除外する。`suppressions.xml` は空の抑制設定として参照する。 |
| [Java用buildspec](../../../../ha-infra/ci/buildspec-java-ci.yml) | Mavenの到達フェーズを `test` から `verify` に変更する。`-Dgroups=!integration` とJUnitレポート設定を維持する。 |
| [ローカル用Compose設定](../../../../ha-build/docker/docker-compose.yml) | Mavenの `install` を実行するJavaサービスに、`ha-tools/config/checkstyle` を読み取り専用でマウントする。 |
| [AGENTS.md](../../../../AGENTS.md) | Java編集後に対象モジュールで解析を実行し、変更箇所の違反を修正する手順を追記する。 |

標準チェックで判定できない日本語やコメント内容の品質、フィールドコメントの要件、ダイヤモンド演算子とRaw型の判断、変更時点に応じたJavadoc更新は、引き続きAGENTS.mdに従う。`@throws` は宣言と構文から判断できる範囲を解析する。

`throws BaseException` を宣言したメソッドやコンストラクタでは、`throw new` で送出する既知の子例外 `SystemException`、`ApiException`、`BusinessException` の重複指摘をXPathで除外する。宣言側の `@throws BaseException` は引き続き検査する。継承関係を追加・変更した場合は、対象の組み合わせとXPathを確認する。

MyBatis Generatorの生成対象を追加する際は、通常のソースツリーに出力されたファイルを確認し、対応するパスを `checkstyle.xml` に追加する。

`target/checkstyle-result.xml` からモジュール別の違反件数を集計する。検出が多いルールを特定し、まず新規・変更箇所で違反を修正する。既存違反の削減後に `-Dcheckstyle.failOnViolation=true` をCIで有効にする。

受入条件は [spec.md](spec.md)、検証項目と結果は [tasks.md](tasks.md) を参照する。
