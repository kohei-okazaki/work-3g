# #1293 作業分担と検証記録

[受入条件](spec.md) · [通信経路と移行計画](plan.md) · [親 Issue](https://github.com/kohei-okazaki/work-3g/issues/1293)

## 実装順と引き継ぎ

チェックは各 Issue の範囲に限る。No.3 と No.4 は No.2 の完了後に独立して着手できる。No.3 の実環境への反映前に No.5・6 のヘルスチェックと認証設定を揃える。

- [x] [No.1 #1380](https://github.com/kohei-okazaki/work-3g/issues/1380) Phase 0。基準コミット、通信表、構成図、入力と出力、移行・切り戻し、費用前提を記録。AC-01〜07 の設計のみ。
- [x] [No.2 #1381](https://github.com/kohei-okazaki/work-3g/issues/1381) Phase 1。[dev](../../../../ha-infra/terraform/01_applications/environments/dev/) と [modules](../../../../ha-infra/terraform/01_applications/modules/) の Provider、既存公開ゾーン参照、両 ACM を実装。新規・既存 ARN・検証レコード重複・入力不足・別リージョンを検証。AC-01。
- [x] [No.3 #1382](https://github.com/kohei-okazaki/work-3g/issues/1382) Phase 2・3・7。ALB、SG、ECS、Alias、出力と旧変数を変更。[Terraform テスト](../../../../ha-infra/terraform/01_applications/modules/tests/)で初回・更新・ON/OFF・希望数・API 公開有無・管理 CIDR 空を組み合わせる。AC-01・AC-02・AC-05・AC-06。
- [x] [No.4 #1383](https://github.com/kohei-okazaki/work-3g/issues/1383) Phase 4。専用 S3・OAC・CloudFront・Alias を定義し、[SPA](../../../../ha-root-front/) の直リンク、欠落資材、ALB 非依存性をローカルで確認。配布保留。AC-01・AC-03・AC-06。
- [x] [No.5 #1384](https://github.com/kohei-okazaki/work-3g/issues/1384) Phase 5。No.3 後に Dashboard、API、共通設定を変更。信頼外の Host・転送ヘッダー、Cookie、メール URL、ヘルスチェック、local の HTTP をテスト。AC-04・AC-05。
- [x] [No.6 #1385](https://github.com/kohei-okazaki/work-3g/issues/1385) Phase 5。管理画面と管理 API の URL、ALB の 8082 と内部監視の 80、CORS、セッション更新・失効、CSRF、再ログインを検証。配布保留。AC-04・AC-05。
- [x] [No.7 #1386](https://github.com/kohei-okazaki/work-3g/issues/1386) Phase 6。Cloud Map・SG と DB クライアントを照合し、署名の成否と ALB 停止時の定義を検証。接続別 TLS の実測は利用者の確認待ち。AC-05。
- [x] [No.8 #1387](https://github.com/kohei-okazaki/work-3g/issues/1387) Phase 8。[画面配布・ECS 判定と外部設定手順](../../../../ha-infra/cd/README.md)を整備し、[生成物、配布失敗、ALB 有無、希望数 0 を検証](#no8-の確認記録)。AWS 反映なし。配布保留。AC-03・AC-06。
- [x] [No.9 #1388](https://github.com/kohei-okazaki/work-3g/issues/1388) Phase 9。No.1〜8 の成果を突合し、Terraform Mock、Java・Python・Nuxt、静的解析、認証と公開範囲のレビュー、実機手順を統合。AC-01〜07。[検証結果と残課題](verification.md)を参照。配布保留。
- [x] [No.10 #1389](https://github.com/kohei-okazaki/work-3g/issues/1389) Phase 10・7。[実行順](../../../../ha-infra/terraform/README.md#https-移行の実行順)・要件・設計・追跡表を最終実装と照合し、[月 730・40 時間の追加料金](cost.md)を再計算。AC-07。[全 Phase の状況](#no10-の確認記録)を参照。配布保留。

## No.1 の確認記録

2026-12-22、リポジトリルートで実施。基準は [計画書](plan.md) 冒頭を参照。

| 観点 | 確認方法と結果 |
| --- | --- |
| AC-01・AC-02 | `git status --short --branch`、`git rev-parse HEAD origin/feature/version1.0.0` で開始点を確認。`git grep -nE 'public_ingress\|public_allowed_cidr\|0\.0\.0\.0/0\|public_ip\|PUBLIC_IP\|PublicIp' -- 'ha-infra/terraform/01_applications/*.tf'` と変数例の比較で、Dashboard の無条件受信、API・管理 API の既定値差、Track の任意受信を特定 |
| AC-03・AC-04 | `git grep -nE 'http://\|API_BASE_URL\|FRONT_URL\|HEALTHINFO_DASHBOARD_URL' -- ha-infra/cd ha-tools/docker/docker-compose.yml 'ha-*/src/main/*.properties' 'ha-*/src/main/*.yml' ha-root-front/env.dev.js ha-root-front/env.local.js` とメール・CORS・Cookie・クライアントの照合で、旧 URL とビルド時の制約を確認 |
| AC-05 | Terraform の SG 付与先と実際の呼び出し元、Cloud Map の 3 名、JDBC・CLI、Track の署名と疎通確認、Compose のポートを照合。内部 HTTP と外部の変更対象を分離 |
| AC-06・AC-07 | 新規は希望数 0 から開始、既存は配布済みイメージを継承、停止時は内部 DNS と認証を維持する設計を机上確認。外部管理設定や実リソースの一致は未確認 |

### 文書の検証

- `npm --prefix ha-docs test` は 14 件成功。`npm --prefix ha-docs run generate` は終了コード 0。Nuxt の設定・非推奨項目、チャンクサイズ、Nitro の依存解決などに警告がある。SSR 無効のため本文の描画確認とは分けた。
- Node.js で変更 4 ファイルの相対リンク先と表の列数を確認し、Playwright の Chromium で計画書の Mermaid を SVG に描画した（16 ノード、22 辺）。`git diff --check` と新規文書の空白検査に問題なし。
- 文書のみの変更で、Terraform、アプリ、テストが参照する API 契約の変更はない。実装・結合テストは後続の担当に残す。

## No.2 の確認記録

2026-12-22、`feature/version1.0.0` の `d0282e48c` を基点に確認。AC-01 のうち [証明書と DNS 検証](../../../../ha-infra/terraform/01_applications/modules/public_certificates.tf)が対象。AWS 反映、実 State の操作、配信用 Alias の作成は行っていない。

- Terraform 1.17.3、AWS Provider 6.75.0、TFLint 0.66.0 を使用。Provider は公式配布の SHA-256 と照合した Linux 版を一時ミラーから取得した。`bash ha-tools/scripts/verification/terraform.sh --verbose 01_applications` は成功。隔離したコピーで `fmt -check -recursive`、`init -backend=false`、`validate` とルート・子の TFLint を実行。変数例は一時コピーの拡張子を `.tfvars` にして書式を確認した。
- [モックテストの手順](../../../../ha-infra/terraform/REFERENCE.md)でアプリ基盤の `terraform test` は全 33 件成功。[新規 17 件](../../../../ha-infra/terraform/01_applications/modules/tests/public_certificates.tftest.hcl)では ALB のない状態での初回計画・両リージョンの発行、既存 ARN の片側・両側指定、CNAME の重複・競合、入力不足、ゾーン不一致、リージョン違いを確認。`enable_public_alb` の ON/OFF と保持の実証は No.3 で実施。
- Terraform のモックは `private_zone` の指定値を上書きできない。追加のローカル試験では Provider の Route 53 接続先をループバックに限定し、非公開ゾーンの模擬応答を返した。plan 時にデータソースの事後条件で拒否されることを確認。実際の委任、既存証明書の対象名、発行と自動更新は[利用者の確認手順](../../../../ha-infra/terraform/README.md#公開証明書の準備)に残す。
- No.3・4 は `local.public_fqdns`、`local.alb_certificate_arn`、`local.cloudfront_certificate_arn` を参照し、証明書作成の条件を ALB の有無に連動させない。

### IaC 検査

`python3 ha-tools/scripts/verification/security.py iac`（Trivy 0.77.0）は初回・再検査とも終了コード 0、同件数。`target/security/` の各対象名の JSON・XML に記録。

| 対象 | Critical | High | Medium | Low | 不明 |
| --- | ---: | ---: | ---: | ---: | ---: |
| 01_applications | 0 | 0 | 6 | 14 | 0 |
| 02_analytics | 0 | 0 | 0 | 1 | 0 |
| cloudformation | 0 | 0 | 1 | 3 | 0 |

変更箇所への指摘なし。Medium は [#1348 の記録](../1348/tasks.md)と同じ DynamoDB（AWS-0024）、VPC（AWS-0178）、RDS（AWS-0077・0176・0177）、S3（AWS-0090）、計算 API（AWS-0001）。既存のデータ保護・監視・API 公開設定に関わるため証明書変更には含めず、AWS 反映前に運用側で再確認する。Low はログ、DynamoDB、ECR、ECS、RDS、S3、Lambda に残る。今回の脆弱性修正・例外申請・承認・期限設定はない。

## No.3 の確認記録

2026-12-22、`8dc33d3db` からの差分を対象に、[切替手順](../../../../ha-infra/terraform/README.md#共有-alb-の切り替え)と [ALB のモックテスト](../../../../ha-infra/terraform/01_applications/modules/tests/public_alb.tftest.hcl)を照合した。

- `bash ha-tools/scripts/verification/terraform.sh 01_applications` で Terraform 1.17.3 の fmt、バックエンドを無効にした初期化と validate、TFLint 0.66.0 の dev・子モジュール検査が成功。旧入力の移行チェックは ALB 無効時も作成する VPC の事前条件に置いた。
- [隔離コピーの手順](../../../../ha-infra/terraform/REFERENCE.md)で AWS Provider 6.75.0 のモックテスト 49 件が成功。新規 16 件で希望数 0、管理 API 非公開、全対象公開、停止、再開、旧入力・証明書不足・許可範囲外・分割 CIDR による全 IPv4 許可の拒否を確認。モック出力では全 4 段階でタスク用 SG 7 個に CIDR による直接受信がなく、ECS サービス・Cloud Map・証明書・検証 CNAME など 25 件の ID が同一だった。
- 実 State の plan、AWS 反映、実通信は未実施。切り替え前に配布中イメージと希望数、ECS・SG の置換有無、Alias と ECS 登録の依存順を確認する。No.4 は管理画面の配信を ALB から独立させる。No.5 は Dashboard の `/healthz` を実装し、No.5・6 は両 API の `/actuator/health/liveness` と併せて認証なしの 200、起動猶予、転送ヘッダーを確認する。No.7 は Batch の起動時に専用 SG が付くことを確認する。
- `python3 ha-tools/scripts/verification/security.py iac`（Trivy 0.77.0）は初回・再検査とも終了コード 0。`target/security/` の JSON・XML に記録。対象と重要度別件数は No.2 の表と同じ。新規指摘なし。既存の Medium は今回の公開入口の範囲外で、反映前にデータ保護・監視・計算 API の対策要否を再確認する。Low も同じ対象に残る。例外承認・期限設定はない。

## No.4 の確認記録

2026-12-22、`e1847a036` からの差分が対象。新規の [CloudFront 配信](../../../../ha-infra/terraform/01_applications/modules/root_front.tf)と外部管理の CD の境界を確認した。旧バケットの所有者・実効権限・公開状態はリポジトリから確定できない。旧バケット、共用 S3、外部パイプラインの設定には変更なし。

- `bash ha-tools/scripts/verification/terraform.sh 01_applications` は成功。Terraform 1.17.3 の fmt・validate、AWS Provider 6.75.0、TFLint 0.66.0 で dev とモジュールを確認。隔離コピーでの `terraform test` は全 56 件成功。うち [管理画面](../../../../ha-infra/terraform/01_applications/modules/tests/root_front.tftest.hcl)の 5 件、[ALB と同時に使う場合](../../../../ha-infra/terraform/01_applications/modules/tests/public_alb.tftest.hcl)の 2 件を追加した。
- [生成物と Function の検証](../../../../ha-infra/terraform/REFERENCE.md#管理画面の生成物と-cloudfront-function-の検証)では架空の管理 API URL を指定した Nuxt 4.7.1 の `generate:dev` が成功。生成した静的 10 画面と動的編集画面、資材 42 件、欠落ファイル・未知ホストを確認した。Chromium でも API とオリジンをローカルで模擬し、トップ、ユーザー作成、編集の直リンク・再読込と欠落資材の拒否を確認した。実際のエッジ実行と AWS 権限は未確認。
- No.6 へ管理画面のオリジンと管理 API の `FRONT_URL` を、No.8 へ配布バケット、専用 KMS 鍵、Distribution ID、配布順と無効化先を引き継ぐ。[移行と実機確認手順](../../../../ha-infra/terraform/README.md#管理画面の-https-配信)に従い、旧 Website の閉鎖も確認する。

### 配信設定の脆弱性検査

Trivy 0.77.0 の結果を記載する。既定の `python3 ha-tools/scripts/verification/security.py iac` は終了コード 0。`target/security/` の対象別 JSON・XML に保存した。既定では配信資源を作らないため、[配信有効時の追加検査](../../../../ha-infra/terraform/README.md#管理画面を有効にした検査)も行った。追加検査はアプリ基盤の別条件であり、既定の数に加算しない。

| 条件 | Critical | High | Medium | Low | 不明 |
| --- | ---: | ---: | ---: | ---: | ---: |
| 01_applications 既定 | 0 | 0 | 6 | 14 | 0 |
| 02_analytics | 0 | 0 | 0 | 1 | 0 |
| cloudformation | 0 | 0 | 1 | 3 | 0 |
| 01_applications 配信有効・初回 | 0 | 2 | 7 | 15 | 0 |
| 01_applications 配信有効・再検査 | 0 | 1 | 7 | 15 | 0 |

- 専用 KMS 鍵と対象 Distribution への復号許可で AWS-0132 を解消。再検査は `--exit-code=10` で終了コード 10、`target/security/root-front-enabled.json` に記録。
- **配布保留**。AWS-0011（High）は親 Issue の対象外の WAF がないことによる。静的な GET・HEAD、正規 Host、OAC、S3 の読取範囲制限は維持する。これらは WAF の代替機能をすべて提供しない。管理 API の認証とは別に、過剰なリクエストや配信費用のリスクを配布前に再評価する。例外承認・承認者・期限は未設定。
- 追加の AWS-0010（Medium、CloudFront アクセスログ）と AWS-0089（Low、S3 アクセスログ）は、利用者識別子を含む URL の保管先、閲覧者、保管期限を決めてから導入を判断する。既存指摘の対象は No.2 の記録と同じ。

## No.5 の確認記録

- AC-04・05 の Dashboard と一般 API が対象。dev の [転送処理](../../../../ha-common/src/main/java/jp/co/ha/common/web/filter/AlbRequestFilter.java) と [テスト](../../../../ha-common/src/test/java/jp/co/ha/common/web/filter/AlbRequestFilterTest.java) は実接続元、Host、HTTPS、ポート、転送ヘッダーの重複・競合、回数制限に使う IP を確認する。[Dashboard](../../../../ha-dashboard/src/test/java/jp/co/ha/dashboard/config/DashboardCsrfWebTest.java) はフォーム認証・CSRF・失効・HSTS、[一般 API](../../../../ha-api/src/test/java/jp/co/ha/api/config/ApiConfigTest.java) は専用コネクターとセッション非生成を確認する。
- 隔離 Compose でテスト用 MySQL、一時鍵を返すローカル SSM 代替、合成利用者を使用。local の HTTP 8080 でログイン・ID 変更・トップ表示・CSRF 拒否・ログアウト・失効、コンテナ間 HTTP 8081 の liveness を確認。dev でも ALB 相当の要求で公開 HTTPS への遷移、Secure・HttpOnly・SameSite=Lax、HSTS 1 日、Host 偽装の拒否を確認した。一般 API の内部 80 と監視 8081 はどちらも 200・UP。実 AWS の TLS・SG・DNS、メール配送、起動猶予は未確認。
- [Terraform の試験](../../../../ha-infra/terraform/01_applications/modules/tests/public_alb.tftest.hcl)で一般 API の TG・ECS・SG を 8081 に揃え、内部 80 と区別した。ALB 停止時の URL 保持と不正な明示値の拒否も確認した。[切替手順](../../../../ha-infra/terraform/README.md#共有-alb-の切り替え)に従い、No.6 で管理 API の信頼経路を分離するまで公開しない。

### No.5 の IaC 検査

Trivy 0.77.0 で 2026-12-22 に検査した。標準の `python3 ha-tools/scripts/verification/security.py iac` は終了コード 0、No.2 の表と同一の Medium 7・Low 18、その他 0。レポートは `target/security/` の対象別 JSON と XML。既存の Medium は対象資源と対策要否を AWS 反映前に再確認する。

追加検査ではモジュールの .tf だけを一時ディレクトリにコピーし、[ALB テスト](../../../../ha-infra/terraform/01_applications/modules/tests/public_alb.tftest.hcl)の共通入力に `enable_public_api=true`、`publish_alb_dns=true`、`api_allowed_cidrs=["192.0.2.1/32"]` を加えた。[配信有効時と同じ Trivy コマンド](../../../../ha-infra/terraform/README.md#管理画面を有効にした検査)で比較した。標準とは別条件のため件数は合算しない。

| ALB 有効のアプリ基盤 | Critical | High | Medium | Low | 不明 | 終了コード | target/security/ のレポート |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 変更前 `0954dbd34` | 1 | 1 | 6 | 14 | 0 | 10 | `issue1384-alb-before.json` |
| No.5 | 1 | 1 | 6 | 14 | 0 | 10 | `issue1384-alb-on.json` |

**配布保留**。22 件すべて重要度・検査 ID・対象資源は同一。公開 ALB（AWS-0053）は接続元 CIDR とホスト・パスを限定し、HTTP リスナー（AWS-0054）は正規 HTTPS への 301 と 404 だけを返す。初回の平文通信は盗聴・改変のリスクが残る。公開 URL とメールには最初から HTTPS を用いる。親 Issue の公開・転送要件を変更するか、代替対策を含む例外を承認するかは反映前に判断し、再検査する。今回の指摘に対する例外承認・期限・承認者は未設定。

## No.6 の確認記録

2026-12-22 に `cc62df2f5` からの差分を確認した。[環境別の値、同時切替・復旧とブラウザー確認](../../../../ha-root-front/README.md#環境設定と同時切替)を No.8 に引き継ぐ。AWS への反映、実 State の参照、配布・無効化は実施していない。

| 受入条件 | 実行内容と結果 |
| --- | --- |
| AC-04・05 | `bash ha-tools/scripts/verification/java.sh --verbose ha-root-api` は依存先を含む 782 件成功、スキップ 0。作業ツリーでの clean 失敗後に同じソースを `target/issue1385-java/` に隔離した。初回の静的解析 6 件を修正して再実行し、Checkstyle・SpotBugs の新規指摘 0。管理 API は専用 MySQL 認証テストを含む 161 件、JaCoCo 行 96.96%、分岐 85.71% |
| AC-04 | [組み込み Tomcat](../../../../ha-root-api/src/test/java/jp/co/ha/root/config/ApplicationPropertiesStartupTest.java) で ALB 相当の転送、HSTS、Cookie 属性と ID 変更、再読込、未許可 Origin、旧 CSRF・失効 Cookie の拒否を確認。[認証チェーン](../../../../ha-root-api/src/test/java/jp/co/ha/root/config/WebSecurityConfigTest.java)で preflight、権限、更新、期限切れを確認 |
| AC-04・05 | `bash ha-tools/scripts/verification/frontend.sh` の lint・型検査・183 件成功、スキップ 0、行 84.55%、分岐 83.10%。`npm --prefix ha-root-front run test:e2e -- --trace off` は Chromium 7 件成功。別途 local の 8083 から 8082 の管理 API に接続し、架空の管理者でログイン、旧 CSRF の 403、再読込、ログアウト 204、保護 API の 401 を確認 |
| AC-04 | `npm --prefix ha-root-front run generate:dev` は HTTP の `API_BASE_URL` で終了 1、`https://root-api.dev.example.com/api/root/` で終了 0。生成物に local の接続先なし。[配信経路テスト](../../../../ha-infra/terraform/REFERENCE.md#管理画面の生成物と-cloudfront-function-の検証)で 11 経路と 42 資材を照合。生成物と API 応答を Chromium で別 HTTPS オリジンに模擬し、ログイン、再読込、編集、ログアウト、再ログインを確認 |
| AC-04・05 | `bash ha-tools/scripts/verification/terraform.sh 01_applications` と隔離コピーの `terraform test` が成功（Terraform 1.17.3、AWS Provider 6.75.0、TFLint 0.66.0、モック 60 件）。[ALB の試験](../../../../ha-infra/terraform/01_applications/modules/tests/public_alb.tftest.hcl)で SG、TG、タスク定義、公開名・停止時の値を照合。AWS の実際の送信元、証明書、120 秒の起動猶予は下表で確認する |

### No.6 の IaC 検査と配布判断

Trivy 0.77.0 の結果。既定は `python3 ha-tools/scripts/verification/security.py iac`。追加検査では [配信有効時の検査](../../../../ha-infra/terraform/README.md#管理画面を有効にした検査)の入力に `enable_public_alb=true`、`publish_alb_dns=true`、`alb_ingress_cidrs=["192.0.2.0/24"]`、`root_api_allowed_cidrs=["192.0.2.4/32"]` を追加した。別条件の件数は合算しない。

| 対象 | Critical | High | Medium | Low | 不明 | 終了 | target/security/ 内のレポート |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | --- |
| 既定 01_applications | 0 | 0 | 6 | 14 | 0 | 0 | 01_applications.json・xml |
| 既定 02_analytics | 0 | 0 | 0 | 1 | 0 | 0 | 02_analytics.json・xml |
| 既定 CloudFormation | 0 | 0 | 1 | 3 | 0 | 0 | cloudformation.json・xml |
| ALB・CloudFront 有効、変更前 | 1 | 2 | 7 | 15 | 0 | 10 | issue1385-before.json |
| 同、変更後・再検査 | 1 | 2 | 7 | 15 | 0 | 10 | issue1385-on.json |

**配布保留**。有効時の 25 件は重要度・検査 ID・対象資源すべて変更前と一致。HTTP リスナー（AWS-0054）は初回平文通信のリスクがあるため管理画面は初回から HTTPS を使用する。公開 ALB（AWS-0053）は送信元・Host・パスで制限する。CloudFront の WAF 未設定（AWS-0011）は No.4 と同じで過剰な要求と配信費用のリスクが残る。親 Issue の方針に関わるため今回の変更で解消していない。Medium・Low は No.2・4 と同じ対象で、データ保護、監視、アクセスログの保持方針と計算 API の公開範囲を AWS 反映前に再評価する。例外承認・承認者・期限は未設定。対応または正式な例外判断と再検査まで配布を再開しない。

## No.7 の確認記録

2026-12-24 に `bccb20c4a` を基準に AC-05 を確認した。[通信経路](plan.md#no7-内部経路の照合結果)と [RDS クライアント一覧](../../../../ha-infra/terraform/REFERENCE.md#rds-の接続元と-tls-確認)を参照。既定値の内部 URL・ポート、SG、RDS、署名方式、local Compose に変更はない。既存の `track_django_allowed_hosts` の検証だけを追加した。内部名を含まない上書きで Batch が拒否されるため、空欄または内部名を含む限定リストを使用する。新たな AWS リソース、変数、利用料金は発生しない。

| 対象 | 実行内容と結果 |
| --- | --- |
| Terraform | 1.17.3、AWS Provider 6.75.0（公式 SHA-256 と照合）、TFLint 0.66.0。`bash ha-tools/scripts/verification/terraform.sh --verbose 01_applications`、テストと tfvars 例の書式検査に成功。実値と backend を持ち込まない[隔離コピー](../../../../ha-infra/terraform/REFERENCE.md)の `terraform test` は 62 件成功。修正前に内部名欠落の拒否テストが失敗し、修正後は明示リストの受理・内部名欠落と全許可の拒否を確認 |
| 通信・DB の保護 | [ALB 停止](../../../../ha-infra/terraform/01_applications/modules/tests/public_alb.tftest.hcl)でプライベート DNS、サービスごとの登録先、タスク定義の URL、Track の待受と署名鍵参照、送信元・宛先 SG と Batch 起動例を確認。[SG 送信](../../../../ha-infra/terraform/01_applications/modules/tests/egress.tftest.hcl)と[セキュリティ設定](../../../../ha-infra/terraform/01_applications/modules/tests/security.tftest.hcl)で RDS の非公開・暗号化、踏み台の有無、JDBC・CLI の TLS 必須と Flyway の有効範囲を確認 |
| Java | JDK 25、Spring Boot 4.2.0、Connector/J 26.10.0、Flyway 12.11.0。隔離コピーで `bash ha-tools/scripts/verification/java.sh --verbose ha-batch ha-api ha-root-api` は依存先を含む 904 件成功、スキップ 0。Checkstyle・SpotBugs の新規指摘 0。Batch は 68 件、JaCoCo 行 91.27%、分岐 87.38%。[dev の接続先と監視パス](../../../../ha-batch/src/test/java/jp/co/ha/batch/healthcheck/ActuatorHealthCheckClientTest.java)を確認 |
| Dashboard 追加検証 | 別の隔離コピーで `mvn -f ha-pom/pom.xml -pl :ha-dashboard -am test -P local -Dtest=AlbRequestFilterTest,DbArchitectureTest,BusinessPropertyConfigTest,HealthSubmissionServiceTest,HealthInfoRegistrationServiceTest,ApplicationStartupTest` は 40 件成功、スキップ 0。上記と重なる依存先 33 件に加え、登録先 URL・一時キー・失敗時の挙動 5 件と専用 MySQL での Flyway・起動 2 件を確認 |
| Track | Python 3.14.11、Django 5.2.20、DRF 3.18.3。`bash ha-tools/scripts/verification/python.sh --verbose ha_track` で Ruff、書式、Django check、33 件成功、スキップ 0、カバレッジ 91%。[連携テスト](../../../../ha_track/api/tests.py)で未許可 Host は 400、不正署名は 401、どちらも書き込みなし。正しい署名は 200 |
| Java → Track の追加確認 | 一時検証用プログラムで Batch の Processor と Java の署名クライアントから Django の dev 設定へ送信。内部名を検証 JVM 内だけでループバックに割り当て、動的ポート、使い捨て鍵、架空の明細、保存先モックを使用。異なる鍵で 401・Java 側失敗、正しい鍵で 200・成功、保存呼び出しは計 1 回。AWS・実データの使用なし |

### No.7 の IaC 検査と引き継ぎ

Trivy 0.77.0 の標準検査は `python ha-tools/scripts/verification/security.py iac`。有効時は No.6 と同じ合成入力で `trivy config` を実行した。レポートは `target/security/`。条件別の件数は合算しない。

| 対象 | Critical | High | Medium | Low | 不明 | 終了 | レポート |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | --- |
| 既定 01_applications | 0 | 0 | 6 | 14 | 0 | 0 | 01_applications.json・xml |
| 既定 02_analytics | 0 | 0 | 0 | 1 | 0 | 0 | 02_analytics.json・xml |
| 既定 CloudFormation | 0 | 0 | 1 | 3 | 0 | 0 | cloudformation.json・xml |
| ALB・CloudFront 有効、変更前 | 1 | 2 | 7 | 15 | 0 | 10 | issue1386-before.json |
| 同、変更後 | 1 | 2 | 7 | 15 | 0 | 10 | issue1386-on.json |

**配布保留を継続。** 変更前後で重要度、検査 ID、ファイル、対象リソースは一致。HTTP リスナー（AWS-0054）、公開 ALB（AWS-0053）、CloudFront の WAF 未設定（AWS-0011）が残る。既定の Medium・Low も No.2 と同じ対象で、DB の保護・監視等は反映前に再評価する。今回の修正は接続先の検証に限定し、上記指摘の修正・例外承認・期限設定はない。No.6 のリスクと緩和策を引き継ぎ、対処または正式な例外判断と再検査まで配布しない。

- No.8 は配布済みリビジョンの内部 URL、Track の許可ホスト・署名鍵参照、既存の Batch 起動設定に 3 個の SG があることを確認する。
- No.9 は下表の実機確認を統合する。AWS、実 DB、State にアクセスしていないため、DNS・ENI、通信経路、実セッションの TLS、管理外クライアントは未確認。
- No.10 は [SYS-NFR-004・006](../../01_requirements/00_system/非機能要件.md) の「Terraform 管理外での HTTPS 終端」「連携 API の認証不要・公開可能」を、現行の共有 ALB と内部限定の [Track 署名検証](../../01_requirements/06_trackapi/要件定義書.md)に合わせる。内部 HTTP と RDS の接続先検証は後続課題。

## No.8 の確認記録

2026-12-24 に `10727d15c` を基準に AC-03・AC-06 を確認した。生成後の S3 アクションを配布専用 CodeBuild に置き換えるための [buildspec・IAM 差分・手動設定と復旧手順](../../../../ha-infra/cd/README.md)を用意した。外部設定は変更していない。配布用 CodeBuild の実行時間、PUT、旧版保存、無効化の費用を切替前に確認する。

| 対象 | ローカル確認結果 |
| --- | --- |
| 画面 | 架空の同一サイトの HTTPS URL で `npm --prefix ha-root-front run generate:dev`、`node ha-infra/cd/deploy_root_front.mjs check` が成功。`bash ha-tools/scripts/verification/frontend.sh` の ESLint・型検査・Vitest 183 件成功 |
| 配布 | `node --test ha-infra/cd/test_deploy_root_front.mjs` 7 件成功。生成物を ZIP にして展開し、直下に index.html を確認。全 55 件のうちフォールバック 2 件を除く 53 件をモックで PUT。配布失敗時は無効化せず、無効化の作成・待機失敗も後続を停止。再試行と復旧の実行 ID を区別 |
| ECS | `python -B ha-infra/cd/test_deploy_ecs.py` 15 件、Ruff 検査・書式確認成功。現行タスクの IP・ポート、旧版の混在、未登録、異常、設定競合、自動切り戻し、同じタグの再実行を検証。4 種のシェルと共通 Python を偽の AWS CLI で実行し希望数 0 の準備完了表示を確認 |
| 基盤との照合 | 隔離したモジュールの `terraform test` で root_front 5 件、public_alb と dev_lifecycle 28 件成功。`root_front_routes.mjs` で 11 経路・42 資材と未知 URL を検証。OAC と配布権限例のキー指定 12 個が一致。buildspec 10 件の YAML と常駐 4 サービスの成果物を照合 |

**配布保留を継続。** IaC・依存関係の変更はなく、No.7 の指摘に対する新たな例外承認・期限設定はない。実 State、外部ジョブ・IAM、配布済みリビジョン、Batch の実際の SG、AWS 上での反映・通信は未確認。No.9 は [切替と実機確認](../../../../ha-infra/cd/README.md#切替と実機確認)を統合し、No.10 は運用手順と要件の不整合を解消する。

## No.9 の確認記録

2026-12-24 に `6481187f3` を基準に、[親の完了条件 20 件と No.1〜8 の対応・再実行手順](verification.md)を整理した。Dashboard と管理画面の HTTP セッション、内部通信、稼働中の ALB 停止・再開時の差分を追加検証した。AWS への操作、実 State の参照・変更、既存データの利用は行っていない。

**配布保留。** [セキュリティレビュー](security.md)の公開構成で Trivy が Critical 1・High 2 件（終了 10）、設計書の npm 監査で High 1 件（再検査もグループ終了 1）。例外承認なし。反映前に指摘への対応・再検査と実効権限の確認が必要。利用者が承認した反映後に [A1〜B7 の実機確認票](aws-checks.md)を使用する。全件未実施。

[No.10 #1389](https://github.com/kohei-okazaki/work-3g/issues/1389) には、配布保留の判断と担当別の指摘、再ログインを含む切替・復旧手順、料金の再計算を引き継ぐ。[SYS-NFR-004・006](../../01_requirements/00_system/非機能要件.md) の HTTPS 終端の管理範囲と連携 API の公開・認証条件は、Terraform 管理の共有 ALB・CloudFront、内部限定かつ署名必須の Track と不一致。要件・設計・追跡表の更新は No.10 で行う。

## No.10 の確認記録

2026-12-24、[No.10 #1389](https://github.com/kohei-okazaki/work-3g/issues/1389)。No.9 完了時の `bf924eb7a` を基準に、[受入条件](spec.md#受入条件)と[親の完了条件 20 件](verification.md#親-issue-の完了条件との対応)を再確認した。No.9 で残した条件 1・15・18・19 の資料を整備した。**配布保留、AWS 実機は全件未実施、親 Issue は未クローズ**。以下の「完了」はリポジトリ内の担当範囲を示す。

| Phase | No. | 状況と変更内容 | AWS での残作業 |
| --- | --- | --- | --- |
| 0 | 1 | 完了。[新旧構成・環境別通信](plan.md)と責任範囲を確定 | 旧経路の所有者・利用元を照合 |
| 1 | 2 | 完了。既存公開ゾーン参照、東京・米国東部の ACM と検証 CNAME | ドメインの委任、名前・期限・更新適格性を確認 |
| 2・3 | 3 | 完了。共有 ALB、リスナー、転送・拒否ルール、TG、Alias、ALB・Batch の SG、ECS 関連付け。タスクの直接受信規則を削除 | 実 plan、旧受信の閉鎖、許可元・拒否・正常性を確認 |
| 4 | 4 | 完了。管理画面専用 S3・鍵・ポリシー、OAC、Function、応答ヘッダー、Distribution、A・AAAA Alias | 配布権限の確認と旧 Website・匿名許可の閉鎖 |
| 5 | 5・6 | 完了。専用ポート、転送情報、認証、HSTS、Cookie、メール、管理画面の Origin・CORS・CSRF | ブラウザーから公開名でログインと再認証を確認 |
| 6 | 7 | 完了。Cloud Map、内部 HTTP と署名、RDS の TLS と暗号化を照合 | 3 サービスの名前解決と接続ごとの TLS 実測 |
| 7 | 3・10 | 完了。[停止・再開](../../../../ha-infra/terraform/README.md#停止と再開)と[料金比較](cost.md) | 課金対象を請求明細と照合。承認後に復旧試験 |
| 8 | 8 | 完了。ECS 配布判定、管理画面の生成・配布・無効化と [IAM 差分](../../../../ha-infra/cd/README.md) | 管理者がジョブ・ロール・変数・トリガーを設定 |
| 9 | 9 | 完了。ローカル・モック試験と[セキュリティレビュー](security.md)。配布条件未達 | [A1〜B7](aws-checks.md)を実施し証跡と判定を記録 |
| 10 | 10 | 完了。運用資料、各 README、設定例の注記、要件・設計・追跡表を最終定義に合わせた | 反映・承認と親の完了判断は利用者が行う |

### 最終差分と利用者の作業

- `44665f0fb` から No.9 までの dev 入力は [証明書 5、ALB と公開制御 6、画面 2](plan.md#公開設定一覧) を追加。旧公開 CIDR 3 入力は空文字だけを許可する。URL の既定値・検証と Track の許可ホストを見直した。[dev 出力](../../../../ha-infra/terraform/REFERENCE.md#公開設定の入力と観測点)は 11 件追加、旧 CIDR 3 件とタスク公開 URL コマンド 2 件を廃止。No.10 の設定例はコメントのみ変更し、リソース、既定値、依存、local のポートは変更していない。
- [共通要件](../../01_requirements/00_system/非機能要件.md) SYS-NFR-002・004・006・008・009 と[追跡表](../../01_requirements/要件トレーサビリティ.md)で、Terraform の TLS 終端、内部限定の Track 署名、停止・復旧を明確にした。TRACK-FR-004 は[内部の疎通応答](../../02_basic-design/06_trackapi/健康情報連携.md#内部の疎通応答)。Track の ALB 登録は対象外。
- 利用者は[手順の入口](../../../../ha-infra/README.md#dev-の-https-移行)から準備・新規または既存移行・手動配布・正常性確認・停止と再開を順に確認する。CD と Terraform を直列化し、復旧版、停止告知、再ログインを準備する。正規 HTTPS の復旧先がなければ公開停止を続ける。実機確認の判定は成功・失敗・未実施・対象外に分ける。

### 検証と保留事項

| 対象 | 実行内容と結果 |
| --- | --- |
| Terraform | [隔離手順](verification.md#terraform-と静的生成)の `terraform fmt -check -recursive`、例を .tfvars として書式確認、`bash ha-tools/scripts/verification/terraform.sh --verbose 01_applications`、Mock の `terraform test` 65 件成功。ALB 差分検査は停止・再開各 16 資源、置換 0 |
| 設定例 | [dev 設定例の検証](../../../../ha-infra/terraform/REFERENCE.md#dev-設定例の検証)で `bash ha-infra/terraform/01_applications/modules/tests/dev_example.sh` を実行。初回、証明書、DNS 公開前、公開、任意 API、Alias 撤去、停止、再開、DNS 復旧の独立した plan 9 件で出力が一致。負の対照として隔離コピーの環境ドメインだけを変更すると、非公開初回を除く 8 件が期待どおり失敗。実 State の差分は未確認 |
| 資料 | dev 入力 48・出力 72 と例の 45 項目、コマンドと設定名を照合。Terraform 資料の Bash 例 36 件は `bash -n` で構文のみ検査。新旧 Mermaid 2 図をローカル Chromium で描画。`npm --prefix ha-docs test` 14 件成功。[料金](cost.md)の公式単価と時間・数量から小計と合計を再計算 |
| レビュー | `bf924eb7a` に対する文書・設定例・設定例テストの差分を確認。直接受信・匿名読取への復旧、実値の追記、公開スイッチや品質条件の緩和なし。実効権限と外部の構成は未確認。アプリ・契約は変更せず、No.9 の機能試験結果と WebKit 2 件の再発調査を引き継ぐ |

[検査手順](security.md#機械検査とリリース条件)で再検査した。件数は Critical / High / Medium / Low / 不明。条件の異なる構成を合算しない。レポートは `target/security/` 以下。

| 検査と対象 | 件数 | 終了コード | レポート |
| --- | --- | ---: | --- |
| Trivy 0.77.0 既定 01_applications | 0 / 0 / 6 / 14 / 0 | 0 | `01_applications.json`、XML |
| 同 02_analytics | 0 / 0 / 0 / 1 / 0 | 0 | `02_analytics.json`、XML |
| 同 CloudFormation | 0 / 0 / 1 / 3 / 0 | 0 | `cloudformation.json`、XML |
| 同 ALB・両 API・CloudFront 有効 | 1 / 2 / 7 / 15 / 0 | 10 | `issue1389-on.json` |
| npm 管理画面 | 0 / 0 / 0 / 0 / 0 | グループ 1 | `ha-root-front.json`、XML |
| npm 設計書 | 0 / 1 / 0 / 0 / 0 | グループ 1 | `ha-docs.json`、XML |

WSL で Trivy が見つからなかった初回の検査は失敗。Windows の指定版で再実行した。公開時 25 件は No.9 と ID・重要度・対象が一致。HTTP リスナー、インターネット向け ALB、WAF 未設定、設計書の es-toolkit に対する [S1〜S4](security.md#セキュリティ上の指摘) は未解決。修正と再検査、または規定に沿った期限・承認者付きの例外判断が必要。例外承認・期限設定なし。S5 の IAM と S6 の内部通信・DB・State の確認も引き継ぐ。

ローカルミラーを使った Terraform の初期化では Linux amd64 用だけのロックファイルを生成した。AWS Provider 6.75.0 の ZIP の SHA-256 を公式レジストリと照合し、一致を確認した。検証用のロックファイルは実環境に渡さない。

[NAT Gateway、WAF、内部 TLS、DB 証明書の身元検証等](spec.md#対象外と残るリスク)は別途費用と要件を評価する。管理画面フッターの資料サイトの HTTP リンクは外部管理者に正規 HTTPS URL を確認する。ドメイン購入・実 State 参照・変更、AWS 反映、実データの使用、配布・実機試験は行っていない。

## 利用者による AWS 確認

全行 **未実施**。No.1 はリポジトリ調査のみ。利用者は反映前に管理権限、対象アカウントとリージョン、変更時間帯、旧版の復旧可否を確認する。反映後の検証には専用のテスト環境と架空データを使う。成功・失敗・未実施・対象外と時刻、対象版、応答コードを残し、認証値、メール本文、健康情報、秘密値は記録しない。

| 時点・担当 | 操作 | 期待結果・中止条件 |
| --- | --- | --- |
| 事前 2・3 | 公開ゾーンの委任先・レコード、ACM の両リージョン、既存 ALB、ECS の ENI・SG、配布中の版をコンソールで照合 | 管理者と競合の有無が判明。ゾーン誤り、証明書の対象名不足、管理者不明なら中止 |
| 事前 4・8 | S3 の Website・公開ブロック・ポリシー、CloudFront のオリジン、Pipeline の配布先・ロール・上書き設定を照合 | 既存資産の所有者と移行先が確定。共用データへの書込や削除が必要なら中止 |
| 反映前 3・8 | CD 停止中に新規・既存更新・OFF・再開の各差分を利用者が確認 | 既存データの置換、仮タグへの逆戻り、希望数の意図しない変更なし。OFF の削除範囲は ALB 関連だけ |
| 公開時 2・3 | DNS とブラウザの証明書を確認。機密情報なしで 80 の転送先、許可元・許可外、未知 Host、非公開 API、タスク直接受信の遮断を確認 | 各 Alias が意図した入口を指し証明書が有効。既知・許可先のみ HTTPS へ遷移。拒否対象はアプリに到達せず、Track に公開 DNS なし |
| 公開時 3・5・6 | ターゲット状態とヘルス応答、ブラウザのログイン・更新・再読込・ログアウト、通知リンク、Cookie 属性、preflight、CSRF 異常を確認 | 全対象が healthy、監視は 200。混在コンテンツや HTTP への逆戻りなし。許可外 Origin・不正更新・失効済みセッションは拒否 |
| 配布時 4・8 | SPA の深い URL と欠落 JS を開き、同じファイルを匿名で S3 と旧 Website から取得できないこと、配布後の版を確認 | 正規ルートだけ表示。旧経路は閉鎖。キャッシュ更新失敗なら配布を止めて旧版に復旧 |
| 内部 7 | [内部疎通](../../../../ha-infra/terraform/REFERENCE.md#cloud-map-の内部疎通)と[接続ごとの TLS](../../../../ha-infra/terraform/REFERENCE.md#実機での判定)を確認 | プライベート IP 経由、署名不正は拒否。TLS 版・暗号スイートが空なら中止。CLI の結果を JDBC の証跡に流用しない |
| 停止・再開 3・9 | ALB を外した後の DNS・SG・Cloud Map・画面を確認。再開前に ACM の更新適格性と期限、再開後に新 ALB とセッションを確認 | OFF では内部通信と静的配信を維持し、外部 API は停止。再開時は正常なターゲットと正規 URL で再ログインできる |
