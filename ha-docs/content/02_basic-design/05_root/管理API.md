# 管理API

ha-root-api は[管理画面](../05_root/管理画面.md)から管理者、業務データ、運用履歴を扱う。ROOT-FR-001〜027、ROOT-NFR-001〜005・007 が対象。ログアウトは画面で完結する。

## 認証と応答

監視用の GET `/actuator/health`（集約）、GET `/actuator/health/liveness`（死活）、ログイン、管理者登録は公開。[5.0 ヘルスチェックAPI](../../03_design/05_rootapi/設計書_5.0.ヘルスチェックAPI.md)は200・503を返し、[バッチ処理](../03_batch/バッチ処理.md)は死活の200かつ UP を正常とする。

業務パスは下表の先頭に `/api/root` を付ける。ログイン成功時に Authorization ヘッダーで8時間有効のJWTを返す。設定した管理画面オリジンにCORSを許可し、同ヘッダーを公開する。保護操作では署名・管理者ID・発行時刻・期限を検証し、サーバー側のログインセッションは作らない。

- 成功時は200。ログイン失敗は401、保護APIの認証不成立は403。フィルターで拒否した応答は業務エラーのJSON形式を保証しない。
- 業務入力の不正は400、システム異常は500を基本とする。エラー時は[ログとエラー通知](../../03_design/05_rootapi/設計書_5.13.管理APIのログとエラー通知.md)の経路がある。操作ごとの応答は [OpenAPI](../../03_design/05_rootapi/openapi.yaml) と各詳細設計に従う。
- 共通JWT検証だけではロール、メモ所有者、指定した対応者の本人性を保証しない。パスワード変更時の本人照合とは区別する。

## 操作と入出力

| 詳細設計 | メソッドとパス | 入力 → 結果・条件 |
| --- | --- | --- |
| [5.1 ログインAPI](../../03_design/05_rootapi/設計書_5.1.ログインAPI.md) | POST `/login` | 利用可能なログインIDとパスワードを照合し、成功時のみJWTを発行 |
| [5.2.1 登録](../../03_design/05_rootapi/設計書_5.2.1.管理者サイトユーザ登録API.md)・[編集](../../03_design/05_rootapi/設計書_5.2.2.管理者サイトユーザ編集API.md)・[取得](../../03_design/05_rootapi/設計書_5.2.3.管理者サイトユーザ取得API.md) | POST `/user`、PUT・GET `/user/{seq_login_id}` | 登録は[パスワードの保存と認証](../パスワードの保存と認証.md)に従い照会権限を付けてIDを返す。取得は状態・期限・備考・割当権限を返す。編集は存在確認後に権限を再構成。パスワード変更にはJWTの本人IDと現パスワードが必要 |
| [5.3.1 利用者一覧](../../03_design/05_rootapi/設計書_5.3.1.アカウント情報一覧取得API.md)・[編集](../../03_design/05_rootapi/設計書_5.3.2.アカウント情報編集API.md) | GET `/account`、PUT `/account/{seq_user_id}` | 有効利用者とファイル設定を取得。対象を確認しメールと期限を更新 |
| [5.4 API通信情報一覧取得API](../../03_design/05_rootapi/設計書_5.4.API通信情報一覧取得API.md) | GET `/apidata` | 取込済みの有効なAPI_LOGをページ取得 |
| [5.5.1 健康情報一覧](../../03_design/05_rootapi/設計書_5.5.1.健康情報一覧取得API.md)・[編集](../../03_design/05_rootapi/設計書_5.5.2.健康情報編集API.md) | GET `/healthinfo`、PUT `/healthinfo/{seq_health_info_id}` | 全利用者の有効な記録と区分を取得。編集は利用者と記録を照合し[共通業務](../07_common/共通業務.md)で再計算 |
| [5.6.1 お知らせ一覧](../../03_design/05_rootapi/設計書_5.6.1.お知らせ情報一覧取得API.md)・[登録](../../03_design/05_rootapi/設計書_5.6.2.お知らせ情報登録API.md)・[編集](../../03_design/05_rootapi/設計書_5.6.3.お知らせ情報編集API.md)・[削除](../../03_design/05_rootapi/設計書_5.6.4.お知らせ情報削除API.md) | GET・POST `/news`、PUT・DELETE `/news/{seq_news_info_id}` | 一覧は有効行とS3本文を合成。登録時は日付文字列・タイトル・タグ・本文を受け取る。編集時は既存タグを保持 |
| [5.7.1 メモ一覧](../../03_design/05_rootapi/設計書_5.7.1.メモ情報一覧取得API.md)・[登録](../../03_design/05_rootapi/設計書_5.7.2.メモ情報登録API.md)・[編集](../../03_design/05_rootapi/設計書_5.7.3.メモ情報編集API.md)・[削除](../../03_design/05_rootapi/設計書_5.7.4.メモ情報削除API.md) | GET・POST `/note`、PUT・DELETE `/note/{seq_root_user_note_info_id}` | 指定管理者の有効メモを件数と同じ範囲で検索。登録・編集は件名と本文が必須。件名はUTF-8で30バイトを超えると書き込まない |
| [5.8.1 権限](../../03_design/05_rootapi/設計書_5.8.1.権限マスタ一覧取得API.md)・[問い合わせ状態](../../03_design/05_rootapi/設計書_5.8.2.問い合わせステータスマスタ一覧取得API.md) | GET `/roles`、GET `/inquiry/status` | コードと名称を選択肢として返す |
| [5.9.1 Top](../../03_design/05_rootapi/設計書_5.9.1.Top情報取得API.md)・[健康情報](../../03_design/05_rootapi/設計書_5.9.2.Top情報健康情報取得API.md)・[アカウント](../../03_design/05_rootapi/設計書_5.9.3.Top情報アカウント情報取得API.md) | GET `/top`、GET `/top/healthinfo`、GET `/top/account` | 年月（省略時は当月）から有効行の日別登録件数を一括または個別取得。解釈できない月は400 |
| [5.10.1 問い合わせ一覧](../../03_design/05_rootapi/設計書_5.10.1.問い合わせ情報一覧取得API.md)・[更新](../../03_design/05_rootapi/設計書_5.10.2.問い合わせ情報編集API.md)・[通知](../../03_design/05_rootapi/設計書_5.10.3.問い合わせ情報通知API.md) | GET `/inquiry`、PUT `/inquiry/{seq_inquriy_mng_id}`、GET `/inquiry/notice` | 管理情報とS3本文を取得。有効な対象の状態と対応者を更新。状態は未対応・対応中・完了。通知の状態省略・不正時は未対応を集計 |
| [5.11 バッチ実行履歴一覧取得API](../../03_design/05_rootapi/設計書_5.11.バッチ実行履歴一覧取得API.md) | GET `/job` | 実行履歴をページ分割して引数を結合し、ページ内のジョブインスタンス単位で集約。総件数は実行単位。[OpenAPI](../../03_design/05_rootapi/openapi.yaml) の `rootGetJobs` を参照 |

## 本文の更新順と未確定事項

お知らせ登録はDB → S3、編集はS3の日付・タイトル・本文を更新しDB更新日時を維持する。削除はDBの論理削除 → S3削除 → Slack通知。メモ登録はS3 → DB、編集はDB → 同じS3キーへの上書き、削除はDBの論理削除と通知で本文を残す。部分失敗時の復旧と保持期間、ロールと所有者の強制範囲、発行済みJWTの即時失効は未確定。

[要件定義](../../01_requirements/05_root/要件定義書.md) · [認証設定](../../../../ha-root-api/src/main/java/jp/co/ha/root/config/WebSecurityConfig.java) · [実装とテスト](../../../../ha-root-api/README.md) · [データ管理](../08_database/データ管理.md) · [基本設計一覧](../README.md)
