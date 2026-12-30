# 全14モジュールのバージョン調査と更新計画

[親 #1439](https://github.com/kohei-okazaki/work-3g/issues/1439) · [調査 #1440](https://github.com/kohei-okazaki/work-3g/issues/1440) · [進捗と受入条件](tasks.md) · [最終結果と親 Issue の判定](result.md)

**Phase 7 追記**　以下は更新前の調査記録。採用版は [技術スタック](../../../../ARCHITECTURE.md#技術スタック) と [移行手順](migration.md) にまとめた。開発・試験 DB は公式 9.7.4.1 を基に同梱物を修正した。更新前と同じ条件の比較、監査の是正と未検証範囲は最終結果を参照する。

2026-12-30（JST）に `feature/version1.0.0` の [2bbd505afe57afde86af90e517892c9caae35b7a](https://github.com/kohei-okazaki/work-3g/tree/2bbd505afe57afde86af90e517892c9caae35b7a) を調査した。開始時の Git 差分は空。Phase 1 は現行環境での調査と計画作成まで。依存宣言・ロック・実行環境の設定は変更していない。AWS の実環境への接続・反映も行っていない。

[環境と期限](#実行環境とサポート期限) · [Java](#java-の直接依存と主要な間接依存) · [Python](#python) · [フロントエンド](#フロントエンド) · [基盤](#コンテナiac開発ツール) · [検証結果](#更新前の検証結果) · [監査](#監査結果)

## 先に判断すること

**配布保留。** 今回ビルドした Java 4本すべての Tomcat に Critical、管理画面と Docs のロックにそれぞれ High 2 件がある。Phase 2 で Spring Boot と MyBatis、Phase 4 の最初に両 Nuxt アプリの間接依存を直す。通常のビルドに成功しても、修正後の同一検査で配布条件を満たすまで公開しない。[監査結果](#監査結果)

| 順序 | 最初に変えるもの | 次に進むための判断 |
| --- | --- | --- |
| 2 Java | Java 25 の修正パッチ、Maven 3.10.3、Boot 4.2.1、MyBatis 3.5.20 | 全7子モジュールで契約・SQL・静的解析と JAR 内の修正版を確認 |
| 3 Python | Track は 3.14 と Django 5.2 LTS、Lambda と tools は 3.15 | 実行系ごとの新規 venv で再現し、連携・計算結果が一致 |
| 4 UI | 間接依存の是正を先に検証し、Node 26 LTS、npm 12、各 UI の順 | 3 ロックの監査、型、画面、検索、配信物が合格 |
| 5 基盤 | 前段で決めた実行系を全ステージ・CI/CD に反映 | 取得可能タグ、SBOM 相当の内訳、Terraform の差を再検査。AWS は変更しない |
| 6 文書 | 宣言と実測を照合し、移行手順を作成 | 既存データを保ったまま開発環境を再現できる |
| 7 総合 | クリーン環境で再検証 | 未実施・失敗・例外を分けて結果を記録 |

## 調査範囲と再現方法

[アーキテクチャ](../../../../ARCHITECTURE.md)、[SYS-NFR-012](../../01_requirements/00_system/非機能要件.md#sys-nfr-012-実行環境の互換性)、[追跡表](../../01_requirements/要件トレーサビリティ.md)、[実行環境と運用](../../02_basic-design/09_infrastructure/実行環境と運用.md)、[機能一覧](../../03_design/機能一覧.md)と照合した。SYS-NFR-012 の列挙版は現行宣言と一致。配備済みの版や将来の組合せの保証には使わない。

| 対象 | 主な指定元・依存方向 | 更新時に結果を比較する対象 |
| --- | --- | --- |
| [ha-pom](../../../../ha-pom/pom.xml) | 親の依存宣言を全子が継承。Boot → AWS の順で BOM を import | local / dev の資材、ci-quality、既知指摘、全 JAR |
| [ha-common](../../../../ha-common/pom.xml) | 親を継承 | ファイル、JSON、AWS クライアント、例外 |
| [ha-db](../../../../ha-db/pom.xml) | common、Flyway | Mapper、既存スキーマからの移行、生成キー |
| [ha-business](../../../../ha-business/pom.xml) | db・common | 認証世代、複数表のロールバック、署名 |
| [ha-api](../../../../ha-api/pom.xml) | 共通3層、Boot Plugin、Wrapper | API キー、登録・照会、[契約](../../03_design/02_api/openapi.yaml) |
| [ha-dashboard](../../../../ha-dashboard/pom.xml) | 共通3層、jsoup、Wrapper、[npm](../../../../ha-dashboard/package.json) | ログイン、CSRF、健康情報、CSP、グラフ、帳票 |
| [ha-batch](../../../../ha-batch/pom.xml) | 共通3層、ジョブと起動シェル | 取込・再開、日次出力、S3、Track、SQS |
| [ha-root-api](../../../../ha-root-api/pom.xml) | 共通3層、メソッド認可 | セッション、権限・所有者、[契約](../../03_design/05_rootapi/openapi.yaml) |
| [ha-root-front](../../../../ha-root-front/package.json) | 独立した Nuxt SPA | ログイン、検索、登録・更新、PC / SP、失敗後の再試行 |
| [ha_track](../../../../ha_track/requirements.txt) | Django・DRF・boto3、[開発用](../../../../ha_track/requirements-dev.txt) | HMAC、時刻、認可、DynamoDB のキーと型、[契約](../../03_design/06_trackapi/openapi.yaml) |
| [ha-calc-api](../../../../ha-calc-api/template.yaml) | CloudFormation、[テスト用](../../../../ha-calc-api/requirements-dev.txt) | 基礎健康情報・カロリー・肺活量の丸め、境界値、[契約](../../03_design/04_calcapi/openapi.yaml) |
| [ha-docs](../../../package.json) | Nuxt Content と組込 SQLite | 公開原本、検索、ダンプ、図、キャプチャ |
| [ha-tools](../../../../ha-tools/README.md) | [DB](../../../../ha-tools/db/requirements.txt)、[API 試験](../../../../ha-tools/ha-api-test/requirements.txt)、Compose、検証スクリプト | Excel から生成する SQL、API 応答、監査の終了値 |
| [ha-infra](../../../../ha-infra/README.md) | [CI](../../../../ha-infra/ci/)・[CD](../../../../ha-infra/cd/)・[Terraform](../../../../ha-infra/terraform/) | イメージ、管理 SPA の配布、両基盤の検証 |

- Git 管理対象の POM 8、requirements 5、package.json と lock 各3、Dockerfile 6、Wrapper、隠し設定、テスト、シェル、Actions、buildspec、Terraform を検索。PowerShell の追跡対象スクリプトはなし。プロジェクト自身の 1.0.0、API・SQL 移行番号、buildspec 0.2、Dependabot 2、IDE 設定の書式番号は更新しない。
- 実測には `mvn -f ha-pom/pom.xml -P local,ci-quality help:effective-pom dependency:tree -Dverbose`、各 npm ディレクトリの `npm ls --depth=0`、`npm outdated --json`、`npm ls node-forge tar minimatch --all`、一時 venv の `pip list`、`pip list --outdated`（API）、`pip check` を使用。Python の解決値は今回の Windows 環境の一例。npm の宣言範囲 → lock 値を示し、固定値は一度だけ記載する。
- 一覧の最新値は調査日取得の Maven Central メタデータ、npm Registry、PyPI、各公式リリースに基づく。先行版は除外。「採用予定」は検証候補。表の「据置」は変更予定なし、「要回帰」は影響を検査する箇所を示す。未確認の動作を互換とみなさない。後続作業の着手日に公式情報を再取得し、変更理由と実測を残す。

## 実行環境とサポート期限

| 分類 | 対象 | 現行版 | 最新安定版 | 採用予定版 | 破壊的変更 | 対応方針 | 公式URL |
| --- | --- | --- | --- | --- | --- | --- | --- |
| Java | JDK / JRE (Temurin) | 25、ローカルは Corretto | 27.0.1.1+4 / LTS 25.0.5.1+2 | 25.0.5.1+2 | 27 非 LTS | 25 の class 形式を維持 | [公式](https://adoptium.net/support/) |
| Java | Corretto JDK | 25.0.2+10 | 25.0.5.1.2（25 系） | 25.0.5.1.2 | パッチ差 | 開発機・CI の実版確認 | [公式](https://github.com/corretto/corretto-25/releases) |
| ビルド | Apache Maven | 3.9.11 / Wrapper 3.9.9 | 3.10.3 | 3.10.3 | CLI・既定 Plugin 差 | Plugin 更新より先 | [公式](https://maven.apache.org/download.cgi) |
| ビルド | Apache Maven Wrapper | 3.3.2 | 3.4.0 | 3.4.0 | 起動スクリプト差 | API・Dashboard 両 OS | [公式](https://repo.maven.apache.org/maven2/org/apache/maven/wrapper/maven-wrapper/maven-metadata.xml) |
| ビルド | Takari Wrapper | 0.5.6 | 0.5.6 | Apache 3.4.0 候補 | 方式変更 | Batch・管理 API に配布版プロパティなし | [公式](https://repo.maven.apache.org/maven2/io/takari/maven-wrapper/maven-metadata.xml) |
| 実行 | Python (Track) | 3.14.11 | 3.15.3 / 3.14.11 | 3.14.11 | Django の上限 | 5.2 LTS と併用 | [公式](https://www.python.org/downloads/) |
| 実行 | Python (tools) | 3.15.0 | 3.15.3 | 3.15.3 | パッチ差 | ツール別に venv 再作成 | [公式](https://www.python.org/downloads/) |
| AWS | Lambda Python | 3.14 | 3.15 | python3.15 | 標準ライブラリ差 | AL2023、3関数を同時検証 | [公式](https://docs.aws.amazon.com/lambda/latest/dg/lambda-runtimes.html) |
| 実行 | Node.js | 24.15.0 / 24 | 26.15.1 LTS / 24.24.0 | 26.15.1 | V8・組込 API 差 | 27 は Alpha | [公式](https://nodejs.org/dist/index.json) |
| AWS | CodeBuild ランタイム | corretto25、Python 3.14、Node 24 | AL2023 標準 6.0 で 25 / 3.15 / 26 | 25、3.14 と 3.15、26 | イメージ依存 | 実際の選択イメージは未確認 | [公式](https://docs.aws.amazon.com/codebuild/latest/userguide/available-runtimes.html) |
| DB | MySQL Community 9.7 LTS | 9.7.4 | 9.7.4.1 | 9.7.4.1（local 候補） | セキュリティ修正 | 同系列で検証、RDS 差を記録 | [公式](https://dev.mysql.com/doc/relnotes/mysql/9.7/en/news-9-7-4-1.html) |
| AWS | RDS MySQL | 9.7.4（定義） | 9.7.4（9.7 系掲載） | 9.7.4 | 提供時期差 | 東京の提供版・パッチ適用状況を別途確認 | [公式](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/MySQL.Concepts.VersionMgmt.html) |

- [Temurin](https://adoptium.net/support/) の 25 系サポートは少なくとも 2033 年9月まで。Corretto は[独自の配布版](https://github.com/corretto/corretto-25/releases/tag/25.0.5.1.2)で管理する。Boot 4.2 系 OSS は [Spring 公開例](https://spring.io/blog/2026/12/17/spring-tools-for-all-your-agents/)で 2027-12-31。サポート表の更新を着手時に再確認する。
- [Node.js](https://github.com/nodejs/Release/blob/main/schedule.json) は 24 が 2028-04-30、26 が 2029-04-30 に終了。[CPython](https://devguide.python.org/versions/) は 3.14 が 2030 年10月、3.15 が 2031 年10月まで。[Lambda](https://docs.aws.amazon.com/lambda/latest/dg/lambda-runtimes.html) は両系列とも廃止予定日が 2029-06-30。CPython の期限より早い。
- [Alpine](https://alpinelinux.org/releases/) 3.24 は main のみで 2028-06-01、3.25 は 2028-11-01 まで。[RDS の 9.7.4](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/MySQL.Concepts.VersionMgmt.html) は標準サポート終了 2027-11-18。その他で製品別終了日を確認できなかったものは未確認。親 BOM、依存上限、セキュリティ告知を再判定の基準にする。

### ローカル・ビルド・dev の差

| 対象 | ローカル実測 / 指定 | Docker | CI/CD 定義 | dev で確認すること |
| --- | --- | --- | --- | --- |
| Java / Maven | Windows Corretto 25.0.2、3.9.11。API と Dashboard の Wrapper は 3.9.9 | Maven 3.10 + Temurin 25。配布は JRE、Batch・Dashboard の開発用は JDK | corretto25、Maven はイメージ依存 | ECS のイメージ digest と JRE。Wrapper と PATH は別 |
| Python | 3.15.0、検証は別途 3.14.10 | Track 3.14.11 | Python CI 3.14、Actions は tools のみ 3.15。CI の pip は都度更新 | ECS と Lambda のパッチ版、後者は現在 3.14 のみ許可 |
| Node / npm | 24.15.0 / 11.12.1。Dashboard は .nvmrc・engines・packageManager で指定 | Dashboard 24.15.0、管理 24。npm 同梱版は未確認 | Java CI は 24.15.0、管理・Docs CI と管理 CD は 24。npm 指定なし | 管理は静的配布、Node は生成時だけ。CodeBuild 選択イメージを確認 |
| MySQL | Compose と Java テスト13ファイルで 9.7.4 | mysql:9.7.4 | Testcontainers | 01 の dev・子 variables.tf と tfvars.example は 9.7.4。自動マイナー更新あり |
| Terraform | PATH 1.16.2 は制約外。検証は 1.17.3 | 指定なし | Actions は Trivy、CLI 検証とは別 | 両 dev・両 modules とも CLI 1.17.3、AWS 6.75.0 完全一致 |

[CodeBuild の提供表](https://docs.aws.amazon.com/codebuild/latest/userguide/available-runtimes.html)で AL2023 x86_64 standard:6.0 の組合せを確認。マイナー・パッチの実在は実行ログで確かめる。Track と計算 API は現状同じ Python CI で一括実行するため、3.15 採用時はインストール・監査・テストを実行系ごとに分ける。Phase 5 への引継ぎまで、片方の結果だけで両方を合格にしない。

## Java の直接依存と主要な間接依存

親の `spring-boot-starter` とその actuator、webmvc、validation、aspectj、jdbc、cache、thymeleaf、restclient、security、security-oauth2-resource-server、freemarker、flyway、batch-jdbc、test、webmvc-test、さらに autoconfigure、configuration-processor、各アプリの spring-boot-maven-plugin は Boot 行に集約した。表の間接依存は代表成果物。採用予定の管理版は [4.2.1 の BOM](https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot-dependencies/4.2.1/spring-boot-dependencies-4.2.1.pom) と照合した。Boot や [AWS SDK BOM](https://repo.maven.apache.org/maven2/software/amazon/awssdk/bom/2.61.9/bom-2.61.9.pom) の管理対象を個別に上書きしない。

| 分類 | 対象 | 現行版 | 最新安定版 | 採用予定版 | 破壊的変更 | 対応方針 | 公式URL |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 親 | Spring Boot | 4.2.0 | 4.2.1 | 4.2.1 | gRPC 既定変更 | BOM・Starter・再パッケージを同時更新 | [Central](https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot-dependencies/maven-metadata.xml) |
| BOM | Spring Framework | 7.1.0 | 7.1.1 | 7.1.1 | RestTemplate 非推奨 | MVC の変換と例外処理 | [Central](https://repo.maven.apache.org/maven2/org/springframework/spring-core/maven-metadata.xml) |
| BOM | Spring Security / spring-security-test | 7.2.0 | 7.2.1 | 7.2.1 | 認可に注意 | CSRF・所有者・セッションを検証 | [Central](https://repo.maven.apache.org/maven2/org/springframework/security/spring-security-core/maven-metadata.xml) |
| BOM | Spring Batch | 6.1.0 | 6.1.1 | 6.1.1 | 再開に注意 | JobRepository・チャンク再試行 | [Central](https://repo.maven.apache.org/maven2/org/springframework/batch/spring-batch-core/maven-metadata.xml) |
| BOM | spring-data-commons | 4.2.0 | 4.2.1 | 4.2.1 | 要回帰 | ページング | [Central](https://repo.maven.apache.org/maven2/org/springframework/data/spring-data-commons/maven-metadata.xml) |
| 間接 | tomcat-embed-core | 11.0.27 | 11.0.30 | 11.0.30 | セキュリティ修正 | 最優先で Boot 経由 | [Central](https://repo.maven.apache.org/maven2/org/apache/tomcat/embed/tomcat-embed-core/maven-metadata.xml) |
| 間接 | thymeleaf | 3.1.7.RELEASE | 3.1.8.RELEASE | 3.1.7.RELEASE | 3.1.8 保留 | Boot 管理、テンプレートを検証 | [Central](https://repo.maven.apache.org/maven2/org/thymeleaf/thymeleaf/maven-metadata.xml) |
| 間接 | freemarker | 2.3.35 | 2.3.35 | 2.3.35 | 据置 | テンプレート解決 | [Central](https://repo.maven.apache.org/maven2/org/freemarker/freemarker/maven-metadata.xml) |
| 間接 | Jackson 3 databind | 3.1.8 | 3.3.1 | 3.1.9 | 系列差 | API の日付・数値・null | [Central](https://repo.maven.apache.org/maven2/tools/jackson/core/jackson-databind/maven-metadata.xml) |
| テスト | Jackson 2 databind | 2.21.8 | 2.23.1 | 2.21.9 | 3 系と型非互換 | テスト移行後に残存経路を再確認 | [Central](https://repo.maven.apache.org/maven2/com/fasterxml/jackson/core/jackson-databind/maven-metadata.xml) |
| 間接 | jackson-annotations | 2.21 | 2.23 | 2.21 | 系列差 | 2 系と 3 系で共有、BOM に追従 | [Central](https://repo.maven.apache.org/maven2/com/fasterxml/jackson/core/jackson-annotations/maven-metadata.xml) |
| 間接 | logback-classic | 1.6.6 | 1.6.10 | 1.6.8 | 設定に注意 | core と同時、ログ秘匿 | [Central](https://repo.maven.apache.org/maven2/ch/qos/logback/logback-classic/maven-metadata.xml) |
| 間接 | slf4j-api | 2.0.20 | 2.0.20 | 2.0.20 | 据置 | バインド重複を検査 | [Central](https://repo.maven.apache.org/maven2/org/slf4j/slf4j-api/maven-metadata.xml) |
| 間接 | log4j-api | 2.26.1 | 2.26.1 | 2.26.1 | 据置 | SLF4J への橋渡しを維持 | [Central](https://repo.maven.apache.org/maven2/org/apache/logging/log4j/log4j-api/maven-metadata.xml) |
| 親 | mybatis-spring-boot-starter | 4.1.0 | 4.1.0 | 4.1.0 | 対応表に差 | 4.2 対応リリースを再照会 | [Central](https://repo.maven.apache.org/maven2/org/mybatis/spring/boot/mybatis-spring-boot-starter/maven-metadata.xml) |
| 間接 | mybatis | 3.5.19 | 3.6.0 | 3.5.20 | 3.6 移行保留 | Starter の 3.5 系で同梱 OGNL を修正 | [Central](https://repo.maven.apache.org/maven2/org/mybatis/mybatis/maven-metadata.xml) |
| 間接 | mybatis-spring | 4.1.0 | 4.1.0 | 4.1.0 | 据置 | Mapper・トランザクション | [Central](https://repo.maven.apache.org/maven2/org/mybatis/mybatis-spring/maven-metadata.xml) |
| DB | flyway-core / flyway-mysql | 12.11.0 | 13.15.0 | 12.11.0 | 13 系保留 | 実行時は Boot に従う | [Central](https://repo.maven.apache.org/maven2/org/flywaydb/flyway-core/maven-metadata.xml) |
| DB | mysql-connector-j | 26.10.0 | 26.10.0 | 26.10.0 | 据置 | TLS・日時・生成キー | [Central](https://repo.maven.apache.org/maven2/com/mysql/mysql-connector-j/maven-metadata.xml) |
| 間接 | HikariCP | 7.1.0 | 7.1.0 | 7.1.0 | 据置 | 接続プール | [Central](https://repo.maven.apache.org/maven2/com/zaxxer/HikariCP/maven-metadata.xml) |
| 親 | AWS SDK for Java v2 BOM | 2.59.13 | 2.61.9 | 2.61.9 | SDK の既定値に注意 | s3、ses、sqs、ssm、apache5-client を一括 | [Central](https://repo.maven.apache.org/maven2/software/amazon/awssdk/bom/maven-metadata.xml) |
| 間接 | netty-handler | 4.2.20.Final | 4.2.22.Final | 4.2.22.Final | 4.1 要求を上書き | BOM 順序と SDK 通信を再確認 | [Central](https://repo.maven.apache.org/maven2/io/netty/netty-handler/maven-metadata.xml) |
| 間接 | httpclient5 | 5.6.5 | 5.7 | 5.6.5 | 5.7 保留 | 同期通信・タイムアウト | [Central](https://repo.maven.apache.org/maven2/org/apache/httpcomponents/client5/httpclient5/maven-metadata.xml) |
| 親 | caffeine | 3.3.1 | 3.3.1 | 3.3.1 | 据置 | キャッシュ失効 | [Central](https://repo.maven.apache.org/maven2/com/github/ben-manes/caffeine/caffeine/maven-metadata.xml) |
| 親 | poi / poi-ooxml | 6.0.0 | 6.0.1 | 6.0.1 | 要回帰 | Excel 取込・出力 | [Central](https://repo.maven.apache.org/maven2/org/apache/poi/poi/maven-metadata.xml) |
| 親 | commons-csv | 1.14.1 | 1.14.1 | 1.14.1 | 据置 | 引用・改行 | [Central](https://repo.maven.apache.org/maven2/org/apache/commons/commons-csv/maven-metadata.xml) |
| 親 | commons-lang3 | 3.21.0 | 3.22.0 | 3.21.0 | 3.22 保留 | Boot 管理 | [Central](https://repo.maven.apache.org/maven2/org/apache/commons/commons-lang3/maven-metadata.xml) |
| 間接 | commons-io | 2.22.0 | 2.22.0 | 2.22.0 | 競合あり | ファイル入出力 | [Central](https://repo.maven.apache.org/maven2/commons-io/commons-io/maven-metadata.xml) |
| 親 | okhttp-jvm | 5.5.1 | 5.5.1 | 5.5.1 | 据置 | HTTP 連携 | [Central](https://repo.maven.apache.org/maven2/com/squareup/okhttp3/okhttp-jvm/maven-metadata.xml) |
| 間接 | kotlin-stdlib | 2.4.21 | 2.5.0 | 2.4.21 | 2.5 保留 | Boot 管理、OkHttp と確認 | [Central](https://repo.maven.apache.org/maven2/org/jetbrains/kotlin/kotlin-stdlib/maven-metadata.xml) |
| 間接 | JetBrains annotations | 13.0 | 26.1.0 | 親に追従 | 競合あり | 依存経路を再照合 | [Central](https://repo.maven.apache.org/maven2/org/jetbrains/annotations/maven-metadata.xml) |
| テスト | json-schema-validator | 2.0.0 | 3.0.9 | 3.0.9 | Jackson 3 が必要 | ApiContract の型と検証違反一覧 | [Central](https://repo.maven.apache.org/maven2/com/networknt/json-schema-validator/maven-metadata.xml) |
| テスト | jsoup | 1.23.2 | 1.24.1 | 1.24.1 | HTML 解析 | Dashboard の DOM 検査 | [Central](https://repo.maven.apache.org/maven2/org/jsoup/jsoup/maven-metadata.xml) |
| テスト | archunit | 1.5.1 | 1.5.1 | 1.5.1 | 据置 | 全層で配置検査 | [Central](https://repo.maven.apache.org/maven2/com/tngtech/archunit/archunit/maven-metadata.xml) |
| テスト | h2 | 2.5.252 | 2.6.260 | 2.5.252 | 2.6 保留 | Boot 管理、テスト SQL | [Central](https://repo.maven.apache.org/maven2/com/h2database/h2/maven-metadata.xml) |
| テスト | testcontainers-mysql | 2.0.5 | 2.0.5 | 2.0.5 | 据置 | Docker 実機と専用 MySQL | [Central](https://repo.maven.apache.org/maven2/org/testcontainers/testcontainers-mysql/maven-metadata.xml) |
| テスト | junit-jupiter | 6.1.3 | 6.1.3 | 6.1.3 | 据置 | Platform と整合 | [Central](https://repo.maven.apache.org/maven2/org/junit/jupiter/junit-jupiter/maven-metadata.xml) |
| テスト | mockito-core | 5.24.0 | 5.25.0 | 5.24.0 | 5.25 保留 | Boot 管理、JDK エージェント | [Central](https://repo.maven.apache.org/maven2/org/mockito/mockito-core/maven-metadata.xml) |
| テスト | assertj-core | 3.27.7 | 3.27.7 | 3.27.7 | 据置 | 既存の厳密な比較 | [Central](https://repo.maven.apache.org/maven2/org/assertj/assertj-core/maven-metadata.xml) |
| 間接 | OGNL（MyBatis 内） | 3.4.4 | 3.4.19 | 3.4.18 | 同梱版差 | MyBatis 3.5.20 経由 | [公式](https://repo.maven.apache.org/maven2/ognl/ognl/maven-metadata.xml) |
| 間接 | Micrometer core | 1.18.0 | 1.18.1 | 1.18.1 | 要回帰 | Actuator の監視結果 | [公式](https://repo.maven.apache.org/maven2/io/micrometer/micrometer-core/maven-metadata.xml) |

### Maven Plugin と品質検証

[ha-pom の POM](../../../../ha-pom/pom.xml)に加え、[API](../../../../ha-api/.mvn/wrapper/maven-wrapper.properties)・[Dashboard](../../../../ha-dashboard/.mvn/wrapper/maven-wrapper.properties)の Wrapper と Batch・管理 API の旧起動スクリプトを照合した。後者の 0.5.6 は起動用 JAR のフォールバック版で、Maven 本体の解決版は未確認。検証スクリプトは PATH の mvn を使う。

「既定」「管理」は Windows の Maven 3.9.11 で得た実効 POM の値。新しい Maven で再取得し、暗黙の Plugin を一斉に明示依存へ変えない。実効 POM の管理値と CLI から起動した調査専用 Plugin の版は区別する。

| 分類 | 対象 | 現行版 | 最新安定版 | 採用予定版 | 破壊的変更 | 対応方針 | 公式URL |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 親 | maven-compiler-plugin | 3.11.0 | 3.16.0 | 3.16.0 | 要確認 | release 25 と注釈処理 | [Central](https://repo.maven.apache.org/maven2/org/apache/maven/plugins/maven-compiler-plugin/maven-metadata.xml) |
| 親 | maven-resources-plugin | 3.3.1 | 3.5.0 | 3.5.0 | 要確認 | local / dev のフィルタリング | [Central](https://repo.maven.apache.org/maven2/org/apache/maven/plugins/maven-resources-plugin/maven-metadata.xml) |
| 親 | maven-clean-plugin | 3.3.1 | 3.5.0 | 3.5.0 | 要確認 | Windows のファイル使用中エラー | [Central](https://repo.maven.apache.org/maven2/org/apache/maven/plugins/maven-clean-plugin/maven-metadata.xml) |
| 親 | maven-assembly-plugin | 3.7.1 | 3.8.0 | 3.8.0 | 要確認 | 配布物・ファイル名 | [Central](https://repo.maven.apache.org/maven2/org/apache/maven/plugins/maven-assembly-plugin/maven-metadata.xml) |
| 親 | exec-maven-plugin | 3.5.0 | 3.8.0 | 3.8.0 | 要確認 | npm と JavaQualityGate の終了値 | [Central](https://repo.maven.apache.org/maven2/org/codehaus/mojo/exec-maven-plugin/maven-metadata.xml) |
| 親 | jacoco-maven-plugin | 0.8.14 | 0.8.16 | 0.8.16 | 計測差 | 行・分岐下限を維持 | [Central](https://repo.maven.apache.org/maven2/org/jacoco/jacoco-maven-plugin/maven-metadata.xml) |
| 親 | maven-checkstyle-plugin | 3.6.0 | 3.6.0 | 3.6.0 | 据置 | 本体との連携 | [Central](https://repo.maven.apache.org/maven2/org/apache/maven/plugins/maven-checkstyle-plugin/maven-metadata.xml) |
| 解析 | checkstyle | 14.5.0 | 14.6.0 | 14.6.0 | 規則差 | 指摘差分を確認 | [Central](https://repo.maven.apache.org/maven2/com/puppycrawl/tools/checkstyle/maven-metadata.xml) |
| 親 | spotbugs-maven-plugin | 4.10.5.0 | 4.10.5.0 | 4.10.5.0 | 据置 | 本体 4.10.5 の指摘差分 | [Central](https://repo.maven.apache.org/maven2/com/github/spotbugs/spotbugs-maven-plugin/maven-metadata.xml) |
| DB | flyway-maven-plugin | 13.13.0 | 13.15.0 | 13.15.0 | 実行時と別系列 | 専用 MySQL で履歴互換を確認 | [Central](https://repo.maven.apache.org/maven2/org/flywaydb/flyway-maven-plugin/maven-metadata.xml) |
| 既定 | maven-surefire-plugin | 3.2.5 | 3.7.0 | 3.7.0 | JUnit Platform | 親で固定を検討、検出件数とタグ | [Central](https://repo.maven.apache.org/maven2/org/apache/maven/plugins/maven-surefire-plugin/maven-metadata.xml) |
| 未使用 | maven-failsafe-plugin | - | 3.7.0 | 導入なし | 対象外 | IT は既存手順、親に実行定義なし | [Central](https://repo.maven.apache.org/maven2/org/apache/maven/plugins/maven-failsafe-plugin/maven-metadata.xml) |
| 既定 | maven-jar-plugin | 3.4.1 | 3.5.1 | 3.5.1 | 成果物差 | 再パッケージ前の JAR 検査 | [Central](https://repo.maven.apache.org/maven2/org/apache/maven/plugins/maven-jar-plugin/maven-metadata.xml) |
| 既定 | maven-install-plugin | 3.1.2 | 3.2.0 | Maven 付属 | 既定値差 | ローカル導入時のみ | [Central](https://repo.maven.apache.org/maven2/org/apache/maven/plugins/maven-install-plugin/maven-metadata.xml) |
| 既定 | maven-deploy-plugin | 3.1.2 | 3.2.0 | Maven 付属 | 既定値差 | 配布は行わない | [Central](https://repo.maven.apache.org/maven2/org/apache/maven/plugins/maven-deploy-plugin/maven-metadata.xml) |
| 既定 | maven-site-plugin | 3.12.1 | 3.22.0 | Maven 付属 | 既定値差 | 未実行 | [Central](https://repo.maven.apache.org/maven2/org/apache/maven/plugins/maven-site-plugin/maven-metadata.xml) |
| 管理 | maven-antrun-plugin | 3.1.0 | 3.2.0 | Maven 付属 | 既定値差 | 管理のみ | [Central](https://repo.maven.apache.org/maven2/org/apache/maven/plugins/maven-antrun-plugin/maven-metadata.xml) |
| 管理 | maven-dependency-plugin | 3.7.0 | 3.11.0 | Maven 付属 | 出力差 | tree を再比較 | [Central](https://repo.maven.apache.org/maven2/org/apache/maven/plugins/maven-dependency-plugin/maven-metadata.xml) |
| 管理 | maven-release-plugin | 3.0.1 | 3.3.1 | Maven 付属 | 既定値差 | 管理のみ | [Central](https://repo.maven.apache.org/maven2/org/apache/maven/plugins/maven-release-plugin/maven-metadata.xml) |

[SpotBugs 本体](https://repo.maven.apache.org/maven2/com/github/spotbugs/spotbugs/maven-metadata.xml) は Plugin の POM で 4.10.5、最新も 4.10.5。JDK 25 上で現行の解析一式が動作した。Maven 3.9.11 の起動時には Guice 5.1.0 からの sun.misc.Unsafe 廃止予定警告が出る。Maven 更新後も残るか確認する。検証用 [test.sh](../../../../ha-tools/scripts/verification/test.sh#L90) の JaCoCo 0.8.14 はログ解析の入力例で、実行版の指定ではない。更新後も [JaCoCo の Java 対応](https://www.jacoco.org/jacoco/trunk/doc/changes.html)と実際の class 読込を確認する。候補 POM の Maven 前提は [Compiler](https://repo.maven.apache.org/maven2/org/apache/maven/plugins/maven-compiler-plugin/3.16.0/maven-compiler-plugin-3.16.0.pom)・JAR・Exec が 3.9.16、Resources が 3.9.12、Assembly が 3.9.11、Clean が 3.9.9、[Surefire](https://repo.maven.apache.org/maven2/org/apache/maven/surefire/surefire/3.7.0/surefire-3.7.0.pom) の prerequisite は 3.9.0。ローカル 3.9.11 のまま全候補を投入しない。

### Java の互換性と見送り理由

1. [Boot 4.2.0 の要件](https://docs.spring.io/spring-boot/system-requirements.html)は Java 17～27、Framework 7.1.0 以上、Maven 3.6.3 以上。25 LTS を維持する。[4.2.1](https://github.com/spring-projects/spring-boot/releases/tag/v4.2.1) は gRPC reflection の既定が無効。該当するサーバー定義は見つからない。[4.2 の廃止予定](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.2-Release-Notes)にある RestTemplate は本番 Java に該当なし。既存 RestClient のエラー変換、Security 7.2 のメソッド認可、Batch 6.1 の再実行・重複送信を検証する。
2. [Starter 4.1.0 の親 POM](https://repo.maven.apache.org/maven2/org/mybatis/spring/boot/mybatis-spring-boot/4.1.0/mybatis-spring-boot-4.1.0.pom) は Boot 4.1.0、MyBatis 3.5.19、MyBatis-Spring 4.1.0。[開発ブランチ](https://github.com/mybatis/spring-boot-starter#requirements)の Boot 4.2 対応をリリース済み 4.1.0 の保証と混同しない。現行 Boot 4.2.0 での検証結果は後述。まず修正済み 3.5 系を解決する Starter の有無を再照会し、なければ Boot BOM 外の MyBatis 本体のみ 3.5.20 を候補にする。[3.6.0](https://github.com/mybatis/mybatis-3/releases/tag/mybatis-3.6.0) は Java 11 以上を満たすが、Starter の対象系列を外れるため保留。Mapper XML、動的 SQL、バッチの queryId とコミット境界を比較する。
3. [networknt 3 系](https://github.com/networknt/json-schema-validator) は Java 17 以上と Jackson 3 を要求する。現行はテストの [ApiContract](../../../../ha-api/src/test/java/jp/co/ha/api/ApiContract.java) が `com.fasterxml.jackson.databind` の JsonNode / ObjectNode を使い、本番は `tools.jackson.databind`。3 系移行時は SchemaRegistry、YAML 読込、Draft 2020-12 とエラーの検証をまとめて移す。annotations の共有と databind の二系列を区別する。
4. [Connector/J 26.10](https://dev.mysql.com/doc/connector-j/en/connector-j-versions.html) と MySQL 9.7 を組み合わせる。Flyway は [MySQL 拡張](https://documentation.red-gate.com/flyway/reference/database-driver-reference/mysql)が必要。Boot 4.2.1 の実行時は 12.11.0、[ha-db](../../../../ha-db/pom.xml) の手動 Plugin は別系列。13 系を本番 classpath に強制しない。専用 DB で現行履歴を使う validate、空のテストスキーマへの migrate、再実行と互換性を確認する。9.7.4.1 と両 Flyway 系列の完全な公式互換保証は未確認。
5. ツリーで `commons-io` 2.20.0 は 2.22.0 に、JetBrains annotations 17.0.0（test 要求）は 13.0 に競合解決された。Netty は SDK 経路の 4.1.138.Final 要求に対して 4.2.20.Final。更新後は同じ verbose ツリーで競合、降格、実行時の欠落を再確認する。選択版だけを見て除外しない。

## Python

「両 API」は Track と計算 API の開発用。計算 API に本番用 requirements はなく、boto3 を使うのは Track。Lambda 同梱 SDK のパッチ版は未確認。固定ファイルを持たない推移依存は、採用時に親の制約を再解決する。

| 分類 | 対象 | 現行版 | 最新安定版 | 採用予定版 | 破壊的変更 | 対応方針 | 公式URL |
| --- | --- | --- | --- | --- | --- | --- | --- |
| Track | Django | 5.2.20 | 6.1.4 | 5.2.20 LTS | 6.1 で login 変更 | 下記の比較で 3.14 と維持 | [公式](https://www.djangoproject.com/download/) |
| Track | djangorestframework | 3.18.3 | 3.18.3 | 3.18.3 | 据置 | 署名・Serializer・応答 | [PyPI](https://pypi.org/project/djangorestframework/) |
| Track | gunicorn | 26.2.0 | 27.0.1 | 27.0.1 | HTTP 400 の条件変更 | WSGI と転送ヘッダー | [PyPI](https://pypi.org/project/gunicorn/) |
| Track | boto3 | 1.43.114 | 1.45.10 | 1.45.10 | SDK の既定値に注意 | DynamoDB Local | [PyPI](https://pypi.org/project/boto3/) |
| 両 API | coverage | 7.13.5 | 7.18.1 | 7.18.1 | 計測差 | 下限・XML | [PyPI](https://pypi.org/project/coverage/) |
| 両 API | ruff | 0.17.1 | 0.17.8 | 0.17.8 | 規則差 | 設定ごとに check / format | [PyPI](https://pypi.org/project/ruff/) |
| 環境 | pip | 26.2.1 / 26.3 | 26.3.1 | 26.3.1 | 解決差 | 一時 venv で再構築 | [PyPI](https://pypi.org/project/pip/) |
| 検査 | pip-audit | 2.10.1 | 2.10.1 | 2.10.1 | 据置 | 監査用 venv を分離 | [PyPI](https://pypi.org/project/pip-audit/) |
| DB | openpyxl | 3.1.5 | 3.1.5 | 3.1.5 | 据置 | Excel 読込 | [PyPI](https://pypi.org/project/openpyxl/) |
| DB | defusedxml | 0.7.1 | 0.7.1 | 0.7.1 | 据置 | DTD 拒否 | [PyPI](https://pypi.org/project/defusedxml/) |
| DB | et_xmlfile | 2.0.0 | 2.0.0 | 2.0.0 | 据置 | Excel 入出力 | [PyPI](https://pypi.org/project/et_xmlfile/) |
| DB | Jinja2 | 3.1.6 | 3.1.6 | 3.1.6 | 据置 | SQL 生成 | [PyPI](https://pypi.org/project/Jinja2/) |
| DB | MarkupSafe | 3.0.4 | 3.0.4 | 3.0.4 | 据置 | テンプレート | [PyPI](https://pypi.org/project/MarkupSafe/) |
| API 試験 | pytest | 9.1.1 | 9.2.0 | 9.2.0 | 要回帰 | 収集件数・fixture | [PyPI](https://pypi.org/project/pytest/) |
| API 試験 | requests | 2.34.2 | 2.34.2 | 2.34.2 | 据置 | TLS と API キー | [PyPI](https://pypi.org/project/requests/) |
| API 試験 | certifi | >=2026.10.19 → 2026.11.20 | 2026.11.20 | 2026.11.20 | CA 差 | 下限を維持して再解決 | [PyPI](https://pypi.org/project/certifi/) |
| 間接 | botocore | 1.43.127 | 1.45.10 | 1.45.10 | SDK 差 | boto3 の制約で解決 | [PyPI](https://pypi.org/project/botocore/) |
| 間接 | python-dateutil | 2.9.0.post0 | 4.0.0 | 4.0.0 候補 | 日時変換 | SDK 更新後に再解決 | [PyPI](https://pypi.org/project/python-dateutil/) |

- [Django の比較](https://www.djangoproject.com/download/)では 5.2.20 LTS は延長サポートが 2028 年4月まで、6.1.4 は通常サポートが 2027 年4月、延長が同年12月まで。Track は保守期間が長い 5.2 の最新修正を優先し、次期 LTS 正式公開時に再評価する。[Python 対応](https://docs.djangoproject.com/en/6.1/faq/install/)は 5.2 が 3.14 まで、6.1.3 以降は 3.15 も対象。[DRF 3.18.3](https://github.com/encode/django-rest-framework/blob/3.18.3/docs/index.md) は両 Django 系列・Python 3.14 / 3.15 をサポートする。
- [Django 6.1](https://docs.djangoproject.com/en/6.1/releases/6.1/#features-removed-in-6-1) の `finders.find(all=...)`、login 時の暗黙の利用者補完は廃止。Track の直接呼び出しは見つからない。将来は settings、独自認証、URL、Middleware を警告有効で確認する。[Gunicorn 27](https://github.com/benoitc/gunicorn/releases/tag/27.0.0) は不適切な Transfer-Encoding を 400 にする。正常な署名付き POST と異常応答を Linux 上で確認する。
- 現行 boto3 は botocore 1.43.114 以上 1.44 未満、実測 1.43.127。そこから python-dateutil 3 未満を要求する。[boto3 1.45.10](https://pypi.org/pypi/boto3/1.45.10/json) は botocore 1.45.10 以上 1.46 未満で、[botocore 1.45.10](https://pypi.org/pypi/botocore/1.45.10/json) が dateutil 5 未満を許すため更新後に 4 系を検証する。今回の他の解決値は [asgiref](https://pypi.org/project/asgiref/) 3.14.0、[sqlparse](https://pypi.org/project/sqlparse/) 0.6.1、[s3transfer](https://pypi.org/project/s3transfer/) 0.19.5、[jmespath](https://pypi.org/project/jmespath/) 1.1.0、[urllib3](https://pypi.org/project/urllib3/) 2.8.1、tzdata 2026.6、six 1.17.0。API 試験の requests は同じ urllib3、idna 3.22、charset-normalizer 3.5.3 を解決した。
- [Python 3.15](https://docs.python.org/3.15/whatsnew/3.15.html) と 3.14 の差は、日時・数値変換、CSV / Excel、標準ライブラリの廃止警告を優先する。Lambda の `FunctionRuntime` は Default と AllowedValues がともに 3.14。変更時は両方と計算 API の `ruff.toml`（現在 py314）を合わせる。Track は py314 を継続する。

## フロントエンド

「画面」は ha-dashboard、「管理」は ha-root-front。複数の値は分類欄の順。全 UI 行の順序は画面 / 管理 / Docs。3 つの lock の packages はルートを除きそれぞれ 179 / 747 / 949 エントリ。OS ごとの任意依存を含むためインストール実数とは区別する。直接依存と開発依存は全項目で `npm ls` と lock の解決版が一致した。

| 分類 | 対象 | 現行版 | 最新安定版 | 採用予定版 | 破壊的変更 | 対応方針 | 公式URL |
| --- | --- | --- | --- | --- | --- | --- | --- |
| npm | npm | 11.12.1 | 12.2.3 | 12.2.3 | view JSON 変更 | Node 同梱版と区別 | [公式](https://github.com/npm/cli/releases/tag/v12.0.0) |
| Docs・管理 | nuxt | ^4.7.1 → 4.7.1 / 4.7.1 | 4.7.1 | 4.7.1 | 据置 | Nitro の間接依存を更新 | [npm](https://www.npmjs.com/package/nuxt) |
| Docs・管理 | vue | ^3.5.48 → 3.5.48 / 3.5.48 | 3.5.48 | 3.5.48 | 据置 | SFC・リアクティビティ | [npm](https://www.npmjs.com/package/vue) |
| Docs・管理 | vuetify | ^4.3.0 → 4.3.0 / 4.3.0 | 4.4.2 | 4.4.2 | レイアウト差 | テーマ・入力・レスポンシブ | [npm](https://www.npmjs.com/package/vuetify) |
| Docs | @nuxt/content | 3.17.1 | 3.17.1 | 3.17.1 | 据置 | SQLite・検索・ダンプ | [npm](https://www.npmjs.com/package/@nuxt/content) |
| Docs | vuetify-nuxt-module | ^0.19.5 → 0.19.5 | 0.19.5 | 0.19.5 | RC 除外 | 安定版のみ | [npm](https://www.npmjs.com/package/vuetify-nuxt-module) |
| Docs・管理 | @mdi/font | ^7.4.47 → 7.4.47 / 7.4.47 | 7.4.47 | 7.4.47 | 据置 | アイコンの欠落検査 | [npm](https://www.npmjs.com/package/@mdi/font) |
| 管理 | axios | 1.22.0 | 1.23.0 | 1.23.0 | 要回帰 | Cookie・CSRF・エラー処理 | [npm](https://www.npmjs.com/package/axios) |
| 管理 | cross-env | 10.1.0 | 10.1.0 | 10.1.0 | 据置 | local / dev の分離 | [npm](https://www.npmjs.com/package/cross-env) |
| Docs・管理 | dompurify | ^3.5.0 → 3.5.0 / 3.5.0 | 3.5.2 | 3.5.2 | 許可属性の差 | SVG・HTML の無害化 | [npm](https://www.npmjs.com/package/dompurify) |
| Docs | mermaid | ^12.2.0 → 12.2.0 | 13.0.0 | 13.0.0 | 描画基盤刷新 | 遅延読込、図、厳格な安全設定 | [npm](https://www.npmjs.com/package/mermaid) |
| Docs | postcss | ^8.5.31 → 8.5.34 | 8.5.35 | 8.5.35 | 要回帰 | CSS 生成 | [npm](https://www.npmjs.com/package/postcss) |
| Docs・管理 | sass | ~1.106.1 → 1.106.1 / 1.101.0 | 2.3.0 | 1.109.0 | 2 で旧 JS API 廃止 | MDI・Vuetify の SCSS | [npm](https://www.npmjs.com/package/sass) |
| Docs | commander | ^15.0.0 → 15.0.0 | 15.1.0 | 15.1.0 | CLI 引数 | 画面キャプチャの check | [npm](https://www.npmjs.com/package/commander) |
| 画面 | @alpinejs/csp | 3.17.6 | 3.17.6 | 3.17.6 | 据置 | CSP と入力補助 | [npm](https://www.npmjs.com/package/@alpinejs/csp) |
| 画面 | chart.js | 4.6.3 | 4.6.4 | 4.6.4 | 要回帰 | グラフ遅延ロード | [npm](https://www.npmjs.com/package/chart.js) |
| 画面 | lucide | 1.94.0 | 1.97.0 | 1.97.0 | 要回帰 | 使用アイコンの出力 | [npm](https://www.npmjs.com/package/lucide) |
| 画面 | mailcheck | cbc33a6 → 1.1.2 | 1.1.2 (GitHub) / 1.1.1 (npm) | 固定 SHA | 配布元差 | 後述の SHA を維持 | [公式](https://github.com/mailcheck/mailcheck/releases) |
| 画面 | tailwindcss | 4.3.5 | 4.3.5 | 4.3.5 | 据置 | プラグインと同版 | [npm](https://www.npmjs.com/package/tailwindcss) |
| 画面 | @tailwindcss/vite | 4.3.5 | 4.3.5 | 4.3.5 | 据置 | Vite 8 対応 | [npm](https://www.npmjs.com/package/@tailwindcss/vite) |
| 画面 | vite | 8.4.4 | 8.4.6 | 8.4.6 | 要回帰 | マニフェストと Thymeleaf | [npm](https://www.npmjs.com/package/vite) |
| 画面 | @types/node | 24.19.5 | 26.6.12 | 26.6.12 | 型定義の差 | Node 26 と同時 | [npm](https://www.npmjs.com/package/@types/node) |
| 画面・管理 | typescript | 6.0.3 / ^6.0.3 → 6.0.3 | 7.1.2 | 6.0.3 | 7 系保留 | lint の peer 上限 | [npm](https://www.npmjs.com/package/typescript) |
| 画面 | typescript-eslint | 8.76.0 | 8.79.0 | 8.79.0 | 規則差 | TS 6 を維持 | [npm](https://www.npmjs.com/package/typescript-eslint) |
| 画面 | @eslint/js | 10.0.1 | 10.0.1 | 10.0.1 | 据置 | ESLint 10 | [npm](https://www.npmjs.com/package/@eslint/js) |
| 画面・管理 | eslint | 10.17.0 / 10.16.0 | 10.17.0 | 10.17.0 | 規則差 | 既存抑制を増やさない | [npm](https://www.npmjs.com/package/eslint) |
| 管理 | eslint-plugin-vue | 10.13.0 | 10.14.0 | 10.14.0 | 規則差 | Vue SFC | [npm](https://www.npmjs.com/package/eslint-plugin-vue) |
| 管理 | vue-eslint-parser | 10.5.1 | 10.5.1 | 10.5.1 | 据置 | テンプレート解析 | [npm](https://www.npmjs.com/package/vue-eslint-parser) |
| 管理 | globals | 17.15.0 | 17.15.1 | 17.15.1 | 定義差 | ブラウザーと Node | [npm](https://www.npmjs.com/package/globals) |
| 管理 | vue-tsc | 3.3.13 | 3.4.5 | 3.4.5 | 型診断差 | Nuxt typecheck | [npm](https://www.npmjs.com/package/vue-tsc) |
| 管理 | @nuxt/test-utils | 4.3.4 | 4.5.0 | 4.5.0 | 環境差 | Nuxt 4 と Vitest 5 | [npm](https://www.npmjs.com/package/@nuxt/test-utils) |
| 管理 | @vue/test-utils | 2.6.0 | 2.6.0 | 2.6.0 | 据置 | フォーム再描画 | [npm](https://www.npmjs.com/package/@vue/test-utils) |
| 管理 | vitest | 5.0.5 | 5.1.2 | 5.1.2 | 実行差 | 失敗・再試行ケース | [npm](https://www.npmjs.com/package/vitest) |
| 管理 | @vitest/coverage-v8 | 5.0.5 | 5.1.2 | 5.1.2 | 計測差 | Vitest と同版 | [npm](https://www.npmjs.com/package/@vitest/coverage-v8) |
| 管理 | happy-dom | 21.0.4 | 21.0.4 | 21.0.4 | 据置 | DOM テスト | [npm](https://www.npmjs.com/package/happy-dom) |
| 画面・管理 | @playwright/test | 1.65.2 | 1.66.1 | 1.66.1 | ブラウザー更新 | 3 エンジンと画像比較 | [npm](https://www.npmjs.com/package/@playwright/test) |

### 間接依存と overrides

| 分類 | 対象 | 現行版 | 最新安定版 | 採用予定版 | 破壊的変更 | 対応方針 | 公式URL |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 全 UI | minimatch | 11.0.19 / 11.0.10 / 11.0.10・11.0.23 | 11.0.31 | 11.0.31 | 照合結果差 | 全経路を再解決 | [公式](https://www.npmjs.com/package/minimatch) |
| 管理・Docs | node-forge | 1.4.5 | 1.6.0 | 1.6.0 | 検証差 | listhen から再解決 | [公式](https://www.npmjs.com/package/node-forge) |
| 管理・Docs | tar | 8.0.2 | 8.2.3 | 8.2.3 | 展開差 | @mapbox/node-pre-gyp の固定を見直す | [公式](https://www.npmjs.com/package/tar) |
| 管理・Docs | readdir-glob | 4.0.0 | 4.0.1 | 4.0.1 | 要回帰 | archiver 固定を再評価 | [公式](https://www.npmjs.com/package/readdir-glob) |
| 管理 | editorconfig | 4.0.3 | 4.0.3 | 4.0.3 | 据置 | js-beautify 経由 | [公式](https://www.npmjs.com/package/editorconfig) |
| 管理・Docs | glob | 14.0.7 | 15.0.20 | 親制約内、現行 14.0.7 | 15 系保留 | 管理は js-beautify 固定、Docs は間接 | [公式](https://www.npmjs.com/package/glob) |
| Docs | zod | 4.6.7 | 4.6.7 | 4.6.7 | 据置 | @nuxt/content 固定 | [公式](https://www.npmjs.com/package/zod) |
| Docs | langium | 4.4.0 指定、lock に無し | 4.5.0 | 経路なしなら削除 | 親変更時に再出現 | Mermaid 更新後に再判定 | [公式](https://www.npmjs.com/package/langium) |
| Docs | lodash-es | ^4.18.1 → 4.18.1 | 4.18.1 | 4.18.1 | 据置 | 固定の必要性を再確認 | [公式](https://www.npmjs.com/package/lodash-es) |
| Docs | uuid | ^14.0.3 → 14.0.3 | 14.0.3 | 14.0.3 | 据置 | 同上 | [公式](https://www.npmjs.com/package/uuid) |
| 管理・Docs | nitropack | 2.14.0 | 2.14.0 | 2.14.0 | 据置 | 静的出力と開発サーバー | [公式](https://www.npmjs.com/package/nitropack) |
| 管理・Docs | Vite（間接） | 8.4.4 / 8.4.1 | 8.4.6 | 8.4.6 候補 | 要回帰 | @nuxt/vite-builder 4.7.1 の範囲内 | [公式](https://www.npmjs.com/package/vite) |
| 全 UI | rolldown | 1.5.1 / 1.3.4・1.5.1 / 1.3.4 | 1.6.0 | 親制約内で 1.6.0 | ネイティブ差 | 各 OS で ci | [公式](https://www.npmjs.com/package/rolldown) |
| 管理・Docs | rollup | 4.69.3 | 5.2.1 | 親制約内で 4 系 | 5 系保留 | Nitro 等の要求を優先 | [公式](https://www.npmjs.com/package/rollup) |
| 管理・Docs | esbuild | 0.28.2 / 0.25.12・0.28.2 | 0.28.2 | 親制約内で 0.28.2 | 0.x 系差 | 複数経路を強制統一しない | [公式](https://www.npmjs.com/package/esbuild) |

- [Nuxt 4.7.1](https://registry.npmjs.org/nuxt/4.7.1) と Docs の engines は Node 22.22.3 以上の 22 系、24.15.0 以上の 24 系、または 26 以上。管理の package.json に engines / packageManager はない。Node 26.15.1 同梱 npm は [11.21.3](https://nodejs.org/dist/index.json)。12.2.3 は別途指定する。[npm 12](https://github.com/npm/cli/releases/tag/v12.0.0) は `npm view --json` の単数値も配列化する。監査スクリプトの JSON 解釈・異常時の終了値も実測する。
- Nuxt の Vue 要求は ^3.5.46。[Vuetify 4.4.2](https://registry.npmjs.org/vuetify/4.4.2) は Vue ^3.5.0 を許す。Docs の [vuetify-nuxt-module](https://registry.npmjs.org/vuetify-nuxt-module) は latest が 1.0.0-rc.9 のため 0.19.5 を維持し、Vuetify 更新後の描画を実測する。両 nuxt.config の compatibilityDate は 2026-04-28。依存更新だけで日付を進めない。
- [typescript-eslint 8.79.0](https://registry.npmjs.org/typescript-eslint/8.79.0) は TypeScript 4.8.4 以上 6.1 未満、ESLint 10 対応。TS 7 は lint・vue-tsc・Nuxt の全対応後に再検討。Docs の間接 TS は 5.9.3。[Vitest 5.1.2](https://registry.npmjs.org/vitest/5.1.2) は Vite 8 と同版の coverage-v8、[Nuxt Test Utils 4.5.0](https://registry.npmjs.org/@nuxt/test-utils/4.5.0) は Nuxt 4、Vitest 5、happy-dom 20.0.11 以上を許容する。
- [Tailwind Plugin 4.3.5](https://registry.npmjs.org/@tailwindcss%2fvite/4.3.5) は Vite 8 対応。[Dashboard](../../../../ha-dashboard/vite.config.ts) は既に rolldownOptions を使用。出力名と自作 generateBundle の順序を検証する。[Vite 8.4.6](https://registry.npmjs.org/vite/8.4.6) の Sass peer は ^1.70.0。[Sass 2](https://sass-lang.com/documentation/breaking-changes/) の旧 JS API 廃止と色関数削除は peer 解消後に検証。[Mermaid 13](https://github.com/mermaid-js/mermaid/releases/tag/mermaid%4013.0.0) は図ごとのプラグインに再編。描画・暗色テーマ・SVG の無害化を [Mermaid.vue](../../../components/Mermaid.vue) と静的配信で確認する。
- [mailcheck の SHA](https://github.com/mailcheck/mailcheck/commit/cbc33a6f1af79c70f8d4a0dfc0b0140b7cd5f9cf) は [1.1.2 タグより後](https://github.com/mailcheck/mailcheck/compare/1.1.2...cbc33a6f1af79c70f8d4a0dfc0b0140b7cd5f9cf)で本体にも差がある。npm 1.1.1 への降格や 2.0.0-beta.2 への切替はしない。次の安定版でメール入力候補の一致を確認する。
- overrides は上位パッケージ更新後に1件ずつ外した場合の lock、peer、監査、テストを比較。修正済みになる場合だけ削除する。`--force`、`--legacy-peer-deps`、一括の audit fix は使わない。

## コンテナ・IaC・開発ツール

| 分類 | 対象 | 現行版 | 最新安定版 | 採用予定版 | 破壊的変更 | 対応方針 | 公式URL |
| --- | --- | --- | --- | --- | --- | --- | --- |
| ビルド | maven | 3.10-eclipse-temurin-25-alpine | 3.10.3-eclipse-temurin-25-alpine | 3.10.3-eclipse-temurin-25-alpine | 既定 Plugin | Java 4 本、開発用も確認 | [公式](https://hub.docker.com/_/maven/tags) |
| 配布 | eclipse-temurin | 25-jre-alpine-3.24 | 25-jre-alpine-3.24（確認分） | 25-jre-alpine-3.24 | 3.25 タグなし | 再取得して JRE パッチと digest 確認 | [公式](https://hub.docker.com/_/eclipse-temurin/tags) |
| 資材 | node | 24.15.0-alpine / 24-alpine3.25 | 26.15.1-alpine3.25 | 26.15.1-alpine3.25 | musl・ネイティブ依存 | コピー先の共有ライブラリ検査 | [公式](https://hub.docker.com/_/node/tags) |
| Track | python | 3.14.11-alpine3.25 | 3.15.3-alpine3.25 | 3.14.11-alpine3.25 | Django 上限 | pip check 後に pip を除去する構成を維持 | [公式](https://hub.docker.com/_/python/tags) |
| OS | Alpine Linux | 3.24 / 3.25 | 3.25.1 / 3.24.4 | 管理 3.25.1、他は親タグ準拠 | musl と apk 差 | 取得日のパッケージを再検査 | [公式](https://alpinelinux.org/releases/) |
| 実行 | Docker Engine / CLI | 29.10.2 | 29.10.2 | 29.10.2 | 据置 | Testcontainers と確認 | [公式](https://github.com/moby/moby/releases) |
| 実行 | Docker Compose | 5.8.1 | 5.8.1 | 5.8.1 | 据置 | ルートで config | [公式](https://github.com/docker/compose/releases) |
| IaC | Terraform CLI | 1.17.3（PATH は 1.16.2） | 1.17.3 | 1.17.3 | 完全一致 | 検証済み CLI を選択 | [公式](https://github.com/hashicorp/terraform/releases) |
| IaC | hashicorp/aws | 6.75.0 | 6.75.0 | 6.75.0 | 据置 | 両基盤で一致 | [公式](https://registry.terraform.io/providers/hashicorp/aws/6.75.0/docs) |
| 解析 | TFLint | 0.66.0（実測） | 0.66.0 | 0.66.0 | 規則差 | 同梱 terraform 0.17.0 | [公式](https://github.com/terraform-linters/tflint/releases) |
| 検査 | Trivy | 0.77.0 | 0.77.0 | 0.77.0 | DB は可変 | 固定 SHA256 と DB 更新日時を確認 | [公式](https://github.com/aquasecurity/trivy/releases) |
| Actions | checkout | 7.0.1 | 7.0.1 | 7.0.1 | 据置 | SHA 3d3c42e… | [公式](https://github.com/actions/checkout/releases) |
| Actions | setup-node | 7.2.0 | 7.2.0 | 7.2.0 | 据置 | SHA 8fccf15… | [公式](https://github.com/actions/setup-node/releases) |
| Actions | setup-python | 7.1.0 | 7.1.0 | 7.1.0 | 据置 | SHA 6d4fd22… | [公式](https://github.com/actions/setup-python/releases) |
| Actions | upload-artifact | 7.0.2 | 7.0.2 | 7.0.2 | 据置 | SHA cf430e0… | [公式](https://github.com/actions/upload-artifact/releases) |
| 開発 | awslabs.aws-documentation-mcp-server | latest | 1.2.8 | 1.2.8 候補 | 起動差 | uv tool run の起動を別途確認 | [公式](https://pypi.org/project/awslabs.aws-documentation-mcp-server/) |
| 開発 | @upstash/context7-mcp | 指定なし | 4.9.21 | 4.9.21 候補 | 起動差 | npx 解決を確認 | [公式](https://www.npmjs.com/package/@upstash/context7-mcp) |
| 開発 | @enokdev/springdocs-mcp | 指定なし | 1.4.1 | 1.4.1 候補 | 起動差 | npx 解決を確認 | [公式](https://www.npmjs.com/package/@enokdev/springdocs-mcp) |
| 開発 | @hypnosis/docker-mcp-server | 指定なし | 2.0.1 | 2.0.1 候補 | 起動差 | npx 解決を確認 | [公式](https://www.npmjs.com/package/@hypnosis/docker-mcp-server) |
| 開発 | hashicorp/terraform-mcp-server | latest | 1.4.1 | 1.4.1 候補 | 起動差 | Docker タグ対応を確認 | [公式](https://github.com/hashicorp/terraform-mcp-server/releases) |
| 開発 | uv | 0.13.8 | 0.14.0 | 0.14.0 候補 | ツール解決差 | 開発環境で確認 | [公式](https://github.com/astral-sh/uv/releases) |
| 開発 | Git for Windows | 2.51.0.windows.2 | 2.56.1.windows.2 | 2.56.1.windows.2 候補 | 改行・パス差 | Git Bash で検証 | [公式](https://github.com/git-for-windows/git/releases) |
| 開発 | Bash | Git 同梱 5.2.37 | 5.3 系、パッチ未確認 | 同梱版 | OS 差 | WSL でも再現 | [公式](https://ftp.gnu.org/gnu/bash/) |
| 開発 | Windows PowerShell | 5.1.26100.10248 | 別製品 PowerShell 7.7.1 | OS 付属を維持 | 別実行系 | プロジェクトによる版指定なし | [公式](https://github.com/PowerShell/PowerShell/releases) |

- Docker Hub で表の候補タグを確認。Temurin の 25-jre-alpine-3.25 は照会時 404。Dashboard 開発用では Node バイナリを Maven ステージへ、管理用は Alpine へコピーするため、musl・libstdc++・ネイティブモジュールを検証する。apk upgrade、追随タグ、ローカルのキャッシュで実際のパッチは変わる。新規ビルド時はベースの digest、java -version、node -v、OS 版を記録する。
- [MySQL 9.7.4.1](https://hub.docker.com/_/mysql/tags?name=9.7.4.1) はセキュリティ修正版。Compose と Testcontainers を同時に検証する。RDS は公開一覧にないパッチを tfvars に転記しない。RDS の 8.4 → 9.7 は公開経路だが今回は 9.7 系。権限を得た別作業でリージョンの ValidUpgradeTarget、停止時間、バックアップからの復元を確認する。[現構成](../../../../ha-infra/terraform/01_applications/modules/rds.tf)は即時適用・自動バックアップ保持0日。メジャー変更、再作成、データ移行は別 Issue とする。
- [01](../../../../ha-infra/terraform/01_applications/environments/dev/versions.tf)・[02](../../../../ha-infra/terraform/02_analytics/environments/dev/versions.tf) の dev と両 modules/variables.tf を同時に点検する。[.gitignore](../../../../ha-infra/terraform/.gitignore) で .terraform.lock.hcl は除外され、追跡版はない。独立コピーで backend 無効の初期化を行い、Provider の取得版と両ルートの検証を照合する。Athena engine version 3、CloudFront の TLSv1.2_2021 はサービス設定で、今回のツール更新から切り離す。
- [Actions](../../../../.github/workflows/security.yml) の現行版は固定 SHA への注釈。上流 release と比較し、更新時は完全 SHA を再検証する。[Codex のプロジェクト設定](../../../../.codex/config.toml)は [MCP 起動方式](https://developers.openai.com/codex/mcp/)と照合した。版未指定・latest の実際のキャッシュ版は未確認。開発者の環境に属する実行コマンドはアプリの更新と分け、固定化の要否を Phase 5 で判断する。OpenAI Docs はリモート URL でローカル版指定なし。

## 更新前の検証結果

[品質検証手順](../../../verification.md)の個別入口を実行した。WSL 側は Java と Node が PATH に無く Python 3.12.3。Windows 11 と Git Bash で実行し、Terraform は指定版の実行ファイルを選択した。レポートは Git 管理外で後続の再実行で上書きされる。

| 対象 | 実行内容 | 終了値と結果 |
| --- | --- | --- |
| Maven | effective-pom、dependency:tree、java.sh --all | 0。親を含む8プロジェクト。clean verify、JUnit 1,332 件成功、失敗・スキップ0。全7子の ArchitectureTest を確認。静的解析の新規0、既知99 |
| Dashboard | Java 検証内で npm ci、型、lint、Node テスト、Vite、監査 | 0。監査の Medium は残存 |
| Python | 3.14.10 で現行 requirements を解決し python.sh --all | 0。Ruff check・format、Django check 合格。Track 33 件、91%。計算 API 12 件、98%。失敗・スキップ0 |
| tools | Python 3.15.0 の別々の venv、db の unittest | 0。DB 21 件成功。Track と計算 API の共用、DB、API 試験の3環境で pip check 合格 |
| npm 3 件 | ls --depth=0、outdated --json | ls は全て 0。outdated は全て 1、画面7・管理13・Docs 7 項目。RC や SHA の違いを含むため更新件数に直接換算しない |
| 管理 | frontend.sh、npm run build | 0。ESLint、型、Vitest 236 件成功、失敗・スキップ0。行96.25%、分岐91.57%。local 本番ビルド成功 |
| Docs | npm test、npm run generate、node --test tests/static/output.test.mjs | すべて 0。単体61、配信物6 件成功 |
| 基盤 | terraform.sh --all、docker compose --project-directory . -f ha-tools/docker/docker-compose.yml config -q | 0。両基盤の fmt、init -backend=false、validate、dev・子 TFLint 合格。Compose 構文合格 |
| CD | ha-infra/cd/test_deploy_ecs.py、test_deploy_root_front.mjs | ともに 0。15 件と7件成功。配布は未実行 |

| Surefire / JaCoCo | 成功 | 行 | 分岐 | 既知の静的指摘 |
| --- | ---: | ---: | ---: | ---: |
| ha-common | 235 | 90.8% | 85.5% | 8 |
| ha-db | 108 | 99.2% | 100% | 0 |
| ha-business | 357 | 89.2% | 95.3% | 24 |
| ha-api | 90 | 100.0% | 100.0% | 0 |
| ha-root-api | 184 | 97.0% | 87.1% | 40 |
| ha-dashboard | 261 | 97.5% | 89.5% | 1 |
| ha-batch | 97 | 94.0% | 90.6% | 26 |

初回は ha-business の clean で停止（343 件通過後、終了1）。同一プロファイルで当該 clean と全体を再実行して成功した。管理の tests/nuxt/listEdits.test.mjs:93 は初回のみ 5 秒でタイムアウト（235/236、終了1）。同ファイル41件と全体が設定変更なしで成功。原因は未確定で、再発時はファイルの使用状況と並列負荷を記録する。サンドボックスでの子プロセス・一時ファイル制限を受けた検証は通常権限で再実行した。Compose はルート指定なしでは環境変数を解決できない。

## 監査結果

2026-12-30、対象モジュールの依存と構成を検査した。件数は npm が依存パッケージ単位、Trivy が検出単位。OSV は解決済み公開 Maven 座標のみで、Plugin 内部や再配置されたクラスを網羅しない。重複する結果は合算しない。C / H / M / L / 不明は Critical / High / Medium / Low / 重要度不明。終了値は検査入口ごとの値。

| 対象 | ツール | C | H | M | L | 不明 | 終了 | ローカルレポート |
| --- | --- | ---: | ---: | ---: | ---: | ---: | ---: | --- |
| Java 公開依存233座標 | [OSV querybatch](https://google.github.io/osv.dev/api/post-v1-querybatch/)・GHSA 照合 | 1 | 0 | 0 | 0 | 0 | 初回集計1、再照合0 | target/1440/osv-verified.json |
| 今回の API・管理 API・Dashboard・Batch の実行 JAR 各々 | Trivy 0.77.0 rootfs | 1 | 0 | 1 | 0 | 0 | 各1 | target/1440/rootfs-{モジュール}.json |
| ha-dashboard | npm audit | 0 | 0 | 1 | 0 | 0 | 0 | target/security/ha-dashboard.json |
| ha-root-front | npm audit | 0 | 2 | 1 | 8 | 0 | 1 | target/security/ha-root-front.json |
| ha-docs | npm audit | 0 | 2 | 1 | 8 | 0 | 1 | target/security/ha-docs.json |
| ha_track、ha-calc-api | pip-audit 2.10.1 | 0 | 0 | 0 | 0 | 0 | 0 | target/security/ の ha_track.json、ha-calc-api.json |
| DB、API 試験 | pip-audit 2.10.1 | 0 | 0 | 0 | 0 | 0 | 0 | target/security/ の ha-tools-db.json、ha-tools-ha-api-test.json |
| 01_applications | Trivy 0.77.0 config | 0 | 0 | 6 | 14 | 0 | 0 | target/security/01_applications.json |
| 02_analytics | 同上 | 0 | 0 | 0 | 1 | 0 | 0 | target/security/02_analytics.json |
| 計算 API | 同上 | 0 | 0 | 1 | 3 | 0 | 0 | target/security/cloudformation.json |
| ha-api、ha-batch、ha-root-api 各々 | Trivy 0.77.0 image | 1 | 0 | 1 | 0 | 0 | 各1 | target/1440/image-{モジュール}.json |
| ha-root-front | 同上 | 0 | 4 | 9 | 6 | 0 | 1 | target/1440/image-ha-root-front.json |
| ha-dashboard、ha-track 各々 | 同上 | 0 | 0 | 0 | 0 | 0 | 各0 | target/1440/image-{サービス}.json |

Trivy は 2026-12-30 更新の脆弱性 DB と Java DB を使用。単体ファイルに対する fs は終了0でも Results が空だったため無効とし、実行 JAR を1本ずつ置いた一時ディレクトリに `trivy rootfs --scanners vuln --pkg-types library --exit-code 1` を実行した。4本すべてで Tomcat 11.0.27 と OGNL 3.4.4 を検出した。

イメージは 12 月25日作成の既存 `work3g/<サービス>:local` 6 件の参考値。ID 先頭は API d7c224c78102、Batch 1eedcc611f2e、管理 API 8bdcf81eab85、管理 UI f75bddb9195d、Dashboard 114c0ef3a019、Track c7beef96da97。イメージの環境情報では Java 4本が jdk-25.0.5.1+2、Track が 3.14.11。Dashboard と Batch には開発用ステージがあり、検出0件から配布 JAR の安全性は判断できない。OSV は結果取得後に ranges のない項目の詳細集計で一度停止し、対象 ID を個別照合してから全233座標の再集計で同じ1件を確認した。通信の終了値は脆弱性の合否を表さない。

### 修正の優先順位と再検査

1. **Critical** [Tomcat CVE-2026-118028](https://github.com/advisories/GHSA-hjgg-fgrg-v37h) は組み込み 11.0.27 が対象で 11.0.29 で修正。RewriteValve の利用設定は追跡ソースに見つからず、実環境での成立は未確認。Boot 4.2.1 管理の 11.0.30 へ進め、転送、認証、拒否応答と全配布 JAR を検査する。Batch にも親から Web 依存が入る。
2. **High** 両 Nuxt の `@nuxt/nitro-server → nitropack` から listhen 1.10.1 → [node-forge](https://github.com/advisories/GHSA-4f24-j528-49r3) 1.4.5 と、@vercel/nft → @mapbox/node-pre-gyp 2.0.3 → [tar](https://github.com/advisories/GHSA-hjrx-998g-jwmr) 8.0.2 に到達。開発・ビルド時の証明書処理やアーカイブ展開が対象。静的 SPA に同じ処理が配布されるかは未確認。前者は ^1.4.0 内の 1.6.0、後者は [管理](../../../../ha-root-front/package.json#L49)・[Docs](../../../package.json#L37) の固定を 8.2.3 で検証する。上位の [tar 要求は ^7.4.0](https://registry.npmjs.org/@mapbox%2fnode-pre-gyp/2.0.3) で、固定を単に消すと旧系列へ戻る。ネイティブ資材のインストールと展開を確認し、上位が修正版を許容すれば固定を外す。管理 UI の既存イメージで検出した High は node-forge の CVE-2026-159117、CVE-2026-161164 と tar の CVE-2026-162048、CVE-2026-162092。いずれも上記候補で再検査する。全 GHSA と Low の波及先は各 JSON に記録。
3. **Medium** [OGNL CVE-2026-113730](https://github.com/advisories/GHSA-crwc-vw2r-qr6m) は MyBatis JAR 内の `META-INF/maven/ognl/ognl/pom.properties` で 3.4.4 を確認。式の評価制限に関わる。SQL 式に外部入力を直接使わないことを確認し、独立した依存追加で済ませず [MyBatis 3.5.20](https://repo.maven.apache.org/maven2/org/mybatis/mybatis/3.5.20/mybatis-3.5.20.pom) の同梱 3.4.18（修正下限 3.4.13）を検査する。[minimatch](https://github.com/advisories/GHSA-p9q2-3w37-w9wr) は 11.0.25 未満の該当系列を全 UI の lint、glob、Content から取り除き、ファイル収集差を検証する。
4. **ベンダー告知** [Spring Framework の FreeMarker](https://spring.io/security/cve-2026-123896)・[PDF](https://spring.io/security/cve-2026-123889) は 7.1.0 が対象で 7.1.1 へ。PDF ビューは見つからず、FreeMarker は入力由来のビュー名を点検する。[Spring Security](https://spring.io/security/cve-2026-59402) は認可サーバーの機能が条件で、親が宣言するのはリソースサーバー。7.2.1 で再検証する。これらは OSV の自動件数と別に扱う。
5. **IaC** Medium は 01 の AWS-0024、AWS-0178、AWS-0077、AWS-0176、AWS-0177、AWS-0090 と計算 API の AWS-0001。DynamoDB・VPC・RDS・S3・Lambda の保護設定を Phase 5 でリソースごとに評価する。バックアップ保持0日を含む開発環境の運用と費用に影響するため、構成変更は別途判断。Low も原本に残す。

検査の入口は [security.py](../../../../ha-tools/scripts/verification/security.py) の npm、ha-dashboard、python、tools、iac、image。npm は開発・任意・peer 依存を含めて lock を検査し、Python は専用の pip-audit 環境から実行した。

修正・修正後の再検査・例外承認は本調査では実施していない。例外期限なし。High 以上、不明、検査不能を残した配布は不可。[検査手順](../../../verification.md#脆弱性検査)に従い同一対象を再検査する。例外が必要なら対象版、ID、到達可能性、理由、代替策、担当者、承認者、再確認期限を記録する。

## 未検証範囲と復旧

- 今回の標準 Java 検証は `!integration`。専用 DB 全 IT、ブラウザー E2E、DynamoDB Local、専用キーを使う登録 API 試験、全ジョブの実行は後続の隔離環境で行う。既存データへの書込みや外部送信を伴う試験は行っていない。Windows での pip 監査は隔離 venv から security.py を実行。Linux での wheel と WSL の一括実行は再確認が必要。
- 更新候補の組合せ、全 Dockerfile の再ビルド、実環境の CodeBuild イメージ・ECS・RDS の版、更新後の回帰は未検証。CI の構成上、管理・Docs は監査失敗で後続処理に進めない。ローカルで個別に得た結果は CI 全体の成功を意味しない。
- 段階ごとに宣言・ロック・設定・テストを一組の差分にし、問題時はその組を直前の検証済み状態へ戻して再構築する。脆弱な旧成果物を再配布しない。DB・state は変更しない。移行が必要ならバックアップ、復旧確認、所要時間、権限、追加料金を別 Issue で合意する。
