# Issue #1283 実装・検証計画

## 実装

- `CommonConfig` で `SystemProperties` と `AwsProperties` を登録する。AWSクライアントと接続設定の所有元を `ha-common` に揃える。環境名とAWSリージョンの変換にはSpring標準の型変換を使用する。
- `BusinessConfig` で `HealthInfoProperties` を登録する。参照ファイル、健康情報、管理者APIのキーを、プレフィックスを限定せず `@Name` で指定する。
- `RootConfig` で `ApplicationProperties` を登録する。一覧コントローラーとCORS構成でrecordのアクセサーを利用する。
- バインド対象は `@EnableConfigurationProperties` に列挙する。各モジュールが公開する設定を明示できるため、スキャン範囲の追加は不要。バッチの既存スキャンはバッチ固有設定に使用する。
- `PropertyReader` の呼び出し元は専用テストのみ。起動設定には既にConfig Dataを使っているため、プログラムからの `Binder` 呼び出しや独自の `Resource` 読み込みを追加せずに削除できる。

## 検証

- 設定の直接バインド、local・devの読み込み、環境変数での上書き、必須値の欠落と不正値をコンテキストテストで確認する。
- H2を使うアプリケーション起動テストで、Bean登録と依存解決を検証する。
- [フェーズ3の手順](../1275-phase3/plan.md)で、Checkstyle、SpotBugs、JaCoCoとテストを検証する。

恒久的な設定管理の方針は [Springの依存性注入](../../03_design/00_共通仕様/Springの依存性注入.md) に記載する。
