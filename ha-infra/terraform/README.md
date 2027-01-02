# 健康管理アプリのAWS反映手順（CloudShell・CodePipeline）

[コマンド早見表](QUICKSTART.md) · [設定と出力](REFERENCE.md) · [環境別通信・新旧構成図](../../ha-docs/content/04_plans/1293/plan.md) · [追加費用](../../ha-docs/content/04_plans/1293/cost.md)

東京リージョン（`ap-northeast-1`）で作業する。Terraform と DB の初期設定には CloudShell を使い、アプリのビルドと反映には作成済みの CodePipeline を使う。

HTTPS の検証後は [ALB の停止](#停止と再開)を使う。基盤全体の削除は、データと資源を破棄する承認を別途得た使い捨て環境に限る。ローカル開発には AWS の公開入口は不要。

| 必要な作業 | 作成する基盤 | 終了時の処理 |
| --- | --- | --- |
| ローカル開発のみ | この Terraform の適用は不要。食品取込には [local 専用の S3](../../ha-tools/docker/README.md#栄養情報の原本を-s3-に配置する) を使用 | 食品原本の保管と費用を確認 |
| AWS 上の画面・API・Batch の確認 | `01_applications` | ALB 用 Alias と ALB を順に停止し、必要なら別途タスク数を調整 |
| [食品成分表の自動取込](#食品成分表の自動取込) | `01_applications` の `nutrition_import` を指定 | `enabled = false` で受付停止、復旧経路を維持 |
| 月次 CSV から Athena 集計・Slack 通知までの確認 | `01_applications` → `02_analytics` | 保持資源を確認。全体廃棄の承認がある場合のみ分析基盤 → アプリ基盤の順 |

[アプリ基盤](01_applications/modules/) が VPC、ECS、ECR、必要時の踏み台、RDS、DynamoDB、共用 S3 などを管理する。[分析基盤](02_analytics/modules/) はアプリ基盤の出力を受け取り、EventBridge、Step Functions、Glue、Athena、SNS、Amazon Q などを管理する。IAM とログは各基盤に含む。[構成・設定の補足](REFERENCE.md)も参照する。

## HTTPS 移行の実行順

**配布保留中。** [#1388 の指摘](../../ha-docs/content/04_plans/1293/security.md)と[再検査](../../ha-docs/content/04_plans/1293/tasks.md#no10-の確認記録)を確認する。既定の検査だけでは非公開時に作られない資源を評価できない。公開構成の Critical・High、設計書の npm High と実効権限を解決し、[配布判断](../../ha-docs/verification.md#脆弱性検査)と作業承認を得てから利用者が実行する。以下は AWS での実施記録ではない。

### 利用者の事前準備

1. 所有者、環境、停止時間、旧版への復旧担当を決める。取得済みドメインの更新期限と委任先を確認し、[既存の公開ゾーンと 2 リージョンの ACM](#公開証明書の準備)を選ぶ。登録事業者での購入・更新、親ゾーンの NS、既存レコードの引き継ぎは管理者の作業。競合するレコードや CloudFront の代替ドメイン名があれば計画を止める。
2. [初回の準備](#事前準備初回のみ)で State 用バケット・ロックと Parameter Store を照合する。Terraform の実行者、ECS 実行ロール、タスクロール、[生成・配布・Commands の権限](../cd/README.md#iam-の差分)を分ける。既存のバケット、鍵、ジョブやロールを作り直さない。対象外の復号・配布・ロール委譲を許す場合は中止する。
3. [CodePipeline と CodeBuild](../cd/README.md#codepipeline-と-codebuild-の設定)で自動実行を止め、処理中の配布と Batch の終了を待つ。ソース・トリガー・上書き変数・役割と復旧用の旧成果物を確保する。設定と IAM は Terraform 管理外。新しい出力値は各資源の作成後に設定する。
4. [入力と出力](REFERENCE.md#公開設定の入力と観測点)、[送信先](#https送信先の設定)、[反映前の検査](#反映前のチェック)を照合し、[ZIP](#1-zipをアップロードして展開する) と [CloudShell](#2-cloudshellを準備する)を用意する。東京、対象アカウント、dev の backend、Terraform 1.17.3、AWS Provider 6.75.0 を確認する。実値ファイル・plan・State・未加工ログを共有しない。

**各段階の共通操作**　初回のみ [手順 3](#3-アプリ基盤を反映する)、以降は [手順 6-2](#6-2-ecsサービスを起動する)のコマンドを使う。各段階で指定した項目だけを変更する。毎回 validate・plan を行い、apply 時の再計画も照合する。Terraform と CD・希望数変更を同時に実行しない。イメージ配布が必要な区間だけ手動で CD を実行し、完了後に計画を取り直す。VPC・既存 SG・DB・ECR・ECS サービス・Cloud Map・証明書・検証 CNAME・S3・鍵の意図しない置換や削除、タグや台数の逆戻り、部分失敗があれば中止し、現在の状態を確認して復旧判断を行う。

### 新規構築

1. 常駐 4 サービスがすべて未作成のときだけ、公開入口と Alias を無効、希望数をすべて 0 にして初回構築する。仮イメージで起動しない。一部だけ既存ならこの手順を使わない。
2. ECR とサービスの出力を [手順 5-1](#5-1-コンテナイメージをecrへ登録する)に渡し、4 サービスと使用する Batch の検査済みイメージを配布する。希望数 0 の `revision prepared` は準備完了だけを示す。各タグ・タスク定義に不一致があれば 0 のまま再配布する。
3. [新規 DB のみ初期設定](#6-1-dbへ接続しdbとアプリ用ユーザを作成するrds-の再作成ごと)し、通常モードの `bootstrap_ecs_services=false`、踏み台無効、Batch の配布済みタグに切り替える。Dashboard の Flyway 完了、必要な依存先と管理 API の起動、[内部疎通](REFERENCE.md#cloud-map-の内部疎通)と [TLS](REFERENCE.md#実機での判定)を確認する。失敗時は公開せず、DB の互換性を確認するまで旧版を起動しない。
4. ゾーンとドメイン、`enable_public_certificates=true` を設定し、両証明書の発行・検証、タスク設定と再起動後の正常性を確認する。[公開前の確認](#公開前の確認と切替)へ進む。

### 既存環境の移行

1. 公開 IP・旧 Website・DNS・証明書・旧配布アクション、4 サービスの実リビジョン、希望数、Batch タグ、画面 ZIP と CORS の対応を記録する。直接受信しかない場合は初回反映から新しい入口の確認まで停止を告知する。稼働中のセッションは引き継げない場合がある。
2. 既存の入力を保持し、[廃止した直接受信と Batch の設定](#移行と前提条件)を移行する。初回モード・DB 初期化は使わない。旧版が新しいポートや環境変数と非互換なら先に計画停止し、希望数 0 を明示した変更として確認する。既存の安全な HTTPS 入口がある場合は所有者と切替順を調整する。
3. 旧直接受信の廃止を最初の plan で確認する。両証明書を準備し、公開名から導くメール URL・管理 API の Origin、専用ポート、Batch の 3 SG を照合する。必要な対応版を配布して承認した希望数で内部動作を確認する。既に保有する証明書・配信資源のスイッチを初期値に戻さない。旧版混在や予期しない受信があれば公開を止める。

### 公開前の確認と切替

1. 新しい入口は Alias 未公開で準備する。[ALB](#検証から公開まで)は検証元の CIDR のみ許可し、対象ごとの正常性と拒否応答を確認する。[管理画面](#管理画面の-https-配信)は専用 S3・鍵・OAC と Distribution を用意する。DNS を外しただけでは到達を防げない。
2. [配布変数](../cd/README.md#環境変数)を設定し、管理 API と同じサイトの別オリジンで画面を生成する。旧 S3 アクションを停止し、配布用 CodeBuild で PUT、無効化完了、直リンク、匿名取得拒否を確認する。失敗時は次の段階へ進まない。
3. ALB の公開対象（管理画面を使用する場合は管理 API を含む）の A Alias、管理画面の A・AAAA Alias の順で公開する。正規 URL で表示・認証を確認し、旧配布先の所有者が Website・匿名許可・旧 DNS を閉鎖する。旧データは保持する。許可元を承認範囲へ変更し、旧経路の拒否を含む [A1〜A6・B1〜B6](../../ha-docs/content/04_plans/1293/aws-checks.md) を確認してから通知・CD を再開する。

### 停止と再開

| 段階 | 入力変更と確認 | 中止・復旧 |
| --- | --- | --- |
| OFF → ON | 証明書・検証 CNAME と許可元を確認。`publish_alb_dns=false` のまま `enable_public_alb=true`。新しい DNS 名・TG・SG とイメージを確認後、正常な対象だけの構成で Alias を公開 | 証明書や TG の異常時は Alias を公開せず、直前の安全な設定を再計画 |
| ON → OFF | 利用者へ通知し、リンク付きメール、外部処理、CD を停止。`publish_alb_dns=false` を先に反映し、旧 DNS の TTL・キャッシュと処理終了を確認。その後 `enable_public_alb=false` を別に反映 | [削除と保持の境界](#検証から公開まで)を確認。関連付け解除の失敗時は TG を手動削除せず、サービスイベントと依存関係を確認 |
| 停止中 | 画面配信・ACM・検証 CNAME・内部通信・希望数・Batch タグを維持。管理画面の表示は可能でも管理 API のログイン・更新は不可。両リージョンで ACM の使用先、更新適格性と期限を監視 | DNS 検証レコードだけでは自動更新を保証できない。更新不可なら期限前に再発行を計画 |
| 再開 | OFF → ON の確認を繰り返す。新 ALB の Alias 先、TG の再登録、旧直接受信がないこと、再ログインと [B7](../../ha-docs/content/04_plans/1293/aws-checks.md)を確認 | 旧 ALB の DNS 名を再利用しない。復旧できなければ公開を停止し、利用者に状況を通知 |

### 障害時の切り戻し

公開範囲・証明書・認可・混在コンテンツ・正常性・配布版に異常があれば、後続の反映と公開拡大を止める。到達制限が必要なら DNS の伝播待ちに依存せず、承認済みの SG・リスナーや配信停止の計画を使う。[旧版の復旧](../cd/README.md#失敗時の再実行と復旧)で DB と互換性のあるタスク定義・Batch タグ、画面 ZIP の再配布と無効化、正規 HTTPS・証明書・CORS・DNS を組で戻す。安全な旧版がなければ停止を維持する。直接 HTTP、S3 匿名公開、旧 Website への切り戻しは禁止。再開前に実機確認票で再検査し、承認者と停止時間を記録する。

## 事前準備（初回のみ）

- state用S3バケット `healthinfo-tfstate` を東京リージョンに用意する。バージョニング有効、SSE-S3暗号化、パブリックアクセスはすべてブロックする。バージョニングを初めて有効にした場合は15分待つ。
- CloudShell利用者に、Terraformでのリソース操作とSSM接続の権限を付与する。stateアクセス権限の例は [こちら](state-backend-policy.example.json)。
- CodePipelineの利用者にパイプラインの実行・結果確認とECRのイメージ参照を許可する。ECRへのpushはCodeBuildのサービスロールに許可する。
- パソコンの `01_applications/environments/dev/terraform.tfvars` に dev 用の値を保存する。管理画面の [CloudFront 設定](#管理画面の-https-配信)を使う場合は `root_front_url` を空にして正規名を使用する。
- 分析基盤を使う場合は、パソコンの `02_analytics/environments/dev/terraform.tfvars` に `slack_team_id` と `slack_channel_id` を設定する。Amazon Q と Slack workspace の認可・チャンネルへの招待を済ませる。
- Systems Manager の Parameter Store に以下を登録する。パラメータ名は `project_name=ha-project`、`app_env=dev` の場合を示す。登録済みのパラメータはそのまま使う。

| パラメータ名 | 種類・用途 |
| --- | --- |
| `/ha-project-dev/db/master/password` | SecureString：RDSマスターパスワード。tfvarsの `db_master_password_parameter_version` と登録バージョンを合わせる |
| `/ha-project-dev/db/app/password` | SecureString：アプリ用DBユーザのパスワード |
| `/ha-project-dev/ha-track/django-secret-key` | SecureString：Djangoの秘密鍵 |
| `/ha-project-dev/ha-track/signing-key` | SecureString。Batch と Track の署名専用に環境ごとに生成した32バイト以上の乱数を16進表記で登録。両タスクの起動前に用意し、更新時は両者を新しい鍵で起動する。 |
| `/dev/crypt_key`、`/dev/crypt_mode`、`/dev/crypt_shift`、`/dev/slack_token`、`/dev/system_mailaddress` | 各アプリ設定値 |

stateは同じバケット内で分け、S3のロックファイルを使用する。設定済みの `backend.hcl` をそのまま使用する。

| 基盤 | stateの保存先 |
| --- | --- |
| アプリ基盤 | `s3://healthinfo-tfstate/dev/application/terraform.tfstate` |
| データ分析基盤 | `s3://healthinfo-tfstate/dev/analytics/terraform.tfstate` |

## 公開証明書の準備

アプリ基盤の `enable_public_certificates` は既定で `false`。証明書を使わない場合も[旧受信設定の移行](#移行と前提条件)が必要。ドメインとゾーンは両方空にするか両方指定する。証明書を有効にしない限り、ゾーン参照、証明書発行、検証レコード作成は行わない。**証明書を準備しても外部通信は HTTPS に切り替わらない。**

### 設定と事前確認

1. 利用者が既存の Route 53 公開ホストゾーンを選び、親からの NS 委任を確認する。環境と同名か、その DNS 上の親のゾーンを使う。例えば `dev.example.com` を別ゾーンに委任済みなら、`example.com` に検証レコードを置いても解決できない。Cloud Map のプライベートゾーンは使用不可。
2. [dev の Provider](01_applications/environments/dev/providers.tf) は東京と `aws.us_east_1` の両方で同じプロジェクト・環境・管理タグを適用する。Terraform 実行者の権限を対象ゾーンの参照・検証 CNAME の変更と変更状態確認、両リージョンの対象証明書の発行・参照・タグ管理など必要な操作に限定する。アプリの実行ロールには付与しない。
3. 下記は有効化する場合の記入例。実際のゾーン ID とドメインは Git 管理外の `terraform.tfvars` で指定する。ドメインには環境名を含め、小文字、末尾ドットなしで記入する。`dashboard.` を含む主名は 64 文字以内。秘密鍵の登録は不要。

```hcl
public_zone_id                      = "ZEXAMPLE"
environment_domain                  = "dev.example.com"
enable_public_certificates          = true
existing_alb_certificate_arn        = ""
existing_cloudfront_certificate_arn = ""
```

| 用途 | 証明書のリージョン | `public_fqdns` のキーと対象名の例 | 検証後の出力 |
| --- | --- | --- | --- |
| No.3 共有 ALB | `ap-northeast-1` | `dashboard` → `dashboard.dev.example.com`、`root_api` → `root-api.dev.example.com`、`api` → `api.dev.example.com` | `alb_certificate_arn` |
| No.4 管理画面 | [`us-east-1`](https://docs.aws.amazon.com/AmazonCloudFront/latest/DeveloperGuide/cnames-and-https-requirements.html) | `root_front` → `root.dev.example.com` | `cloudfront_certificate_arn` |

- **新規発行**　空の ARN に対応する側のみ [ACM と検証レコード](01_applications/modules/public_certificates.tf)を管理する。初回の差分は最大で証明書 2 枚、検証 CNAME 4 件と検証待ち 2 件。任意公開 API の名前を先に含めても、配信用 Alias や受信許可は作られない。
- **既存証明書**　対応する ARN だけを指定する。Terraform は形式とリージョンを検査し、証明書や検証 CNAME を作成・取得管理せず指定 ARN を返す。利用者が対象アカウントとリージョンの ACM コンソールで ARN を照合し、状態が `ISSUED`、有効期限内、対象名すべてが SAN でカバーされることを確認する。既存証明書の DNS 検証と更新は従来の管理者が担当する。条件を満たさなければ使用しない。
- **競合**　初回 plan では ACM が返す名前・値は未確定。要求した FQDN ごとに検証情報をまとめ、同一の CNAME は共有し、不一致なら停止する。既存レコードは上書きしない。別の管理者が同名レコードを保持している場合は削除せず、既存 ARN の利用または所有権の調整を先に行う。

### 利用者による反映と維持

[初回構築](#3-アプリ基盤を反映する)・[既存更新](#6-2-ecsサービスを起動する)の手順で差分を確認する。ゾーンの作成・置換、想定外の証明書や CNAME の削除、既存業務資源の置換があれば中止する。反映後に ACM の各対象名の検証状態、公開 DNS での検証 CNAME と ACM 指定値の一致、両証明書の `ISSUED` を確認する。検証待ちが続く場合はゾーンの委任、レコードの重複、CAA と権限を確認し、解決するまで後続に渡さない。

[dev 出力](01_applications/environments/dev/outputs.tf)の `public_fqdns` は環境ドメイン未設定時に空マップ。証明書が無効なら両 ARN は null でルート出力から省略される。有効時は `terraform output public_fqdns` と各 ARN 出力を上表と照合する。新規発行では [DNS 検証完了](https://registry.terraform.io/providers/hashicorp/aws/6.75.0/docs/resources/acm_certificate_validation)後の ARN を使う。名前があってもサービスの稼働や公開は保証しない。

**ALB を停止しても `enable_public_certificates=true` と検証 CNAME を維持する。** [ACM の自動更新](https://docs.aws.amazon.com/acm/latest/userguide/managed-renewal.html)は未使用時に適格性を失う場合がある。停止中も ACM の両リージョンで更新適格性、利用中のサービス、期限、[DNS 検証](https://docs.aws.amazon.com/acm/latest/userguide/dns-validation.html)を定期的に確認し、再開前にも確認する。更新不可なら期限前に再発行と切替を計画する。

証明書は `01_applications` の State に属する。無効化、発行済みの ARN を既存 ARN 入力へ移す操作、基盤全体の削除では Terraform 管理中の証明書・レコードが削除対象になり得る。保持する場合は実行せず、管理範囲と引き継ぎを先に決める。外部管理の公開ゾーンと既存 ARN は削除対象外。

## 共有 ALB の切り替え

**配布保留（#1384）**　[ALB 有効時の追加検査](../../ha-docs/content/04_plans/1293/tasks.md#no5-の確認記録)で、公開 ALB と HTTP リスナーに既存の High・Critical 指摘がある。80 は許可したホスト・パス・送信元からの HTTPS 転送または 404 のみ。最初から HTTPS URL を利用し、HTTP に認証情報やトークンを送らない。公開方針の再評価と再検査を済ませるまで反映しない。

**既存環境への初回反映で、タスクの公開 IP からの直接受信は停止する。** 既定の `enable_public_alb=false` では外部から Dashboard にも接続できない。切り替え時間を確保し、利用者に停止を通知する。タスクの公開 IPv4 は外向き通信に使う。Cloud Map と内部 HTTP は ALB の状態に依存しない。

### 移行と前提条件

1. 旧 `api_public_allowed_cidr`、`root_api_public_allowed_cidr`、`track_public_allowed_cidr` を tfvars、環境変数、配布設定から除く。非空なら計画はエラーになる。承認された接続元だけを新しい設定に転記する。Track・Batch に公開入口はない。旧 `*_public_allowed_cidr` 出力と `track_public_url_command`・`root_api_public_url_command` の利用をやめる。
2. 既存の Batch が終了した後で切り替える。起動時は最新の `batch_run_command` を使う。独自の起動設定にも `shared_db_client`、`internal_app_client` と新しい `batch_client` を指定する。内部の受信元は一般 API が Dashboard と Batch、管理 API と Track が Batch のみ。
3. [公開証明書](#公開証明書の準備)を準備し、東京の ACM の対象名・有効性、異なる 2 AZ 以上の公開サブネットと空き IP、ECS サービスリンクロール、対象 SG・ELB・Alias を変更する権限を確認する。既存の同名 DNS レコードは上書きしない。
4. **No.5（#1384）・No.6（#1385）の対応イメージで以下を確認するまで ALB は OFF に保つ。** Dashboard は管理ポートを無効のまま `/healthz` で本文なしの 200 を返す。タスクのプライベート IP を Host にした認証なしの GET で、機密情報を含まない HTTP 200 を確認する。認証画面への転送や DB 接続の成否で判定しない。

| ECS サービス | 公開パス | ALB からの HTTP ポートと監視パス | ECS 起動猶予 |
| --- | --- | --- | --- |
| Dashboard | `/*` | 80 `/healthz` | Flyway 込み 300 秒 |
| 管理 API | `/api/root/*` | 8082 `/actuator/health/liveness` | 120 秒 |
| 一般 API | `/api/*` | 8081 `/actuator/health/liveness` | 120 秒 |

一般 API と管理 API の 80 は Cloud Map 専用。管理 API の内部通信は Batch の監視に限定する。dev の追加コネクター（8081、8082）は ALB の SG からだけ許可する。対応イメージとタスク定義を揃え、既存のターゲットグループがある場合はポート変更に伴う置換と登録順を確認する。ALB を停止しても内部ポート、タスクの待受、メール用 URL は変えない。

切替前後に [Cloud Map の内部疎通](REFERENCE.md#cloud-map-の内部疎通)を確認する。Track は非公開のまま、`track_django_allowed_hosts` は原則空にする。既存の明示値があれば、Batch の接続先と一致する内部名が含まれ、全許可の `*` がないことを確認する。

- `APP_ALB_HOST` はサービスごとの公開 FQDN、`APP_ALB_SUBNETS` は ALB を配置するサブネットの CIDR、`APP_ALB_PORT` は一般 API が 8081、管理 API が 8082。ALB の X-Forwarded-For は append、クライアントポートなしを維持する。公開名なしでは監視以外の公開要求を拒否する。
- `HEALTHINFO_DASHBOARD_URL` は `https://dashboard.<environment_domain>/`。ドメイン設定後は `health_info_dashboard_url` を空にするか同じ URL を指定する。移行中にドメイン未設定で明示する場合も HTTPS の DNS 名と末尾の / が必要。未設定時はリンク付きメールを送らない。ALB 停止前に通知処理を止め、再開時はリンクの期限を確認する。
- 公開後にログイン・失効・ログアウトの Location が公開 HTTPS または同一サイトの相対パスであること、Cookie の Secure・HttpOnly・SameSite=Lax、HSTS の `max-age=86400`、CSRF 不一致の拒否を確認する。一般 API では許可元から Api-Key で疎通を確認し、内部 80 では偽の転送情報を付けてもリダイレクトや HSTS、セッション発行がないことを確認する。

猶予は暫定値。配布前にコールドスタートから正常応答までの時間を測り、余裕を確認する。DB の確認は別に行う。公開リスナーでは `/healthz*` と `/actuator*` を 404 にする。

### 検証から公開まで

以下は検証用の例。文書用アドレスを実際の許可元に置き換える。各リストは IPv4 ネットワーク形式で最大 30 件。管理 API と一般 API は ALB の許可範囲内で指定し、全 IPv4 を許可しない。

```hcl
enable_public_alb      = true
publish_alb_dns        = false
alb_ingress_cidrs      = ["192.0.2.0/28"]
root_api_allowed_cidrs = ["192.0.2.5/32"]
enable_public_api      = false
api_allowed_cidrs      = []
```

- [共有 ALB](01_applications/modules/public_alb.tf) の SG と Dashboard は `alb_ingress_cidrs` を使う。DNS を公開する前も ALB には到達できるため、検証元だけを指定する。両リスナーで [Host・接続元 IP・パス](https://docs.aws.amazon.com/elasticloadbalancing/latest/application/rule-condition-types.html) を照合する。送信元は ALB への接続元で、転送ヘッダーの申告値は使わない。
- 管理 API は `root_api_allowed_cidrs=[]` なら非公開。一般 API は `enable_public_api=true` と `api_allowed_cidrs` の両方が必要。各サービスを個別に外すときも、他のサービスの接続元を広げない。
- 80 は許可された経路だけ同一ホストの HTTPS に 301 転送する。443 は [TLS 1.2 以上](https://docs.aws.amazon.com/elasticloadbalancing/latest/application/describe-ssl-policies.html)で終端する。認証情報、トークン、健康情報は初回から HTTPS を使う。ALB からタスクへの HTTP は暗号化されない。

| 段階 | plan・反映後の確認と期待結果 |
| --- | --- |
| 初回・既存更新 | 手順 3・6-2 に従い、初回だけ `bootstrap_ecs_services=true` と希望数 0 を使う。既存では false を維持し、CD を止めて配布中のイメージ・希望数・サービス ID を保存する。旧受信ルールの廃止と Batch 用 SG の追加を照合する。VPC、既存 SG、ECS サービス、DB の置換やイメージ・希望数の意図しない変更があれば中止する。 |
| ON・DNS 未公開 | 東京の証明書、ALB 1 台、専用 SG、両リスナー、対象別 IP 型 TG と転送ルール、[ECS 登録](https://docs.aws.amazon.com/AmazonECS/latest/developerguide/alb.html)の順序を確認。希望数 0 では登録先が空。起動後は `target_group_arns` の全対象が healthy になるまで公開しない。 |
| 許可・拒否の確認 | `alb_dns_name` 宛てに正規の Host と SNI を使って確認する。例は `curl --connect-to dashboard.dev.example.com:443:ALBのDNS名:443 https://dashboard.dev.example.com/login`。許可元は証明書検証に成功し、HTTP は HTTPS に転送。未知 Host・SG 内の管理許可外・非公開 API は両ポートで 404。SG 外と全タスクの公開 IP への HTTP は接続不可。 |
| DNS 公開 | `publish_alb_dns=true` で対象だけに A Alias を追加する。`public_endpoints` の各 HTTPS URL と DNS、証明書、ログインを確認する。URL の存在は稼働を保証しない。 |
| 停止 | 先に `publish_alb_dns=false` で Alias を外し、DNS キャッシュと進行中の処理を確認する。続いて `enable_public_alb=false`。ECS 関連付け解除、ルール・リスナー・TG・ALB・専用 SG の削除を確認する。DNS 設定が true のままでも OFF 時に Alias は残らない。基盤全体の削除は行わない。 |
| 停止中・再開 | `public_alb_enabled=false`、`alb_dns_name` は null、`target_group_arns` は空で `public_endpoints` には管理画面の公開 Alias だけが残り得る。直接受信不可、Cloud Map・Batch の疎通、S3・ACM・検証 CNAME の維持を確認する。管理画面の静的配信があれば表示だけが残り、管理 API は利用できない。再開時は証明書を再確認し、DNS 未公開から繰り返す。 |

[ロードバランサーの関連付け変更](https://docs.aws.amazon.com/AmazonECS/latest/developerguide/alb.html)は ECS の再デプロイを伴う。既存の最小正常率 0%・最大 100% では一時停止があり得る。各段階でサービスイベント、実行中のイメージと希望数を照合する。異常時は公開を止めて原因を調べ、直接受信は復活させない。ALB は希望数 0 でも作成中は課金対象になる。

## 管理画面の HTTPS 配信

**配布保留（#1383）**　[配信有効時の検査](#管理画面を有効にした検査)で Trivy が WAF 未設定を High（AWS-0011）と判定した。[親 Issue](https://github.com/kohei-okazaki/work-3g/issues/1293) は WAF の導入を除外している。以下は構成と移行の手順であり、配布の承認を意味しない。指摘と方針の整合を取り、再検査と配布判断を終えるまで実環境に適用しない。

### 配布先の決定

[管理画面用の定義](01_applications/modules/root_front.tf)で新しい専用バケットを作る。既存の Website、業務・分析用の `app_data`、Terraform State、パイプライン成果物のバケットは使わない。[CodeBuild](../cd/buildspec-ha-root-front-cd-dev.yml) の成果物は `ha-root-front/.output/public/` の中身。配布アクションと旧バケットの管理者・実効権限・公開状態はリポジトリ外にある。

1. 所有者と管理台帳を照合し、旧バケットのアカウント・リージョン、データの用途、保持条件、Website 設定、公開 DNS、ACL、バケットポリシー、アカウント・バケット双方の公開ブロック、他の利用者を確認する。管理者と旧版の復旧方法が確定するまで切り替えない。
2. CodePipeline の入力成果物、展開、配布先、接頭辞、ACL、暗号化、実行ロールと権限境界を記録する。旧版の成果物、HTTPS 配信先、DNS・CORS と設定値の組を確保する。旧バケットは削除・再作成しない。
3. 今回の新設方式では import は不要。既存バケットを再利用する別案は、専用であることと管理移管の承認を確認し、既存の管理との二重登録を解消してから検討する。名前を現物に合わせた定義を用意し、別途承認を得てバケット、所有権、公開ブロック、暗号化、版管理、ポリシーを各アドレスへ個別に取り込む。取り込み前後の plan で既存データ、鍵と配布権限の維持を照合し、置換・削除があれば中止する。

### 有効化と配布

[公開証明書](#公開証明書の準備)で `root.<environment_domain>` を含む米国東部の証明書を準備する。以下は初回設定例。ALB は独立して切り替えられる。

```hcl
enable_root_front      = true
publish_root_front_dns = false
root_front_url         = ""
```

- `environment_domain` を設定した時点で管理 API の `FRONT_URL` も正規オリジンに変わる。ALB・CloudFront の停止中も維持する。移行前にドメイン未指定で既存の HTTPS 配信を使う場合のみ `root_front_url` を明示する。既定は空で、HTTP、パス付き、環境ドメイン指定時の名前不一致は拒否する。[管理画面と管理 API の同時切替](../../ha-root-front/README.md#環境設定と同時切替)を参照する。
- [画面 CD の設定と IAM 差分](../cd/README.md)に従い、生成・配布両プロジェクトに `API_BASE_URL` と `ROOT_FRONT_URL` を設定する。後者は `root_front_url` と同じ HTTPS オリジン。接続先を変更したら再生成する。
- 後段の配布用 CodeBuild だけに `root_front_bucket_name`、`root_front_kms_key_arn`、`root_front_distribution_id` と実行 ID を渡す。専用ロールには配布キーへの単一 PUT、専用鍵のデータキー生成、対象 Distribution の無効化と照会を許可する。旧 S3 アクションは併用しない。
- [OAC の常時署名](https://docs.aws.amazon.com/AmazonCloudFront/latest/DeveloperGuide/private-content-restricting-access-to-s3.html)で S3 のリージョン別 REST エンドポイントを利用する。対象 Distribution から指定オブジェクトの読取と復号だけを許可する。CD ロールの書込と分離し、ACL と匿名取得は許可しない。バケットポリシーと鍵ポリシーの反映後に配布する。
- ハッシュ付き資材を先に、ビルド情報と HTML を後に配布する。旧資材を同時に消さない。HTML と `/_nuxt/builds/*` は [CachingDisabled](https://docs.aws.amazon.com/AmazonCloudFront/latest/DeveloperGuide/using-managed-cache-policies.html) と `no-store`、その他の `/_nuxt/*` は CachingOptimized とブラウザーの 1 年キャッシュを使う。配布成功後に対象 Distribution の `/*` を無効化し、完了を待つ。ブラウザーに残る資材は同じ名前で差し替えない。

### 実機確認と切り戻し

| 操作 | 期待結果 |
| --- | --- |
| Distribution が Deployed になったら、DNS 公開前に正規名を使って確認。例は `curl --connect-to root.dev.example.com:443:配信用ドメイン:443 -I https://root.dev.example.com/login`。配信用ドメインは `root_front_distribution_domain` | 正規名の TLS 1.2 以上で 200。HTTP は HTTPS に転送。既定の CloudFront ドメインから直接開くと 403。許可する Host は正規名のみ。DNS 未公開だけではアクセス制限にならない |
| `/`、`/account`、`/user/entry`、`/user/edit/42` の直リンクと再読込、存在しない JS・CSS、許可外キーを確認 | 画面は 200 で表示し、未認証時はアプリがログインへ誘導。欠落資材・拒否は 403 または 404。HTML への一括置換なし。HSTS は当該ホストだけ 1 日、nosniff、フレーム拒否、参照元非送信、CSP と Cache-Control を確認 |
| 正規名、別の公開レコードとの競合、管理 API 側の許可元、CORS・セッションを確認後、`publish_root_front_dns=true` | A・AAAA のみ対象 Distribution に向く。`public_endpoints.root_front` が正規名と一致。ALB 停止時もファイルを取得でき、管理 API 操作はできない |
| 新旧バケットの管理者が旧 Website の利用者を移行し、匿名許可・公開 ACL を解消、公開ブロックを有効化し、Website 設定と旧 DNS を廃止 | 未署名で新旧 REST、旧 Website の既知の HTML と資材を取得できない。正規配信と同一アカウントの CD による更新は成功。別用途と共有している場合は所有者と分離を完了するまで切り替えない |
| 新しい版を配布して無効化し、別セッションと再読込で HTML、マニフェスト、参照先のハッシュを照合 | 新版で欠落なし。失敗時は配布を止め、保存した旧版一式を同じ非公開配布先へ戻し、再度無効化して確認 |

DNS の切り戻しが必要なら管理 API のオリジン設定と併せて確認済みの旧 HTTPS 経路へ戻す。安全な復旧先がなければ公開停止を選び、Alias の撤去に加え配信自体の停止も別途計画する。**匿名 S3、Website、タスクへの直接受信は復活させない。** `enable_root_front=false` は配信資源の削除を計画する。停止目的で使わず、データ・過去版・鍵を保持する間は有効のまま全体削除も避ける。ALB 停止中も S3 の旧版保管、KMS 鍵、CloudFront 配信、無効化等の費用を確認する。

## dev バッチの定期実行

[dev の設定例](01_applications/environments/dev/terraform.tfvars.example)の `batch_schedules` で通常6項目と AI 健康分析2項目を個別に指定する。省略時はすべて停止。食品取込は従来の `nutrition_import` に設定し、構成時のみ計9項目になる。[Scheduler](01_applications/modules/batch_scheduler.tf) は `Asia/Tokyo` 固定、時間枠 OFF。1回につき Fargate タスク1件を直接起動する。ファイル準備が必要な `healthInfoFileRegistBatchJob` と日次の子は手動起動を維持する。

| 起動単位 | Spring Batch のジョブ名 | 既定の時刻（JST） | 式 | 業務引数 |
| --- | --- | --- | --- | --- |
| `health_check` | `healthCheckBatchJob` | 5分ごと | `cron(0/5 * * * ? *)` | なし |
| `monthly_health_info_summary` | `monthlyHealthInfoSummaryBatchJob` | 毎月1日 03:00 | `cron(0 3 1 * ? *)` | 前月 `m` |
| `health_info_migrate` | `healthInfoMigrateBatchJob` | 毎日 00:30 | `cron(30 0 * * ? *)` | 前日 `d` |
| `aws_sqs_import` | `awsSqsImportBatchJob` | 15分ごと | `cron(0/15 * * * ? *)` | なし |
| `data_purge` | `dataPurgeBatchJob` | 毎日 04:00 | `cron(0 4 * * ? *)` | 従来の保持期間を使用 |
| `daily_analysis_jobset` | `dailyAnalysisJobSet` | 毎日 02:00 | `cron(0 2 * * ? *)` | 子に同じ前日 `d` |
| `ai_health_weekly` | `aiHealthAnalysisBatchJob` | 月曜 06:00 | `cron(0 6 ? * MON *)` | `analysisType=WEEKLY`、前日まで7日 |
| `ai_health_monthly` | `aiHealthAnalysisBatchJob` | 毎月1日 07:00 | `cron(0 7 1 * ? *)` | `analysisType=MONTHLY`、前日まで30日 |
| `nutrition_import` | `nutritionImportBatchJob` | 毎日 01:00 | `cron(0 1 * * ? *)` | なし（固定キー） |

**既存環境での日次分析の切替**　食品取込の `enabled` はそのまま保持する。これまで取込と連動していた日次の受付は独立する。03:00 を継続する場合は、最初の plan より前に次の項目を既存の map に加える。省略すると日次は停止する。食品構成時は既存の `nutrition[0]`（取込）と `nutrition[1]`（日次）のアドレスと専用権限を維持し、日次の5本目で食品を出力する。食品未構成時は通常タスクで4本を処理する。食品の追加・撤去では日次の起動先・スケジュールが切り替わるため、先に日次を止め、実行中のタスクと未配送分がないことを確認する。

```hcl
batch_schedules = {
  daily_analysis_jobset = { enabled = true, schedule_expression = "cron(0 3 * * ? *)" }
}
```

### 起動時刻と受付状態を変更する

1. `01_applications/environments/dev` で対象アカウント、東京リージョン、State と現在の設定を確認する。配布中のサービスと [CD](../cd/README.md) を調整し、初期構築時は全件停止する。CodeBuild の ECR への配布後、Batch 用の不変タグを `image_tag` に設定して `bootstrap_ecs_services = false` とする。常駐4サービスの Commands は Batch を更新しない。再配布のたびに Terraform でタグとタスク定義を更新する。有効時は Terraform 実行者に対象 ECR の `ecr:DescribeImages` が必要。
2. [DB の初期設定](#6-1-dbへ接続しdbとアプリ用ユーザを作成するrds-の再作成ごと)、Parameter Store、S3、SQS、Cloud Map と [SG・内部疎通](REFERENCE.md#cloud-map-の内部疎通)を確認する。`desired_count = 0` でも Scheduler は起動する。死活確認には一般 API と管理 API、健康情報連携には Track が必要。依存先が利用できる時間帯だけ有効にし、停止前に受付を止める。
3. 通知先は既存の食品用 SNS と Slack を共用できる。食品未構成時は同一アカウント・東京の Slack 連携済み標準 SNS の ARN を `batch_alarm_topic_arn` に指定する。指定時は通常系の通知で優先する。CloudWatch の発行権限、暗号化時の鍵の権限、Amazon Q と通知先を事前に確認する。通知先のない有効化と未配布タグは検査で止める。
4. 必要な項目の `enabled` だけを `true` にする。例として月次を 03:30 にずらす場合は `monthly_health_info_summary` の `schedule_expression` だけを `"cron(30 3 1 * ? *)"` に変更する。時刻変更前に直前・次回の対象日、月次分析との前後関係、[再試行期限](REFERENCE.md#定期実行の確認と障害対応)を照合する。停止中の回を後から自動補完する機能はない。
5. [反映前のチェック](#反映前のチェック)と `terraform plan` で対象だけの変更か確認する。状態・時刻だけの変更では再作成なし。配布時は対象の新リビジョンが Scheduler と RunTask 権限の双方に反映されること、旧版の参照・意図しない削除や置換がないことを確認する。承認後に反映し、`terraform output -json batch_schedules` と [実機での照合](REFERENCE.md#定期実行の確認と障害対応)を行う。
6. 停止時は対象の `enabled` を `false` にして同じ手順を踏む。食品構成自体は残す。手動起動は可能で、実行中のタスクは強制停止しない。切戻しは配送・実行中の処理がなくなってから旧タグと対応する設定を組で戻す。旧設定では取込と日次が再び連動する。

**destroy 前**　全受付と手動投入を停止し、再試行の期限経過、実行中タスク・DB 更新の終了、両 DLQ の調査・復旧完了を確認する。必要な履歴、出力、ログと設定を退避し、外部 SNS や共有資源を削除しない。保全対象・削除範囲・承認が確認できない場合は削除を中止する。[削除範囲](#dev-の費用と削除範囲)も参照する。

### 東京での月額試算

AI 健康分析を停止し、ほかは30日間すべて既定時刻、月初1回、再試行なしの例。死活確認8,640回、SQS 2,880回、健康情報連携・日次・パージ・取込が各30回、月次1回で計11,641タスク。子は同じタスクで動く。Linux x86 の [Fargate](https://aws.amazon.com/jp/fargate/pricing/) はイメージ取得開始から秒単位、最低60秒。[東京の時間単価](https://instances.usage.ai/fargate?region=ap-northeast-1)を 0.05056 USD/vCPU、0.00553 USD/GB とし、全件60秒と仮定する。

| 対象 | 計算 | USD/月 |
| --- | --- | ---: |
| 通常5種 | 11,581 / 60 × (0.25 × 0.05056 + 0.5 × 0.00553) | 2.97 |
| 食品取込・日次5本 | 60 / 60 × (0.5 × 0.05056 + 2 × 0.00553) | 0.04 |
| [公開 IPv4](https://aws.amazon.com/vpc/pricing/) | 11,641 / 60 × 0.005 | 0.97 |
| [標準アラーム](https://aws.amazon.com/cloudwatch/pricing/) | 通常4個＋既存食品5個を各0.10と仮定、無料枠適用前 | 0.90 |
| 合計 | 上記に限った概算 | **4.88** |

[Scheduler](https://aws.amazon.com/eventbridge/pricing/) は月1,400万回の無料枠に収まる前提。実行・IP 保持が長い場合はそれぞれ実秒数で再計算する。依存サービス、通信、SQS、SNS、KMS、S3、カスタムメトリクス、ログ、税は別途。停止中も構成済みのアラーム、鍵、既存データやログの保管費等は残る。ログ保持は通常1日、食品用30日。料金と無料枠の残量は利用前に確認する。

## dev の AI 健康分析

[設定と権限](01_applications/modules/ai_health.tf) ・ [監視と予算](01_applications/modules/ai_health_monitoring.tf) ・ [障害復旧と再作成](REFERENCE.md#ai-健康分析の監視と復旧) ・ [Job の設計](../../ha-docs/content/03_design/03_batch/設計書_3.14.週間・月間AI健康分析バッチ.md)

初期状態は新規生成停止、推論権限なし、週・月とも `DISABLED`。Dashboard だけで手動実行する場合は両方のスケジュールを停止したままにする。dev の実通信と実環境への反映は未検証。利用前に [配布条件](../../ha-docs/content/04_plans/1293/security.md#機械検査とリリース条件)を確認する。

### 設定例と段階的な有効化

1. 初期作成は [terraform.tfvars.example](01_applications/environments/dev/terraform.tfvars.example) の停止設定を維持する。通常の初期設定後、Dashboard で Flyway V1.0.18 以降を確認し、週月共通 Job を含む Batch の不変タグを指定する。Dashboard は [CD](../cd/README.md) が稼働中のタスク定義のイメージだけを更新し、Terraform が配布済みタグを引き継ぐ。Batch は `image_tag` を Terraform で更新する。設定変更中は CD と競合させない。
2. 非公開の `terraform.tfvars` で、既存の設定に次の値を統合する。例はスタブで週次だけを開始する場合。食品用通知がなければ東京にある同一アカウントの運用 SNS を `batch_alarm_topic_arn` に指定する。既存の `batch_schedules` のほかの項目は保持する。実値ファイルや State を Git に加えない。

```hcl
ai_health = {
  enabled            = true
  stub               = true
  model_id           = "jp.amazon.nova-2-lite-v1:0"
  allowed_model_ids  = ["jp.amazon.nova-2-lite-v1:0"]
  log_retention_days = 1
}
batch_schedules = {
  ai_health_weekly  = { enabled = true, schedule_expression = "cron(0 6 ? * MON *)" }
  ai_health_monthly = { enabled = false, schedule_expression = "cron(0 7 1 * ? *)" }
}
```

3. 実通信前に両予定を停止する。IAM と組織ポリシー、国内推論先、HTTPS、入力上界、料金版、アカウントのモデル呼び出しログが無効なこと、請求と [月次枠の照合](../../ha-docs/content/03_design/00_共通仕様/AI健康分析の同意と利用制限.md#精算と照合)を確認する。次は実通信用の記入例。**有効化前は `enabled = false` を維持**し、先に通知経路を準備する。入力上界の0は未検証を示す。#1407 で対象モデルと指示版に対して確認した正のトークン数に置き換えるまで実通信を有効にできない。

```hcl
aws_region = "ap-northeast-1"
ai_health = {
  enabled             = false
  stub                = false
  model_id            = "jp.amazon.nova-2-lite-v1:0"
  allowed_model_ids   = ["jp.amazon.nova-2-lite-v1:0"]
  connect_timeout_ms  = 3000
  socket_timeout_ms   = 25000
  attempt_timeout_ms  = 30000
  call_timeout_ms     = 35000
  max_attempts        = 1
  max_input_tokens    = 3000
  max_output_tokens   = 1000
  manual_daily_limit  = 5
  daily_limit         = 100
  batch_limit         = 100
  monthly_budget_usd  = 5
  log_retention_days  = 1
  cost_alarm_percent  = 10
  budget_emails       = ["operations@example.invalid"]
  actual_percentages  = [80, 100]
  forecast_percentage = 100
  input_bound = {
    model_id        = "jp.amazon.nova-2-lite-v1:0"
    prompt_version  = "advice-v1"
    overhead_tokens = 0
  }
  price = {
    model_id           = "jp.amazon.nova-2-lite-v1:0"
    version            = "tokyo-20261229"
    valid_from         = "2026-12-30T01:40:34"
    input_rate         = 0.396
    output_rate        = 3.311
    max_additional_usd = 0
  }
}
```

4. 予算はアカウントで一元管理する。既存予算を使う場合は `budget_emails` を省略し、`existing_budget_name` に確認済みの予算名を指定する。既存予算への変更や存在確認は自動化していない。新設する場合は重複がないことを確認し、上の架空アドレスを運用用の宛先に置き換える。1〜10件。両方式の併用は禁止。既存予算も Bedrock の対象、金額、実績・予測閾値と宛先を照合する。通知先は State に残るので閲覧権限を制限する。
5. [反映前のチェック](#反映前のチェック)の後、許可された環境で差分を確認する。承認を得て `enabled = true` でまず手動、次に週・月を1件ずつ有効にする。実データを使わず、送信回数・課金・通知・停止を照合する。スケジュール単独で機能全体を有効にすることはできない。

接続・読取の各上限は1試行以内、1試行は全体以内。総試行数は初回を含め1〜3回で、SDK が再試行するのは明示的なスロットリングだけ。1起動は最大100人、日次と月間は手動・週・月で共有。単価は入力・出力それぞれ100万トークン当たり USD、追加費用は1回の上限。適用日時は日本時間。任意の `valid_until` はその時刻を含まない。変更時は新規受付を止め、適用版と両入口のタスク定義を揃える。

### 推論の許可と経路

- [Converse](https://docs.aws.amazon.com/bedrock/latest/APIReference/API_runtime_Converse.html) は実通信時の Dashboard・通常 Batch のタスクロールだけに `bedrock:InvokeModel` を付与する。[既定プロジェクト](https://docs.aws.amazon.com/bedrock/latest/APIReference/API_GetProject.html) は東京の自アカウントの `project/default`。認証はタスクロールを使用し、DB 等の秘密値は既存の Parameter Store 参照を維持する。両タスクの `SPRING_APPLICATION_JSON` には共通の通信・料金設定だけを渡す。実行ロール、一般・管理 API、食品取込・出力には推論権限を追加しない。
- [Nova 2 Lite の JP プロファイル](https://docs.aws.amazon.com/bedrock/latest/userguide/model-card-amazon-nova-2-lite.html) は東京のプロファイルと東京・大阪の基盤モデルだけを列挙し、基盤モデルを [InferenceProfileArn 条件](https://docs.aws.amazon.com/bedrock/latest/userguide/inference-profiles-prereq.html)で限定する。東京で `amazon.nova-lite-v1:0` を直接使う場合は許可リスト、選択 ID、入力上界と単価を合わせて切り替える。複数の許可候補があっても選択中の1経路だけに付与する。
- [VPC](01_applications/modules/network.tf) の DNS 解決・ホスト名を有効にし、Dashboard と通常 Batch は公開サブネットでタスクに公開 IP を割り当てる。IGW への既存ルートと [内部クライアント SG](01_applications/modules/security_groups.tf) の TCP 443（`https_egress_cidrs.ecs` と `.java` の和集合）を使う。東京の `bedrock-runtime.ap-northeast-1.amazonaws.com` の実際の DNS 応答と許可 CIDR を照合する。大阪への振り分けは Bedrock 内で行う。RDS は非公開のまま。到達できない場合は送信先 CIDR の更新または Interface Endpoint の時間・処理料金を評価する。NAT Gateway、専用 Endpoint、全宛先への許可は追加しない。

## 食品成分表の自動取込

[構成と保存期間](../../ha-docs/content/02_basic-design/09_infrastructure/実行環境と運用.md#食品成分表の配置と自動起動) ・ [停止・通知・復旧](../../ha-docs/content/03_design/03_batch/設計書_3.12.栄養情報取込バッチ.md#停止通知復旧) ・ [設定例](01_applications/environments/dev/terraform.tfvars.example)

**既定は未構成。** 反映には個別承認が必要。食品取込は月次分析基盤と独立し、共用バケットのバージョニング設定にかかわらず、指定キーの取得時点の本表を処理する。

既存環境は受付と配置を止め、実行中のタスクが終了してから切り替える。[DB 移行](../../ha-db/README.md#マイグレーション)で旧構成の表を削除するため、[DB 全体の退避と切替手順](../../ha-docs/food-import.md#データ移行と切替)を確認し、移行後は旧バッチを起動しない。[S3 定義](01_applications/modules/s3.tf)の [`removed`](https://developer.hashicorp.com/terraform/language/block/removed) は `destroy = false` で旧 `aws_s3_bucket_versioning.app_data` の管理だけを外す。plan でバケットの再作成や版管理停止がないことを確認する。既存の版、削除マーカー、他機能の要件と管理者を確認し、State 用バケットや管理画面用バケットは変更しない。非現行版の自動失効（原本365日、結果90日、Athena 結果1日）を外すため、版管理済みの場合は残るデータの保管費と保持要件を反映前に再確認する。現行オブジェクトの期限は維持する。

1. 初期構築と DB 移行（V1.0.19 以降）を済ませ、取込・日次5ジョブ・食品単独出力を含む配布済み `image_tag` を指定する。取込・日次分析の2タスクを登録する。ECR、Logs、Parameter Store、Slack への HTTPS、S3 と RDS への疎通、長い形式の ECS タスク ARN を確認する。
2. 既存の配置専用 IAM ロール（他の S3 権限がないもの）の名前と、Amazon Q で認可済みの Slack ワークスペース ID、月次用と別の未使用チャンネル ID を設定例に合わせて指定する。チャンネルに Amazon Q を招待する。準備時は `nutrition_import.enabled = false` とする。通常の [反映前のチェック](#反映前のチェック)後、バケットの置換、既存通知・日次・月次の変更、意図しない削除がないことを plan で確認する。
3. `terraform output -json nutrition_import` で両スケジュール、タスク、ログ、DLQ を照合する。移行時は旧受付と重複する日次起動を止め、処理中のタスクの終了後に切り替える。取込ロールから出力ポリシーが外れ、日次側に食品4キーの一覧・読取・条件付き書込、既存4キーの所有者用 ACL 付き書込、対応する KMS 権限と通知用パラメータの読取が限定されることを確認する。`key_pattern` が `foods/import/` 直下の承認名と一致し、S3 と KMS の原本用権限に日付別のワイルドカードがないことを確認する。承認後に取込と日次それぞれの `enabled` を設定し、初回の取込予定時刻までに原本を一度配置する。
4. 運用担当は[公式ページと正誤表](../../ha-docs/content/03_design/00_共通仕様/食品成分表の取込仕様.md#版と調査資料)を確認し、承認済み本表第2章を未編集で保存する。以下は配置権限を持つ担当者用の単一 PUT 例。出力の `bucket` と `kms_key_arn` を設定し、原本のあるディレクトリで実行する。新しいファイル名や訂正版は事前に [3.12 の版承認](../../ha-docs/content/03_design/03_batch/設計書_3.12.栄養情報取込バッチ.md#原本の承認)と [Terraform の承認名](01_applications/modules/nutrition.tf)を照合する。

```bash
file=20260327-mxt_kagsei-mext-000029402_02.xlsx
aws s3api put-object --region ap-northeast-1 --bucket "$BUCKET" \
  --key "foods/import/$file" --body "$file" --if-none-match '*' \
  --server-side-encryption aws:kms --ssekms-key-id "$KMS_KEY_ARN"
```

[EventBridge Scheduler](01_applications/modules/nutrition_events.tf) の既定は毎日 01:00 JST に `nutritionImportBatchJob`、02:00 JST に `dailyAnalysisJobSet` をそれぞれ ECS タスクで直接起動する設定。予定時刻で再配送を識別する。取込は `key_pattern` の固定キーを毎回確認し、未配置は `NO_INPUT` で異常終了する。ECS の非ゼロ終了は既存の監視から Slack に通知する。日本時間の前日を処理対象日とするのは日次分析。日次は取込結果に依存せず、最後に現行の食品4表を出力する。取込の配送再試行は最大1時間。長時間実行で更新が日次抽出に間に合わなければ、更新後に食品だけ再送する。`nutrition_import.enabled = false` は取込と配置用権限を停止する。日次は `batch_schedules.daily_analysis_jobset.enabled` で独立して止める。自動補完はない。毎日2回の Fargate 実行、転送、保管、監視、KMS の費用を確認する。

[分析側](02_analytics/nutrition.py) は `load_daily(read, ["20261222"])` のように日付で4ファイルを読み込む。取込・日次出力とも Scheduler と ECS の入力は従来の日付指定で足りる。オブジェクトはキーで参照し、過去オブジェクトを読む IAM 権限は不要。旧ヘッダーは拒否する。[移行時の保管・再送](../../ha-docs/food-import.md#データ移行と切替)を確認する。

### 食品取込の再実行

- [運用手順](../../ha-docs/food-import.md#障害時の判断)で配送失敗、実行中、取込失敗、更新後の出力失敗を区別する。専用グループの配送エラー、打切り、DLQ 送信と、食品用 ECS タスクの異常停止を監視する。
- [取込の再実行](../../ha-docs/food-import.md#取込を再実行する)は新しい `run.id` だけを指定する。同じ原本でも全件検証後に食品マスタ4表を洗い替える。分析出力は起動しない。
- [出力だけの再送](../../ha-docs/food-import.md#出力だけを再送する)は日次側のタスク定義で対象日を指定する。実行時のマスタで[CSV 4表を照合](../../ha-docs/content/03_design/03_batch/設計書_3.13.日次栄養情報データ分析連携バッチ.md#分析側での参照)してから分析を再開する。
- 旧方式に戻す場合は定時起動を止め、タスクの終了後に配布イメージと対応する基盤定義を同時に戻す。AWS への反映・復旧は別途承認が必要。

## dev の費用と削除範囲

[東京で月 730 時間と 40 時間の比較](../../ha-docs/content/04_plans/1293/cost.md)を参照する。希望数を 0 にするだけでは ALB 本体とその公開 IPv4 の課金は続く。ALB を削除しても管理画面の専用鍵・オブジェクト・過去版、配信と DNS などの費用は残る。

- **作成中**　ECS の希望数が 0 でも RDS インスタンス・ストレージや踏み台には費用がかかる。希望数を上げるのは検証対象とその依存先だけにする。起動中の Fargate タスクと踏み台のパブリック IPv4 にも料金がかかる。[RDS 料金](https://aws.amazon.com/rds/mysql/pricing/)・[Fargate 料金](https://aws.amazon.com/fargate/pricing/)・[IPv4 料金](https://aws.amazon.com/vpc/pricing/)
- **作成のたびに確認する費用**　Cloud Map のプライベート DNS 名前空間には Route 53 ホストゾーンが付く。標準ホストゾーンは作成から 12 時間以内に削除した場合の例外があるが、それを超えると月途中の作成・削除でも日割りにならない。[Cloud Map 料金](https://aws.amazon.com/cloud-map/pricing/)・[Route 53 料金](https://aws.amazon.com/route53/pricing/)
- **削除後**　カスタマー管理 KMS キーは削除待ちの間、鍵の保管料金が発生しない。削除を取り消すと待機期間も課金される。[KMS 料金](https://aws.amazon.com/kms/pricing/)
- **管理対象外**　state 専用 S3 とその旧バージョン、既存の Parameter Store、CodeBuild・CodePipeline と成果物、移行前の管理画面の配布先、手動スナップショットは、この 2 基盤の削除では消えない。残存費用はアカウントの請求明細で確認する。state には機密情報が含まれるため、保管先と読み取り権限を維持する。

### 使い捨ての dev を選ぶ

アプリ基盤の `terraform.tfvars` で、**共用 S3 の全データを破棄してよい環境だけ**次のように設定する。

```hcl
app_env                  = "dev"
allow_dev_bucket_cleanup = true
```

既定は `false`。有効にすると `destroy` のほか、バケットの置換時にも月次ファイル・分析結果を含む全オブジェクトを削除する。state 用 S3 は対象外。設定変更は削除前に通常の `apply` で反映する。削除時に変数を渡すだけでは[バケットの削除設定](https://registry.terraform.io/providers/hashicorp/aws/6.75.0/docs/resources/s3_bucket)は切り替わらない。

この変数は RDS、DynamoDB、ECR には影響しない。これらのデータは dev 基盤の削除時に失われ、RDS の最終スナップショットも残らない。すでに削除した環境に DB 移行は不要。保持対象のデータがある場合は置換・削除を止め、バックアップと復元を別途計画する。

## HTTPS送信先の設定

アプリ基盤の `01_applications/environments/dev/https-egress.auto.tfvars.json` に、許可済みの**送信先** IPv4 CIDR を設定する。下の文書用アドレスは実際の宛先に置き換える。JSON は Git 管理外。Terraform が [`terraform.tfvars` より優先して読み込む](https://developer.hashicorp.com/terraform/language/values/variables)ため、`https_egress_cidrs` の 3 項目をまとめて指定する。

```json
{
  "https_egress_cidrs": {
    "ecs": ["192.0.2.0/28"],
    "java": ["198.51.100.10/32"],
    "bastion": ["203.0.113.0/28"]
  }
}
```

| 項目 | TCP 443の送信元 | 許可する宛先の確認項目 |
| --- | --- | --- |
| `ecs` | 全ECSタスク（Track、Batchを含む） | ECR API・レジストリ、CloudWatch Logs、Parameter Storeなど、[タスクの起動・実行に必要なサービス](https://docs.aws.amazon.com/AmazonECS/latest/developerguide/fargate-task-networking.html) |
| `java` | Dashboard、API、管理API、Batch | `ecs` に含まれないSQS、SES、計算API、SlackのAPI・ファイル送信先など。追加分がないときは `[]` |
| `bastion` | 踏み台EC2 | [Systems Managerの接続先](https://docs.aws.amazon.com/systems-manager/latest/userguide/setup-create-vpc.html)（SSM、SSM Messages、利用構成に応じてEC2 Messages） |

`ecs` は 1 件以上、`bastion` は踏み台を作成するときに 1 件以上指定する。踏み台を使わない場合は `bastion = []` でもよい。各値はネットワークアドレス形式の `/8` 〜 `/32` に限り、必要な最小範囲を選ぶ。リージョン内の S3 と Track 用 DynamoDB は [AWS 管理プレフィックスリスト](https://docs.aws.amazon.com/vpc/latest/userguide/working-with-aws-managed-prefix-lists.html)を Terraform から参照するため、CIDR の入力は不要。実行者には `ec2:DescribePrefixLists` と、踏み台作成時に [Amazon Linux 2023 の公開 AMI パラメータ](https://docs.aws.amazon.com/linux/al2023/ug/ec2.html)を取得する `ssm:GetParameter` が必要。

セキュリティグループはIPアドレスで制限する。接続先のDNS応答が変わる場合は、サービス側の変更に合わせて許可範囲を更新する。送信先が確定できない場合は、安定した接続先を用意するまで反映を保留する。反映前に送信ルールの差分とルール数の上限を確認し、反映後はECSの新規タスク起動、内部API・DB・外部サービス接続、踏み台を作成した場合は SSM 接続を確認する。

## 反映前のチェック

[開発環境の移行](../../ha-docs/content/04_plans/1439/migration.md) では CLI と Provider の制約は据え置き。下記の隔離検証で両基盤を再初期化する。通常は `-upgrade` を付けない。Provider 変更時のみ、各 `environments/dev/versions.tf` と `modules/variables.tf` の制約を揃え、隔離した検証用コピーで [init -upgrade](https://developer.hashicorp.com/terraform/cli/commands/init#plugin-installation) による再解決を確認する。手元の `.terraform.lock.hcl` は Git 管理外。作業環境の選択版・署名・チェックサムを照合し、実 backend の初期化は承認された操作手順で行う。

毎回、ZIPを作る前に、反映するコミットをローカルのリポジトリルートで検査する。LinuxのBash（WindowsではWSL2）で、Terraform `1.17.3`、[TFLint](https://github.com/terraform-linters/tflint/releases/tag/v0.66.0)（動作確認版 `0.66.0`）、Python 3.11以上を用意する。AWSへのログインは不要。両基盤とも検査には `.tf` を一時コピーし、手元の `tfvars`・state・ロックファイルは使わない。

### TerraformとTFLint

```bash
tflint --version
bash ha-tools/scripts/verification/terraform.sh --verbose --all
```

[検証スクリプト](../../ha-tools/scripts/verification/terraform.sh)は基盤ごとに `fmt -check -recursive`、`init -backend=false`、`validate`、`tflint` の順に実行する。初期化にはAWS Provider `6.75.0` の取得が必要。

TFLintは[共通設定](.tflint.hcl)の内蔵推奨ルールで `environments/dev` と `modules` をそれぞれ検査する。`01_applications`、`01_applications-modules`、`02_analytics`、`02_analytics-modules` の4件すべてで `PASS` を確認する。

### TrivyによるIaC検査

Trivyがない場合は、Linux x86_64で次のコマンドを実行する。固定版のハッシュを検証し、現在のシェルで使えるようにする。

```bash
scanner=$(bash ha-tools/scripts/verification/install-trivy.sh) && export PATH="$scanner:$PATH"
```

同じシェルで検査を実行する。

```bash
trivy --version
python3 ha-tools/scripts/verification/security.py iac
```

[検査スクリプト](../../ha-tools/scripts/verification/security.py)は `trivy config` で両基盤と計算APIのCloudFormationを検査する。`target/security/` の `01_applications`、`02_analytics`、`cloudformation` ごとにJSONで指摘箇所を、XMLで判定を確認する。依存ライブラリ・Dockerイメージの検査は[共通の脆弱性検査手順](../../ha-docs/verification.md#脆弱性検査)を参照する。

**両方の検証が成功してから手順1へ進む。** TFLintの指摘、検査エラーや未実行があれば反映を止め、原因を解消して再検査する。IaC検査の終了コードは `1` がCritical・High・重要度不明の検出、`2` が検査異常で、いずれも反映を止める。`0` でもMediumは影響と対応要否を確認し、Lowも記録する。 [公開構成の検査](../../ha-docs/content/04_plans/1293/security.md#機械検査とリリース条件)も別途行い、未解決の配布停止条件があれば次へ進まない。

### 管理画面を有効にした検査

既定で無効の資源を検査するため、リポジトリルートから以下も実行する。検証専用の入力だけを使う。レポートの重要度を確認し、High 以上・重要度不明・検査異常があれば配布を止める。ここでの終了コード 10 は指摘ありを示す。

```bash
(
  set -eu
  work=$(mktemp -d)
  cp ha-infra/terraform/01_applications/modules/*.tf "$work/"
  cat > "$work/terraform.tfvars" <<'EOF'
enable_public_certificates = true
enable_root_front = true
publish_root_front_dns = true
environment_domain = "dev.example.com"
public_zone_id = "ZEXAMPLE"
https_egress_cidrs = { ecs = ["192.0.2.0/28"], java = [], bastion = [] }
EOF
  mkdir -p target/security
  trivy config --tf-vars="$work/terraform.tfvars" --ignorefile= --exit-code=10 \
    --include-non-failures --format=json --output target/security/root-front-enabled.json "$work"
)
```

## 1. ZIPをアップロードして展開する

1. [事前準備](QUICKSTART.md#1-事前準備)に沿って、設定済みの `terraform.tfvars` を含む `ha-infra/terraform` フォルダを `terraform.zip` に圧縮する。`backend.hcl` と、存在する場合は `.terraform.lock.hcl` も含める。ロックファイルの AWS Provider の版が `versions.tf` と一致することを確認する。
2. [CloudShell の準備](QUICKSTART.md#2-cloudshell-の準備)に沿って、`terraform.zip` をアップロードし、`$HOME/terraform` に展開する。初回・更新時ともに、各基盤の `environments/dev/terraform.tfvars` は ZIP の設定をそのまま使う。
3. アプリ基盤の [HTTPS 送信先](#https送信先の設定)は初回に CloudShell で `https-egress.auto.tfvars.json` に保存する。更新時は[展開後の手順](QUICKSTART.md#展開後の手順)で退避先から復元する。

## 2. CloudShellを準備する

新しいセッションでは、この節を再実行する。大きなファイルは `/tmp/work` に置く。stateはS3に残る。

```bash
export AWS_REGION=ap-northeast-1
export AWS_DEFAULT_REGION="$AWS_REGION"
export TF_WORKSPACE=default
export TF_PLUGIN_CACHE_DIR=/tmp/work/plugin-cache
APP_TF_DIR="$HOME/terraform/01_applications/environments/dev"
ANALYTICS_TF_DIR="$HOME/terraform/02_analytics/environments/dev"
mkdir -p "$TF_PLUGIN_CACHE_DIR"

sudo dnf install -y dnf-plugins-core shadow-utils
sudo dnf config-manager --add-repo https://rpm.releases.hashicorp.com/AmazonLinux/hashicorp.repo
sudo dnf install -y terraform-1.17.3
terraform version
aws sts get-caller-identity
docker info
```

Terraformは[HashiCorp公式のAmazon Linux向けリポジトリ](https://developer.hashicorp.com/terraform/install)から両基盤の `versions.tf` が指定する `1.17.3` をインストールする。
アプリと分析で `TF_DATA_DIR` を分ける。以下の各手順の `export` を省略しない。
長時間のapply中もCloudShellを操作し、無操作によるセッション終了を防ぐ。

## 3. アプリ基盤を反映する

作り直すたびに、`terraform.tfvars` の 4 つの `*_desired_count` をすべて `0` にし、Batch の `image_tag` は仮の `"dev"` に戻す。`bootstrap_ecs_services` と `enable_bastion` はファイルでは `false` のままにする。手順 3 のコマンドで新規作成時だけ既存サービスの参照を省き、DB 初期設定用の踏み台を作成する。仮タグでタスクを起動しない。

**公開範囲を確認する。** 反映前に[共有 ALB の切り替え](#共有-alb-の切り替え)と旧設定の移行を確認する。ALB は既定で無効。タスクの公開 IP は外部アクセスに使用できない。

認証情報や健康情報を公開 HTTP に送らない。外部公開を伴う検証では、アクセス制限・HTTPS 終端・管理画面と管理 API の同一サイト構成を別途確認する。

```bash
export TF_DATA_DIR=/tmp/work/application
cd "$APP_TF_DIR"
terraform init -backend-config=backend.hcl
terraform validate
terraform plan  -var='bootstrap_ecs_services=true' -var='enable_bastion=true'
terraform apply -var='bootstrap_ecs_services=true' -var='enable_bastion=true'
```

各コマンドが成功したことを確認してから次へ進む。意図しない置換・削除があれば中止する。共用 S3 はアプリ設定に合わせた固定名 `healthinfo-app-dev` で、[削除後は同名を再取得できない場合がある](https://docs.aws.amazon.com/AmazonS3/latest/userguide/bucketnamingrules.html)。作成に失敗した場合は、所有元を確認するまで書き込みを再開しない。

**既存環境の更新**では上の初回用コマンドを使わず、CD を止めて手順 6-2 の通常の `plan` と `apply` を使う。Terraform はサービスが参照するタスク定義からイメージを引き継ぐ。実行者に `ecs:DescribeServices` と `ecs:DescribeTaskDefinition` が必要。取得失敗時は既存サービス名と権限を確認する。

## 4. 共有情報を渡して、データ分析基盤を反映する

分析を使わない日は手順 5 へ進む。分析を使う場合は、アプリ基盤を作り直すたびに以下を実行する。以前の `application.auto.tfvars.json` を流用せず、`source_kms_key_arn` が今回の共用 S3 の鍵と一致することを確認する。

```bash
export TF_DATA_DIR=/tmp/work/application
terraform -chdir="$APP_TF_DIR" output -json analytics_inputs > /tmp/work/application-inputs.json &&
  mv /tmp/work/application-inputs.json "$ANALYTICS_TF_DIR/application.auto.tfvars.json"
```

書き出し成功後、分析側を反映する。生成したJSONの値は `terraform.tfvars` の同じ項目より優先される。

```bash
export TF_DATA_DIR=/tmp/work/analytics
cd "$ANALYTICS_TF_DIR"
terraform init -backend-config=backend.hcl
terraform validate
terraform plan
terraform apply
```

月次CSVの出力は、分析基盤の反映が完了してから開始する。

## 5. CodePipelineでビルド・反映する

反映対象のコミットを、各パイプラインのソースに設定したブランチへpushする。コンテナのDockerfileはテストをスキップするため、テスト済みのソースを使用する。

### 5-1. コンテナイメージをECRへ登録する

各 CodeBuild の `ECR_REPOSITORY_URI` を手順 3 の出力に合わせる。タグは `dev-<CODEBUILD_BUILD_ID の末尾の UUID>` で、同一コミットの再ビルドでも別のタグになる。[タグの上書き禁止](https://docs.aws.amazon.com/AmazonECR/latest/userguide/image-tag-mutability.html)を維持し、検査に合格したイメージの URI を `image-uri.txt` に出力する。

常駐 4 サービスの Commands には Bash、Python 3.11 以上、AWS CLI v2 を用意する。各成果物のルートに `image-uri.txt`、`ha-infra/cd/` に対象の `deploy-ha-*-dev.sh` と `deploy_ecs.py` が必要。対象サービスごとに実行を直列化し、Terraform の plan から apply まで CD を停止する。

実行ロールには対象サービスの `ecs:DescribeServices`・`ecs:UpdateService`、タスク定義の `ecs:DescribeTaskDefinition`・`ecs:ListTagsForResource`・`ecs:RegisterTaskDefinition`・`ecs:TagResource`、対象のタスクロールとタスク実行ロールだけに対する `iam:PassRole` が必要。`iam:PassedToService` を `ecs-tasks.amazonaws.com` に限定し、タグ付けは登録時だけ許可する。[ECS 配布に必要な権限](https://docs.aws.amazon.com/codepipeline/latest/userguide/action-reference-ECS.html)を参照する。 ALB に接続するサービスには [タスクとターゲットの参照権限](../cd/README.md#iam-の差分)を追加する。

| 対象アプリ | `ECR_REPOSITORY_URI` に対応するTerraform出力 | ECSサービス名の出力 |
| --- | --- | --- |
| `ha-api` | `api_ecr_repository_url` | `api_service_name` |
| `ha-dashboard` | `dashboard_ecr_repository_url` | `dashboard_service_name` |
| `ha-batch` | `batch_ecr_repository_url` | — |
| `ha-root-api` | `root_api_ecr_repository_url` | `root_api_service_name` |
| `ha-track` | `track_ecr_repository_url` | `track_service_name` |

ECSのデプロイスクリプトをCodePipelineのCommandsアクションで実行する場合は、`AWS_DEFAULT_REGION=ap-northeast-1`、`ECS_CLUSTER_NAME` に `cluster_name` の出力、`ECS_SERVICE_NAME` に対象サービス名の出力を設定する。Terraform出力はアプリ基盤から確認する。以下は `ha-api` の例。

```bash
export TF_DATA_DIR=/tmp/work/application
terraform -chdir="$APP_TF_DIR" output api_ecr_repository_url
terraform -chdir="$APP_TF_DIR" output cluster_name
terraform -chdir="$APP_TF_DIR" output api_service_name
```

1. 東京リージョンのCodePipelineコンソールで、今回動かすアプリとその依存先に対応するパイプラインを開く。対象コミットの実行が進行中なら完了を待つ。対象コミットのイメージが今回のECRに未登録なら、ソースの最新コミットが反映対象であることを確認し、「変更のリリース（Release change）」を選ぶ。ECRを再作成した場合は、対象コミットに過去の成功履歴があっても再実行する。
2. ECR のタグと成果物の URI を照合する。常駐サービスは Commands が配布中のタスク定義から対象コンテナのイメージだけを差し替え、新リビジョンでの安定化を確認する。希望数 0 は準備完了のみ。初回は手順 6 で起動後に再確認する。稼働時は関連付けのあるグループで対象タスク全件の正常性を確認し、ALB のないサービスは別途内部疎通を確認する。
3. Batch は配布後に `image-uri.txt` のコロン以降をアプリ基盤の `image_tag` に設定し、Terraform でタスク定義を更新する。この変数は Batch 専用。反映前に実行すると旧版を起動するか、初回はイメージが見つからない。
4. 切り戻す場合は後続の配布を止める。今回の ECR に対象イメージがあり、旧タスク定義が `ACTIVE` なら、その ARN を指定してサービスを更新する。Batch は旧タグに戻す。必要なリビジョンやイメージがなければ検証済みの旧コミットを再配布する。切り戻し後に安定化と疎通を確認する。

### 5-2. `ha-root-front` の静的サイトを公開する

[管理画面の HTTPS 配信](#管理画面の-https-配信)で検査と移行条件を確認する。配布用 IAM、旧 Website の閉鎖、管理 API の許可オリジン、キャッシュ更新の確認が必要。

## 6. アプリを起動・更新する

起動するサービスと依存先について、手順 5-1 で今回の ECR への登録とタスク定義の更新を確認する。新しい DB ではテーブルを作る Dashboard と接続先の API も用意する。DB とアプリ用ユーザを作成済みなら手順 6-2 へ進む。

まず、CloudShellのターミナル1でアプリ基盤の作業環境を設定する。

```bash
export AWS_REGION=ap-northeast-1
export AWS_DEFAULT_REGION="$AWS_REGION"
export TF_WORKSPACE=default
export TF_DATA_DIR=/tmp/work/application
export TF_PLUGIN_CACHE_DIR=/tmp/work/plugin-cache
APP_TF_DIR="$HOME/terraform/01_applications/environments/dev"
mkdir -p "$TF_PLUGIN_CACHE_DIR"
cd "$APP_TF_DIR"
terraform init -backend-config=backend.hcl
```

### 6-1. DBへ接続し、DBとアプリ用ユーザを作成する（RDS の再作成ごと）

RDSは非公開のため、**CloudShell → SSM → 踏み台EC2 → RDS** の順で接続する。
同じCloudShell環境でターミナルを2つ開く。

RDS に接続するクライアントには [開発・試験用イメージ](../../Dockerfile.mysql) の mysql を使う。RDS のエンジン指定は変更しない。次は x86_64 の CloudShell 用にローカルのリポジトリルートから検査済みイメージを用意する例。Docker の空き容量を確認し、検査に失敗した場合は転送しない。

```bash
(
  set -euo pipefail
  image=mysql:9.7.4.1-work3g.1
  docker build --pull --platform linux/amd64 -f Dockerfile.mysql -t "$image" .
  python3 ha-tools/scripts/verification/security.py image "$image"
  docker image save "$image" | gzip > target/mysql-it.tar.gz
  sha256sum target/mysql-it.tar.gz
)
```

承認済みの作業時に `target/mysql-it.tar.gz` を CloudShell のホームへ転送する。CloudShell で `sha256sum "$HOME/mysql-it.tar.gz"` を実行し、ローカルの値と一致したら `docker image load -i "$HOME/mysql-it.tar.gz"` で取り込む。異なる CPU の場合はその環境用のイメージを別途ビルド・検査する。

#### ターミナル1：接続用トンネルを開く

踏み台がSystems Managerの管理対象としてオンラインで、SSM Agentが `3.1.1374.0` 以上であることが前提。

```bash
if ! command -v session-manager-plugin >/dev/null; then
  case "$(uname -m)" in
    x86_64) PLUGIN_ARCH=linux_64bit ;;
    aarch64) PLUGIN_ARCH=linux_arm64 ;;
  esac
  sudo dnf install -y "https://s3.amazonaws.com/session-manager-downloads/plugin/latest/$PLUGIN_ARCH/session-manager-plugin.rpm"
fi
DB_HOST=$(terraform output -raw db_endpoint_address)
DB_PORT=$(terraform output -raw db_port)
BASTION_ID=$(terraform output -raw bastion_instance_id)

aws ssm start-session --target "$BASTION_ID" \
  --document-name AWS-StartPortForwardingSessionToRemoteHost \
  --parameters "{\"host\":[\"$DB_HOST\"],\"portNumber\":[\"$DB_PORT\"],\"localPortNumber\":[\"13306\"]}"
```

このターミナルは接続したままにする。

#### ターミナル2：MySQLに接続して初期設定する

以下は既定のマスターユーザ名 `healthapp_master` の例。変更している場合はtfvarsの値に合わせる。
パスワードには事前にParameter Storeへ登録したRDSマスターパスワードを入力する。

マスターとアプリ用ユーザーの**それぞれの接続直後**に[セッションの TLS 確認](REFERENCE.md#実機での判定)を行う。確認できるまで初期設定を進めない。起動時 Flyway と Java 4 タスクも個別に確認する。

```bash
docker run --rm -it --pull never --network host mysql:9.7.4.1-work3g.1 \
  mysql --ssl-mode=REQUIRED -h 127.0.0.1 -P 13306 -u healthapp_master -p
```

MySQL内で以下を実行する。DB名・ユーザ名を変更している場合はtfvarsに合わせ、`<APP_DB_PASSWORD>` はParameter Storeのアプリ用パスワードへ置き換える。

```sql
CREATE DATABASE IF NOT EXISTS work3g;
CREATE USER 'app_user'@'%' IDENTIFIED WITH caching_sha2_password BY '<APP_DB_PASSWORD>';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, DROP, INDEX, REFERENCES ON work3g.* TO 'app_user'@'%';
```

マスター接続を `exit` で終了し、アプリ用ユーザでも接続できることを確認する。

```bash
docker run --rm -it --pull never --network host mysql:9.7.4.1-work3g.1 \
  mysql --ssl-mode=REQUIRED -h 127.0.0.1 -P 13306 -u app_user -p work3g
```

確認後はMySQLで `exit`、ターミナル1で `Ctrl+C` を入力してトンネルを閉じる。
以降はターミナル1で作業する。

### 6-2. ECSサービスを起動する

DB 接続終了後、アプリ基盤の `terraform.tfvars` で検証に必要なサービスだけ希望数を増やす。以下は Dashboard と API を使う場合。Batch を実行する場合は手順 5-1 のタグも設定する。 初回の例を既存環境に転記しない。管理サイトの確認には配布済みの `root_api_desired_count = 1`、Track 連携には `track_desired_count = 1` も必要。

```hcl
bootstrap_ecs_services  = false
enable_bastion          = false
dashboard_desired_count = 1
api_desired_count       = 1
root_api_desired_count  = 0
track_desired_count     = 0
```

CD と同時に実行しない。手順 3 の `-var` を付けずに反映し、踏み台 EC2・専用の IAM とセキュリティグループが削除されることを確認する。踏み台のルート EBS は終了時に削除する。後日 DB に接続するときは一時的に `-var='enable_bastion=true'` を `plan` と `apply` に付け、接続終了後に再び通常の設定を反映する。

```bash
cd "$APP_TF_DIR"
terraform validate
terraform plan
terraform apply
```

各コマンドの成功を確認してから次へ進む。`plan` の内容を確認し、`apply` の確認に `yes` と入力する。
`ha-dashboard` の起動時にFlywayがテーブルを作成・更新する。バッチは常駐させず、必要時に単発タスクとして実行する。

ECS の実行タスク数、サービスイベント、CloudWatch Logs、ヘルスチェックを確認する。公開 Alias がある場合は `terraform output public_endpoints` で HTTPS URL を確認する。メールのリンクは公開 Dashboard の HTTPS URL と照合する。管理画面を配布した場合は画面表示・ログイン・管理 API への接続を確認する。

### 6-3. 同じイメージタグで手動再デプロイする場合

新しいイメージを使う場合は手順 5 で配布する。現在のタスク定義を変えずに再起動する場合だけ、対象サービスを指定する。以下は API の例。

```bash
export TF_DATA_DIR=/tmp/work/application
cd "$APP_TF_DIR"
CLUSTER=$(terraform output -raw cluster_name)
SERVICE=$(terraform output -raw api_service_name)
aws ecs update-service --cluster "$CLUSTER" --service "$SERVICE" \
  --force-new-deployment --query 'service.serviceName' --output text
```

## 削除する場合

**通常の ALB 停止ではこの節を実行しない。** [停止と再開](#停止と再開)を使う。ACM・検証 CNAME・CloudFront・管理画面の専用 S3 と鍵を含め、保持対象が一つでもあれば全体廃棄を中止する。

### 終了前の確認

1. 手順 2 の変数を設定し、AWS アカウント、リージョン、各 `backend.hcl` の dev 用 state を確認する。CD、Batch、S3 への書き込みを止め、実行中のタスク・分析・クエリの終了を待つ。削除中と環境不在時に自動配布が走らないようにする。
2. RDS、DynamoDB、ECR、ログ、キュー、共用 S3 を破棄してよいことを確認する。必要なデータがあればここで中止する。
3. 以下で共用 S3 の設定と中身の有無を確認する。設定を変更する場合は、手順 6-2 の通常の `plan` と `apply` で先に反映する。`force_destroy = false` で中身がある場合や確認に失敗した場合は、部分的な削除を避けるため中止する。

```bash
export TF_DATA_DIR=/tmp/work/application
terraform -chdir="$APP_TF_DIR" init -backend-config=backend.hcl
terraform -chdir="$APP_TF_DIR" state show module.application.aws_s3_bucket.app_data | grep force_destroy
BUCKET=$(terraform -chdir="$APP_TF_DIR" output -raw app_data_bucket_name)
OWNER=$(aws sts get-caller-identity --query Account --output text)
aws s3api list-objects-v2 --bucket "$BUCKET" --expected-bucket-owner "$OWNER" \
  --max-keys 1 --no-paginate --query KeyCount --output text
```

`KeyCount` が 1 なら少なくとも 1 件ある。バージョニングを外部で有効にしていた場合は旧バージョンと削除マーカーも確認する。

### 分析基盤を作成した場合のみ先に削除する

手順 4 で生成した今回の変数ファイルを使用する。各コマンドの成功を確認してから次に進み、`plan -destroy` と `destroy` の確認画面で対象を照合する。削除に失敗した場合はアプリ基盤の削除に進まない。

```bash
export TF_DATA_DIR=/tmp/work/analytics
terraform -chdir="$ANALYTICS_TF_DIR" init -backend-config=backend.hcl
terraform -chdir="$ANALYTICS_TF_DIR" plan -destroy
terraform -chdir="$ANALYTICS_TF_DIR" destroy
terraform -chdir="$ANALYTICS_TF_DIR" state list
```

### アプリ基盤を削除する

```bash
export TF_DATA_DIR=/tmp/work/application
terraform -chdir="$APP_TF_DIR" plan -destroy
terraform -chdir="$APP_TF_DIR" destroy
terraform -chdir="$APP_TF_DIR" state list
```

最後に両方の作成済み基盤で管理リソースが state に残っていないことを確認する。AWS 側でも RDS、Fargate タスク、踏み台と EBS、パブリック IPv4、Cloud Map、ECR、共用 S3 を確認する。KMS キーは削除予約を確認する。CD が別途登録したタスク定義の履歴や[管理対象外のリソース](#dev-の費用と削除範囲)は残る場合がある。

削除が途中で止まった場合は同じ state を維持し、原因と残ったリソースを確認する。次の開発日は手順 3 から作り直し、必要なイメージの配布と DB 初期設定をやり直す。

参考：[CloudShellのZIP転送](https://docs.aws.amazon.com/cloudshell/latest/userguide/multiple-files-upload-download.html)、[CodePipelineの手動実行](https://docs.aws.amazon.com/ja_jp/codepipeline/latest/userguide/pipelines-rerun-manually.html)、[ECRのイメージ詳細](https://docs.aws.amazon.com/AmazonECR/latest/userguide/image-info.html)、[SSMのリモートホスト接続](https://docs.aws.amazon.com/systems-manager/latest/userguide/session-manager-working-with-sessions-start.html#sessions-remote-port-forwarding)。
