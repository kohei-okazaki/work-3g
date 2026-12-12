# CI/CD

`ha-infra/ci/`、`ha-infra/cd/`、`ha-calc-api/buildspec.yml` を起点に、ビルドするソース、サービスロール、ログ、成果物、デプロイ先をつなぐ。GitHub Actions は対象に `.github/workflows/` の定義がある場合に確認する。CodeBuild・CodePipeline のトリガーや承認がリポジトリ外にある場合は未確認事項として報告する。

- GitHub Actions はワークフロー・ジョブ別の `permissions`、外部 Action の完全なコミット SHA 固定、OIDC ロールの信頼条件、利用できるシークレットの範囲を確認する。PR のタイトルや本文、ブランチ名などがスクリプトに直接展開される箇所を調べる。フォークを含む信頼できない PR のイベント、チェックアウトする ref、キャッシュ・成果物、特権ジョブへの受け渡しを追う。
- CodeBuild・CodePipeline は実行ロールの信頼ポリシーと最小権限を確認する。ECR push、S3 成果物、KMS、ECS 更新、CloudFormation、`iam:PassRole` を対象リソースと環境に対応付ける。ビルド用権限と配布用権限、通常ブランチと信頼できない入力を処理するビルドの境界を確認する。
- Git やパッケージの認証、Parameter Store／Secrets Manager、ログ、アーティファクト、キャッシュ、テストレポート、静的 SPA 成果物への機密値の流入を確認する。スクリプトのトレース、環境変数の一括出力、マスクの対象外となる加工値も確認する。
- Java、Python、Nuxt の既存の品質ジョブを起点に、依存・イメージの脆弱性検査、認証・認可の回帰テスト、失敗時のゲート、例外の期限を確認する。単に検査が見当たらない場合は外部設定の有無を記し、確認できたセキュリティ欠陥と分ける。

公式資料は [GitHub Actions Secure Use](https://docs.github.com/en/actions/reference/security/secure-use)、[AWS CodeBuild Security](https://docs.aws.amazon.com/codebuild/latest/userguide/security.html)、[AWS CodePipeline Security](https://docs.aws.amazon.com/codepipeline/latest/userguide/security.html)を参照する。
