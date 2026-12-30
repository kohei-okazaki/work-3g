# Java の更新結果 #1441

[Issue #1441](https://github.com/kohei-okazaki/work-3g/issues/1441) · [Phase 1 の候補と出典](plan.md#java-の直接依存と主要な間接依存) · [進捗](tasks.md)

2026-12-30（JST）、開始時の `0d9ee92ab` と調査時の `2bbd505af` の差は計画書2点。Maven Central の安定版と [Corretto 25](https://github.com/corretto/corretto-25/releases/tag/25.0.5.1.2) を再照合した。プロジェクト版は全8件で 1.0.0 のまま。以下のレポートはローカルの `target/1441/` を起点とする。

## 採用版

| 対象 | 更新前 | 更新後 | 決定根拠 |
| --- | --- | --- | --- |
| 検証用 Corretto JDK | 25.0.2+10 | 25.0.5.1+2 | 25 LTS を維持。コンパイル設定を `release=25` に集約。検証用に展開し、端末の既定 JDK は変更していない |
| Temurin JRE | Docker で 25 を指定 | 25.0.5.1+2 | [公式配布版](https://github.com/adoptium/temurin25-binaries/releases/tag/jdk-25.0.5.1%2B2) の Windows x64 を検証用に展開。Docker は Phase 5 で更新する |
| Maven | PATH 3.9.11、Wrapper 3.9.9 または未指定 | 3.10.3 | 検証プロセスの PATH と4アプリの配布版を統一 |
| Maven Wrapper | API・Dashboard 3.3.2、Batch・管理 API は Takari 0.5.6 のスクリプト | Apache 3.4.0 | 公式の only-script 版。配布 ZIP の SHA-512 を指定。4組の Windows と Git Bash で `-v` が成功 |
| Boot BOM、Starter、4アプリの再パッケージ | 4.2.0 | 4.2.1 | [親 POM](../../../../ha-pom/pom.xml) の共通プロパティから解決 |
| Framework / MVC、Security、Batch、Data Commons | 7.1.0、7.2.0、6.1.0、4.2.0 | 7.1.1、7.2.1、6.1.1、4.2.1 | Boot 管理 |
| 組み込み Tomcat、Logback、Micrometer | 11.0.27、1.6.6、1.18.0 | 11.0.30、1.6.8、1.18.1 | Boot 管理。[Tomcat の修正範囲](https://github.com/advisories/GHSA-hjgg-fgrg-v37h)を確認 |
| AWS SDK v2、Netty | 2.59.13、4.2.20.Final | 2.61.9、4.2.22.Final | S3・SES・SQS・SSM・apache5-client は AWS BOM。SDK 経路の Netty 4.1.142.Final は先に取り込む Boot BOM に従う |
| MyBatis 本体、同梱 OGNL | 3.5.19、3.4.4 | 3.5.20、3.4.18 | [Starter 4.1.0](https://repo.maven.apache.org/maven2/org/mybatis/spring/boot/mybatis-spring-boot/4.1.0/mybatis-spring-boot-4.1.0.pom) は 3.5.19 を要求。[修正済み OGNL](https://github.com/advisories/GHSA-crwc-vw2r-qr6m) を含む本体を BOM 管理外で指定 |
| Flyway Maven Plugin | 13.13.0 | 13.15.0 | [ha-db](../../../../ha-db/pom.xml) の手動操作用。実行時は Boot 管理の 12.11.0 |
| POI / OOXML、jsoup | 6.0.0、1.23.2 | 6.0.1、1.24.1 | Excel の取込、[お知らせ本文の無害化](../../../../ha-dashboard/src/main/java/jp/co/ha/dashboard/news/NewsArticleView.java)と DOM テスト。Phase 1 の分類と異なり jsoup は Dashboard の本番依存 |
| networknt、itu | 2.0.0、1.14.0 | 3.0.9、1.17.0 | API 契約の検証に利用。SnakeYAML Engine 3.0.1 が推移的に入る |
| Jackson core / databind、YAML | 3.1.8 とテスト用 2.21.8 | 3.1.9 | テストも Jackson 3 に統一。共有 annotations は 2.21 |
| Commons IO、JetBrains annotations | 2.22.0、13.0 | 2.22.0、26.1.0 | 2.20.0 と 17.0.0 の別要求あり。両 BOM の管理外で版を揃えた |
| Compiler、Resources、Clean、Assembly、Exec | 3.11.0、3.3.1、3.3.1、3.7.1、3.5.0 | 3.16.0、3.5.0、3.5.0、3.8.0、3.8.0 | 親で指定 |
| Surefire、JAR | 3.2.5、3.4.1 | 3.7.0、3.5.1 | Maven の既定値に依存しないよう親で指定 |
| Checkstyle 本体、JaCoCo | 14.5.0、0.8.14 | 14.6.0、0.8.16 | ルール、既知指摘一覧、合格下限を維持 |
| Install、Deploy、Site、Dependency | 3.1.2、3.1.2、3.12.1、3.7.0 | 3.2.0、3.2.0、3.22.0、3.11.0 | Maven の既定値と調査用 tree の実行版。配布なし |

### 見送りと互換性

- [Boot 4.2.1 の BOM](https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot-dependencies/4.2.1/spring-boot-dependencies-4.2.1.pom) を優先し、Thymeleaf 3.1.7.RELEASE、Commons Lang 3.21.0、HttpClient 5.6.5、Kotlin 2.4.21、H2 2.5.252、Mockito 5.24.0、Flyway 12.11.0 と上表の Jackson・Logback は新しい単独版へ上げていない。次回 BOM 更新時に再確認する。
- MyBatis-Spring / Starter 4.1.0 を維持。3.6.0 は Starter の 3.5 系を外れる。Boot 4.2 の明示的な対応保証は確認できていない。Starter 更新時の[解消条件](../../../../ha-pom/README.md#mybatis-の依存管理)を参照。
- 調査時から据置の安定版は Connector/J 26.10.0、HikariCP 7.1.0、CSV 1.14.1、OkHttp 5.5.1、Caffeine 3.3.1、FreeMarker 2.3.35、SLF4J 2.0.20、Log4j API 2.26.1、JUnit 6.1.3、AssertJ 3.27.7、ArchUnit 1.5.1、Testcontainers 2.0.5、Checkstyle Plugin 3.6.0、SpotBugs Plugin 4.10.5.0 と本体 4.10.5。未使用の Failsafe、Antrun、Release Plugin は追加していない。
- Phase 1 の Maven 前提を訂正する。配布 JAR の `META-INF/maven/plugin.xml` で確認した最低版は Compiler・JAR・Resources・Clean・Assembly が 3.6.3、Exec・Surefire が 3.9.0、Flyway が 3.10.1。Plugin 自身のビルド用プロパティとは異なる。

## 変更した挙動と確認範囲

- [Spring MVC の転送処理](../../../../ha-common/src/main/java/jp/co/ha/common/web/filter/AlbRequestFilter.java)は削除予定の既定コンストラクタを置き換えた。検証済みの ALB の `X-Forwarded-*` を採用し、標準 `Forwarded` やプレフィックスの混入は従来どおり拒否する。内部ポート・死活監視で両形式を取り除く回帰テストを追加した。
- 一般・管理 API の3つの契約テストで Jackson 3 の YAML、参照文字列、オブジェクトの複製を使用する。OpenAPI 3.1 の原本、Draft 2020-12、正常・異常応答の判定は維持した。Batch のテストでは旧コンストラクタが使った StepExecution ID 0 を明示した。
- [Boot 4.2.1 の gRPC 既定変更](https://github.com/spring-projects/spring-boot/releases/tag/v4.2.1)に該当するサーバー設定はない。既存の認証・認可設定と YAML を維持した。一般 API は外部キー、管理 API と Dashboard はセッションを使う。独自の JWT 発行・認証経路は確認されなかった。
- `mvn -f ha-pom/pom.xml -P local,ci-quality help:effective-pom dependency:tree -Dverbose` の実効 POM とツリーを比較した。公開依存 233 → 232、競合した座標 2 → 0、同一座標での複数版・更新前からの降格は 0。`versions.json`、`effective-final.xml`、`tree-final.log`、`resolved.json` に記録。
- 専用の MySQL 9.7.4 で Flyway 12.11.0 が既存 SQL 18本を適用。Plugin 13.15.0 の info・validate・migrate・validate と実行時の再検証が成功し、再適用は 0 本。終了値 0、`flyway.log`。既存 SQL は変更していない。

## 回帰テストと静的解析

Windows 11・Git Bash で `bash ha-tools/scripts/verification/java.sh --all` を実行し、終了値 0。親を含む全8プロジェクトの `local,ci-quality` で clean verify が成功した。JUnit 1,334 件、失敗・エラー・スキップ 0。更新前の 1,332 件に内部通信と死活監視の2件を追加した。Checkstyle 0 件、SpotBugs 既知99件、新規0件。全モジュールで JaCoCo の行・分岐下限を維持した。各モジュールの `target/surefire-reports` と `target/site/jacoco/jacoco.xml` を集計した結果は `work-summary.json` に記録。

| モジュール | 成功 | うち ArchitectureTest | 行 | 分岐 | 既知指摘 |
| --- | ---: | ---: | ---: | ---: | ---: |
| ha-common | 237 | 2 | 90.94% | 86.31% | 8 |
| ha-db | 108 | 2 | 99.15% | 100% | 0 |
| ha-business | 357 | 3 | 89.21% | 95.29% | 24 |
| ha-root-api | 184 | 4 | 97.01% | 87.13% | 40 |
| ha-api | 90 | 8 | 100% | 100% | 0 |
| ha-dashboard | 261 | 4 | 97.52% | 89.47% | 1 |
| ha-batch | 97 | 1 | 93.96% | 90.60% | 26 |

4アプリで `ApplicationStartupTest` の実行を確認。認証・セッション・CSRF、API のエラー応答、Dashboard の画面表示・お知らせ本文の許可リスト、CSV・合成 Excel、Batch のジョブとタスクレット、AWS クライアントの構成・モックを検証した。Dashboard は npm ci、型チェック、ESLint、Node テスト、Vite ビルドも成功。

初回は作業ツリー内のコンパイル出力がテスト実行時に欠落し、結合テストでも SQL 資材の読込失敗が発生した。並行実行中には JVM と Node がメモリ不足になり、Docker も停止した。復旧後はソース・設定・テスト資材を照合した隔離コピー（標準 `work/`、結合 `it/`）で順次実行した。検証時だけ JVM を最大 768 MiB、Maven を 512 MiB、利用 CPU 数を 3 に設定。標準検証の記録は `work/target/verification/java.brIczH`。

### 専用 MySQL と契約テスト

`mvn -B -ntp -f ha-pom/pom.xml test -P local -Dgroups=integration -Dha.mysql.integration=true` が終了値 0、55 件成功、失敗・エラー・スキップ 0。診断抽出の awk で文字コードの警告が出たため、再実行時刻と Surefire XML 10ファイルの件数も照合した。集計は `it-summary.json`。

| 対象 | 成功 | 検証した内容 |
| --- | ---: | --- |
| DB | 25 | 旧スキーマの履歴と既存データ保持、再適用、Mapper XML の SQL・結果マッピング |
| 共通業務 | 17 | 食品取込、食事、トランザクションとロールバック、パスワード再設定の排他 |
| 管理 API | 7 | 運用概要の正常・異常レスポンスとローカル参照の解決 |
| 一般 API | 3 | 健康情報登録の要求・応答、必須項目の欠落を検出すること |
| Batch | 3 | 専用 DB での取込、失敗時の既存データ保持、入力なし、日次出力 |

### 配布 JAR の確認

[承認済みの食品成分表](../../../food-import.md)の SHA-256 が既定値に一致することを確認し、[原本検証](../../../../ha-batch/README.md#栄養情報取込バッチ)の `FoodTableOriginalIT` と `NutritionImportOriginalIT` を実行した。Maven は Corretto JDK、Surefire の `-Djvm` は Temurin JRE 25.0.5.1+2 の `java.exe` を指定した。Windows の分析処理には `-Dfood.analysis.python` で Python の実行ファイルを指定した。

両テスト成功、終了値 0。食品 2,538 件、成分値 134,514 件が一致。専用 MySQL とローカルの模擬 S3 で配布用 Batch JAR を起動し、初回・同一原本の再取込・原本未配置・4種の gzip CSV 出力と分析側での読戻しを確認した。`batch-original.log` と `work/ha-batch/target/surefire-reports/TEST-*OriginalIT.xml` を参照。

### ブラウザでの確認

- Dashboard は `npm --prefix ha-dashboard run test:e2e:prebuilt` でビルド済みの資材を使用した。Chromium・Firefox・WebKit の各3画面幅で21シナリオずつ、計189件が成功した。終了値 0、`dashboard-e2e.log` と `work/ha-dashboard/target/playwright.xml`。
- 管理画面は Chromium、管理 API、専用 MySQL を使う `RootSessionPlaywrightIT` でログイン、セッション復元、更新、ログアウトを確認した。1件成功、終了値 0、`root-e2e.log`。どちらのブラウザ試験もスキップはない。
- 管理画面の試験で MySQL が日付の区切り文字 `/` に対して非推奨の警告 4095 を29件出した。既存の `V1.0.0__init.sql` にこの表記がある。適用済み SQL のチェックサムを維持し、次の MySQL 更新時に新規構築での受入可否を再確認する。

### HA Docs

メモリ不足の解消後、`ha-docs` で `npm test`（61件）、`npm run generate`、`node --test tests/static/output.test.mjs`（6件）を順に再実行した。すべて終了値 0 で、公開対象、記事内リンク、見出しの検査に合格した。`docs-unit.log`、`docs-generate.log`、`docs-static.log` を参照。計画と検証記録は非掲載のまま。

## 依存関係の検査

Java の差分とその依存先を対象にした。Phase 1 で確認した [FreeMarker](https://spring.io/security/cve-2026-123896)・[PDF](https://spring.io/security/cve-2026-123889) と [Spring Security](https://spring.io/security/cve-2026-59402) の修正を含む Framework 7.1.1 と Security 7.2.1 を解決した。下表の件数は検査ごとに集計し、重複する結果は合算しない。

| 対象・ツール | Critical | High | Medium | Low | 不明 | 終了値 | レポート |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | --- |
| 公開 Maven 依存 232 座標・OSV querybatch | 0 | 0 | 0 | 0 | 0 | 0 | `osv.json`、`osv-verified.json` |
| API・管理 API・Dashboard・Batch の実行 JAR 各々、Trivy 0.77.0 rootfs | 0 | 0 | 0 | 0 | 0 | 各0 | `rootfs-{モジュール}.json` |

2026-12-30 更新の Trivy DB と Java DB を使用。各 JAR を別々のディレクトリに置き、`trivy rootfs --scanners vuln --pkg-types library --exit-code 1 --list-all-pkgs --format json` で検査した。検査対象は管理 API が171パッケージ、他の3本が各172。4本とも Tomcat 11.0.30、MyBatis 3.5.20、OGNL 3.4.18 を確認。更新前の各 Critical 1・Medium 1 は解消した。アプリの class はすべて Java 25 の major 69。OSV は解決済み公開依存、Trivy は実行 JAR が対象で、ビルドツール内部・ベース OS は対象外。

Dashboard の `npm audit --audit-level=high` は終了値 0。ロックは変更していない。[Phase 1 の件数](plan.md#監査結果)で Medium 1 件の [minimatch](https://github.com/advisories/GHSA-p9q2-3w37-w9wr) 11.0.19 が残り、管理画面・Docs の High とともに Phase 4 で対応する。例外承認・例外期限なし。イメージの再検査も終わるまで配布保留。

## 調査と再現の範囲

- GitHub で Issue とコメント、Springdocs で Boot 4.2.1、Framework 7.1.1、Security 7.2.1、Batch 6.1.1 のリリース内容を確認した。Context7 では [Spring の非推奨 API](https://github.com/spring-projects/spring-framework/wiki/Spring-Framework-7.1-Release-Notes)、[networknt と Jackson 3](https://github.com/networknt/json-schema-validator)、MyBatis Starter、Maven Wrapper を確認した。開発ブランチや版の指定がない例は、使用版の POM、ソース JAR、実行結果と照合した。
- AWS Documentation で [SDK v2 の Maven 構成](https://docs.aws.amazon.com/sdk-for-java/latest/developer-guide/setup-project-maven.html)と [ALB の転送ヘッダー](https://docs.aws.amazon.com/elasticloadbalancing/latest/application/x-forwarded-headers.html)を確認した。Docker MCP でローカルデーモンの停止と復旧を確認。Compose の自動検出はルートに定義がないため失敗し、ファイルを指定して開発用 MySQL の停止状態を確認した。DB テストは開発用サービスに依存しない。

## Phase 5 への引継ぎ

Java 25 の class 形式を維持する。開発・ビルド用ステージと CodeBuild で JDK 25 の修正版と Maven 3.10.3、配布用で Temurin JRE 25.0.5.1+2 以降のセキュリティ修正版を実測する。4アプリと開発用2ステージを再ビルドし、Trivy で OS とライブラリの両方を再検査する。ローカルでのビルド結果から配備済みの版は判断できない。AWS・開発 DB への反映、イメージの配布は行っていない。
