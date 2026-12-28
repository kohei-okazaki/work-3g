# Javaモジュールのセキュリティ対応

調査日 2026-12-05 JST。対象は `feature/version1.0.0` の `49bf79a92` を基準とした作業ツリー。対象モジュールは `ha-pom`、`ha-root`、`ha-dashboard`、`ha-api`、`ha-batch`、`ha-business`、`ha-common`、`ha-db`。

## 確認結果

P0は先行して対処する項目、P1は次に対処する項目。優先度はコードから判断した暫定値。悪用の有無と稼働環境からの到達性は未確認。

| ID | 優先度 | 確認したリスクと根拠 |
| --- | --- | --- |
| SEC-01 | P0 | 調査時は、メールによる本人確認がパスワード更新まで引き継がれず、更新と回復トークンの消費が別処理だった。これにより正規の本人確認を欠いたアカウント更新が生じ得た。回復状態の照合とパスワード更新の実装、稼働環境の切替条件は設計書とタスク一覧を参照。 [パスワード再設定機能設計書](../../03_design/01_dashboard/設計書_1.7.パスワード再設定機能.md)・[対応タスク](tasks.md) |
| SEC-02 | P0 | 管理者サイトの利用者登録は認証不要で、照会権限が付く。管理 API の Bearer 認証は権限を設定せず、保護対象にログイン済みかどうかだけを要求する。照会権限の利用者が、他の管理者アカウントの権限・パスワードや利用者データを変更し得る。 [WebSecurityConfig](https://github.com/kohei-okazaki/work-3g/blob/49bf79a92f0e495bf5a931421f9952bb5bf14219/ha-root/src/main/java/jp/co/ha/root/config/WebSecurityConfig.java#L70-L73)・[JWTAuthorizationFilter](https://github.com/kohei-okazaki/work-3g/blob/49bf79a92f0e495bf5a931421f9952bb5bf14219/ha-root/src/main/java/jp/co/ha/root/config/JWTAuthorizationFilter.java#L95-L108)・[UserEditApiController](https://github.com/kohei-okazaki/work-3g/blob/49bf79a92f0e495bf5a931421f9952bb5bf14219/ha-root/src/main/java/jp/co/ha/root/contents/user/controller/UserEditApiController.java#L91) |
| SEC-03 | P0 | 過去のログに資格情報が記録された期間と、閲覧可能だった範囲は未確認。管理 API はリクエスト DTO を汎用のログ処理に渡しているため、監査に必要な出力項目の明示と、共通 API 通信ログ・例外・外部通知の点検が残る。リポジトリの ECS 定義では管理 API に `awslogs` を設定している。 [RootApiAspect](https://github.com/kohei-okazaki/work-3g/blob/49bf79a92f0e495bf5a931421f9952bb5bf14219/ha-root/src/main/java/jp/co/ha/root/config/RootApiAspect.java#L39)・[ECS定義](https://github.com/kohei-okazaki/work-3g/blob/49bf79a92f0e495bf5a931421f9952bb5bf14219/ha-infra/terraform/01_applications/modules/ecs.tf#L283) |
| SEC-04 | P1 | お知らせの本文は管理 API から書き込み、S3から読み出して、ダッシュボードで `th:utext` によりHTMLとして表示する。サーバー側でHTMLを無害化する処理がなく、保存型XSSの経路がある。 [NewsServiceImpl](https://github.com/kohei-okazaki/work-3g/blob/49bf79a92f0e495bf5a931421f9952bb5bf14219/ha-root/src/main/java/jp/co/ha/root/contents/news/service/NewsServiceImpl.java#L65)・[NewsComponent](https://github.com/kohei-okazaki/work-3g/blob/49bf79a92f0e495bf5a931421f9952bb5bf14219/ha-business/src/main/java/jp/co/ha/business/component/NewsComponent.java#L103)・[お知らせテンプレート](https://github.com/kohei-okazaki/work-3g/blob/49bf79a92f0e495bf5a931421f9952bb5bf14219/ha-dashboard/src/main/resources/templates/news/list.html#L37) |
| SEC-05 | P1 | 管理 API の利用者一覧が利用者の API キーを返し、管理画面にも表示する。発行時にキーをパスワードと時刻から生成し、DBの値を健康情報 API の認証にそのまま使用する。キーが漏えいすると、その利用者の健康情報の参照・登録に使われ得る。 [AppUserServiceImpl](https://github.com/kohei-okazaki/work-3g/blob/49bf79a92f0e495bf5a931421f9952bb5bf14219/ha-root/src/main/java/jp/co/ha/root/contents/appuser/service/AppUserServiceImpl.java#L42)・[一覧レスポンス](https://github.com/kohei-okazaki/work-3g/blob/49bf79a92f0e495bf5a931421f9952bb5bf14219/ha-root/src/main/java/jp/co/ha/root/contents/appuser/response/AppUserListApiResponse.java#L71)・[UserComponent](https://github.com/kohei-okazaki/work-3g/blob/49bf79a92f0e495bf5a931421f9952bb5bf14219/ha-business/src/main/java/jp/co/ha/business/component/UserComponent.java#L295)・[CommonService](https://github.com/kohei-okazaki/work-3g/blob/49bf79a92f0e495bf5a931421f9952bb5bf14219/ha-business/src/main/java/jp/co/ha/business/api/healthinfoapp/service/CommonService.java#L43) |
| SEC-06 | P1 | 調査時は管理者と一般ユーザのパスワードをSHA-256で1回だけハッシュ化していた。保存値が流出した場合の推測コストを引き上げるため、[#1279](../1279/spec.md) で両者を共通のBCrypt方式へ切り替える。 |
| SEC-07 | P1 | Cookieセッションを使うダッシュボードでCSRF保護を無効化し、GETによるログアウトも許可している。ブラウザーがCookieを送る状況では、意図しない更新やログアウトが生じ得る。 [CSRF設定](https://github.com/kohei-okazaki/work-3g/blob/49bf79a92f0e495bf5a931421f9952bb5bf14219/ha-dashboard/src/main/java/jp/co/ha/dashboard/config/DashboardConfig.java#L87)・[ログアウト設定](https://github.com/kohei-okazaki/work-3g/blob/49bf79a92f0e495bf5a931421f9952bb5bf14219/ha-dashboard/src/main/java/jp/co/ha/dashboard/config/DashboardConfig.java#L98) |
| SEC-08 | P1 | 管理 API は署名済みJWTの主体を認証済みとして扱い、リクエスト時にアカウント状態を照合しない。発行済みのJWTを、アカウント停止やパスワード変更後も有効期限まで受け入れ得る。 [JWTAuthenticationFilter](https://github.com/kohei-okazaki/work-3g/blob/49bf79a92f0e495bf5a931421f9952bb5bf14219/ha-root/src/main/java/jp/co/ha/root/config/JWTAuthenticationFilter.java)・[JWTAuthorizationFilter](https://github.com/kohei-okazaki/work-3g/blob/49bf79a92f0e495bf5a931421f9952bb5bf14219/ha-root/src/main/java/jp/co/ha/root/config/JWTAuthorizationFilter.java#L95-L108) |
| SEC-09 | P1・環境条件あり | 解決済みの `tomcat-embed-core:11.0.27` は、CVE-2026-116830（HTTP/2のDoS）やCVE-2026-116600（OWB連携時のWebSocketのDoS）などの公開影響範囲に入る。両件の修正版は11.0.29。稼働環境での実際のコネクタ・連携設定と到達性は未確認。 [Apache Tomcat 11のセキュリティ情報](https://tomcat.apache.org/security-11.html#Fixed_in_Apache_Tomcat_11.0.29) |

管理者の公開登録、利用者一覧の `api_key`、再設定の入力画面のみでのトークン検証、お知らせ本文のHTML表示は既存設計にも記載がある。修正に合わせて管理・健康情報 API の契約、ダッシュボードの画面設計、利用者向けの移行手順を更新する。 [管理 API OpenAPI](../../03_design/05_rootapi/openapi.yaml)・[健康情報 API OpenAPI](../../03_design/02_api/openapi.yaml)・[再設定設計](../../03_design/01_dashboard/設計書_1.7.パスワード再設定機能.md)・[お知らせ設計](../../03_design/01_dashboard/設計書_1.6.お知らせ一覧機能.md)

## 受入条件

| 条件 | 対応 | 確認できる状態 |
| --- | --- | --- |
| AC-01 | SEC-01 | 正規の回復メールで対象アカウントを1回だけ更新できる。本人確認なし、対象やセッションの不一致、期限切れ、使用済みの回復情報ではDBが変わらない。同時実行でも成功は1件。登録の有無で受付応答が変わらず、再設定画面やログにパスワードを返さない。 |
| AC-02 | SEC-02 | 保護対象で未認証は401、権限不足は403。照会権限は許可した読取だけ可能。管理者の追加・権限変更は承認された管理者だけが実行でき、拒否時はDB・S3・外部通知に副作用がない。 |
| AC-03 | SEC-03 | 過去ログの調査結果と影響範囲が記録され、影響が確認された資格情報の失効・再発行が完了している。共通 API 通信ログ・例外・外部通知に資格情報が含まれず、監査ログで認証失敗、権限拒否、資格情報の変更を追跡できる。 |
| AC-04 | SEC-04 | 新規・編集・既存のお知らせで許可した書式は使え、ブラウザーで能動的なHTMLが実行されない。 |
| AC-05 | SEC-05 | 管理側の一覧に完全なキーが出ず、キー変更後は新しいキーだけが対象利用者と許可操作に使える。対象不一致・失効時は健康情報の参照・更新を拒否する。 |
| AC-06 | SEC-06 | 新規・変更・再設定の保存値がバージョン付きの適応型パスワードハッシュになる。旧SHA-256形式での認証を拒否し、移行処理を設けない。認証失敗時に保存値を変更しない。 |
| AC-07 | SEC-07 | ログイン・更新・ログアウトで所定のCSRF検証が働く。有効なトークン付きフォーム・AJAX・ファイル送信が動作し、不正・未指定時は更新・メール送信・S3保存を行わない。GETではセッションを破棄しない。 |
| AC-08 | SEC-08 | 署名不正・期限切れ・失効済み・停止済みアカウントのJWTは401。権限変更は次の保護対象リクエストから反映され、認証エラーが500にならない。 |
| AC-09 | SEC-09 | 提供用成果物のTomcatが該当CVEの修正版に揃う。全Javaモジュールの解決済み依存関係を、日時とデータソースが分かる形で継続照合できる。 |
