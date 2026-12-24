# #1388 HTTPS 移行の結合・回帰検証

2026-12-24、`feature/version1.0.0` の `6481187f3` と今回追加した試験を対象に確認。前提は [#1293](https://github.com/kohei-okazaki/work-3g/issues/1293) の [AC-01〜07](spec.md#受入条件)。**配布保留**。ローカルの成功は AWS での成功を意味しない。[セキュリティレビュー](security.md)と[反映後の実機確認票](aws-checks.md)を併用する。

## 親 Issue の完了条件との対応

以下は No.9 時点の判定。No.10 での要件・運用・料金の更新と配布保留の再確認は [最終確認記録](tasks.md#no10-の確認記録)を参照する。

番号は親の「完了条件」の掲載順。No.1〜8 の個別結果と変更前の条件は [検証記録](tasks.md) に残す。ここでは今回の横断判定と残作業を示す。

| 番号・完了条件 | 受入条件・担当 No. | 今回の根拠と未完了事項 |
| --- | --- | --- |
| 1 全 Phase | AC-07・1〜10 | No.1〜8 の成果と本検証を突合。No.10 の要件・運用・料金確定が残る |
| 2 local HTTP | AC-05・1、5〜7 | Compose の経路と設定差分、下記の HTTP 結合試験を照合。No.5 は隔離 Compose、今回は既存一式の同時起動を未実施 |
| 3 dev 公開 HTTPS | AC-01・02・2、3、5、6 | 既知 Host・パス・送信元の判定、HTTPS への転送、専用ポートを検証。実機 A1〜A5 |
| 4 ALB の集約 | AC-02・3 | Dashboard と公開対象の API が同じ ALB に登録され、無効時 0、有効時 1。実機 A1 |
| 5 ACM | AC-01・2 | 東京と米国東部の対象名、既存 ARN、新規発行、検証 CNAME 保持のモック。発行・更新は A1、B7 |
| 6 管理画面の配信 | AC-03・4、8 | OAC、鍵、配信経路、成果物、無効化順を検証。匿名取得・旧 Website の閉鎖は A6、B4 |
| 7 タスク直接受信禁止 | AC-02・3、7 | 対象 SG とポート、Track の内部限定を検証。実効 SG は A4 |
| 8 ALB の切替 | AC-06・3、8 | 希望数 0、稼働中、管理 API のみ追加、一般 API の公開あり・なし、初回と既存更新を組み合わせた |
| 9 無効時の直接受信 | AC-02・06・3、7 | `stop_alb` と新しい停止計画で ALB の SG・関連付けを解除。直接受信の追加なし。実機 A4、B7 |
| 10 不要な再作成の防止 | AC-06・3、4、8 | 同一入力の対照計画と停止・再開計画を比較。モックでは置換 0。実 State での差分は反映前に利用者が判定 |
| 11 Cloud Map | AC-05・7 | サービス登録、内部 URL、呼出元 SG、署名検証を照合。VPC の実際の名前解決・疎通は B5 |
| 12 認証とブラウザー | AC-04・5、6 | 実際のフィルター・セッション・認可・CORS・CSRF とブラウザー操作を確認。実 TLS、メール、混在コンテンツは B1〜B3 |
| 13 RDS | AC-05・7 | 非公開・保存時暗号化・TLS 必須の定義を確認。接続ごとの TLS は B6 |
| 14 NAT・WAF | AC-06・1、3、4 | アプリ基盤のモックに新規 NAT Gateway・WAF なし。WAF の指摘は配布判断が必要 |
| 15 料金 | AC-07・1、10 | [費用試算](plan.md#追加費用の前提)あり。最新の公式単価、無料枠、稼働時間別の再計算は No.10 |
| 16 テスト | AC-01〜07・2〜9 | 下表と再実行コマンド。失敗を区別し、業務コード・認証・品質基準は変更していない |
| 17 レビュー | AC-07・9 | [指摘と対応](security.md)を参照。例外未承認 |
| 18 README と設計 | AC-07・1〜8、10 | ALB の転送ポートの誤記を修正。非機能要件との相違は No.10 に引き継ぐ |
| 19 反映と復旧 | AC-06・07・3、4、6、8 | [基盤の切替](../../../../ha-infra/terraform/README.md#共有-alb-の切り替え)と[アプリの切替・復旧](../../../../ha-infra/cd/README.md)を確認。実行は未実施 |
| 20 実機限定項目 | AC-07・9、10 | [A1〜B7](aws-checks.md)に前提・操作・期待結果・証跡・中止判断を集約。全件未実施 |

## 結果

| 区分 | 対象 | 観測した結果と限界 |
| --- | --- | --- |
| 成功 | Terraform 1.17.3、AWS Provider 6.75.0、TFLint 0.66.0 | fmt、backend 無効の初期化、validate、ルート・モジュールの TFLint、アプリ基盤の Mock 65 件。ALB 試験 25 件を単独でも再確認 |
| 成功 | ALB 切替 | [テスト入力](../../../../ha-infra/terraform/01_applications/modules/tests/public_alb.tftest.hcl) と [差分検査](../../../../ha-infra/terraform/01_applications/modules/tests/alb_switch.mjs)。Dashboard と管理 API は希望数各 1、一般 API 非公開、管理画面配信あり。停止時に ALB 関連 16 資源だけ削除、再開時に同じ 16 資源だけ作成。両サービスの更新属性は関連付けと起動猶予。RDS と 2 個の SG のモック差分は設定不変の対照計画でも発生。別途、再開計画の管理 API サービスを置換する模擬入力を与え、検査が終了 1 になることを確認 |
| 成功 | JDK 25、Spring Boot 4.2.0、Spring Security 7.2.0 | 標準 JUnit 1,146 件、失敗・スキップ 0。common 226、db 89、business 302、Dashboard 242、一般 API 58、管理 API 161、Batch 68。JaCoCo 判定成功。Checkstyle・SpotBugs の新規指摘 0。追加した管理 API 結合テストのフィールド名 3 件は別途検出・修正後 Checkstyle を再実行し 0 |
| 成功 | Track、CD | Python 3.14.11、Django 5.2.20。Ruff・書式・システムチェック、Track 33 件、カバレッジ 91%。ECS 配布 15 件、画面配布 7 件。希望数 0、旧版混在、未登録、異常、競合、配布・無効化失敗を含む |
| 成功 | 管理画面 | Node.js 24.15.0、Nuxt 4.7.1、Vue 3.5.48。ESLint・型検査、Vitest 183 件、行 84.55%、分岐 83.10%。生成物の検査と CloudFront Function モックで 11 経路・42 資材、未知パス、別 Host を確認。API 応答を模擬した Chromium 7 件も成功 |
| 成功 | Dashboard の HTTP 8080 | [DashboardPlaywrightIT](../../../../ha-dashboard/src/test/java/jp/co/ha/dashboard/DashboardPlaywrightIT.java) 1 件。Testcontainers の専用 MySQL 9.7.4 に Flyway を適用。実際のフォーム認証、Cookie、再読込、更新、CSRF、ログアウトを確認。一般 API への登録と外部送信はテスト用の代替。型検査・ESLint 成功。3 ブラウザー × 3 画面サイズ × 16 件の再実行で 144 件成功 |
| 成功 | 管理画面と管理 API | [RootSessionPlaywrightIT](../../../../ha-root-api/src/test/java/jp/co/ha/root/config/RootSessionPlaywrightIT.java) 1 件。Chromium が local 8083 から 8082 に接続。ログイン、Cookie 属性、再読込、CSRF 欠落の PUT 403、許可された PUT 200、資格情報付き CORS、再照会、ログアウト 204、保護 API 401。認証・認可・HTTP は実装、ユーザー情報取得と更新先等はテスト用の代替。DB 永続化はこの試験の対象外 |
| 成功 | 内部 HTTP | ループバックに固定した追加試験で Batch の `ActuatorHealthCheckClient` から local の一般 API 8081 と管理 API 8082 に接続し両方 200・UP。DB はメモリー上の H2。Java の `HealthInfoMigrateApi` から Django 8086 へ架空の 1 件を送信。署名不一致 401、正しい署名 200、保存モック呼出 1 回。Cloud Map、RDS、DynamoDB の実接続は未実施 |
| 成功 | 設計書 | サイトのテスト 14 件。変更した Markdown の相対リンク・アンカーと表の列数を確認 |
| 失敗 | 機械検査 | 公開構成の Trivy と設計書の npm 監査で配布停止の指摘あり。[検査別の件数・再検査と担当](security.md#機械検査とリリース条件)を参照 |
| 未実施 | 通常の Compose 全体と dev | Docker MCP の local プロファイルで通常のサービスは停止中。通常の [Compose](../../../../ha-tools/docker/docker-compose.yml) はホストの AWS 設定、既存 DB、外部サービスを利用するため起動せず。No.1 開始時から Compose と Dockerfile に差分なし。実データ・秘密値・実 State を使わず、ドメイン購入・AWS 反映・実配布なし |

Dashboard 初回は WebKit で 5 件失敗。3 件は `Set-Cookie` が `SameSite=Lax` でも Playwright の Cookie 一覧に `None` と出る現象を単独で再現した。[テスト](../../../../ha-dashboard/e2e/dashboard.spec.ts)で応答の属性を直接検査し、ブラウザー側でも HttpOnly・Secure の有無とセッションの維持を確認した。タブレットのログイン画面遷移とスマートフォンの CSV 一括登録の 2 件は全件再実行で再現せず、原因は未確定。No.5 の再発時の調査対象とする。今回の記録は `target/issue1388/dashboard-first.xml` と `target/issue1388/dash/ha-dashboard/target/playwright.xml`。

## ローカルでの再実行

リポジトリルートで [標準検証の前提](../../../verification.md)を揃える。今回は Java とフロントを追跡ソースの隔離コピーで実行した。標準 JUnit は結合試験を追加する前に実行し、追加後は下記の個別の Maven コマンドと Dashboard の型検査・ESLint で変更箇所を再検証した。Java は JDK 25 と Maven、テスト専用 MySQL 用のローカル Docker を使う。Track は開発用依存を含む専用 venv を有効にする。ローカル実値や AWS プロファイルは持ち込まない。

```bash
set -euo pipefail
v=ha-tools/scripts/verification
bash "$v/java.sh" --verbose --all
mvn -B -ntp -f ha-pom/pom.xml -pl :ha-root-api,:ha-dashboard -am \
  -P local,ci-quality checkstyle:check -Dcheckstyle.failOnViolation=true
npm --prefix ha-dashboard run typecheck
npm --prefix ha-dashboard run lint
bash "$v/python.sh" --verbose ha_track
python -B ha-infra/cd/test_deploy_ecs.py
python -m ruff check ha-infra/cd
python -m ruff format --check ha-infra/cd
node --test ha-infra/cd/test_deploy_root_front.mjs
npm --prefix ha-root-front ci
bash "$v/frontend.sh"
npm --prefix ha-root-front run test:e2e -- --trace off
npm --prefix ha-docs test
git diff --check 6481187f3
```

HTTP 結合試験には Playwright 1.65.2 に対応するブラウザーを用意する。Dashboard は Chromium・Firefox・WebKit、管理画面は Chromium。8080・8082・8083 が空いていることを確認し、既存サービスに向けない。標準の Java 検証で Dashboard の資材をビルド済みの場合は以下を実行する。結合試験は通常の JUnit 件数と別集計。`surefire.failIfNoSpecifiedTests=false` は対象クラスを持たない依存モジュール用であり、各対象の Surefire で実行 1 件、失敗・スキップ 0 を確認する。

```bash
mvn -B -ntp -f ha-pom/pom.xml -pl :ha-dashboard -am test -P local \
  -Ddashboard.assets.prebuilt=true -Ddashboard.e2e.port=8080 \
  -Dtest=DashboardPlaywrightIT -Dsurefire.failIfNoSpecifiedTests=false
mvn -B -ntp -f ha-pom/pom.xml -pl :ha-root-api -am test -P local \
  -Dtest=RootSessionPlaywrightIT -Dsurefire.failIfNoSpecifiedTests=false
```

Dashboard のブラウザー別の結果は `ha-dashboard/target/playwright.xml`、Java は対象モジュールの `target/surefire-reports/` で確認する。管理 API の結合テストは実行毎にテスト用のパスワードを作り、[専用設定](../../../../ha-root-front/playwright.local.config.mjs)で Nuxt を子プロセスとして起動する。管理画面・API を事前起動する必要はない。ブラウザーの認証値をログやトレースに残さない。

### 内部 HTTP の追加確認

[Batch と内部 API の HTTP 再現手順](internal-http.md)で、既存の [監視クライアントの試験](../../../../ha-batch/src/test/java/jp/co/ha/batch/healthcheck/ActuatorHealthCheckClientTest.java)と [Track の署名試験](../../../../ha_track/api/tests.py)を補完する。標準 JUnit の実行後、管理 API のブラウザー試験と同時に起動しない。API の 8081・8082 と Track の 8086 はループバックに限定し、既存の DB や AWS には接続しない。

### Terraform と静的生成

```bash
set -euo pipefail
terraform fmt -check -recursive ha-infra/terraform/01_applications
bash ha-tools/scripts/verification/terraform.sh 01_applications
src=ha-infra/terraform/01_applications/modules
work=$(mktemp -d)
mkdir "$work/tests"
cp "$src"/*.tf "$work/"
cp "$src"/tests/*.tftest.hcl "$work/tests/"
terraform -chdir="$work" init -backend=false -input=false
terraform -chdir="$work" test
terraform -chdir="$work" test -filter=tests/public_alb.tftest.hcl -verbose -json |
  node "$src/tests/alb_switch.mjs"
export ROOT_FRONT_URL=https://root.dev.example.com
export API_BASE_URL=https://root-api.dev.example.com/api/root/
npm --prefix ha-root-front run generate:dev
node ha-infra/cd/deploy_root_front.mjs check
terraform -chdir="$work" test -filter=tests/root_front.tftest.hcl -verbose -json |
  node "$src/tests/root_front_routes.mjs"
```

[Mock Provider](https://developer.hashicorp.com/terraform/language/tests/mocking) の検証専用データだけを使用する。実 backend、tfvars、State、AWS 認証情報、実機の JSON を持ち込まない。実際の Provider・AWS による置換、証明書の更新、SG の競合、DNS 伝播はこの検査の対象外。
