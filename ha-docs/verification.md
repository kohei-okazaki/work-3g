# 品質検証の実行方法とレポート

ローカルと [CodeBuild](../ha-infra/ci/) で同じ[検証スクリプト](../ha-tools/scripts/verification/)を使う。対象の選び方と完了条件は [code-change-verification](../.agents/skills/code-change-verification/SKILL.md) を参照する。

## 準備

Windows 11 では WSL2 の Bash を使う。リポジトリルートで実行し、ツール・仮想環境・node_modules を実行側の OS に揃える。Dashboard の npm 依存は Maven が導入する。Python と管理 UI の依存は事前に導入する。

- **Java** は JDK 25、Maven、UTF-8 ロケールを用意する。Dashboard と管理 API の認証テストは通常の CI 対象にも含まれる。Docker デーモンと Testcontainers から利用できる MySQL イメージが必要。
- **Dashboard を含む Java 検証** は Node.js 24.15.0、npm 11.12.1 と npm レジストリへの接続を用意する。実行前に [資材の変更監視](../ha-dashboard/README.md#フロントエンドの開発) を終了する。`clean verify` が出力先と依存ディレクトリを作り直す。
- **Python** は 3.14 の仮想環境で次の依存を導入する。Track は `APP_ENV=local` で実行する。既定のログ先に書けない場合は `DJANGO_LOG_DIR` に書き込み可能な絶対パスを指定する。
- **管理 UI** は Node.js 24 を使う。依存を初回導入またはロックファイルと同期するときは下記の `npm ci` を実行する。
- **Terraform** は各 dev の `versions.tf` 指定版を使う。現在は CLI 1.17.3 と AWS Provider 6.75.0。初期化にはプロバイダーの取得元へのアクセスが必要。既存の CI に Terraform ジョブはない。

```bash
python -m pip install -r ha_track/requirements.txt -r ha_track/requirements-dev.txt -r ha-calc-api/requirements-dev.txt
npm --prefix ha-root-front ci
```

## 実行

```bash
v=ha-tools/scripts/verification
bash "$v/java.sh" ha-api ha-dashboard
bash "$v/python.sh" ha_track
bash "$v/python.sh" ha-calc-api
bash "$v/frontend.sh"
bash "$v/terraform.sh" 01_applications
bash "$v/terraform.sh" 02_analytics
```

Java・Python・Terraform はモジュール名の代わりに `--all` を渡すとその領域を全件実行する。`bash "$v/all.sh"` は4領域の標準検証を順に実行し、最初の失敗で停止する。個別実行と全体実行を重ねる必要はない。

**結合・E2E は別途実行する。** Java の integration タグ（OpenAPI、専用 MySQL）、DynamoDB Local、Playwright は専用環境や明示的な有効化が必要。[結合テスト手順](content/04_plans/1275-phase2/plan.md)で影響するものを追加する。認証・認可、回帰テストも影響範囲から外さない。

Dashboard の画面・セキュリティ・出力機能は、[Playwright の準備と失敗時の調査](../ha-dashboard/README.md#ブラウザー回帰テスト)に従う。`java.sh ha-dashboard` が成功した直後は、ブラウザーを導入して `npm --prefix ha-dashboard run test:e2e:prebuilt` を実行する。資材の編集後や単独実行では `npm --prefix ha-dashboard run test:e2e` でビルドし直す。Java CodeBuild は Dashboard ジョブだけでこの結合テストを追加実行する。Docker デーモンに加え、Playwright の OS 依存を導入できる Linux イメージとダウンロード先への接続が必要。

## 検証範囲と出力先

[Java の行・分岐カバレッジ下限と実測値](java-coverage.md)

| 領域 | 実行内容 | レポート |
| --- | --- | --- |
| Java の依存と配置 | 各モジュールの `*ArchitectureTest` を標準の JUnit で実行する。Web は業務 Controller ごとに同じ機能の同名 Service が 1 件注入され、その実装が登録対象であることを検査する。業務層は機能と CRUD、DB は Mapper を検査する。各テストで検査対象の読み込みと依存方向を確認する | `target/surefire-reports/TEST-*ArchitectureTest.xml`。CI は対象と依存先を検査する。共通層を変更したときは `java.sh --all` で全利用先を検査する |
| Java | [親 POM](../ha-pom/pom.xml) の `clean verify`（`local,ci-quality`、`!integration`）でコンパイル、JUnit、JaCoCo、Checkstyle、SpotBugs、既知指摘比較を各1回実行 | 各モジュールの `target/` 以下の `surefire-reports/`、`failsafe-reports/`（生成時）、`checkstyle-result.xml`、`spotbugsXml.xml`、`site/jacoco/index.html` と `jacoco.xml` |
| Dashboard の画面資材 | `java.sh` が `npm audit` を実行し、high 以上で失敗する。[Dashboard POM](../ha-dashboard/pom.xml) が `npm ci` と [本番ビルド](../ha-dashboard/package.json)（strict 型検査、ESLint、Node テスト、Vite）を実行 | `ha-dashboard/target/generated-resources/dashboard/` と実行 JAR。MockMvc でログイン画面の参照先と配信内容、テンプレート検査で CSP の規約を確認 |
| Dashboard の E2E | [3ブラウザー×3画面幅](../ha-dashboard/playwright.config.ts) で認証、TOP、単票・一括登録、照会、ファイル受信、計算、設定、パスワード再設定、問い合わせ、共通 UI を検証。Chromium で [#1354 の各幅](content/04_plans/1354/tasks.md)も確認 | `ha-dashboard/target/playwright.xml` を Java CI の JUnit レポートに収集。ケース名・結果・所要時間と失敗位置を記録し、画面内容と通信本文は保存しない |
| Python | Ruff check・format check の後、Track は Django のシステムチェックと単体テスト、計算 API は unittest。いずれも Coverage で実行 | サービスごとの `coverage.xml` とログの合計。下限は各 `.coveragerc` |
| 管理 UI | [npm scripts](../ha-root-front/package.json) の lint、typecheck、test:coverage。Vitest は1回 | `ha-root-front/reports/junit.xml`、`ha-root-front/coverage/` の HTML・Cobertura。下限は [vitest.config.mjs](../ha-root-front/vitest.config.mjs) |
| Terraform | dev と子モジュールの .tf を一時コピーし、[既存の検証処理](../.agents/skills/terraform-development/scripts/validate.sh)で再帰的 fmt チェック、`init -backend=false -input=false`、validate、dev に設定があれば TFLint | 終了コードと診断ログ。ローカルの tfvars・state・ロックはコピーしない。AWS リソースへの反映、実環境や drift の確認は行わない |

Java のアプリ指定では Maven の `-pl` と `-am` で依存先を含める。ローカルで ha-common、ha-db、ha-business、ha-pom を指定すると利用側を含む全リアクターに広げる。CodeBuild は既存のジョブ分割を維持するため `--ci "$TARGET_MODULE"` で指定モジュールと依存先に限定する。共通変更は全利用側のジョブまたはローカルの全件で確認する。

CodeBuild のランタイム・依存導入・キャッシュ・レポートグループは各 buildspec で管理する。Java は JUnit XML、Track は Cobertura、管理 UI は JUnit XML と Cobertura を収集する。計算 API は XML を生成し、下限判定と数値をビルドログで確認する。

Dashboard 単体の確認は `bash ha-tools/scripts/verification/java.sh ha-dashboard` を使う。配布用イメージは [CD と同じ Dockerfile](../ha-infra/cd/buildspec-ha-dashboard-cd-dev.yml) で `docker build --platform linux/amd64 -f Dockerfile.ha-dashboard -t ha-dashboard:verify .` を実行する。Node ステージでテンプレートから Tailwind CSS を生成し、ビルド済み資材を Maven に渡す。JRE ステージには実行 JAR をコピーする。JAR 内の `META-INF/dashboard/manifest.json` を取り出し、各入口と静的 import の `file` と `css` が `BOOT-INF/classes/` 配下にあることを確認する。`/login`、`/accountregist/input`、`/accountrecovery/index` の各画面で `ui` の JS・CSS を HTTP 200 で取得し、旧 CSS や `common` 入口への参照がないことを確認する。

[DashboardMySqlTest](../ha-dashboard/src/test/java/jp/co/ha/dashboard/DashboardMySqlTest.java) と [RootPasswordIntegrationTest](../ha-root-api/src/test/java/jp/co/ha/root/config/RootPasswordIntegrationTest.java) は専用の MySQL に ha-db の Flyway SQL を適用する。イメージ変更時は Compose とテストを揃える。TOP 表示の[架空データ](../ha-dashboard/src/test/resources/fixtures/dashboard-top.sql)は MockMvc テスト後にロールバックする。

[Java の Checkstyle 設定](../ha-tools/config/checkstyle/checkstyle.xml) は、Service・Component 型のインスタンスフィールド名がそれぞれ `Service`・`Component` で終わることと、クラス内のメソッドが public、protected、アクセス修飾子なし、private の順であることを検査する。次の5型には専用のフィールド名を使用する。

| 型 | フィールド名 |
| --- | --- |
| `SlackApiComponent` | `slack` |
| `AwsS3Component` | `s3` |
| `AwsSesComponent` | `ses` |
| `AwsSqsComponent` | `sqs` |
| `AwsSystemsManagerComponent` | `ssm` |

## 失敗時の確認

1. 非ゼロの終了コードと `FAIL` のステップを確認する。引数不正は 2、検証ツールの失敗はその終了コードを返す。後続ステップは未検証。古いレポートと区別するため更新時刻も確認する。
2. `target/verification/` の該当ログまたは `bash "$v/java.sh" --verbose ha-api` のように先頭に `--verbose` を付けて、処理段階、エラー種別、ファイル位置、件数を確認する。ログには診断用に抽出した情報だけを残す。例外本文や入力値は転記せず、詳細は該当ツールのレポートで確認する。
3. テスト総数・成功・失敗（エラーを含む）・スキップと品質ゲートを確認する。Java は行・分岐のいずれかのカバレッジが各モジュールの POM で定めた下限を下回ると失敗する。Checkstyle はテストも、SpotBugs は本番コードを検査する。全 SpotBugs 指摘を失敗にする追加調査では Maven に `-Dspotbugs.maxAllowedViolations=0` を指定する。
4. 新規指摘は修正し、解消分は[既知指摘一覧](../ha-tools/config/java-static-analysis-baseline.tsv)から削除する。Checkstyle はモジュール・相対パス・ルール・前後空白を除いた行、SpotBugs はモジュール・クラス・ルール・指摘ハッシュで照合する。現状の一覧は例として `java ha-tools/ci/JavaQualityGate.java list ha-common ha-common/target jar` で確認できる。ESLint の解消分は `ha-root-front` で `npm exec -- eslint . --prune-suppressions` を実行し差分を確認する。
5. 原因修正後に失敗箇所と関連範囲を再検証する。スクリプト変更時は `bash "$v/test.sh"` で選択範囲、呼び出し回数、異常終了とログの扱いを確認し、実ツールでも検証する。
