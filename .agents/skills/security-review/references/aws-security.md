# AWS・Terraform

`ha-infra/terraform/01_applications`（ECS、RDS、S3、DynamoDB 等）、`02_analytics`（EventBridge、Step Functions、Athena、Glue、SNS 等）、`ha-calc-api/template.yaml`（HTTP API と Lambda）を入口とする。環境別ルートから module、変数、関連ポリシー、SDK 呼び出しへ進む。`versions.tf` の Terraform・AWS Provider 制約、追跡されたロックファイルがあれば解決版、対象リージョンとランタイムを確認する。稼働状態が必要な点はリポジトリの構成定義と区別し、未確認として扱う。

- IAM は主体、信頼ポリシー、`Action`、`Resource`、`Condition`、クロスアカウント委任、`iam:PassRole` の宛先・条件を確認する。ワイルドカードはサービス仕様上のリソースレベル制約の可否と代替条件を調べる。ECS の Task Role はアプリの SDK 操作、Task Execution Role はイメージ取得・ログ・タスク定義経由のシークレット取得に対応させる。
- ネットワークはサブネット、ルート、パブリック IP、Security Group の送受信、入口の許可 CIDR、Cloud Map の名前解決を組み合わせて到達性を判断する。RDS の `publicly_accessible`、DB アクセス元、保存時暗号化、バックアップ保護、接続時 TLS を確認する。
- S3 はパブリックアクセスブロック、ポリシー、オブジェクト所有権、暗号化と KMS 鍵の権限、安全な転送、保持・削除を確認する。SPA 配布用と健康情報・分析用のバケットはデータ分類ごとに経路を追う。HTTP 入口、配布元、内部アプリ間通信、外部連携で TLS が終端する場所と後段の転送も確認する。
- API Gateway のルート・ステージ・認証・アクセスログと、Lambda の呼び出し許可の呼出元範囲・実行ロールを確認する。Track では ECS の到達制御と DynamoDB のテーブル単位の権限・暗号化をたどる。分析の EventBridge → Step Functions → Athena／Glue → 結果用 S3 → SNS／Slack では、実行主体、対象データ、結果の保存先と配信内容を照合する。
- CloudWatch Logs は機密項目、ログ閲覧権限、保持期間、必要な暗号化を確認する。Parameter Store、Secrets Manager の参照範囲、鍵の復号権限、ECS への注入、更新・ローテーション時の反映、環境変数やログへの露出を追う。
- Terraform は追跡済みの backend 定義とポリシー例で state のアクセス範囲、暗号化、バージョン管理・ロック、環境の分離を確認する。機密値の `sensitive` 指定による表示制御と state・plan への残存はそれぞれ確認する。state や実際の認証設定を取得せず、公式仕様と構成定義で判断できる範囲を明示する。

公式資料は [AWS Well-Architected Security Pillar](https://docs.aws.amazon.com/wellarchitected/latest/framework/security.html)、[IAM ベストプラクティス](https://docs.aws.amazon.com/IAM/latest/UserGuide/best-practices.html)、[ECS Task Role](https://docs.aws.amazon.com/AmazonECS/latest/developerguide/task-iam-roles.html)、[Terraform S3 Backend](https://developer.hashicorp.com/terraform/language/backend/s3)、[Terraform の機密データ管理](https://developer.hashicorp.com/terraform/language/manage-sensitive-data)、[AWS Provider](https://registry.terraform.io/providers/hashicorp/aws/latest/docs)の該当バージョンを参照する。
