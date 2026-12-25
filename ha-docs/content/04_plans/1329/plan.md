# #1329 認証方式の選定と移行計画

## 移行前の状態

[ログイン](../../03_design/05_rootapi/設計書_5.1.1.ログインAPI.md)で8時間の署名済み JWT を Authorization に返す。画面は `vuex` キーに ID・JWT・権限を保存し、各画面で Bearer ヘッダーを組み立てる。[ログアウトAPI](../../03_design/05_rootapi/設計書_5.1.2.ログアウトAPI.md)でブラウザーの値だけを初期化する。API は署名と期限を検証するが、認証主体には権限を設定していない。

お知らせ本文の HTML 表示は DOMPurify を通し、非対応環境では描画しない。この処理を維持する。Nuxt の静的生成設定に CSP はなく、配信先のレスポンスヘッダーはリポジトリから確定できない。Cookie 移行後もスクリプトから本人の権限で通信できるため、サニタイズと接続先の限定を継続する。

## 方式と制約

| 案 | 保存と失効 | 配布への影響 |
| --- | --- | --- |
| Spring Security のサーバーセッション | API だけに送る HttpOnly Cookie に識別子を格納。サーバーでログアウト時に破棄でき、ページ再読込時も認証状態を確認できる。 | 同一サイトの HTTPS 配下に SPA と API を配置する。単一プロセス内のセッションは再起動で消失し、複数台に拡張する前に共有方式の設計が必要。 |
| 短命 Bearer JWT をメモリで保持 | Web Storage に残らない。実行中の JavaScript から参照でき、失効を別途管理しない場合は期限まで有効。 | 異なるサイト間でも利用可能。再読み込みで再ログインが必要。 |

## 採用するセッション方式の API と画面

1. `GET /api/root/session` でログイン状態と、Spring Security が発行したマスク済み CSRF トークンを取得する。認証済みの場合のみ本人の ID と権限を返す。応答はキャッシュしない。
2. ログイン前の登録を含む POST・PUT・DELETE に `X-CSRF-TOKEN` を付ける。ログイン成功時はセッション ID を変更し、以前の CSRF トークンを無効にする。認証情報はレスポンス本文や Authorization に含めない。
3. Cookie はホスト限定、Path は `/api/root`、HttpOnly、SameSite=Lax、Secure を指定する。Secure を外すのはローカル HTTP のみ。認証から最長8時間に制限する。無操作の上限は既存の Dashboard と同じ30分とする。要求ごとに DB の有効な権限を確認し、パスワード変更も検知する。期限切れや無効なアカウントでは保護 API を拒否する。
4. 画面は専用の Axios クライアントで API を呼ぶ。再読込時やログイン成功後にセッションを確認する。未認証は 401、権限不足・CSRF 不一致は 403。ログアウトは CSRF 付き `POST /api/root/logout` でセッションを無効化し、Cookie を消す。通信失敗を失効成功と扱わない。
5. 認可は照会に 01、業務データの更新に 02 を要求する。自己編集での権限変更は 00 に限定する。メモ所有者と問い合わせの対応者は認証主体と照合する。公開登録の初期権限 01 は現行の [ROOT-FR-003](../../01_requirements/05_root/要件定義書.md) に従う。登録可能な利用者の業務上の範囲は別途確認する。一般の利用者が管理画面に到達できると、登録だけで照会可能になるため、配布前に到達範囲を確認する。

## 移行と検証

S3 に置く静的ファイルに認証情報を埋め込まない。[S3 のウェブサイトエンドポイント](https://docs.aws.amazon.com/AmazonS3/latest/userguide/WebsiteEndpoints.html)を直接使う HTTP 配信と、異なるサイトへの Cookie 送信を前提にしない。切替前にブラウザーから見た URL、TLS 終端、許可オリジン、API 台数、管理者権限を確認する。API と画面の切替を揃え、旧画面のキャッシュを更新して再ログインする。切り戻す場合も両方を揃え、旧 JWT が再び利用可能になる期間を避ける。DB 定義の変更や AWS への反映は行わない。

[配布手順](../../../../ha-infra/terraform/README.md) は `root_api_url` を案内しているが、確認した [dev の出力定義](../../../../ha-infra/terraform/01_applications/environments/dev/outputs.tf) には同名の出力がない。[公開 URL 取得コマンド](../../../../ha-infra/terraform/01_applications/modules/outputs.tf) が示す HTTP のタスク IP は配布用に使用できない。dev の静的生成では資格情報・クエリ・フラグメントを含まない `https://<API ホスト>/api/root/` を `API_BASE_URL` に設定し、API の `FRONT_URL` とブラウザーの画面オリジンを一致させる。配布前に同一サイトでの Cookie 送信、API からの Set-Cookie 転送とキャッシュ禁止、画面の CSP、SPA の直リンクを実環境で確認する。

認証フィルターを含む MockMvc、専用 MySQL、Vitest、Playwright で [受入条件](spec.md) を確認する。[Spring Security の CSRF 保護](https://docs.spring.io/spring-security/reference/servlet/exploits/csrf.html)と[ログアウト](https://docs.spring.io/spring-security/reference/servlet/authentication/logout.html)を参照する。
