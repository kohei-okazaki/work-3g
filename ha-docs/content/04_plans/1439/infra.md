# Phase 5　Docker・Terraform・CI/CD の更新結果

[対象 #1444](https://github.com/kohei-okazaki/work-3g/issues/1444) · [計画](plan.md#コンテナiac開発ツール) · [進捗](tasks.md) · [Java](java.md) · [Python](python.md) · [画面](frontend.md)

2026-12-30 JST、開始時 `85f19e4f6`。[SYS-NFR-012](../../01_requirements/00_system/非機能要件.md#sys-nfr-012-実行環境の互換性) の実行環境を照合した。**配布保留**。アプリ8イメージの再検査は合格したが、開発・結合試験用 MySQL に Critical 2 件、High 42 件が残る。[監査と要対応事項](#監査と要対応事項)を参照。例外承認はない。

Phase 7 で開発・試験用 MySQL の同梱物を修正した。以下は Phase 5 時点の記録。[最終タグと再検査](result.md#開発試験用-mysql)を参照。

## 環境別の採用版

ローカルは検証プロセスの版。CI/CD と dev はリポジトリ上の指定および採用条件。AWS の照会は東京の RDS 提供カタログに限定した。実ジョブ・配備済みの版は未確認。

| 対象 | ローカル | Docker | CI/CD | dev | 差異の理由 |
| --- | --- | --- | --- | --- | --- |
| Java | Corretto 25.0.5.1 | Temurin JDK / JRE 25.0.5.1+2 | corretto25 | ECS 用 JRE 25 | Java 25 のクラス形式。管理イメージのパッチはログで確認 |
| Maven | 3.10.3 | 3.10.3 | Wrapper 3.4.0 → 3.10.3 | 実行 JRE に同梱しない | 4アプリと開発用2ステージで同じ版 |
| Python | Track 3.14.11、計算・ツール 3.15.3 | Track 3.14.11 | 同じ2版。ECR 検査の制御用は 3.15 系 | Track 3.14.11、Lambda python3.15 | Django 5.2 の上限。Lambda のパッチは AWS 管理 |
| Node.js | 26.15.1 | 26.15.1 | 26.15.1 | 静的資材と JAR | ビルド・開発時のみ |
| npm | 12.2.3 | 12.2.3 | 12.2.3 | 同梱しない | Node 同梱は 11.21.3。依存導入前に明示更新 |
| MySQL | Testcontainers 2.0.5 で 9.7.4.1 | 9.7.4.1 | 同じテスト用タグ | RDS 9.7.4 | RDS パッチは別管理。9.7.4.R3 が Community 9.7.4.1 相当 |
| Terraform | 1.17.3 / AWS 6.75.0 | 対象外 | Actions は Trivy で IaC 検査 | 両基盤 1.17.3 / AWS 6.75.0 | 通常 PATH の 1.16.2 は制約外。検証用 PATH だけ変更 |

### 変更前との比較

| 対象 | 変更前 | 変更後・判断 |
| --- | --- | --- |
| Java ビルド | Maven 3.10 系タグ、CI は PATH 依存 | 3.10.3。Java 25 LTS を維持 |
| 画面ビルド | Node 24.15.0 または 24、npm は同梱版 | 26.15.1 LTS と npm 12.2.3。管理画面の実行用 Alpine を 3.25 から 3.25.1 に固定 |
| Python 監査 | CodeBuild は 3.14 一括、Actions の計算 API も 3.14 | 3.14.11 と 3.15.3 に分離。Lambda は Phase 3 の指定を維持 |
| 開発・試験 DB | mysql:9.7.4 | mysql:9.7.4.1。RDS の指定は据置 |
| CLI・静的解析 | Terraform 1.17.3、AWS 6.75.0、TFLint 0.66.0、Trivy 0.77.0、pip-audit 2.10.1 | 公開安定版と一致。検査対象の追加と実行漏れの是正を実施 |

## Docker と CI/CD

- Docker Engine 29.10.2、Compose 5.8.1、Linux x86_64。ECS の X86_64 と CD の `--platform linux/amd64` に合わせた。全6本を `docker build --pull --platform linux/amd64` でビルドし、Batch と Dashboard は `--target development` も検査した。ARM は未検証。
- [API](../../../../Dockerfile.ha-api)・[管理 API](../../../../Dockerfile.ha-root-api)・[Batch](../../../../Dockerfile.ha-batch)・[Dashboard](../../../../Dockerfile.ha-dashboard) の Maven タグを 3.10.3 に固定。JDK と JRE は同じ修正版で Alpine 3.24.4。Temurin 25 JRE の Alpine 3.25 タグは照会時なし。配布用の JRE タグと apk の更新処理を維持した。
- Node ステージは Alpine 3.25.1。[管理画面](../../../../Dockerfile.ha-root-front) と Dashboard 開発用へ Node をコピーすると両方で `libatomic.so.1` が欠けて終了127。コピー先の Alpine から libatomic・libstdc++ を導入し、コピー直後に `node --version` を実行する。両方で起動を再確認。Dashboard は Vite 8.4.6 も起動し、[.npmrc](../../../../ha-dashboard/.npmrc) を npm ci より先にコピーする。[Track](../../../../Dockerfile.ha-track) は Alpine 3.25.1、Gunicorn 27.0.1。BusyBox・SQLite・tzdata の導入と pip check 後の pip 除去を維持。
- 取得したベースの SHA-256 先頭12桁は Maven `2269dc30d42b`、Temurin `69c2a26e9894`、Node `5f34ae846dc2`、Alpine `deacde40308b`、Python `9d944bbbe74e`、MySQL `5f4a2cb7e07e`。タグが同じでも再取得時に確認する。
- [Java CI](../../../../ha-infra/ci/buildspec-java-ci.yml) は [Wrapper の配布 URL と SHA-512](../../../../ha-api/.mvn/wrapper/maven-wrapper.properties) で取得した Maven を PATH の先頭に置く。npm が呼ぶ E2E 用 mvn にも適用する。Linux 上で Wrapper 配下の実版を確認した。キャッシュは Maven リポジトリと npm・pip の取得物に絞り、[依存宣言・ロックのハッシュで切替](https://docs.aws.amazon.com/codebuild/latest/userguide/caching-s3.html)。
- [Python CI](../../../../ha-infra/ci/buildspec-python-ci.yml) は pyenv と別々の venv で導入・pip check・Ruff・テスト・監査を実行する。監査は Track、計算、補助ツールを全て試み、最大の終了値を返す。既存の `audit-python.sh python` と `--all` は同一実行系での一括監査用に維持。個別指定はモジュール名ごとに異なる JSON・XML を出す。
- [Actions](../../../../.github/workflows/security.yml) の checkout 7.0.1、setup-node 7.2.0、setup-python 7.1.0、upload-artifact 7.0.2 の完全 SHA を公開タグと照合した。週次・手動検査も Python を分離し、MySQL と開発用2ステージを追加した。PR 時の IaC 検査とイメージ配布前の停止条件を維持。

## Terraform と RDS

[01](../../../../ha-infra/terraform/01_applications/environments/dev/versions.tf)・[02](../../../../ha-infra/terraform/02_analytics/environments/dev/versions.tf) の dev と modules/variables.tf の4か所は [CLI 1.17.3](https://github.com/hashicorp/terraform/releases/tag/v1.17.3)・[AWS 6.75.0](https://registry.terraform.io/providers/hashicorp/aws/6.75.0/docs) の最新安定版に一致。ほかの外部 Provider はない。[v6 移行ガイド](https://registry.terraform.io/providers/hashicorp/aws/6.75.0/docs/guides/version-6-upgrade) は 5 系からの移行が対象。今回の検証では廃止・非推奨属性の警告なし。[既存方針](../../../../ha-infra/terraform/.gitignore)で追跡するロックはなく、独立コピーで両方とも HashiCorp 署名付き 6.75.0 を取得した。[TFLint 0.66.0](https://github.com/terraform-linters/tflint/releases/tag/v0.66.0) は同梱 terraform 0.17.0 の recommended。外部プラグインなし。リソース定義・バージョン制約・バックエンドに差分はなく、今回の変更に伴う再作成・state 移行は不要。実環境のドリフトは未評価。

[MySQL 9.7 LTS の修正版](https://dev.mysql.com/doc/relnotes/mysql/9.7/en/news-9-7-4-1.html)を Compose と Java テスト13ファイルで統一。`mysqld --version` の表示は 9.7.4 で、RPM は `mysql-community-server-minimal-9.7.4.1-1.el9`。Connector/J 26.10.0、Flyway 実行時 12.11.0 を専用 DB で検証。[Flyway の検証済み一覧](https://documentation.red-gate.com/flyway/reference/database-driver-reference/mysql) は 9.4 まで。手動 Plugin 13.15.0 の版、既存マイグレーションと開発 DB は変更していない。

[東京の提供版](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/MySQL.Concepts.VersionMgmt.html) は `describe-db-engine-versions` で 9.7.4 が available、ValidUpgradeTarget は空。既定の db.t3.micro・gp3 は `describe-orderable-db-instance-options` で確認。9.7.4 の RDS 標準サポート終了予定は 2027-11-18。9.7.4.R3 の適用有無は DB ごとに確認する。`9.7.4.1` を [RDS の入力](../../../../ha-infra/terraform/01_applications/environments/dev/terraform.tfvars.example) に転記しない。

## 検証結果

- 両基盤で `bash ha-tools/scripts/verification/terraform.sh --all` が終了0。fmt・init -backend=false・validate と dev・子モジュールの TFLint が成功。AWS モックはアプリ69件、分析2件成功。モックの対象指定に伴う警告あり。[dev 設定例](../../../../ha-infra/terraform/01_applications/modules/tests/dev_example.sh)は Git Bash と Windows CLI で -filter が一致せず0件で終了0を再現。単一ファイルだけを置く一時ディレクトリでフィルターを外し、9件成功を照合するよう修正。再検証は9件成功。
- [計算 API](../../../../ha-calc-api/template.yaml) は3関数と両配布経路で python3.15。cfn-lint 1.64.0 は原本のローカルパス3件で W3002、終了4。外部通信を遮断した模擬 S3 と [AWS CLI 2.44.10](https://github.com/aws/aws-cli/blob/2.44.10/CHANGELOG.rst) で package 後に東京指定で再検査し、指摘0、終了0。実 AWS の package・deploy は行っていない。
- 全11 buildspec の YAML とコマンド構文、Python 監査の実行先と失敗伝播4通り、actionlint、配布モック ECS 15件・管理7件、`bash ha-tools/scripts/verification/test.sh`（監査10件含む）が成功。
- `all.sh` は Java 1,334件（全7モジュールの ArchitectureTest を含む、静的解析の新規0・既知99）、Track 33件、計算12件、管理236件と両基盤が成功。Windows の一括検証は Python 3.14.10 共用。別途 WSL2 で採用版を各 venv に導入し、pip check・Ruff・Django check、Track 33件（91%）、計算12件（98%）が成功。Docs は単体62件、静的生成、配信物6件成功。
- `docker compose --project-directory . -f ha-tools/docker/docker-compose.yml config --quiet` が成功。[Compose](../../../../ha-tools/docker/docker-compose.yml) の解決結果から既存ネットワーク・コンテナ名・公開ポート・ホストマウントを外し、別プロジェクト、内部ネットワーク、架空の接続情報、tmpfs の MySQL を使用した。配布版 JAR と Gunicorn で起動。MySQL healthy、Dashboard と Track の `/healthz`、一般・管理 API の `/actuator/health/liveness`、管理画面の `/login` はすべて HTTP 200。管理画面の Host は Compose の公開先 localhost:8083 を指定（サービス名では 403）。Batch の `healthCheckBatchJob` は終了0。検証コンテナは停止し、削除していない。
- 専用 MySQL の `mvn -B -ntp -f ha-pom/pom.xml test -P local -Dgroups=integration -Dha.mysql.integration=true` は55件成功（DB 25、共通業務17、管理・一般 API 契約10、Batch 3）。Python 3.15.3 で DB ツール21件成功。登録 API 試験は別 venv で pip check と1件の収集まで確認。登録送信は行っていない。
- MySQL 指定を変更した追加3件も成功。管理画面の `RootSessionPlaywrightIT`、[食品成分表の原本](../../../food-import.md)の SHA-256 照合後に実行した `NutritionWorkflowIT` と `NutritionImportOriginalIT` で、セッション、取り込み後の API 操作、再取り込み、原本なし、模擬 S3 への出力と分析側の読み取りを確認した。標準検証には Dashboard の専用 MySQL 試験95件を含む。Phase 4 の全ブラウザー E2E は今回再実行していない。

## 監査と要対応事項

[脆弱性検査](../../../verification.md#脆弱性検査)に従って実行。件数は検査対象ごと。イメージは OS と言語依存を含む。レポートは Git 管理外の同名 JSON・XML。Trivy は [0.77.0](https://github.com/aquasecurity/trivy/releases/tag/v0.77.0)、Linux 用公式チェックサムと [導入スクリプト](../../../../ha-tools/scripts/verification/install-trivy.sh) が一致。脆弱性 DB、Java DB とも 2026-12-30 更新。

| 対象・ツール | Critical | High | Medium | Low | 不明 | 終了値 | レポートの基底名 |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | --- |
| Trivy image アプリ6本と開発用2本（各） | 0 | 0 | 0 | 0 | 0 | 0 | target/1444/ha-* |
| Trivy image mysql:9.7.4.1 | 2 | 42 | 42 | 8 | 0 | 1 | target/1444/mysql |
| 比較のみ。Oracle community-server:9.7.4.1 | 0 | 107 | 64 | 2 | 0 | 1 | target/1444/mysql-oracle |
| Trivy config アプリ基盤 | 0 | 0 | 6 | 14 | 0 | 0 | target/security/01_applications |
| Trivy config 分析基盤 | 0 | 0 | 0 | 1 | 0 | 0 | target/security/02_analytics |
| Trivy config 計算 API | 0 | 0 | 1 | 3 | 0 | 0 | target/security/cloudformation |
| npm audit 12.2.3（各） | 0 | 0 | 0 | 0 | 0 | 0 | target/security/ha-dashboard、ha-root-front、ha-docs |
| pip-audit 2.10.1（各） | 0 | 0 | 0 | 0 | 0 | 0 | target/security/ha_track、ha-calc-api、ha-tools-db、ha-tools-ha-api-test |

### MySQL の同梱物

Docker Hub の [9.7.4.1、同 -oracle、同 -oraclelinux9](https://github.com/docker-library/official-images/blob/master/library/mysql) はいずれも amd64 の manifest が `099b0e1f9fd1` で一致。Critical は mysql-shell の certifi 2026.2.25（[CVE-2026-144304](https://nvd.nist.gov/vuln/detail/CVE-2026-144304)、修正版 2026.10.18）と gosu の Go 標準ライブラリ v1.24.6（[CVE-2025-68121](https://nvd.nist.gov/vuln/detail/CVE-2025-68121)、修正版 1.24.13 等）。High は shadow-utils、sqlite-libs、mysql-shell の cryptography・pyOpenSSL・urllib3 と gosu に残る。MySQL Shell の RPM 所属と gosu のパスを確認した。RDS・アプリ本体の検出件数には含めない。別配布元も High が残るため切り替えなかった。

**別 Issue 案　開発・試験用 MySQL イメージの同梱物を修正する。** 9.7 系の上流再ビルドを優先し、解消しない場合は OS 更新、不要な Shell の削減、権限切替バイナリの修正版を含む専用イメージの保守・署名・配布方法を検討する。Compose・Testcontainers・CI の取得方法、UID、既存ボリュームの互換性に影響する。再検査で重大指摘がなく、空 DB での起動、既存データの復元試験、Flyway と結合テストが成功してから切り替える。今回の動作試験は外部通信を遮断した専用 Compose と Testcontainers の一時 DB を使用。既存データ・実認証情報は使用しない。週次で再検査し、次回確認は 2027-01-04 JST。例外の申請・承認・有効期限なし。担当者と承認者は未決定。追跡先は [#1444](https://github.com/kohei-okazaki/work-3g/issues/1444)。

### IaC の既存指摘

[Phase 1](plan.md#監査結果) と同数。AWS の構成変更は別途、以下を検討してから判断する。

- Medium の AWS-0024（DynamoDB の時点復旧）、AWS-0077・0177（RDS の保持0日・dev の削除保護なし）、AWS-0090（共用 S3 の版管理）はデータ復旧に影響する。実データ利用前に復旧目標・保持費用を決め、復元を試験する。S3 の版管理は Terraform 管理外のため、実設定を確認してから判断する。
- Medium の AWS-0176 は RDS IAM 認証。既存の SSM・TLS 接続を維持し、短期トークンの更新とコネクションプールの対応を別途設計する。AWS-0178（VPC Flow Logs）と AWS-0001（API Gateway アクセスログ）は調査に必要な項目、保管期間、料金と健康情報を残さない設定を決める。
- Low は AWS-0017（ログ鍵6件）、0025（DynamoDB 鍵1件）、0033（ECR 鍵5件）、0034（ECS 監視1件）、0089（S3 ログ1件）、0133（RDS 性能監視1件）、0066（Lambda トレース3件）。鍵の権限・置換の有無と監視費用を運用設計時に確認する。

## AWS 側の確認と復旧

1. [CodeBuild の提供表](https://docs.aws.amazon.com/codebuild/latest/userguide/available-runtimes.html) と [管理イメージ](https://github.com/aws/aws-codebuild-docker-images/tree/master/al/x86_64/standard/6.0) を基に Linux x86_64 を選定する。Java のブラウザー試験は Playwright の OS 依存を導入できる Ubuntu standard:8.0 等を選び、ブラウザー3種を確認する。管理イメージの既定パッチには差があるため、n と pyenv で指定版を導入できる通信経路・タイムアウト、JDK の修正版、キャッシュキー、JUnit・カバレッジ・非公開監査成果物の権限を確認する。
2. [CI/CD の外部設定](../../../../ha-infra/README.md)でプロジェクトの buildspec パス、起動対象と IAM、ECR 用の特権モード、Trivy DB 到達性を確認。配布ジョブでは AWS CLI v2 を検査する。開発機の既存 CLI は 2.31.13、隔離検証版は 2.44.10。管理イメージと Commands のパッチ版は外部管理で、更新後に実測する。[Lambda](https://docs.aws.amazon.com/lambda/latest/dg/lambda-runtimes.html) は既存スタックの FunctionRuntime と3関数の実版を確認する。
3. **別 Issue 案　RDS 更新・移行が必要になった場合** は対象リージョンの更新経路・停止時間、認証方式、容量と料金を確認する。[現行設定](../../../../ha-infra/terraform/01_applications/modules/rds.tf) は即時適用、自動バックアップ保持0日。承認後にスナップショットと別環境での復元を確認し、書込停止、件数・TLS・Flyway 検証、接続先切替、切戻しを計画する。今回はメジャー更新・再作成・データ移行なし。
4. ビルド障害時は同一コミットの Dockerfile・CI・検証スクリプトと依存宣言を一組で復旧し、修正済み成果物を再検査する。既存 DB を古いイメージで開かない。AWS 反映、実 state 操作、配布、既存 DB・ボリュームの変更は行っていない。開発者の MCP 起動設定はアプリ配布系から独立しており今回は変更していない。

## 調査の範囲

- GitHub MCP で親 Issue・対象 Issue とコメント、Docker MCP でデーモンと Compose の状態を確認した。イメージの取得・ビルド・起動はローカル CLI で検証した。
- AWS Documentation MCP で CodeBuild・Lambda・RDS の提供版、Terraform MCP で AWS Provider 6.75.0 と v6 移行ガイドを確認した。RDS の東京リージョンの提供状況は AWS CLI の読み取り専用照会で補った。
- Context7 で npm 12、pyenv、Flyway、Connector/J、Testcontainers、Spring Boot を調査した。Springdocs の Boot 4.2 向け Testcontainers 資料は HTTP への転送が拒否され取得できなかった。Context7 の開発版や版指定のない記述は、プロジェクトの Spring Boot 4.2.1、Testcontainers 2.0.5 と実際の MySQL 起動・結合試験で照合した。
