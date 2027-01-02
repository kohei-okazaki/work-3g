# 品質検証の実行方法とレポート

ローカルと [CodeBuild](../ha-infra/ci/) で同じ[検証スクリプト](../ha-tools/scripts/verification/)を使う。対象の選び方と完了条件は [code-change-verification](../.agents/skills/code-change-verification/SKILL.md) を参照する。

ローカルで [Codex Hooks](../ha-tools/scripts/codex/README.md) を使う場合も標準コマンドは共通。追加検証は記録に対応する入口を選べる。直接実行した任意のコマンドや別セッションで得た結果は自動照合できない場合がある。警告が出たら対象と実行済みのレポートを照合し、必要な分だけ再実行する。

## 準備

[採用版と管理元](../ARCHITECTURE.md#技術スタック)・[Windows 11 と WSL2 の移行手順](content/04_plans/1439/migration.md)を確認する。以下は WSL2 の Bash でリポジトリルートから実行し、ツール・仮想環境・node_modules を実行側の OS に揃える。Dashboard の npm 依存は Maven が導入する。Python、管理 UI、HA Docs の依存は事前に導入する。

- **Java** は JDK 25、[Maven 3.10.3](../ha-pom/README.md#ビルド環境)、UTF-8 ロケールを用意する。Dashboard と管理 API の認証テストは通常の CI 対象にも含まれる。Docker デーモンが必要。全件・Dashboard・管理 API の `java.sh` は [開発・試験用 MySQL](../Dockerfile.mysql) を自動ビルドする。直接 Maven、IDE、Playwright から専用 DB のテストを実行する場合は初回と定義変更時にルートで `docker build --pull -f Dockerfile.mysql -t mysql:9.7.4.1-work3g.1 .` を実行する。Testcontainers と同じ Docker デーモンにローカルタグを作る。
- **Dashboard を含む Java 検証** は Node.js 26.15.1、npm 12.2.3 と npm レジストリへの接続を用意する。実行前に [資材の変更監視](../ha-dashboard/README.md#フロントエンドの開発) を終了する。`clean verify` が出力先と依存ディレクトリを作り直す。
- **Python** は Track 用に 3.14.11、計算 API 用に 3.15.3 の新規仮想環境を用意する。以下は Bash でリポジトリルートから実行する例。Track は `APP_ENV=local` で実行する。既定のログ先に書けない場合は `DJANGO_LOG_DIR` に書き込み可能な絶対パスを指定する。
- **管理 UI と HA Docs** は Node.js 26.15.1 と npm 12.2.3 を使う。Node.js 同梱の npm とは版が異なるため、実行前に `node -v` と `npm -v` を確認する。依存を初回導入またはロックファイルと同期するときは下記の `npm ci` を実行する。
- **Terraform** は各 dev の `versions.tf` 指定版（CLI 1.17.3、AWS Provider 6.75.0）と TFLint を用意する。初期化にはプロバイダーの取得元へのアクセスが必要。AWS への反映前に [TFLint と Trivy の両方を実行する](../ha-infra/terraform/README.md#反映前のチェック)。

```bash
python3.14 -V  # 3.14.11
python3.15 -V  # 3.15.3
python3.14 -m venv target/venv-track
python3.15 -m venv target/venv-calc
target/venv-track/bin/python -m pip install -r ha_track/requirements.txt -r ha_track/requirements-dev.txt
target/venv-track/bin/python -m pip check
target/venv-calc/bin/python -m pip install -r ha-calc-api/requirements-dev.txt
target/venv-calc/bin/python -m pip check
npm --prefix ha-root-front ci
npm --prefix ha-docs ci
```

## 実行

```bash
v=ha-tools/scripts/verification
bash "$v/java.sh" ha-api ha-dashboard
(source target/venv-track/bin/activate && bash "$v/python.sh" ha_track)
(source target/venv-calc/bin/activate && bash "$v/python.sh" ha-calc-api)
bash "$v/frontend.sh"
bash "$v/terraform.sh" 01_applications
bash "$v/terraform.sh" 02_analytics
```

Java・Python・Terraform はモジュール名の代わりに `--all` を渡すとその領域を全件実行する。`bash "$v/all.sh"` は4領域の標準検証を順に実行し、最初の失敗で停止する。`python.sh --all` は両モジュールを同じ Python で実行する。採用版の検証では上記の個別実行を使う。

**結合・E2E は別途実行する。** Java の integration タグ（OpenAPI、専用 MySQL）、DynamoDB Local、Playwright は専用環境や明示的な有効化が必要。[結合テスト手順](content/04_plans/1275-phase2/plan.md)で影響するものを追加する。認証・認可、回帰テストも影響範囲から外さない。

Dashboard の画面・セキュリティ・出力機能は、[Playwright の準備と失敗時の調査](../ha-dashboard/README.md#ブラウザー回帰テスト)に従う。`java.sh ha-dashboard` が成功した直後は、ブラウザーを導入して `npm --prefix ha-dashboard run test:e2e:prebuilt` を実行する。資材の編集後や単独実行では `npm --prefix ha-dashboard run test:e2e` でビルドし直す。Java CodeBuild は Dashboard ジョブだけでこの結合テストを追加実行する。Docker デーモンに加え、Playwright の OS 依存を導入できる Linux イメージとダウンロード先への接続が必要。

管理 UI は `npm --prefix ha-root-front exec -- playwright install chromium` の後に [E2E と管理 API 結合テスト](../ha-root-front/README.md#単体テスト)を実行する。Dashboard と同じ版の Chromium を導入済みなら再取得は不要。

### HA Docs の掲載・表示変更

`all.sh` とは別に、[単体テスト、静的生成、配信物検査](README.md#build-setup)を順に実行する。静的サーバーで変更記事の URL を直接開き、メニュー・検索と掲載対象を確認する。

```bash
npm --prefix ha-docs test
npm --prefix ha-docs run generate
node --test ha-docs/tests/static/output.test.mjs
```

## 検証範囲と出力先

[Java の行・分岐カバレッジ下限と実測値](java-coverage.md)

| 領域 | 実行内容 | レポート |
| --- | --- | --- |
| Java の依存と配置 | 各モジュールの `*ArchitectureTest` を標準の JUnit で実行する。Web は業務 Controller ごとに同じ機能の同名の具象 Service が 1 件注入されることを検査する。具象 Service は配置、命名と `@Service` の対応、共通ファイル入出力と健康情報 API は例外契約を検査する。業務層は機能と CRUD、DB は Mapper を検査する。各テストで検査対象の読み込みと依存方向を確認する | `target/surefire-reports/TEST-*ArchitectureTest.xml`。CI は対象と依存先を検査する。共通層を変更したときは `java.sh --all` で全利用先を検査する |
| Java の自作例外 | [ExceptionArchitectureTest](../ha-common/shared/src/test/java/jp/co/ha/architecture/ExceptionArchitectureTest.java) が各モジュールの本番クラスを継承関係で分類し、検査例外は `BaseException`、非検査例外は `BaseRuntimeException` の配下にあることを確認する。内部・ネストクラスや名前が `Exception` で終わらない型も対象。該当する例外がない場合も本番クラスの読み込みは必須 | 7 モジュールそれぞれの `target/surefire-reports/TEST-jp.co.ha.architecture.ExceptionArchitectureTest.xml`。違反時はクラス名と期待する基底クラスを確認する |
| Java | [親 POM](../ha-pom/pom.xml) の `clean verify`（`local,ci-quality`、`!integration`）でコンパイル、JUnit、JaCoCo、Checkstyle、SpotBugs、既知指摘比較を各1回実行 | 各モジュールの `target/` 以下の `surefire-reports/`、`failsafe-reports/`（生成時）、`checkstyle-result.xml`、`spotbugsXml.xml`、`site/jacoco/index.html` と `jacoco.xml` |
| Dashboard の画面資材 | `java.sh` が `npm audit` を実行し、high 以上で失敗する。[Dashboard POM](../ha-dashboard/pom.xml) が `npm ci` と [本番ビルド](../ha-dashboard/package.json)（strict 型検査、ESLint、Node テスト、Vite）を実行 | `ha-dashboard/target/generated-resources/dashboard/` と実行 JAR。MockMvc でログイン画面の参照先と配信内容、テンプレート検査で CSP の規約を確認 |
| Dashboard の E2E | [3ブラウザー×3画面幅](../ha-dashboard/playwright.config.ts) で認証、TOP、単票・一括登録、照会、ファイル受信、計算、設定、パスワード再設定、問い合わせ、共通 UI を検証。Chromium で [#1354 の各幅](content/04_plans/1354/tasks.md)も確認 | `ha-dashboard/target/playwright.xml` を Java CI の JUnit レポートに収集。ケース名・結果・所要時間と失敗位置を記録し、画面内容と通信本文は保存しない |
| Python | Ruff check・format check の後、Track は Django のシステムチェックと単体テスト、計算 API は unittest。いずれも Coverage で実行 | サービスごとの `coverage.xml` とログの合計。下限は各 `.coveragerc` |
| 管理 UI | [npm scripts](../ha-root-front/package.json) の lint、typecheck、test:coverage。Vitest は1回 | `ha-root-front/reports/junit.xml`、`ha-root-front/coverage/` の HTML・Cobertura。下限は [vitest.config.mjs](../ha-root-front/vitest.config.mjs) |
| Terraform | dev と子モジュールの `.tf`、[共通の TFLint 設定](../ha-infra/terraform/.tflint.hcl)を一時コピーし、[検証処理](../ha-tools/scripts/verification/terraform.sh)で再帰的 fmt チェック、`init -backend=false -input=false`、validate、dev と子モジュールそれぞれの TFLint | 終了コードと診断ログ。ローカルの tfvars・state・ロックはコピーしない。AWS リソースへの反映、実環境や drift の確認は行わない |

Java のアプリ指定では Maven の `-pl` と `-am` で依存先を含める。ローカルで ha-common、ha-db、ha-business、ha-pom を指定すると利用側を含む全リアクターに広げる。CodeBuild は既存のジョブ分割を維持するため `--ci "$TARGET_MODULE"` で指定モジュールと依存先に限定する。共通変更は全利用側のジョブまたはローカルの全件で確認する。

CodeBuild のランタイム・依存導入・キャッシュ・レポートグループは各 buildspec で管理する。Java は JUnit XML、Track は Cobertura、管理 UI は JUnit XML と Cobertura を収集する。計算 API は XML を生成し、下限判定と数値をビルドログで確認する。

Dashboard 単体の確認は `bash ha-tools/scripts/verification/java.sh ha-dashboard` を使う。配布用イメージは [CD と同じ Dockerfile](../ha-infra/cd/buildspec-ha-dashboard-cd-dev.yml) で `docker build --pull --platform linux/amd64 -f Dockerfile.ha-dashboard -t ha-dashboard:verify .` を実行する。Node ステージでテンプレートから Tailwind CSS を生成し、ビルド済み資材を Maven に渡す。JRE ステージには実行 JAR をコピーする。JAR 内の `META-INF/dashboard/manifest.json` を取り出し、各入口と静的 import の `file` と `css` が `BOOT-INF/classes/` 配下にあることを確認する。`/login`、`/accountregist/input`、`/accountrecovery/index` の各画面で `ui` の JS・CSS を HTTP 200 で取得し、旧 CSS や `common` 入口への参照がないことを確認する。

[DashboardMySqlTest](../ha-dashboard/src/test/java/jp/co/ha/dashboard/DashboardMySqlTest.java) と [RootPasswordIntegrationTest](../ha-root-api/src/test/java/jp/co/ha/root/config/RootPasswordIntegrationTest.java) は専用の MySQL に ha-db の Flyway SQL を適用する。イメージ変更時は Compose とテストを揃える。TOP 表示の[架空データ](../ha-dashboard/src/test/resources/fixtures/dashboard-top.sql)は MockMvc テスト後にロールバックする。

[Java の Checkstyle 設定](../ha-tools/config/checkstyle/checkstyle.xml) は、Service・Component 型のインスタンスフィールド名がそれぞれ `Service`・`Component` で終わることと、クラス内のメソッドが public、protected、アクセス修飾子なし、private の順であることを検査する。次の5型には専用のフィールド名を使用する。

| 型 | フィールド名 |
| --- | --- |
| `SlackApiComponent` | `slack` |
| `AwsS3Component` | `s3` |
| `AwsSesComponent` | `ses` |
| `AwsSqsComponent` | `sqs` |
| `AwsSystemsManagerComponent` | `ssm` |

## 脆弱性検査

依存宣言・ロックファイル、Dockerfile、IaC を変更したら対応する行を通常の品質検証に追加する。共通の監査処理を変更した場合は全行と `bash ha-tools/scripts/verification/test.sh` を実行する。監査は外部の公開情報に接続するため、ローカルの `all.sh` とは分けて実行する。

リポジトリルートで `v=ha-tools/scripts/verification` を設定する。Linux では Python 3.11 以上、対象版の Node.js と npm、Python の venv、イメージ検査には Docker を用意する。Trivy がない Linux x86_64 環境では `scanner=$(bash "$v/install-trivy.sh") && export PATH="$scanner:$PATH"` で固定版のハッシュ検証と配置を行う。

| 変更対象 | コマンド | 範囲 |
| --- | --- | --- |
| 管理 UI・ha-docs | `python3 "$v/security.py" npm` | Node.js 26・npm 12。[npm audit](https://docs.npmjs.com/cli/v12/commands/npm-audit/) で両ロックの開発用・間接依存を含める |
| Dashboard | `bash "$v/java.sh" ha-dashboard` | 既存の npm 監査を使用。週次は同じロックを `python3 "$v/security.py" ha-dashboard` で検査 |
| Track・計算 API | 各 venv で `bash "$v/audit-python.sh" ha_track`、`bash "$v/audit-python.sh" ha-calc-api` | Track は Python 3.14.11 で本番・開発用、計算 API は 3.15.3 で開発用を確認。対象ごとに JSON・XML を出力する |
| DB ツール・API テスト | 3.15.3 の venv で `bash "$v/audit-python.sh" tools` | 各ディレクトリの requirements を個別に解決 |
| Terraform・計算 API テンプレート | `python3 "$v/security.py" iac` | Trivy config で 2 基盤の .tf と CloudFormation を検査。ローカルの tfvars・state は渡さない |
| 開発・試験用 MySQL | `python3 "$v/security.py" image mysql:9.7.4.1-work3g.1` | `docker build --pull --platform linux/amd64 -f Dockerfile.mysql -t mysql:9.7.4.1-work3g.1 .` で検査対象を作る。公式ベースと区別する |
| Dockerfile とイメージ内の依存 | `python3 "$v/security.py" image "$IMAGE"` | 変更した Dockerfile を CD と同じ `docker build --pull --platform linux/amd64` でビルドし、そのローカルタグを IMAGE に設定。Batch と Dashboard は Compose 用の `--target development` も別タグでビルドし、両方を [Trivy image](https://trivy.dev/docs/latest/target/container_image/) で検査 |

[pip-audit](https://github.com/pypa/pip-audit) は一時 venv からモジュールごとに別プロセスで実行する。間接依存を解決し、検査をスキップしたパッケージがあれば失敗する。検出した GHSA または CVE の ID を [GitHub Advisory Database](https://docs.github.com/en/rest/security-advisories/global-advisories) と照合する。公開情報に該当なし、照合可能な ID なし、判定不能は不明とする。パッケージ名・版を公開レジストリへ送信するため、非公開依存を追加する際は送信先を見直す。

### 検出時の判断

- `target/security/<対象>.json` に検出一覧、同名の XML に JUnit の判定を記録する。イメージは `image.json` と `image.xml` を使うので連続実行時はイメージごとに退避する。生の標準エラー、IaC 本文、環境変数は成果物に含めない。
- 終了コード 0 は検出なし、または警告のみ。Medium（npm の moderate を含む）は利用経路と影響を確認して対応要否を決め、Low も記録する。1 は Critical・High・不明の検出、2 は検査不能・出力不整合。インストール失敗を含め非ゼロならマージ・配布を保留する。異常時は接続、ツールの版、対象ファイル、レポートの更新時刻を確認し、原因を解消して再実行する。
- 担当者は対象コミット、モジュール・版、検出 ID、重要度、修正版、到達可能性、対応と再検査結果を記録する。機密を含む調査は公開 Issue に記載しない。依存更新・設定修正後は同じ対象で再検査し、通常のテストも実行する。
- 修正版なし等で対応を保留する場合は管理者が例外ごとに **検出 ID・対象版・理由・影響範囲・代替対策・担当者・承認者・再確認期限・追跡先** を記録する。週次検査ごとに期限と修正版を確認し、期限切れは再審査する。記録だけでは CI を通過しない。検査エラーの除外、一括無視、期限の自動延長は行わない。

定期実行、通知先、CodeBuild の権限は[導入手順](../ha-infra/README.md#脆弱性検査の導入)を参照する。

## 失敗時の確認

1. 非ゼロの終了コードと `FAIL` のステップを確認する。引数不正は 2、検証ツールの失敗はその終了コードを返す。後続ステップは未検証。古いレポートと区別するため更新時刻も確認する。
2. `target/verification/` の該当ログまたは `bash "$v/java.sh" --verbose ha-api` のように先頭に `--verbose` を付けて、処理段階、エラー種別、ファイル位置、件数を確認する。ログには診断用に抽出した情報だけを残す。例外本文や入力値は転記せず、詳細は該当ツールのレポートで確認する。
3. テスト総数・成功・失敗（エラーを含む）・スキップと品質ゲートを確認する。Java は行・分岐のいずれかのカバレッジが各モジュールの POM で定めた下限を下回ると失敗する。Checkstyle はテストも、SpotBugs は本番コードを検査する。全 SpotBugs 指摘を失敗にする追加調査では Maven に `-Dspotbugs.maxAllowedViolations=0` を指定する。
4. 新規指摘は修正し、解消分は[既知指摘一覧](../ha-tools/config/java-static-analysis-baseline.tsv)から削除する。Checkstyle はモジュール・相対パス・ルール・前後空白を除いた行、SpotBugs はモジュール・クラス・ルール・指摘ハッシュで照合する。現状の一覧は例として `java ha-tools/ci/JavaQualityGate.java list ha-common ha-common/target jar` で確認できる。ESLint の解消分は `ha-root-front` で `npm exec -- eslint . --prune-suppressions` を実行し差分を確認する。
5. 原因修正後に失敗箇所と関連範囲を再検証する。スクリプト変更時は `bash "$v/test.sh"` で選択範囲、呼び出し回数、異常終了とログの扱いを確認し、実ツールでも検証する。
