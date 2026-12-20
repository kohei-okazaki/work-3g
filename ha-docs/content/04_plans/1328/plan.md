# #1328 実装・移行計画

本体の呼び出し元は HealthInfoMigrateWriter。ha-tools/other_tools/api/api.json は手動用の無署名例で、変更後は 401。現行の内部 HTTP で鍵を送信せず、時刻・メソッド・パスと送信バイト列に HMAC-SHA256 を適用する。対象利用者と明細は Batch が同じ抽出行から確定する。Track は独自の利用者台帳を持たない。鍵を持つ Batch と有効時間内の同一要求の再送を信頼する。通信の暗号化は別途必要。

1. Track と Java の実送信経路、ログ、失敗判定を更新する。認証失敗と不正入力の無書き込みをテストする。
2. Compose と ECS で専用鍵を共有する。Terraform 上は internal_app_client SG から受信し、追加 CIDR の既定値は空。Track と Batch の CloudWatch Logs 保持は各 1 日。公開 CIDR は空で運用する。
3. 事前に環境別 SecureString を登録し、ジョブを止めてタスク定義と両イメージを同時に切り替える。疎通確認後に再開する。復旧時は送信を停止し両者の整合した版と鍵に戻す。既存テーブルの移行は不要。AWS への適用・稼働確認は別作業。
