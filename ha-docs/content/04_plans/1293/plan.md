# #1293 HTTPS 移行計画

[方針と受入条件](spec.md) · [後続 Issue](tasks.md) · [検証結果](verification.md) · [セキュリティレビュー](security.md) · [実機確認票](aws-checks.md) · [調査依頼 #1380](https://github.com/kohei-okazaki/work-3g/issues/1380)

2026-12-22 に `feature/version1.0.0` の `44665f0fbad7e629913c19fcfcc13aadf4986db0` から調査を開始した。No.10 は 2026-12-24 に `bf924eb7a` の実装と再照合した。[構築・移行・復旧](../../../../ha-infra/terraform/README.md#https-移行の実行順)と[料金試算](cost.md)を参照。[#1270 の分割](../1270/plan.md)後の `ha-root-front`、`ha-root-api`、`ha-tools/docker`、`ha-infra/cd` を対象とする。Track のディレクトリは `ha_track`、サービス名は `ha-track`。

**結論**　dev の外部入口は共有 ALB と管理画面用 CloudFront に集約する。公開 IP はタスクから外へ出るために残す。ALB の有無にかかわらずタスクへの直接受信を廃止する。No.1 では設定を変更していない。以下の「移行前」は No.1 調査時の Git 管理下の定義であり、実際の公開状況、実効変数、外部リソースの有無・所有者は未確認。

## 通信経路の新旧対照

### local

[Compose](../../../../ha-tools/docker/docker-compose.yml)と[起動手順](../../../../ha-tools/docker/README.md)が全行のポートの根拠。ホストからは localhost、コンテナ間はサービス名を使う。ホストへのポート割り当ては管理画面だけが `127.0.0.1` を明記する。他の公開ポートをループバック限定とは見なさず、信頼できる開発環境でのみ使う。

| 呼び出し元 → 先 | 現行 | 移行後・公開要否 | 認証と根拠 | No. |
| --- | --- | --- | --- | --- |
| 一般ブラウザ → Dashboard | HTTP 8080 `/login` | 維持、開発用 | [フォーム・セッション・CSRF](../../../../ha-dashboard/src/main/java/jp/co/ha/dashboard/config/DashboardConfig.java) | 5 |
| 管理ブラウザ → 管理画面 | HTTP 8083 | 維持、ホスト限定 | [Nuxt](../../../../ha-root-front/nuxt.config.js) の画面取得は認証不要 | 6 |
| 同ブラウザ → 管理 API | HTTP 8082 `/api/root/` | 維持、開発用 | [接続先](../../../../ha-root-front/env.local.js)、[Cookie と CSRF](../../../../ha-root-front/plugins/01.compat.client.js)。画面と API はともに localhost | 6 |
| テスト端末、Dashboard、Batch → API | HTTP 8081 `/api/`、内部は `ha-api` | 維持、開発・内部用 | [Api-Key](../../03_design/02_api/openapi.yaml)、内部登録は一時キー | 5、7 |
| Batch → API・管理 API | HTTP `ha-api:8081`、`ha-root-api:8082` | 維持、内部監視用 | [liveness](../../../../ha-batch/src/main/java/jp/co/ha/batch/healthcheck/ActuatorHealthCheckClient.java) は認証不要 | 7 |
| Batch → Track | HTTP `ha-track:8086/api/healthinfo/` | 維持、内部用。8086 はホストにも割当 | [署名と登録権限](../../../../ha_track/api/authentication.py) | 7 |
| 開発者 → Batch | [ジョブを起動](../../../../ha-batch/README.md)、受信ポートなし | 維持、公開不要 | Docker 実行権限 | 7 |
| Java 4 アプリ → MySQL | `mysql:3306`、JDBC `useSSL=false` | 維持、開発用。3306 はホストにも割当 | DB ユーザー、[Compose の設定](../../../../ha-tools/docker/docker-compose.yml) | 7 |
| Track → DynamoDB | HTTPS 443、[AWS 上の local テーブル](../../../../ha_track/README.md) | 維持、受信公開不要 | ホストからマウントする AWS 認証情報 | 7 |
| Dashboard・API・管理 API → 計算 API | [HTTPS 443](../../../../ha-business/src/main/resources/local/healthInfo.properties) | 維持、別系統 | [テンプレート](../../../../ha-calc-api/template.yaml)に独自のリクエスト認証なし | 7 |

### dev

共通の根拠は [ECS](../../../../ha-infra/terraform/01_applications/modules/ecs.tf)、[受信・送信規則](../../../../ha-infra/terraform/01_applications/modules/security_groups.tf)、[環境変数](../../../../ha-infra/terraform/01_applications/modules/locals.tf)。`N` は [Cloud Map](../../../../ha-infra/terraform/01_applications/modules/cloud_map.tf) のプライベート名前空間 `<正規化した project_name-app_env>.local`。表の公開ホスト名には例として `.dev.example.com` を補う。実ドメインは未定。

| 呼び出し元 → 先 | 移行前 | 最終定義・公開要否 | 認証と個別の根拠 | No. |
| --- | --- | --- | --- | --- |
| 一般ブラウザ → Dashboard | タスク HTTP 80 を全 IPv4 に許可 | A Alias `dashboard` → ALB で TLS 終端 → HTTP 80 | [セッション・CSRF](../../../../ha-dashboard/src/main/java/jp/co/ha/dashboard/config/DashboardConfig.java)、[Secure Cookie](../../../../ha-dashboard/src/main/resources/application-dev.yml) | 3、5 |
| 管理ブラウザ → 管理画面 | [配布手順](../../../../ha-infra/terraform/README.md)は外部管理 S3。親 Issue は Website HTTP 80 を想定、実 URL・TLS 不明 | A・AAAA Alias `root` → CloudFront で TLS 終端 → 非公開 S3 REST HTTPS 443 | 静的取得は公開、S3 読取は OAC。[生成工程](../../../../ha-infra/cd/buildspec-ha-root-front-cd-dev.yml) | 4、8 |
| 管理ブラウザ → 管理 API | [画面は HTTPS 必須](../../../../ha-root-front/env.dev.js)。タスクは CIDR 指定時 HTTP 80、TLS 終端不明 | A Alias `root-api` → ALB で TLS 終端 → HTTP 8082 `/api/root/`、許可元のみ | [CORS・認可・CSRF](../../../../ha-root-api/src/main/java/jp/co/ha/root/config/WebSecurityConfig.java)、[ROOTSESSION](../../../../ha-root-api/src/main/resources/application.yml) | 3、6、8 |
| 外部クライアント → API | CIDR 指定時タスク HTTP 80 | 明示時だけ A Alias `api` → ALB で TLS 終端 → HTTP 8081 `/api/` | [Api-Key と利用者の照合](../../../../ha-business/src/main/java/jp/co/ha/business/healthinfo/service/impl/HealthApiAccessServiceImpl.java) | 3、5 |
| Dashboard → API | `POST http://ha-api.N:80/api/{seq_user_id}/healthinfo` | `dashboard_ingress` → `api_task` | [画面からの登録](../../../../ha-business/src/main/java/jp/co/ha/business/healthinfo/service/impl/HealthSubmissionServiceImpl.java)は登録専用の一時キー | 5、7 |
| Batch → API | `POST http://ha-api.N:80/api/{seq_user_id}/healthinfo` | `batch_client` → `api_task` | [ファイル取込](../../../../ha-batch/src/main/java/jp/co/ha/batch/healthInfoFileRegist/HealthInfoFileRegistWriter.java)も明細ごとに一時キーを発行 | 7 |
| Batch → API | `GET http://ha-api.N:80/actuator/health/liveness` | `batch_client` → `api_task` | [一般 API の監視](../../../../ha-batch/src/main/java/jp/co/ha/batch/healthcheck/AppApiHealthCheckTasklet.java)。認証不要 | 3、7 |
| Batch → 管理 API | `GET http://ha-root.N:80/actuator/health/liveness` | `batch_client` → `root_api_task` | [管理 API の監視](../../../../ha-batch/src/main/java/jp/co/ha/batch/healthcheck/RootApiHealthCheckTasklet.java)。認証不要 | 3、7 |
| Batch → Track | `POST http://ha-track.N:80/api/healthinfo/` | `batch_client` → `track_task` のみ。直接公開を廃止 | [Writer](../../../../ha-batch/src/main/java/jp/co/ha/batch/healthInfoMigrate/HealthInfoMigrateWriter.java)、[HMAC 署名](../../../../ha-business/src/main/java/jp/co/ha/business/api/track/HealthInfoMigrateApi.java)、[許可ホスト](../../../../ha_track/ha_track/settings.py) | 3、7 |
| 運用者 → ECS → Batch | [batch_run_command](../../../../ha-infra/terraform/01_applications/modules/outputs.tf) で単発起動 | 維持、受信ポート・ALB 不要 | AWS API HTTPS 443、IAM。タスクは送信用 IPv4 を使用 | 3、7、8 |
| Dashboard・API・管理 API・Batch → RDS | MySQL 3306、JDBC `sslMode=REQUIRED`。Flyway 有効は Dashboard | `shared_db_client` → `db` | 非公開、保存時暗号化。[クライアント別の設定と実機確認](../../../../ha-infra/terraform/REFERENCE.md#rds-の接続元と-tls-確認) | 7 |
| 運用者 → 踏み台 → RDS | MySQL 3306、CLI `--ssl-mode=REQUIRED` | 有効時だけ `bastion` → `db` | [SSM 転送](../../../../ha-infra/terraform/README.md#6-1-dbへ接続しdbとアプリ用ユーザを作成するrds-の再作成ごと)は手元の 13306 を使用 | 7 |
| Track → DynamoDB、Java → AWS サービス | HTTPS 443 | IAM と送信先制限を維持 | [boto3](../../../../ha_track/api/util/dynamo_util.py)、[タスクロール](../../../../ha-infra/terraform/01_applications/modules/iam.tf)。Track は RDS を使わない | 7 |
| Dashboard・API・管理 API → 計算 API | [HTTPS 443](../../../../ha-business/src/main/resources/dev/healthInfo.properties) | 維持、今回の ALB 対象外 | [API Gateway・Lambda](../../../../ha-calc-api/template.yaml)に独自のリクエスト認証なし | 7 |

外部 4 経路は Route 53 の公開 Alias から HTTPS 443 を使用する。ALB への接続元は許可 IPv4 に限定し、タスクの受信元は ALB 専用 SG に限定する。内部の 80 への受信規則は下記の呼び出し元だけに適用する。local は公開 DNS・ALB・CloudFront を使わず、ブラウザーは localhost、コンテナは Compose のサービス名を使う。

[Dockerfile](../../../../Dockerfile.ha-track) の Track は 8086。ECS では Gunicorn の bind も 80 に上書きする。`GET /healthz` は[ミドルウェア](../../../../ha_track/ha_track/middleware.py)で署名不要。公開する理由にはならない。 local も AWS に接続するため、外部呼び出しを伴う検証はスタブ等で隔離する。

### No.7 内部経路の照合結果

上表の SG は受信規則の送信元と宛先。Java 4 アプリが共有する `internal_app_client` は内部 HTTP の送信を許可する。受信側は Dashboard と Batch の専用 SG で送信元を区別する。SG はパスを制限しない。[単発起動](../../../../ha-infra/terraform/01_applications/modules/outputs.tf)で Batch に `shared_db_client`、`internal_app_client`、`batch_client` の 3 個が必要。Track に付くのは `track_task` だけで、共有 ALB と公開 DNS の対象外。

[dev の設定](../../../../ha-business/src/main/resources/dev/healthInfo.properties)から [HealthInfoProperties](../../../../ha-business/src/main/java/jp/co/ha/business/io/file/properties/HealthInfoProperties.java) に渡る基底 URL は次のとおり。HTTP の既定ポートは 80。[監視クライアント](../../../../ha-batch/src/main/java/jp/co/ha/batch/healthcheck/ActuatorHealthCheckClient.java)は基底パスを置換し、リダイレクトを追わない。

| ECS 環境変数 | 注入先 | 基底 URL | 利用するプロパティ |
| --- | --- | --- | --- |
| `HEALTHINFO_API_URL` | Dashboard、Batch | `http://ha-api.N/api/` | `healthInfoApiUrl()` |
| `ROOT_API_URL` | Batch | `http://ha-root.N/api/root/` | `rootApiUrl()`。サービス名と異なり内部名に `-api` は付かない |
| `HEALTHINFO_TRACK_API_URL` | Batch | `http://ha-track.N/api/` | `trackApiUrl()`。末尾の `/` は署名対象のパスに必要 |

[ECS のサービス検出](https://docs.aws.amazon.com/AmazonECS/latest/developerguide/service-discovery.html)は各タスクのプライベート IP を登録する。3 サービスとも同じ VPC の A レコード（TTL 30 秒）を使う。定義と[モック](../../../../ha-infra/terraform/01_applications/modules/tests/public_alb.tftest.hcl)では ALB 停止後も VPC 内で完結し、公開名・インターネット経由の接続先はない。外向きの計算 API・AWS サービスは別経路。実際の DNS、ENI と通信は[実機手順](../../../../ha-infra/terraform/REFERENCE.md#cloud-map-の内部疎通)で確認する。

ALB からタスク、タスク間とも HTTP なので、内部での盗聴やなりすましへの対策が残る。Track の署名は本文を秘匿せず、時刻差 60 秒以内の再送も防がない。内部 TLS はサービス名と証明書の対応、発行・更新、通信相手の認証、切替中の監視と復旧を設計し、ALB 後段の再暗号化とタスク間の Service Connect・mTLS を別々に評価する。

### 移行前の設定と最終実装の差

[dev 入力](../../../../ha-infra/terraform/01_applications/environments/dev/variables.tf) → [受け渡し](../../../../ha-infra/terraform/01_applications/environments/dev/main.tf) → [子モジュール](../../../../ha-infra/terraform/01_applications/modules/variables.tf) と [tfvars 例](../../../../ha-infra/terraform/01_applications/environments/dev/terraform.tfvars.example) を比較した。下表の既定値と設定例は **No.1 開始時** の記録。最終値は [入力と出力](../../../../ha-infra/terraform/REFERENCE.md#公開設定の入力と観測点)と下記の共有設定を参照。実値ファイルと State は参照していない。

| 項目 | 既定値 | 設定例 | 移行判断 |
| --- | --- | --- | --- |
| `project_name`、`app_env`、`aws_region` | `healthinfo-app`、`dev`、`ap-northeast-1`（リージョンはルート） | `ha-project`、同環境・同リージョン | 既存名を維持。設定例の上書きで内部 DNS やリソース名を変えない |
| `api_public_allowed_cidr`、`root_api_public_allowed_cidr` | 両方 `0.0.0.0/0` | 両方空 | 例では直接受信なし。当時は省略時に開いた。Dashboard の `dashboard_public_ingress` は別の無条件ルール |
| `track_public_allowed_cidr`、`track_django_allowed_hosts` | 両方空 | 両方空 | 外部受信なし、許可ホストは内部 FQDN に解決 |
| `root_front_url`、`health_info_dashboard_url` | `http://localhost:8083`、空 | `https://admin.example.com`、空 | いずれも新しい公開名との照合が必要 |
| `bootstrap_ecs_services`、4 サービスの `*_desired_count`、`image_tag` | false、各 0、`dev` | 同左 | SG の許可とタスクの稼働は別。仮タグで起動しない |
| `az_count`、`enable_bastion`、`db_engine_version` | 2、false、9.7.4 | 同左 | 公開 2 AZ を利用。踏み台は別管理の SSH 許可条件を維持 |
| `https_egress_cidrs` | 必須 | 3 集合とも空 | 例単体では検証に通らない。承認済みの宛先で ecs、踏み台使用時は bastion も補う |

- No.1 時点の [REFERENCE.md](../../../../ha-infra/terraform/REFERENCE.md) は既存 S3 Website を前提とし、README は配布先と TLS 終端を別管理としていた。Terraform の `root_front_url` は CORS 用の入力で、Website の存在も匿名公開も裏付けない。No.4 では旧配布先の所有者と実効権限をリポジトリから特定できず、独立した新規バケットを選択した。現物の照合は切替前に行う。
- No.1 時点の `api_from_dashboard` は共有 SG からの受信を許可していた。No.3 で専用 SG に分離し、Batch 起動コマンドも更新した。No.7 で[送信規則](../../../../ha-infra/terraform/01_applications/modules/tests/egress.tftest.hcl)と受信元・付与先を再照合した。
- [ネットワーク](../../../../ha-infra/terraform/01_applications/modules/network.tf)の `0.0.0.0/0` は経路表の宛先。ECS の `assign_public_ip = true`、Batch の `assignPublicIp=ENABLED` は維持する。踏み台の公開 IP と条件付き SSH 22 はアプリの入口と分ける。
- タスクの公開 IP を使う `root_api_public_url_command`・`track_public_url_command` は No.3 で[モジュール出力](../../../../ha-infra/terraform/01_applications/modules/outputs.tf)と [dev 出力](../../../../ha-infra/terraform/01_applications/environments/dev/outputs.tf)から廃止した。`dashboard_health_info_api_url`、`api_internal_base_url`、`root_api_internal_base_url`、`track_internal_base_url` は内部 URL として維持している。
- No.7 の再照合時点で dev の内部 URL は環境変数から取得し、Elastic Beanstalk の固定 URL は残っていない。[Batch のテスト](../../../../ha-batch/src/test/java/jp/co/ha/batch/healthcheck/ActuatorHealthCheckClientTest.java)で接続設定と監視パスを確認する。
- No.5 では Dashboard の `HEALTHINFO_DASHBOARD_URL` に公開ドメインから導出した HTTPS URL を渡す。公開名がなければ `health_info_dashboard_url` の明示値を使い、両方なければリンクを送らない。[登録通知](../../../../ha-dashboard/src/main/java/jp/co/ha/dashboard/healthinfo/service/impl/HealthInfoMailServiceImpl.java)はその基底に `healthinforeference/index` を連結し、[再設定通知](../../../../ha-dashboard/src/main/java/jp/co/ha/dashboard/user/service/impl/RecoveryMailDeliveryServiceImpl.java)は HTTPS を検証し `accountrecovery/edit/…` を使用する。[メールテンプレート](../../../../ha-business/src/main/resources/templates/mail-templates/)も参照。Compose の `http://ha-dashboard:8080/` は再設定メールに使えず、コンテナ名も通常のブラウザからは解決できない。local の検証のために [HTTP 拒否](../../../../ha-dashboard/src/test/java/jp/co/ha/dashboard/user/service/impl/RecoveryMailDeliveryServiceTest.java)を緩めない。
- 管理 API の [dev 設定](../../../../ha-root-api/src/main/resources/application-dev.yml)には調査時点で localhost が残っていた。No.6 で削除した。`FRONT_URL` とフロント生成時の `API_BASE_URL` は用途が異なる。[フッター](../../../../ha-root-front/components/AppFooter.vue)の HTTP Website は資料サイトへのリンクであり、管理画面の配布先を示す証拠にはならない。No.10 でも資料サイトの正規 HTTPS URL と所有者を確認できなかった。外部リンク先の移行を別途確認し、管理画面向けの DNS・S3 を流用しない。

## dev の移行前

No.1 開始時のコードと外部管理の想定を区別する。公開 DNS と TLS 終端は旧 Terraform の管理外。ブラウザー用 API 設定が要求する HTTPS への接続先と、タスクの HTTP 受信許可は別の情報であり、当時の実通信経路は未確認。

```mermaid
flowchart TB
  U["一般ブラウザ"] -->|公開 IPv4 HTTP 80| D
  M["管理ブラウザ"] -. 旧 DNS・配信先未確認 .-> S["旧静的配布先"]
  M -. API は HTTPS を要求 .-> X["管理 API<br/>TLS 終端は不明"]
  E["許可 CIDR の端末"] -->|直接 HTTP 80 設定次第| R
  E -->|直接 HTTP 80 設定次第| A
  E -->|直接 HTTP 80 設定次第| H
  subgraph VPC["東京 VPC"]
    D["Dashboard<br/>SG 全 IPv4 許可"] -->|Cloud Map HTTP 80| A["一般 API"]
    B["Batch"] -->|内部 HTTP 80| A
    B -->|内部 HTTP 80| R["管理 API"]
    B -->|内部 HTTP 80| H["Track"]
    D & R & A & B -->|TLS 3306| DB[("非公開 RDS")]
  end
```

## dev の移行先

[No.2 の実装](../../../../ha-infra/terraform/01_applications/modules/public_certificates.tf)から No.3 は `local.alb_certificate_arn`、No.4 は `local.cloudfront_certificate_arn` を参照する。新規発行時は DNS 検証完了を待つ。既存 ARN は形式とリージョンを検査し、対象名と発行状態は利用者が事前確認する。名前は `local.public_fqdns` で共有する。入口を有効にする際は対象 ARN が null なら拒否し、無効化しても証明書の設定は変更しない。

点線は DNS と証明書の参照。実線はリクエストの経路。管理 API の接続元は管理者のブラウザで、送信元制限にはその出口 IP を使う。

```mermaid
flowchart TB
  U["一般ブラウザ"] -. 名前解決 .-> DNS["Route 53<br/>公開ゾーン"]
  M["管理ブラウザ"] -. 名前解決 .-> DNS
  E["外部クライアント"] -. 名前解決 .-> DNS
  DNS -. A Alias .-> L
  DNS -. A・AAAA Alias .-> C
  U -->|dashboard HTTPS 443| L
  M -->|root-api HTTPS 443 許可元のみ| L
  E -->|api HTTPS 443 任意| L
  M -->|root HTTPS 443| C["CloudFront<br/>TLS 終端"]
  C -->|HTTPS 443 OAC| S["管理画面用<br/>非公開 S3"]
  V["ACM us-east-1"] -.-> C
  T["ACM 東京"] -.-> L
  subgraph VPC["東京 VPC"]
    L["共有 ALB 1 台<br/>TLS 終端"] -->|ALB SG から HTTP 80| D["Dashboard / dashboard_ingress"]
    L -->|ALB SG から HTTP 8082| R["管理 API / root_api_task"]
    L -->|ALB SG から公開時 HTTP 8081| A["一般 API / api_task"]
    D -. 内部 DNS .-> N["Cloud Map"]
    B["Batch / batch_client"] -. 内部 DNS .-> N
    D -->|登録 HTTP 80| A
    B -->|登録・監視 HTTP 80| A
    B -->|監視 HTTP 80| R
    B -->|署名付き HTTP 80| H["Track / track_task"]
    D & R & A & B -->|TLS 3306| DB[("非公開 RDS / db")]
  end
  H -->|HTTPS 443| DY["DynamoDB"]
```

### 管理範囲と依存関係

[Terraform 1.17.3、AWS Provider 6.75.0](../../../../ha-infra/terraform/01_applications/environments/dev/versions.tf) を維持する。No.1 調査時の [01_applications](../../../../ha-infra/terraform/01_applications/) には公開 DNS・証明書・ALB・CloudFront・管理画面配布先・パイプライン本体の定義がなかった。No.2 で任意の証明書と検証 CNAME、No.3 で[共有 ALB と切替手順](../../../../ha-infra/terraform/README.md#共有-alb-の切り替え)を追加した。[既存の運用範囲](../../../../ha-infra/terraform/README.md)と[外部設定一覧](../ha-infra-migration/plan.md)を基に次の分担とする。

| 対象 | 管理者と作成順 | 引き渡し・制約 |
| --- | --- | --- |
| ドメイン・公開ゾーン | 利用者が所有・委任・既存レコードと変更権限を確認。No.2 は既存 zone ID を参照 | Cloud Map の private zone と区別。既存 Alias・検証 CNAME と衝突したら所有者と調整するまで停止 |
| ACM・検証 CNAME | No.2 が [既定 Provider](../../../../ha-infra/terraform/01_applications/environments/dev/providers.tf) と共通タグを維持し `aws.us_east_1` を子へ渡す。既存 ARN または DNS 検証で発行 | 東京は dashboard・root-api・api の 3 名、[米国東部](https://docs.aws.amazon.com/AmazonCloudFront/latest/DeveloperGuide/cnames-and-https-requirements.html)は root。検証名・型が同じ CNAME は値の一致を確認し管理主体を一つにする。[更新条件](https://docs.aws.amazon.com/acm/latest/userguide/dns-validation.html)も確認 |
| ALB・ECS・Alias | No.3 が既存公開サブネット 2 AZ 以上に ALB、専用 SG、リスナー、サービス別 [IP 型ターゲットグループ](https://docs.aws.amazon.com/AmazonECS/latest/developerguide/alb.html)を作る | 証明書検証 → リスナー・ルールとターゲットグループの関連付け → ECS 登録 → 正常性確認 → 公開 Alias。Track・Batch は登録しない |
| S3・CloudFront・Alias | No.4 は[専用の非公開バケット新設](../../../../ha-infra/terraform/01_applications/modules/root_front.tf)を採用。既存配布先の所有者・権限・データ保持条件を確認後に切り替える | [業務・分析共用 S3](../../../../ha-infra/terraform/01_applications/modules/s3.tf)・State 保管先とは分離。Block Public Access 全項目、REST オリジン、[OAC 常時署名](https://docs.aws.amazon.com/AmazonCloudFront/latest/DeveloperGuide/private-content-restricting-access-to-s3.html)。読取は対象 Distribution の ARN と配布オブジェクトに限定 |
| CodeBuild・CodePipeline・IAM | 外部管理者がジョブ、トリガー、上書き変数、旧 S3 配布アクションからの切替、サービスロールを確認。No.8 は [CD 資材と外部設定手順](../../../../ha-infra/cd/README.md)を担当 | 既存パイプラインを無断で取り込まない。配布ロールの書込先とキャッシュ無効化先を限定し OAC と分離。Terraform と同時更新しない |

公開基盤の運用は [ALB の停止と再開](../../../../ha-infra/terraform/README.md#停止と再開)を使用する。ACM、検証 CNAME、管理画面の S3・鍵・CloudFront はアプリ基盤と同じ State に属する。環境全体の廃棄は保持対象のない使い捨て環境で別途承認された場合に限る。

### 公開設定一覧

No.2 の入力 5 件と出力 3 件は[実装済み](../../../../ha-infra/terraform/README.md#公開証明書の準備)。No.3 で ALB の作成、公開範囲、Alias、状態出力を実装した。No.4 で [S3、OAC、CloudFront と管理画面の Alias](../../../../ha-infra/terraform/README.md#管理画面の-https-配信)を実装した。No.5 で Dashboard の URL 導出と一般 API の ALB 専用ポートを実装した。No.6 で管理 API の ALB 専用ポートと管理画面の URL 導出を実装した。No.7 で内部経路を確認し、No.8 で配布条件を実装した。dev ルートから子へ同名で渡し、出力も両層で揃える。`app_env` は既存値を使用し、環境を含む `environment_domain` に二重で付加しない。

| 入力名と既定値 | 判定と出力 | No. |
| --- | --- | --- |
| `public_zone_id`、`environment_domain` は空文字 | 両方空なら公開設定なし。片方だけの指定はエラー。証明書の有効化時に非公開ゾーンと名前の不一致を拒否。例は `dev.example.com`。両方設定時の `public_fqdns` は `dashboard`、`root_api`、`api`、`root_front` をキーに各 FQDN を保持 | 2 |
| `enable_public_certificates=false`、`existing_alb_certificate_arn`・`existing_cloudfront_certificate_arn` は空文字 | true でゾーンとドメイン必須。各 ARN 指定時は Terraform が形式とリージョンを検査し、利用者が対象名・有効性を確認。空の側だけ発行し、検証後に `alb_certificate_arn`・`cloudfront_certificate_arn` を出力。ALB 停止時も true を保つ | 2 |
| `enable_public_alb=false`、`root_api_allowed_cidrs=[]` | true で東京証明書必須、Dashboard を対象にする。管理 API は有効な IPv4 CIDR があるときだけ追加。全 IPv4 の許可は拒否。`alb_dns_name`・`target_group_arns` を出力 | 3 |
| `enable_public_api=false`、`api_allowed_cidrs=[]` | true と許可 CIDR の両方が必要。true で空はエラー。ALB 停止中は設定を維持しても外部経路なし | 3 |
| `enable_root_front=false` | true で米国東部証明書必須。ALB から独立して `root_front_bucket_name`、`root_front_kms_key_arn`、`root_front_distribution_id`、`root_front_distribution_domain`、`root_front_url` を出力 | 4 |
| `publish_alb_dns=false`、`publish_root_front_dns=false` | 初回確認後に個別に Alias を切り替える。対応する入口がないときは生成しない。DNS の未公開だけでは ALB 宛ての通信を遮断できないため、検証中は SG で確認元に限定 | 3、4 |
| `alb_ingress_cidrs=[]` | ALB の SG で許可する IPv4 送信元。ALB 有効時は必須。検証元から開始し、公開時は Dashboard の利用範囲まで拡大する。管理 API・任意公開 API の許可元はこの範囲内に限る | 3 |

- `public_fqdns` は設定用の名前で、稼働状態を表さない。`public_endpoints` は公開 Alias があるサービスだけの HTTPS URL マップとし、ALB 無効時には ALB 配下のキーを除く。`public_alb_enabled` で作成状態も出力する。ALB 無効時は `alb_dns_name` が null（ルート出力では省略）、`target_group_arns` が空。`public_endpoints` の画面 URL は画面の Alias があれば残る。希望数 0 でも DNS 有効なら URL は存在し得るため、稼働判定には使わない。
- 旧 `api_public_allowed_cidr`・`root_api_public_allowed_cidr`・`track_public_allowed_cidr` は No.3 で既定を空にし、移行期間は非空なら移行先を示してエラー。直接受信ルールと旧出力を削除した。既存利用者は実効値を棚卸しし、承認済みの狭い範囲だけ新リストへ手動転記して旧指定を除く。Track は移行先なし。全公開や空値を新しい許可に変換しない。旧入力は利用箇所の解消後に廃止する。
- `root_front_url` と `health_info_dashboard_url` は移行期の入力として既定を空に統一した。公開名があればそこから導出し、明示値との不一致を拒否。未移行で既存の外部終端を使う間は確認済みの HTTPS 値だけを明示する。未設定時は外部公開・リンク送信・管理画面配布を行わず、内部監視用の起動は可能にする。localhost、旧 HTTP、IP への代替は禁止。

| 値の流れ | 例と検証 |
| --- | --- |
| `public_fqdns.dashboard` → `local.dashboard_url` → Dashboard の `HEALTHINFO_DASHBOARD_URL` | `https://dashboard.dev.example.com/`。末尾 / を含め、Host ヘッダーから作らない。停止中はリンクを含む通知を止め、再開時に期限を確認 |
| `public_fqdns.root_front` → `local.root_front_origin` → 管理 API の `FRONT_URL` | `https://root.dev.example.com`。パス・末尾 / なしの Origin。管理画面を閉じるときもワイルドカードにしない |
| `public_fqdns.root_api` → CodeBuild の `API_BASE_URL` → [env.dev.js](../../../../ha-root-front/env.dev.js) | `https://root-api.dev.example.com/api/root/`。資格情報・クエリ・断片なし。[generate:dev](../../../../ha-root-front/package.json) が `APP_ENV=dev` で静的生成する。変更時は再生成が必要。ALB 停止中も設定済みの正規名を使い、稼働成功とは扱わない |
| `public_endpoints` → 利用者・外部クライアント | Dashboard は `https://dashboard.dev.example.com/`、管理 API は `https://root-api.dev.example.com/api/root/`、任意公開 API は `https://api.dev.example.com/api/`、画面は `https://root.dev.example.com`。Track は常に除外 |

### 公開時の判定

1. ALB の SG は 80・443 のみ。443 は TLS 1.2 以上、80 は許可ホストだけ HTTPS へ転送する。両方で [Host と source-ip](https://docs.aws.amazon.com/elasticloadbalancing/latest/application/rule-condition-types.html) をサービス別に判定し、未知 Host・許可外は固定エラー。機密情報は最初から HTTPS で送る。ターゲットへの送信は対象 SG の専用ポート（Dashboard 80、一般 API 8081、管理 API 8082）に限定し、外部からの監視用パスは転送しない。 CloudFront も HTTP を HTTPS に転送し、画面用の証明書とレスポンスヘッダーを設定する。
2. 管理 API と API の ALB ヘルスチェックは `GET /actuator/health/liveness`、成功は 200 のみ。[管理 API テスト](../../../../ha-root-api/src/test/java/jp/co/ha/root/config/WebSecurityConfigTest.java)と [API テスト](../../../../ha-api/src/test/java/jp/co/ha/api/healthcheck/ActuatorHealthTest.java)を参照。DB 障害は別に確認する。[Dashboard](../../../../ha-dashboard/src/main/resources/application.yml) は `management.server.port=-1`。No.5 の `GET /healthz` は本文なしの 200 を返す。ログイン転送は不可。No.3 は Dashboard を Flyway 込み 300 秒、両 API を 120 秒と設定した。実機の起動時間とホスト検証を確認してから有効化する。
3. No.5 は Spring Boot の `server.forward-headers-strategy: none` で自動処理を止める。dev のみ [AlbRequestFilter](../../../../ha-common/src/main/java/jp/co/ha/common/web/filter/AlbRequestFilter.java) で ALB 専用 SG・ポートを前提に接続元 CIDR、正規 Host、HTTPS・443 を検証する。競合ヘッダーは 400 とし、ALB が末尾に追加した実 IP だけを回数制限に渡す。Spring の ForwardedHeaderFilter が転送情報を一度だけ適用し、Spring Security が検証済みの HTTPS に限り HSTS を 86400 秒（サブドメイン・preload なし）付ける。監視と内部 HTTP は転送情報を除去する。No.6 の管理 API は内部監視の 80 と ALB の 8082 を SG で分離する。[環境設定・切替とブラウザー確認](../../../../ha-root-front/README.md#環境設定と同時切替)で CORS・セッション・CSRF を確認する。
4. Dashboard・管理 API の Cookie は Secure、HttpOnly、SameSite=Lax、ホスト限定。local は Secure を外す。管理 API は Path `/api/root`。`GET /api/root/session`、Cookie 付きリクエスト、更新時の `X-CSRF-TOKEN`、ログアウト失効を維持する。[preflight](https://docs.spring.io/spring-security/reference/servlet/integrations/cors.html) は認証前に判定し、許可 Origin、GET・POST・PUT・DELETE、Content-Type と CSRF ヘッダーに絞る。一般 API にはセッション認証を追加しない。
5. [Dashboard のログイン設計](../../03_design/01_dashboard/設計書_1.0.ログイン機能.md)と[管理 API の認証](../../../../ARCHITECTURE.md)ではセッションをプロセス内に保持する。複数タスクで継続利用できると仮定しない。切替時の再ログインを告知し、複数台なら振り分けの固定とタスク交代時の失効を検証する。ALB などのログに再設定リンクのクエリや認証情報を残さない。

## 反映順と切り戻し

[利用者向け手順](../../../../ha-infra/terraform/README.md#https-移行の実行順)の要約。配布保留を解消し、実施承認を受ける。作業前に CD を止め、現在の DNS、証明書期限、配布版、実行中のリビジョン、希望数、Batch タグを照合する。データ資源の置換・消失、意図しない公開、配布中の更新があれば進めない。以下は紙上での経路確認で、実 State の差分や AWS での成功を示さない。

| シナリオ | 操作順 | 影響と復旧判断 |
| --- | --- | --- |
| 新規 | 公開 OFF、初回のみ `bootstrap_ecs_services=true`、4 希望数 0 → ECR 配布・DB 初期設定 → 通常モード false に戻し Batch の `image_tag` を指定 → Dashboard の Flyway と各依存先を起動・確認 → 証明書、非公開 S3、CloudFront、ALB の順に準備 | ドメインがなければ内部利用に限定。仮イメージや未検証の証明書では公開しない。失敗時は該当入口を閉じたまま修正 |
| 既存環境 | 初回モードを使わず [ECS の実リビジョン](../../../../ha-infra/terraform/01_applications/modules/ecs.tf)を継承。停止を告知し、最初の反映で旧直接受信を閉じる。証明書・静的配布を準備し、内部経路と新しいタスク設定を確認。既存の安全な HTTPS 終端があれば切替まで維持できるか照合 | 旧 IP しかない場合は閉鎖から新経路確認まで停止。タスク再配置・ホスト変更で再ログインが必要。既存レコードや配布先の所有者が不明なら切替前に中止 |
| 公開切替 | 検証元限定で証明書、ターゲット、内部監視を確認 → 管理 API の許可元・Origin と画面ビルドを揃える → ALB 側の Alias、画面の Alias を順に反映 → HTTPS でブラウザ確認 → 旧 Website の匿名経路閉鎖・旧経路の残存確認 → 許可元変更と再検査 → CD 再開 | DNS キャッシュ中は新旧の応答が混在し得る。失敗時は確認済みの旧 HTTPS 終端と対応する版に戻す。安全な旧経路がなければ公開を止める。直接 HTTP や匿名 S3 は復活させない |
| ALB 無効化 | 通知・外部利用を止め、ALB 用 Alias を外し DNS キャッシュと処理終了を確認する → ECS 関連付け解除・安定化 → ルール、リスナー、ターゲットグループ、ALB、専用 SG の削除順を確認 | Dashboard・外部 API・管理 API は停止。管理画面の静的配信は残るがログイン・更新不可。Cloud Map、DB、内部 SG、希望数、ACM、検証 CNAME、ゾーン、CloudFront、S3 は保持 |
| 再開 | ACM の有効期限・更新適格性と CNAME、配布版、希望数を照合 → ALB を再作成 → 新しい登録先と 200 を確認 → 新 ALB に Alias を設定 → 同一サイトで再ログイン | 未使用の証明書の自動更新を前提にしない。期限切れや不健全なターゲットなら Alias を戻さず再発行・復旧後に再確認 |

[常駐 4 サービスの配布](../../../../ha-infra/cd/deploy_ecs.py)はイメージ差替え後に安定化を待つ。ALB 関連付けと稼働タスクがある場合だけターゲット正常性も確認する。希望数 0 は配布準備まで。失敗時は互換性のある旧リビジョンと Batch タグを戻し、再確認する。

[画面 CD](../../../../ha-infra/cd/buildspec-ha-root-front-cd-dev.yml) は管理 API と画面の URL、生成物を検査し、`ha-root-front/.output/public` の中身を渡す。[配布用 CodeBuild](../../../../ha-infra/cd/README.md) はハッシュ付き資材を先に、`no-store` のビルド情報と HTML を後に配布する。**S3 配布成功後**に対象 Distribution の `/*` を無効化し、完了を待つ。失敗時は後続を止め、同一成果物で再試行するか旧版一式を再配布後に無効化する。欠落 JS・CSS やアクセス拒否を一律 200 にしない。

## 追加費用の前提

2026-12-24 に [東京の単価と各サービスの増分](cost.md)を再計算した。既存公開ゾーン、空き無料枠、平均 0.1 LCU、公開 IPv4 2 個、1 USD = 150 円の例で、管理画面の専用鍵・保管等を含め月 730 時間は約 3,999 円、40 時間は約 366 円。希望数 0 だけでは ALB の課金は続く。停止後も専用鍵・配信先等を維持する。
