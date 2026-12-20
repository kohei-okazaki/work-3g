# Issue #1270 移行と検証

[受入条件](spec.md) · [進捗](tasks.md) · [変更後の構成](../../../../ARCHITECTURE.md)

## 影響範囲と移行順

1. 追跡ファイル、隠しファイル、環境別設定、スクリプト、CI、文書を調査する。旧 `ha-root/front` の追跡ファイルだけを `ha-root-front` へ移し、npm のパッケージ名を揃える。生成物は引き継がない。
2. 旧 `ha-root` の Java 資材を `ha-root-api` へ移し、親子 POM と検証対象を修正する。既知指摘の識別子はモジュール列だけを更新する。管理 API のログ名と Spring のアプリ名を維持する。
3. `ha-build/docker` と旧 README を `ha-tools/docker` にまとめる。Compose のルートと `.env` はリポジトリ直下のまま、Dashboard の Maven リアクター用 COPY、バッチの定数、管理画面と API のマウント先を確認する。
4. [配布設定](../../../../ha-infra/README.md) と外部設定の対応を確認する。Cloud Map の `ha-root` は既存の名前解決に必要。Terraform のリソースアドレス、セキュリティグループの説明、サービス名、IAM 権限は維持する。
5. 開発指示、設計資料、構成図を整備し、履歴と現行手順を区別して旧参照を再検索する。[品質検証](../../../verification.md) と [ローカル起動手順](../../../../ha-tools/docker/README.md) に従う。既存 DB やボリュームを削除せず、確認のために起動したサービスだけを停止する。

## リポジトリ外の確認項目

AWS 側の設定は未照合。旧値がある場合のみ変更する。外部設定を切り替える際は同じリビジョンのビルド定義と組み合わせ、復旧時もコードと外部指定を一緒に戻す。

| 対象サービス | 対象リソース | 設定項目 | 変更前 | 変更後 | 確認方法 |
| --- | --- | --- | --- | --- | --- |
| CodeBuild・CodePipeline | 管理 API の Java CI | TARGET_MODULE | ha-root | ha-root-api | プロジェクトの環境変数と Build アクションの上書きを照合 |
| CodeBuild | 管理画面 CI・CD | 外部 buildspec の作業・収集先 | ha-root/front 以下 | ha-root-front 以下 | リポジトリの CI・CD 定義と照合し、reports、coverage、.output/public を確認 |
| CodePipeline | 管理サイトのソース・ビルド | パスフィルター、外部コマンド | ha-root/**、ha-root/front/**、ha-build/docker/** | ha-root-api/**、ha-root-front/**、ha-tools/docker/** | トリガーの対象・除外条件とアクション設定を確認 |
