# #1388 セキュリティレビューと配布判断

**配布保留**。2026-12-24 時点の `module` レビュー。対象は `6481187f3` の [#1293](spec.md) の No.1〜8 と No.9 の回帰試験。local と dev の外部入口、内部経路、管理画面、認証・認可・データ参照、タスクと配布の権限を確認した。実際の AWS 設定・ログ、State、既存の認証情報・DB、ドメイン、外部ジョブは対象外。[実行版とテスト結果](verification.md)・[反映後の確認](aws-checks.md)も参照。

## 境界ごとの確認結果

| 境界 | コード、既存試験、新たに確認した点 |
| --- | --- |
| 公開範囲 | [ルール](../../../../ha-infra/terraform/01_applications/modules/public_alb.tf) 35〜50、99〜203 行で Host・送信元・パスの条件を HTTP と HTTPS で共用し、監視用パスと既定ルールは 404。[SG](../../../../ha-infra/terraform/01_applications/modules/security_groups.tf) 150〜288 行では ALB からの受信と内部受信を分離。CloudFront は正規 Host だけを受け、既知の画面以外を HTML に置換しない。切替時の保持対象・差分をモックで確認 |
| 転送ヘッダー | [AlbRequestFilter](../../../../ha-common/src/main/java/jp/co/ha/common/web/filter/AlbRequestFilter.java) 78〜130 行。内部コネクターと監視では転送情報を除去。公開側は実接続元のサブネット、正規 Host、HTTPS・443 の単一指定を要求し競合は 400。[ALB の append](https://docs.aws.amazon.com/elasticloadbalancing/latest/application/x-forwarded-headers.html) で末尾に付く IP を使う。[回帰テスト](../../../../ha-common/src/test/java/jp/co/ha/common/web/filter/AlbRequestFilterTest.java)で境界を確認。実 SG・ルール・属性の上書きは A3〜A5 で再確認 |
| Dashboard と一般 API | [DashboardConfig](../../../../ha-dashboard/src/main/java/jp/co/ha/dashboard/config/DashboardConfig.java) 153〜216 行。回復専用と通常のチェーンを分け、フォーム認証、セッション ID 変更、CSRF、ログアウトを確認。一般 API は [利用判定](../../../../ha-business/src/main/java/jp/co/ha/business/healthinfo/service/impl/HealthApiAccessServiceImpl.java) 46 行以降でアカウントとキーを照合。照会は `requireRecord` に健康情報 ID と利用者 ID を渡す。[API 契約試験](../../../../ha-api/src/test/java/jp/co/ha/api/healthinfo/controller/HealthInfoOpenApiIntegrationTest.java)と [Dashboard E2E](../../../../ha-dashboard/e2e/dashboard.spec.ts)で確認 |
| 管理 API | [WebSecurityConfig](../../../../ha-root-api/src/main/java/jp/co/ha/root/config/WebSecurityConfig.java) 75〜143 行。サーバーセッション、変更時の CSRF、完全一致の画面 Origin と資格情報付き CORS。本人の管理者情報・付与可能な役割を別途検査し、照会 01・更新 02、未定義操作は拒否。[セッション再評価](../../../../ha-root-api/src/main/java/jp/co/ha/root/contents/auth/service/impl/SessionApiServiceImpl.java) 39〜54 行で有効期限・削除・パスワード変更・役割を照合。[管理 API テスト](../../../../ha-root-api/src/test/java/jp/co/ha/root/config/WebSecurityConfigTest.java)に加え、今回ブラウザーから CSRF 欠落時の更新拒否と正規の更新を確認 |
| Cookie とブラウザー | [画面クライアント](../../../../ha-root-front/plugins/01.compat.client.js) は許可先に Cookie と CSRF ヘッダーを送る。dev の Secure、HttpOnly、SameSite=Lax、ログイン後の旧 CSRF とログアウト済みセッションの拒否は [組み込みサーバー試験](../../../../ha-root-api/src/test/java/jp/co/ha/root/config/ApplicationPropertiesStartupTest.java)。local の HTTP では Secure なし。HSTS は信頼済みの HTTPS で 1 日。実際の TLS、メール、ブラウザーの Mixed Content は B1〜B4 |
| 内部経路と保管 | [Track](../../../../ha_track/api/authentication.py) 29〜64 行で署名・時刻・長さと同期主体を確認。公開入口なし。署名用パラメーターの参照は Batch と Track に分離。RDS は非公開・保存時暗号化・TLS 必須。実際の名前解決と TLS は B5〜B6 |
| 秘密値と CI/CD | [IAM](../../../../ha-infra/terraform/01_applications/modules/iam.tf) 1〜22、109〜230 行でアカウント・サービス主体、ECR・ログ・SSM の対象を確認。[配布処理](../../../../ha-infra/cd/deploy_root_front.mjs) 98〜112 行は許可キーだけを単一 PUT し、最後に無効化。生成ロール、配布ロール、OAC の権限差は[設定例](../../../../ha-infra/cd/README.md#iam-の差分)の範囲で確認。公開設定に秘密値を入れず、実効ロールの確認は A6。テストは使い捨ての認証値、外部送信の代替、ブラウザートレース無効で実行 |

## セキュリティ上の指摘

Confirmed は静的根拠または検査で確認した事象。実機の到達可否や不正利用の発生まで意味しない。分類は確認したスキャナー ID または公開アドバイザリを用い、追加の OWASP・CWE 対応付けは未確認。

| No. | 重要度・判定 | 対象・根拠 | 発生条件と影響 | 対処状況・推奨対応・追加検証 |
| --- | --- | --- | --- | --- |
| S1 | Critical・Confirmed | [public_alb.tf](../../../../ha-infra/terraform/01_applications/modules/public_alb.tf) 99、139 行。AWS-0054 | 80 番の最初の要求は平文。301 が返るまでの経路に盗聴・改変の余地がある | 許可先への転送と 404 のみ。初回から HTTPS を使用。No.3・10 で HTTP 転送要件を再判定し、A2・A3 と再検査まで保留 |
| S2 | High・Confirmed | 同 53〜57 行、[security_groups.tf](../../../../ha-infra/terraform/01_applications/modules/security_groups.tf) 249〜288 行。AWS-0053 | インターネット向け ALB。公開範囲の誤設定で不特定の接続を受け得る | 送信元・Host・パスと専用 SG で制限。No.3・10 で公開範囲を再確認し、A3〜A5 と再検査まで保留 |
| S3 | High・Confirmed | [root_front.tf](../../../../ha-infra/terraform/01_applications/modules/root_front.tf) 208 行。AWS-0011 | CloudFront の WAF 未設定。過大な要求、配信費用の増加に対する防御が限定的 | 正規 Host、GET・HEAD、OAC とキー制限は維持。WAF は親の対象外。No.4・10 で公開方針と監視・費用抑制を評価し、A6・B4 と再検査まで保留 |
| S4 | High・Confirmed（依存版） | [ha-docs のロック](../../../../ha-docs/package-lock.json) 5249、7064 行。Mermaid 12.2.0 経由で es-toolkit 1.46.1。[GHSA-mc5p-3gj7-h877](https://github.com/advisories/GHSA-mc5p-3gj7-h877) | 設計書サイトの依存に該当。対象のテンプレート処理に信頼できない入力が届くかは未確認。管理画面のロックの監査は 0 件 | 再監査でも検出。npm が示す影響範囲は `>=1.26.0 <1.53.1` で修正候補あり。今回の範囲で依存を更新していない。No.10 から設計書の依存管理担当へ修正版の選定とロック更新を引き継ぎ、図の表示・ビルド・監査を再確認。設計書の配布と共通 npm ゲートを保留 |
| S5 | Medium・Needs verification | [iam.tf](../../../../ha-infra/terraform/01_applications/modules/iam.tf) 24〜51、172〜202 行、[既定のプレフィックス](../../../../ha-infra/terraform/01_applications/modules/variables.tf) 299 行 | アプリロールに共通のパラメーター範囲、実行ロールに SSM 経由の復号。実際の配置・鍵ポリシー次第で用途外の権限となる可能性 | No.7・8 の設定管理者が実効ポリシーと必要な ARN の対応を確認。対象外の読取・復号・配布を許さないことをポリシー評価で確認するまで反映しない |
| S6 | Medium・Confirmed | [locals.tf](../../../../ha-infra/terraform/01_applications/modules/locals.tf) 57、72〜75 行、[rds.tf](../../../../ha-infra/terraform/01_applications/modules/rds.tf) 1〜3、28 行 | 内部 HTTP は暗号化されず、JDBC の REQUIRED では接続先の身元未検証。機微な DB 設定を持つ State は取扱制限が必要 | No.7 の SG・署名・TLS 必須を維持し、B5・B6 と State 閲覧者の限定を確認。内部再暗号化、CA 更新と VERIFY_IDENTITY は後続課題。平文の外部公開・TLS 未使用は中止条件 |

## セキュリティ改善提案

| No. | 重要度・判定 | 対象・根拠 | 発生条件と影響 | 対処状況・推奨対応・追加検証 |
| --- | --- | --- | --- | --- |
| I1 | Info・Needs verification | [配布手順](../../../../ha-infra/cd/README.md) と [公開設定](plan.md#公開時の判定) | プロセス内のセッションはタスク交代後も保持される保証がない。実運用の台数・通知は未確認 | No.10 で再ログインの案内、複数台化前のセッション設計と切替時の確認を運用資料に反映。B2、B7 で再確認 |

## 機械検査とリリース条件

`target/security/` 以下のローカルレポート。件数は Critical / High / Medium / Low / 不明。条件の違う行は合算しない。

| 対象・検査 | 件数 | 終了コード | ファイル |
| --- | --- | --- | --- |
| Trivy 0.77.0・既定 01_applications | 0 / 0 / 6 / 14 / 0 | 0 | `01_applications.json` と XML |
| 同 02_analytics | 0 / 0 / 0 / 1 / 0 | 0 | `02_analytics.json` と XML |
| 同 CloudFormation | 0 / 0 / 1 / 3 / 0 | 0 | `cloudformation.json` と XML |
| 同 ALB・両 API・CloudFront 有効 | 1 / 2 / 7 / 15 / 0 | 10 | `issue1388-on.json` |
| npm 11.12.1・ha-root-front | 0 / 0 / 0 / 0 / 0 | npm グループ 1 | `ha-root-front.json` と XML |
| npm 11.12.1・ha-docs | 0 / 1 / 0 / 0 / 0 | npm グループ 1、再実行も 1 | `ha-docs.json` と XML |
| pip-audit 2.10.1・Track、計算 API | 各 0 / 0 / 0 / 0 / 0 | 0 | `ha_track.json`、`ha-calc-api.json` と XML |

`bash ha-tools/scripts/verification/java.sh --all` の Dashboard 用 `npm run audit` も成功。検査対象の Dockerfile とイメージ定義に変更なし。新しいイメージのビルド・配布前の検査は今回は対象外。

次のコマンドを個別に実行し、それぞれの終了コードとレポートを確認する。npm の失敗時も Python と IaC の検査を行う。

```bash
python3 ha-tools/scripts/verification/security.py npm
bash ha-tools/scripts/verification/audit-python.sh python
python3 ha-tools/scripts/verification/security.py iac
```

追加の Trivy 検査は [管理画面の検査](../../../../ha-infra/terraform/README.md#管理画面を有効にした検査)の隔離コピーと同じ入力・オプションを使い、検証専用の `terraform.tfvars` に以下を追加する。出力名は `target/security/issue1388-on.json` にする。実 State・実値は渡さない。

```hcl
enable_public_alb      = true
publish_alb_dns        = true
alb_ingress_cidrs      = ["192.0.2.0/24"]
root_api_allowed_cidrs = ["192.0.2.4/32"]
enable_public_api      = true
api_allowed_cidrs      = ["192.0.2.8/32"]
```

追加検査の 25 件は [No.7](tasks.md#no7-の確認記録)と重要度・検査 ID・対象資源が一致した。既定の Medium は DynamoDB、VPC、RDS、S3、計算 API の保護・監視と公開制御を反映前に評価する。追加の CloudFront アクセスログ（AWS-0010）は URL 内の識別子の扱い、保管先・権限・保存期限を決めてから判断する。Low はログ、DynamoDB、ECR、ECS、RDS、S3、Lambda に残り、No.2・4 の検討事項を引き継ぐ。

今回の試験変更では上記指摘の解消、例外承認・期限・承認者の設定は行っていない。対応または理由・影響範囲・代替対策・期限・承認者を伴う正式な例外判断と再検査まで配布を再開しない。失敗した監査の除外や検出抑制は行わない。

## 確認資料と限界

GitHub で親と #1388、AWS Documentation で転送属性、Terraform MCP で AWS Provider 6.75.0 の `lb_listener_rule`、Docker MCP でローカル接続先・停止状況・隔離コピーの宣言を確認。Springdocs の [Servlet 認証チェーン](https://docs.spring.io/spring-security/reference/servlet/architecture.html) は 7.2.1 で、実際の 7.2.0 は依存解決結果と試験を優先した。Boot 4.2 の Servlet 参照は HTTP リダイレクト拒否で取得できず、[公式資料](https://docs.spring.io/spring-boot/how-to/webserver.html)・[CSRF](https://docs.spring.io/spring-security/reference/servlet/exploits/csrf.html)・実装と試験を照合した。Context7 は Django のライブラリー検索時に月間上限となり、[Django 5.2 の設定](https://docs.djangoproject.com/en/5.2/ref/settings/#allowed-hosts)と実装・試験を使った。実効 IAM、実通信、実ログへの値の混入は AWS での確認待ち。
