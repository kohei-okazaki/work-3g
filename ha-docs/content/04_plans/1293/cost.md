# dev の HTTPS 化で増える月額

2026-12-24 確認。東京（ap-northeast-1）と日本の閲覧者を想定する。[構成と通信経路](plan.md)に対する予算用の比較で、請求実績は未確認。1 USD = 150 円は[親 Issue](https://github.com/kohei-okazaki/work-3g/issues/1293)と同じ比較用の固定値。税・為替手数料・ドメイン取得更新料を除き、割引、クレジット、期間限定の新規利用特典は見込まない。

**既存の公開ゾーンと空き無料枠を使う例**では、月 730 時間で約 **3,999 円**、40 時間で約 **366 円**。差は約 **3,633 円**。管理画面と鍵を残すため、月を通じて ALB がなくても例の保管・リクエスト量なら約 **155 円** が残る。

## 月額の内訳

金額は USD。ALB の課金時間だけを変え、静的サイトは通月保持する。(単価 × 数量) を丸めずに合算し、円表示の最後で四捨五入する。

| 増分と計算式 | 730 時間 | 40 時間 | ALB なし |
| --- | ---: | ---: | ---: |
| [ALB](https://aws.amazon.com/elasticloadbalancing/pricing/) 1 台 × 0.0243 × 時間 | 17.7390 | 0.9720 | 0 |
| 使用 LCU 平均 0.1 × 0.008 × 時間 | 0.5840 | 0.0320 | 0 |
| [公開 IPv4](https://aws.amazon.com/vpc/pricing/) 2 個 × 0.005 × 時間 | 7.3000 | 0.4000 | 0 |
| **ALB 関連小計** | **25.6230** | **1.4040** | **0** |
| [Route 53](https://aws.amazon.com/route53/pricing/) 既存標準ゾーンと対象 Alias は増分 0、標準クエリ 1,000 件 × 0.40 / 100 万件 | 0.0004 | 0.0004 | 0.0004 |
| [ACM](https://aws.amazon.com/certificate-manager/pricing/) 東京・米国東部の統合サービス用公開証明書 2 枚 | 0 | 0 | 0 |
| [CloudFront](https://aws.amazon.com/cloudfront/pricing/pay-as-you-go/) 転送・HTTPS 要求・Function・無効化 | 0 | 0 | 0 |
| [S3 Standard](https://aws.amazon.com/s3/pricing/) 旧版込み平均 1 GB 月 × 0.025 | 0.0250 | 0.0250 | 0.0250 |
| S3 PUT 等 1,000 件 × 0.0047 / 1,000 件、GET 等 10,000 件 × 0.0037 / 10,000 件 | 0.0084 | 0.0084 | 0.0084 |
| [KMS](https://aws.amazon.com/kms/pricing/) 専用の対称鍵 1 個月、操作 11,000 件 | 1.0000 | 1.0000 | 1.0000 |
| [東京からのインターネット送信](https://aws.amazon.com/ec2/pricing/on-demand/) 純増 1 GB（停止月は 0） | 0 | 0 | 0 |
| **合計 USD** | **26.6568** | **2.4378** | **1.0338** |
| **合計 円** | **3,999** | **366** | **155** |

- [東京の ALB 単価](https://pricing.us-east-1.amazonaws.com/offers/v1.0/aws/AWSELB/20261210175411/ap-northeast-1/index.json)は Application の通常利用。起動時間は端数を切り上げる。複数回作り直すなら各回で考える。LCU は新規接続、同時接続、処理バイト、ルール評価の利用量で変わる。予約なし。2 AZ に各 1 個の IPv4 を仮定し、スケール時は実個数で再計算する。
- 公開ゾーンは Terraform の管理外。既存の Cloud Map のプライベートゾーンは別費用。ALB・CloudFront への A・AAAA Alias の対象クエリは無料。上表の有料分は検証 CNAME 等。新たに標準公開ゾーンを 1 個維持する場合のみ、最初の 25 ゾーンの単価で月 0.50 USD（75 円）を各列に足す。親の約 3,920 円は ALB 小計と新規ゾーンだけなら 3,918.45 円。既存ゾーン利用時に再加算しない。
- [専用バケットと鍵](../../../../ha-infra/terraform/01_applications/modules/root_front.tf)は新設。旧配布先の削減額は未確定のため相殺しない。[東京 S3](https://pricing.us-east-1.amazonaws.com/offers/v1.0/aws/AmazonS3/20261214230727/ap-northeast-1/index.json)は最初の 50 TB の単価。旧バージョンの増加分も保存対象。[東京 KMS](https://pricing.us-east-1.amazonaws.com/offers/v1.0/aws/awskms/20261210175552/ap-northeast-1/index.json)の鍵料金は時間按分。初回ローテーション前を想定し、自動ローテーションの 1、2 回目に各月額 1 USD 分が追加される。リクエスト数は実測で補正する。

## 無料枠の残量と配布頻度

無料枠はほかの利用分を差し引いた残りを使う。以下は全量が無料枠を超えた場合の比較。超過分だけに各単価を掛ける。

| 対象 | 表で想定した月間利用と無料枠 | 枠を消費済みの場合の追加 USD |
| --- | --- | ---: |
| CloudFront 従量制、日本のエッジ | 10 GB / 1 TB、HTTPS 10 万件 / HTTP・HTTPS 合計 1,000 万件 | 10 × 0.114 + 10 × 0.012 = 1.26 |
| CloudFront Functions | 10 万回 / 200 万回 | 0.1 × 0.10 = 0.01 |
| [キャッシュ無効化](https://docs.aws.amazon.com/AmazonCloudFront/latest/DeveloperGuide/PayingForInvalidation.html) | 配布 10 回 × `/*` 1 パス / アカウントで 1,000 パス | 10 × 0.005 = 0.05 |
| KMS 対称鍵操作 | 11,000 件 / 全リージョン合計 20,000 件 | 1.1 × 0.03 = 0.033 |
| ALB 経由の追加送信 | 1 GB / AWS 共通の対象サービス・リージョン合計 100 GB | 1 × 0.114 = 0.114 |

[CloudFront 料金表](https://pricing.us-east-1.amazonaws.com/offers/v1.0/aws/AmazonCloudFront/20261218175304/index.json)と[東京の転送単価](https://pricing.us-east-1.amazonaws.com/offers/v1.0/aws/AWSDataTransfer/20261216201215/ap-northeast-1/index.json)は最初の有料帯を使う。S3 から CloudFront へのオリジン転送は無料。S3 の GET はオリジン取得数で数え、画面配信量を東京からの直接送信にも加算しない。既存の通信と同量なら ALB 側の送信純増は 0。全枠消費済みなら稼働月に 1.467 USD、停止月に 1.353 USD を加算する。

**配布工程は別計算。** 外部管理のジョブの仕様と実行時間が未確定のため、上表の合計には含めない。例えば [東京の CodeBuild](https://pricing.us-east-1.amazonaws.com/offers/v1.0/aws/CodeBuild/20261209102512/ap-northeast-1/index.json) で Linux オンデマンド build.general1.small の配布工程を 10 回、各 3 分追加するなら無料枠消費後は 30 × 0.005 = 0.15 USD。[CodePipeline](https://aws.amazon.com/codepipeline/pricing/) は既存 V1 を維持すればパイプライン数の増分 0。V2 は旧配布アクションから増えた課金対象の実行分数 × 0.002 USD を見込む。既存ビルドとの重複を避け、成果物の保管・ログ・再試行も実績で確認する。

## 停止で変わる範囲

ECS 希望数 0 でも ALB 本体と公開 IPv4 は課金される。LCU は実際の負荷による。[Alias を先に外して ALB を削除](../../../../ha-infra/terraform/README.md#停止と再開)した後も、管理画面の S3・鍵・CloudFront、公開ゾーンと DNS、配布関連の費用は残る。ACM は更新適格性と有効期限を確認する。

既存の Fargate・タスク用 IPv4、踏み台、Cloud Map、RDS、DynamoDB、業務・State 用 S3、ECR、ログ等は上表に含めない。台数や稼働時間を変えた場合はその差額を別に計算する。NAT Gateway、WAF、内部 TLS と DB 証明書の身元検証は [後続の検討事項](spec.md#対象外と残るリスク)であり、この構成では追加しない。
