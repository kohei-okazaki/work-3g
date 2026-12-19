# #1328 確認項目

- [x] AC-01/02 認証・入力境界、Python 品質検証
- [x] AC-01/03 Java 送信・ログ・失敗判定、全モジュール検証
- [x] AC-04 DynamoDB Local の登録・同一キー更新・不正入力
- [x] AC-01/03 ECS、IAM、Compose、設計と OpenAPI の整合

## 検証結果

- Python 3.14、Django 5.2.20、DRF 3.18.3。Ruff・整形・Django check と単体27件に成功。行・分岐の合計90%。dev/prd設定で未設定・空白・短い鍵を拒否し、DEBUG無効とINFOレベルを確認。
- Java 25、Spring Boot 4.2.0。local,ci-qualityの7モジュールで905件成功、スキップ0。BatchのJavadoc指摘を修正後、Batchと依存先604件、Checkstyle・SpotBugs・JaCoCoの再検証に成功。604件は905件の内数。
- JavaからループバックのDjangoへ実際に署名して送信し、HTTP 200と保存引数のID・小数・UTC時刻を確認。保存先はモック。別途、DynamoDB Local 3.3.0の結合4件に成功。
- Terraform 1.17.3、AWS Provider 6.75.0のアプリ基盤でfmt・初期化（backend無効）・validateに成功。Composeの展開で鍵の受け渡し先がBatchとTrackだけであることを確認。OpenAPIの参照と要求・応答例7件を照合。
- AWS環境への反映・接続は対象外。反映時は[移行計画](plan.md)に従い、SecureString、実効SG、ログ保持、署名付き連携を環境ごとに確認する。

## セキュリティレビュー

module モードで変更前の HEAD と修正後の Track、Batchからの送信、ログ、関連するECS設定を照合した。行番号は修正前。既存のログやテーブルの内容は対象外。

| 重要度 | 判定 | 根拠と影響 | 修正と確認 |
| --- | --- | --- | --- |
| 高 | 修正済み | ha_track/api/views.py:18 で到達可能な匿名要求も保存対象になっていた。 | AC-01。署名・時刻・Batch権限、対象利用者と明細の改変拒否を検証。 |
| 高 | 修正済み | ha_track/api/views.py:25 と ha-common の BaseApi.java:102、ApiLogComponent.java:168 で健康情報がログやSQSに残った。 | AC-03。正常時と失敗時のログ、キューの本文を検証。 |
| 中 | 修正済み | ha_track/api/serializers.py:7 の型変換と件数制限の不足により範囲外データや大量登録を受理した。 | AC-02。件数・容量・数値の境界と拒否時の無書き込みを検証。 |
| 中 | 修正済み | ha_track/api/views.py:59 で保存時の例外詳細を400応答に含めた。 | AC-03/04。中央の明細失敗時の500応答、後続処理、秘密情報の抑止を確認。 |
| 中 | 環境確認待ち | 内部HTTPでは本文が平文で、署名時刻の前後60秒以内に同じ署名済み要求を再送できる。 | 許可元と内部通信経路を実環境で確認する。回数制限はワーカー単位。 |
