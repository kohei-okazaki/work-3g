# dev の管理画面と ECS の配布

**配布保留中。** [#1293 の検査記録](../../ha-docs/content/04_plans/1293/tasks.md#no7-の確認記録)にある公開 ALB、HTTP リスナー、WAF 未設定の指摘への対処または正式な例外判断と再検査を終えるまで反映しない。以下は外部管理者向けの切替手順。AWS の実設定・実効権限は未確認。Pipeline、CodeBuild、実行ロールは Terraform 管理外のまま維持する。

## CodePipeline と CodeBuild の設定

[移行時の構成](../../ha-docs/content/04_plans/ha-infra-migration/plan.md#aws側外部運用で確認する設定)では画面の CodeBuild が生成し、外部の S3 アクションが展開・配布する。[S3 アクション](https://docs.aws.amazon.com/codepipeline/latest/userguide/action-reference-S3Deploy.html)にはファイル別の書込順やキャッシュ指定がないため、後段を配布専用 CodeBuild に置き換える。旧アクションと併用しない。

1. 自動起動を止めて実行中の処理を待つ。東京の CodePipeline でソースのブランチ、トリガー、各アクションの順序・入出力名・ロール・上書き値、S3 の展開先と ACL を記録する。CodeBuild のプロジェクト、環境、buildspec の指定、IAM の有効なポリシーと権限境界も保存する。前回成功したソース、画面 ZIP、API タスク定義・イメージ、URL と DNS の組を保管する。
2. IAM に下記の配布専用ロールを用意し、CodeBuild では生成と配布に別プロジェクトを使う。ともにソース・成果物の種類は CodePipeline、Amazon Linux 2023 x86_64 standard:6.0、Node.js 26.15.1。生成時は npm 12.2.3 を導入する。配布には AWS CLI v2 を用意する。特権モード不要。プロジェクトの buildspec を表のリポジトリ相対パスに合わせ、古い上書き指定を外す。
3. Pipeline の各工程を別ステージとして直列にする。同じ配布先への並列実行・旧実行の追い越しを禁止し、承認したコミットだけを使う。プルリクエストから配布ロールを使わせない。生成失敗時に ZIP が残っても後続を実行しない。

| 工程 | 入力 → 出力 | 担当 |
| --- | --- | --- |
| Source | 対象コミット → `Source` | リポジトリの ZIP。配布用コードと生成に使うソースを一致させる |
| Build | `Source` → `FrontSite` | [生成用 buildspec](buildspec-ha-root-front-cd-dev.yml) で環境検査、`npm ci`、`generate:dev`、生成物検査。`ha-root-front/.output/public/` の**中身**をパスを保って渡す。ZIP 直下に `index.html`、`login/index.html`、`_nuxt/` が必要 |
| Deploy | `Source` と `FrontSite` → 出力なし | [配布用 buildspec](buildspec-ha-root-front-deploy-dev.yml) で `PrimarySource=Source`。同じ実行の `Source` から [配布スクリプト](deploy_root_front.mjs)を実行し、`CODEBUILD_SRC_DIR_FrontSite` のファイルだけを配布する。配布用プロジェクトで再ビルドしない |

[複数入力の指定](https://docs.aws.amazon.com/codepipeline/latest/userguide/action-reference-CodeBuild.html)と[入力ディレクトリ](https://docs.aws.amazon.com/codebuild/latest/userguide/sample-multi-in-out-create.html)を照合する。管理画面の CI トリガーには `ha-infra/cd/*root*front*`、Python CI には `ha-infra/cd/*deploy_ecs.py` と その呼出元 `ha-infra/cd/deploy-ha-*-dev.sh` を追加する。各 CI の buildspec も対象にする。配布用ソースを変えたときは対応する CD 成果物を新しく作る。

### 環境変数

[dev の出力](../terraform/01_applications/environments/dev/outputs.tf)は同じ環境・アカウントの値を使う。空・null は配布不可。接続先を変更したら再生成する。CLI の認証は各実行ロールで行う。

| 設定場所 | 変数 | 値・確認方法 |
| --- | --- | --- |
| 生成・配布の両プロジェクト | `API_BASE_URL` | `https://<public_fqdns.root_api>/api/root/`。例 `https://root-api.dev.example.com/api/root/`。公開中は `public_endpoints.root_api` と一致 |
| 同上 | `ROOT_FRONT_URL` | `root_front_url`。例 `https://root.dev.example.com`。管理 API タスクの `FRONT_URL` と同じ。パス・末尾スラッシュなし |
| 配布プロジェクト | `ROOT_FRONT_BUCKET_NAME` | `root_front_bucket_name`。専用の非公開バケット名。キー接頭辞なし。Website・成果物・業務・State 用は不可 |
| 配布プロジェクト | `ROOT_FRONT_KMS_KEY_ARN` | `root_front_kms_key_arn`。東京の専用鍵。ARN のアカウントを S3 の想定所有者にも指定 |
| 配布プロジェクト | `ROOT_FRONT_DISTRIBUTION_ID` | `root_front_distribution_id`。OAC、オリジンと Alias も照合 |
| Pipeline の Deploy アクションの環境変数 | `FRONT_RELEASE_ID` | [実行単位の変数](https://docs.aws.amazon.com/codepipeline/latest/userguide/reference-variables.html) `#{codepipeline.PipelineExecutionId}`。同じ実行の再試行では固定 |
| 各 ECR ビルドと常駐サービスの Commands | `ECR_REPOSITORY_URI`、`AWS_DEFAULT_REGION`、`ECS_CLUSTER_NAME`、`ECS_SERVICE_NAME` | ビルドに対象リポジトリ URL、Commands に `ap-northeast-1`、`cluster_name`、対象サービス名。対応表は [ECR 登録手順](../terraform/README.md#5-1-コンテナイメージをecrへ登録する) |

## IAM の差分

Pipeline ロールには対象の CodeBuild プロジェクトの `codebuild:StartBuild`・`codebuild:BatchGetBuilds` を許可する。旧 S3 アクション専用の書込権限は外す。成果物用 S3・鍵、ログは対応するパイプラインのパス・鍵・ロググループに限定する。生成側には配布先の権限を付けない。配布側は両 ZIP を読む。CodeBuild の信頼関係は同一アカウントの対象プロジェクトに限定し、任意のプロジェクト起動・ソースや buildspec の上書きを許可しない。

以下は **配布プロジェクトのロールへの追加分**。`BUCKET`、`KEY_ARN`、`ACCOUNT`、`DISTRIBUTION` は順に表のバケット名、鍵 ARN、12 桁のアカウント ID、Distribution ID に置換する。[単一 PUT の SSE-KMS](https://docs.aws.amazon.com/AmazonS3/latest/userguide/UsingKMSEncryption.html) を使う。配布先の一覧、読取、削除、ACL、復号は付けない。[OAC](../terraform/01_applications/modules/root_front.tf) は当該 Distribution からの対象キーの読取・復号のみ。画面の追加時はルート、OAC、以下の権限、配布リスト、テストを一緒に変更する。

```json
{
  "Version": "2012-10-17",
  "Statement": [
    {
      "Effect": "Allow",
      "Action": "s3:PutObject",
      "Resource": [
        "arn:aws:s3:::BUCKET/_nuxt/*",
        "arn:aws:s3:::BUCKET/favicon.ico",
        "arn:aws:s3:::BUCKET/index.html",
        "arn:aws:s3:::BUCKET/account/index.html",
        "arn:aws:s3:::BUCKET/apidata/index.html",
        "arn:aws:s3:::BUCKET/healthinfo/index.html",
        "arn:aws:s3:::BUCKET/inquiry/index.html",
        "arn:aws:s3:::BUCKET/job/index.html",
        "arn:aws:s3:::BUCKET/login/index.html",
        "arn:aws:s3:::BUCKET/news/index.html",
        "arn:aws:s3:::BUCKET/note/index.html",
        "arn:aws:s3:::BUCKET/user/entry/index.html"
      ],
      "Condition": {
        "StringEquals": {
          "s3:x-amz-server-side-encryption": "aws:kms",
          "s3:x-amz-server-side-encryption-aws-kms-key-id": "KEY_ARN"
        }
      }
    },
    {
      "Effect": "Allow",
      "Action": "kms:GenerateDataKey",
      "Resource": "KEY_ARN",
      "Condition": { "StringEquals": { "kms:ViaService": "s3.ap-northeast-1.amazonaws.com" } }
    },
    {
      "Effect": "Allow",
      "Action": ["cloudfront:CreateInvalidation", "cloudfront:GetInvalidation"],
      "Resource": "arn:aws:cloudfront::ACCOUNT:distribution/DISTRIBUTION"
    }
  ]
}
```

常駐サービスの Commands は[既存権限](../terraform/README.md#5-1-コンテナイメージをecrへ登録する)を維持し、ALB に登録し得るサービスのロールに以下を追加する。Track と Batch は不要。

- [ECS](https://docs.aws.amazon.com/service-authorization/latest/reference/list_ecs.html) の `ecs:ListTasks` は `Resource: "*"` に `ArnEquals` で `ecs:cluster` を対象クラスター ARN に限定する。`ecs:DescribeTasks` は同じクラスターの `arn:aws:ecs:ap-northeast-1:ACCOUNT:task/CLUSTER/*` に限定する。
- [ELBv2](https://docs.aws.amazon.com/service-authorization/latest/reference/list_elb-v2.html) の `elasticloadbalancing:DescribeTargetHealth` はリソース ARN 指定に非対応。単独のステートメントで `Resource: "*"`、`aws:RequestedRegion=ap-northeast-1` に限定する。コードは対象サービスの関連付けだけを照会する。登録・解除・リスナー変更権限は不要。

## 切替と実機確認

以下は承認後、検証環境で実施する。Pipeline 実行 ID、コミット、リビジョン、ビルド ID、成否と時刻を記録し、認証値や業務データは出力しない。

1. 管理操作と配布を止める。Terraform の計画から反映完了まで CD と希望数変更を止め、[ALB](../terraform/README.md#共有-alb-の切り替え)と[管理画面配信](../terraform/README.md#管理画面の-https-配信)を準備する。初回の画面 Alias は未公開にする。既存サービスは配布中のタグ・希望数を維持する。[タスク定義](../terraform/01_applications/modules/locals.tf)の内部 URL、Track の `DJANGO_ALLOWED_HOSTS` と Batch・Track の `TRACK_SIGNING_KEY` の参照先、[batch_run_command](../terraform/01_applications/modules/outputs.tf) の SG 3 個（`shared_db_client`、`internal_app_client`、`batch_client`）を[内部疎通の手順](../terraform/REFERENCE.md#cloud-map-の内部疎通)と照合する。実値の不一致や意図しない置換があれば中止する。
2. API を先に準備する。各成果物のルートで `bash ha-infra/cd/deploy-ha-<対象>-dev.sh` を実行する Commands は [共通処理](deploy_ecs.py)を呼ぶ。現在のサービスが使うタスク定義で対象コンテナのイメージだけを `image-uri.txt` の不変タグに更新する。同じイメージなら登録を省略する。希望数や ALB 関連付けは操作しない。Batch は既存どおり [個別のタグ](../terraform/README.md#5-1-コンテナイメージをecrへ登録する)を引き継ぐ。
3. [ECS 安定化](https://docs.aws.amazon.com/cli/latest/reference/ecs/wait/services-stable.html)後にリビジョン、希望数、稼働数、保留数、関連付けとロールアウトを照合する。更新競合・自動切り戻し・待機失敗なら中止する。次の表の判定を確認する。管理 API が未稼働なら画面の生成・保管までとし、既存の静的配信と内部通信は維持する。
4. [管理 API と画面の切替条件](../../ha-root-front/README.md#環境設定と同時切替)を満たしたら、同じ実行の `FrontSite` を展開してルート・接続先・ビルド ID を照合し、Deploy を実行する。`_nuxt/` のハッシュ付き JS・CSS・フォントは `public, max-age=31536000, immutable`、次にビルド別メタデータ、`latest.json`、favicon、各画面 HTML、最後にルート HTML を `no-store` で PUT する。`200.html` と `404.html` は配布しない。旧資材は削除せず、同名のハッシュ付き資材を別内容で置き換えない。
5. 全 PUT の成功後にのみ当該 Distribution の `/*` を無効化する。既知の直リンク、書き換え先、過去のエラー応答も対象とする。[完了待ち](https://docs.aws.amazon.com/cli/latest/reference/cloudfront/wait/invalidation-completed.html)の成功と CloudFront の `Completed` を照合する。無効化でブラウザーの長期キャッシュは消えないため、変更資材は新しいハッシュの URL にする。
6. 同じ保守時間内に画面 Alias・API の公開経路と CORS を揃える。正規 HTTPS で `/login` と `/user/edit/42` の再読込、HTML と `latest.json` のビルド ID 一致、参照 JS・CSS の 200 と Content-Type、Cache-Control を確認する。存在しない JS、匿名 S3 と旧 Website は取得不可であること。架空の検証用アカウントで再ログイン、更新、ログアウトが成功してから利用と自動起動を再開する。

| ECS の状態 | Commands の期待結果 |
| --- | --- |
| 希望数 0。関連付けの有無を問わない | `revision prepared`。タスク列挙・ターゲット照会なし。初回の DB 準備後、別途起動した段階で同じ成果物から再確認する |
| 希望数 1 以上、ALB なし・API 非公開・内部限定の Track | ECS の安定化まで。存在しないグループを待たず、アプリの疎通は未確認と表示。内部監視は別途確認する |
| 希望数 1 以上、対象グループあり | [実行タスク](https://docs.aws.amazon.com/cli/latest/reference/ecs/describe-tasks.html)のリビジョンと対象コンテナのプライベート IPv4 を確認。各グループで該当 IP と登録ポートの[正常性](https://docs.aws.amazon.com/cli/latest/reference/elbv2/describe-target-health.html)が全件 `healthy`。旧版だけ正常、未登録、`initial`、`unhealthy`、権限不足は失敗 |

## 失敗時の再実行と復旧

- 生成・入力検査失敗時は接続先、成果物名、生成ルートを修正して新しい実行で再生成する。S3 への書込も無効化も行わない。
- PUT 途中の失敗では無効化せず後続を止める。S3 の複数キーは一括で切り替わらず、先に書いた HTML が配信される可能性がある。保守を継続し、バケット・鍵・権限・失敗キーを確認して**同じ実行の Deploy ステージだけ**を再試行する。成功済みキーにも新しい S3 バージョンができる。
- 無効化の作成失敗・タイムアウトも配布失敗とする。ログの ID と CloudFront の状態を確認し、権限や障害を解消後、他の配布がないことを確認して同じ Deploy を再試行する。[同じ CallerReference とパス](https://docs.aws.amazon.com/cloudfront/latest/APIReference/API_CreateInvalidation.html)では既存の無効化を再取得する。成果物変更・別版の割込み・完了後の再無効化には新しい実行 ID が必要。
- ECS の失敗時は現在のタスク定義、サービスイベント、ヘルス理由、ポート・SG・起動猶予を確認する。一時的な起動待ちなら安定化後に同じ成果物で再確認する。切替中は Terraform と競合させない。
- 復旧時は後続を止め、旧版の互換性と ECR の存在を確認し、以前の ACTIVE なタスク定義 ARN、Batch タグ、URL・DNS・CORS を組で戻す。確認済みの旧画面 ZIP と対応する承認済みソースを**新しい実行 ID**で同じ非公開バケットへ再配布し、無効化と上記の実機確認を繰り返す。旧 ZIP が非対応なら検証済みの旧版を再生成する。外部ジョブの復旧は保存した定義・権限の差分を戻し、接続先を再照合する。旧 Website や直接受信は復活させず、安全な復旧先がなければ公開を停止する。

## AWS を使わない確認

リポジトリルートで実行する。生成にはロック済みの依存と架空の URL を使う。`deploy` は実行しない。

```bash
set -eu
python -B ha-infra/cd/test_deploy_ecs.py
node --test ha-infra/cd/test_deploy_root_front.mjs
export API_BASE_URL=https://root-api.dev.example.com/api/root/
export ROOT_FRONT_URL=https://root.dev.example.com
node ha-infra/cd/deploy_root_front.mjs check-env
npm --prefix ha-root-front ci
npm --prefix ha-root-front run generate:dev
node ha-infra/cd/deploy_root_front.mjs check
```
