# 調査と移行順序

[仕様](spec.md) に基づき、[モジュール構成](../../../../ARCHITECTURE.md) と [DI 設計](../../03_design/00_共通仕様/Springの依存性注入.md) を実装と同期する。

| 対象 | 調査結果と対応 |
| --- | --- |
| ha-common → ha-db | 汎用処理と SQL の分離を維持。MapperScan、暗号化、マスキング、Mapper XML を変更しない。 |
| ha-business | 操作別の CRUD、大小文字が混在する機能、回復処理を再配置する。問い合わせ状態の逆依存を解消し、共通判定と外部連携を機能別に整理する。 |
| ha-api | MVC 基底、入力検証、レスポンス組立を API 側に移す。利用可否、所有者確認、登録は業務側に残す。 |
| ha-dashboard | TOP 集計、登録、照会、計算、利用者、回復、問い合わせ、お知らせの各入口を整理する。認証済み ID とセッション、多重送信制御を維持する。 |
| ha-root | contents 配下で実装を分離する。管理者・権限、ノート、健康情報編集、集計と照会を機能用 Service に移す。 |
| ha-batch | チャンク、Step、queryId を維持し、共有型の移動先と起動を確認する。 |
| ha-pom・ha-tools | 既存の JUnit 実行経路に設計検査を追加する。テストの対象は各 CI ジョブでビルドするモジュールに合わせる。 |

変更前後で `bash ha-tools/scripts/verification/java.sh --all` の結果を比較し、専用 MySQL と API 契約、画面回帰を追加確認する。永続データの移行は不要。切り戻す場合は同一版のアプリと共通ライブラリを一緒に戻す。

## レビュー対応

`2a2de195c` を基準に、各 Web アプリで Controller と Service の対応を検査し、複数の画面や操作を兼ねている Service を分割する。共通の業務処理は既存の ha-business の Service を再利用する。7 モジュールの本体・テストで ID とフィールドの名前、メソッドの順序をそろえ、ArchUnit と Checkstyle で再発を検出する。
