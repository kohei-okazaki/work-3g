# #1367 実装計画

1. [DB](../../../../ha-db/README.md) の DashboardUserInfoMapper が取得する部分列を DashboardUserRecoveryInfo に改名し、検索・ロックのメソッド、XML と契約テストを対応させる。SQL 本文は維持する。
2. 共通メール資材、業務層の DashboardUserService、DashboardUserRecoveryService と CRUD を変更し、Dashboard、API、Batch の利用箇所を追う。管理画面の一覧と集計も一般利用者が対象。管理者のセッションと認証では RootLoginInfo と認証用 DTO を区別する。
3. 一般利用者 API の JSON キーと URL を下表に合わせる。管理 SPA、ページングリンク、認可の対象パスを合わせて変更する。テンプレート名と URL を分け、Nuxt では移動元の URL を明示する。設定値、試行制限の保存値、回復 URL を維持する。
4. [機能一覧](../../03_design/機能一覧.md) と規約を更新する。移動前の参照を再検索し、[標準検証](../../../verification.md) と [MySQL 結合テスト](../../../../ha-db/coverage.md)、両画面の E2E を実行する。

各 Java モジュールを同じ版で再ビルドする。DB 移行や依存変更は不要。切り戻し時はアプリと同梱資材を一緒に旧版へ戻す。

## 一般利用者 API の変更

追加依頼で当初の互換性要件を変更した。次のパスと JSON キーを一括で切り替える。

| 対象 | 旧 | 新 |
| --- | --- | --- |
| 健康情報登録・照会の所有者 | `account` | `user` |
| 一般利用者一覧 | `GET /api/root/account` | `GET /api/root/dashboard_user` |
| 一覧の配列・ページング | `account_list`、`account?page=…` | `user_list`、`dashboard_user?page=…` |
| 一般利用者編集 | `PUT /api/root/account/{seq_user_id}` | `PUT /api/root/dashboard_user/{seq_user_id}` |
| 一般利用者登録数 | `GET /api/root/top/account` | `GET /api/root/top/dashboard_user` |
| Top 全体と登録数の配列 | `account_reg_graph_list` | `user_reg_graph_list` |

一般利用者は `/dashboard_user`、管理者本人は従来の `/user` を使う。照会には権限 01、編集には権限 02 と CSRF トークンを引き続き要求する。管理画面の URL は `/account` のまま。

旧 API との併用期間は設けない。健康情報 API とそのクライアント（Dashboard、Batch、外部利用者）、管理 API と管理 SPA はそれぞれ同時に切り替え、切り戻しも同じ単位で行う。OpenAPI から生成するクライアントでは健康情報の `User` と、次の管理 API の操作名・型名に対応させる。

## 管理 API のクラス名と変数名

一覧・編集は ha-root-api と ha-business の対象パッケージを `dashboarduser` に揃える。Top は全体・健康情報・一般利用者で同じ Controller と Service を共有する。一般利用者を集計するメソッドと変数に `dashboardUser` を使う。URL、JSON キー、認可条件は上記のまま維持する。

| 操作 | Java | OpenAPI 操作名 | OpenAPI 専用型 |
| --- | --- | --- | --- |
| 一覧 | DashboardUserListApiController | rootListDashboardUsers | RootDashboardUserListResponse、RootDashboardUser |
| 編集 | DashboardUserEditApiController | rootEditDashboardUser | RootDashboardUserEditRequest |
| Top の一般利用者登録数 | TopApiController.dashboardUserRegistrations | rootGetTopDashboardUser | RootTopDashboardUserResponse |
