# #1367 変更と検証の記録

[受入条件](spec.md) と [実装計画](plan.md) に対応する。

- [x] AC-01 Git 管理対象のパスと本文を調査し、Entity、Mapper、呼び出し元と公開契約で分類
- [x] AC-01・03 DB、共通業務、メールと Java 呼び出し元の改名
- [x] AC-02 一般利用者 API のパスと JSON の変更、管理 SPA の追随、既存の画面 URL の維持
- [x] AC-01・04 用語規約、設計書、リンクと残存名の確認
- [x] AC-03・04 標準検証・専用 MySQL・E2E

## 判断基準

- `DASHBOARD_USER_INFO` から取得する登録者は一般利用者。健康情報 API、ファイル登録バッチ、管理サイトの一般利用者一覧・編集・登録数も対象は DashboardUser。回復時の部分取得は Entity と区別して DTO に置く。
- `ROOT_LOGIN_INFO` とその権限の照合対象は管理者本人。Entity は `rootLoginInfo`、認証用の AuthInfo は `rootAuthInfo`、権限との結合結果は `rootLoginWithRoles` とした。
- 管理者向けの一般利用者検索は DashboardUserListService、管理者本人の照会は RootUserQueryService。追加依頼の対象である一般利用者一覧・編集の AppUser を DashboardUser に統一した。TopApiController と TopApiService は全体集計と健康情報にも使うため共通名を維持し、一般利用者の集計対象を includeDashboardUserRegistrations、集計結果を dashboardUserRegistrations とした。

## クラスとファイル

各 Java 型は同名の .java に移動した。Service 行はインターフェースと Impl の両方を含む。内部型は外側のファイルを維持した。

| 対象 | 変更前 | 変更後 |
| --- | --- | --- |
| ha-db | RecoveryAccount | DashboardUserRecoveryInfo |
| ha-business | DashboardUserAccountService | DashboardUserService |
| ha-business | AccountRecoveryService | DashboardUserRecoveryService |
| ha-business | AccountRecoveryCreateService | DashboardUserRecoveryCreateService |
| ha-business | AccountRecoverySearchService | DashboardUserRecoverySearchService |
| ha-business | AccountRecoveryUpdateService | DashboardUserRecoveryUpdateService |
| ha-business | AccountRecoveryDeleteService | DashboardUserRecoveryDeleteService |
| ha-business | DashboardUserAccountServiceImplTest | DashboardUserServiceImplTest |
| ha-business | AccountRecoveryPersistenceTest | DashboardUserRecoveryPersistenceTest |
| ha-business | AccountRecoveryServiceTest | DashboardUserRecoveryServiceTest |
| ha-business・ha-api | BaseAppApiResponse.Account | BaseAppApiResponse.DashboardUserResponse |
| ha-root-api | AppUserListApiController | DashboardUserListApiController |
| ha-root-api | AppUserListApiRequest | DashboardUserListApiRequest |
| ha-root-api | AppUserListApiResponse | DashboardUserListApiResponse |
| ha-root-api | AppUserListApiResponse.AccountResponse | DashboardUserListApiResponse.DashboardUserResponse |
| ha-root-api | AppUserListApiService | DashboardUserListApiService |
| ha-root-api | AppUserEditApiController | DashboardUserEditApiController |
| ha-root-api | AppUserEditApiRequest | DashboardUserEditApiRequest |
| ha-root-api | AppUserEditApiResponse | DashboardUserEditApiResponse |
| ha-root-api | AppUserEditApiService | DashboardUserEditApiService |
| ha-root-api | AppUserEditApiControllerTest | DashboardUserEditApiControllerTest |
| ha-business | account-recovery-template.ftl | dashboard-user-recovery-template.ftl |
| ha-dashboard | layout/ui/account.html | layout/ui/dashboard-user.html |
| ha-docs 基本設計 | ログインとアカウント.md | ログインと利用者管理.md |
| ha-docs 詳細設計 | 設計書_1.4.アカウント登録・変更機能.md | 設計書_1.4.一般利用者登録・変更機能.md |
| ha-docs 詳細設計 | 設計書_5.3.1.アカウント情報一覧取得API.md | 設計書_5.3.1.一般利用者情報一覧取得API.md |
| ha-docs 詳細設計 | 設計書_5.3.2.アカウント情報編集API.md | 設計書_5.3.2.一般利用者情報編集API.md |
| ha-docs 詳細設計 | 設計書_5.9.3.Top情報アカウント情報取得API.md | 設計書_5.9.3.Top情報一般利用者情報取得API.md |

## ディレクトリ

| 起点 | 変更前 | 変更後 |
| --- | --- | --- |
| ha-dashboard/src/main/resources/templates | accountregist/ | dashboard-user/regist/ |
| 同上 | accountsetting/ | dashboard-user/setting/ |
| 同上 | accountrecovery/ | dashboard-user/recovery/ |
| ha-business の本体・テスト | jp/co/ha/business/appuser/ | jp/co/ha/business/dashboarduser/ |
| ha-root-api の本体・テスト | jp/co/ha/root/contents/appuser/ | jp/co/ha/root/contents/dashboarduser/ |
| ha-root-front/pages | account/ | dashboard-user/ |
| ha-docs/pages | healthinfoapp/dashboard/account/ | healthinfoapp/dashboard/dashboard-user/ |
| 同上 | root/api/account/ | root/api/dashboard-user/ |
| 同上 | root/api/top/account/ | root/api/top/dashboard-user/ |

## API の変更と維持する名前

| 対象 | 変更内容と確認結果 |
| --- | --- |
| `user`、`user_list`、`user_reg_graph_list` | 健康情報の所有者、一般利用者一覧、登録数の JSON キーを変更。Jackson の読み書きと管理 SPA での一覧・月別グラフの表示を確認。 |
| `/api/root/dashboard_user`、`/api/root/dashboard_user/{seq_user_id}`、`/api/root/top/dashboard_user` | 管理 API、認可設定、ページング、管理 SPA、OpenAPI、テスト資材を変更。管理者本人の `/api/root/user` と管理画面の `/account` は維持。 |
| `/accountregist`、`/accountsetting`、`/accountrecovery` 配下 | Dashboard の URL 26 件を変更前と比較。移動したビュー 9 件に対応する HTML とメール内の再設定リンクを確認。 |
| `front.account.page`、`LOGIN_ACCOUNT`、`ACCOUNT_*`、`account_recovery*` | 外部設定、既存の試行制限カウンター、エラー値、運用ログのイベント名。エラー識別子と DW コードは変更前と同じ組み合わせ。既存のエラー文言も維持。 |
| `isAccountNonExpired`、`isAccountNonLocked`、`mdi-account*`、AWS 関連 | Spring Security、アイコン、クラウド固有の名前。Track と計算 API の該当箇所も AWS 固有。 |
| 適用済み Flyway、DDL 資料、過去の計画・調査記録、命名規約の例 | DB 定義と履歴を保存。Git 管理パスで旧語を含むのは適用済みの V1.0.4__account_recovery.sql のみ。 |

DashboardUserInfoMapper の XML は DTO 型、resultMap ID と参照、検索・ロックの ID だけを変更。SQL 本文、トランザクション宣言、HTTP マッピング、JSON 注釈の値を変更前と比較した。旧回復 Mapper のログ抑制は現行の 4 Mapper に対応付けた。

### OpenAPI のクライアント生成に影響する変更

一覧・編集のタグを DashboardUser に変更した。パス確定後の仕様と比較し、タグ・操作名・型名とその参照だけを変更したことを確認した。変更した Java 23 ファイルでは HTTP メソッド、パス、パス変数、クエリ、JSON キーと書式の注釈が変更前と一致した。

| 対象 | 変更前 | 変更後 |
| --- | --- | --- |
| 一覧 | rootListAppUsers、RootAppUserListResponse、RootAppUser | rootListDashboardUsers、RootDashboardUserListResponse、RootDashboardUser |
| 編集 | rootEditAppUser、RootAppUserEditRequest | rootEditDashboardUser、RootDashboardUserEditRequest |
| Top の一般利用者登録数 | rootGetTopUsers、RootTopUsersResponse | rootGetTopDashboardUser、RootTopDashboardUserResponse |

## 検証

各ファイルは改名前後を 1 件とし、`git diff HEAD -M30%` で集計した。Java は通常の JUnit と integration タグの件数を分けた。行・分岐は JaCoCo、既知は SpotBugs の検出数を示す。

| モジュール | 変更ファイル | JUnit | 結合 | 行 | 分岐 | 既知 |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| ha-common | 5 | 215 | 0 | 90.75% | 86.24% | 8 |
| ha-db | 10 | 86 | 18 | 99.82% | 100% | 0 |
| ha-business | 51 | 294 | 11 | 91.37% | 95.17% | 24 |
| ha-api | 8 | 56 | 2 | 100% | 100% | 0 |
| ha-batch | 4 | 67 | 0 | 91.03% | 87.38% | 26 |
| ha-dashboard | 45 | 236 | 0 | 97.49% | 87.74% | 1 |
| ha-root-api | 33 | 147 | 0 | 97.04% | 86.84% | 40 |
| ha-root-front | 9 | — | — | — | — | — |
| ha-docs | 53 | — | — | — | — | — |
| ha-tools | 2 | — | — | — | — | — |
| ルート・.agents | 4 | — | — | — | — | — |
| 合計 | 224 | 1,101 | 31 | — | — | 99 |

- 全 7 モジュールでビルドと ArchUnit を含む JUnit に成功し、通常・結合とも失敗・スキップは 0 件。Checkstyle 指摘 0 件、SpotBugs 新規 0 件。全モジュールが JaCoCo の基準を満たした。
- 追加の API 変更前に実行した Dashboard の Playwright は Chromium・Firefox・WebKit と PC・タブレット・スマートフォン幅の全 9 組み合わせで各 14 件、計 126 件成功。レポートは `target/check1367/ha-dashboard/target/playwright.xml`。
- 初回の Dashboard の npm audit は Critical・High・Moderate・Low・Info 全て 0 件で終了コード 0。レポートは `target/verification/1367-dashboard-audit.json`。依存宣言やロックの変更なし。
- 管理 SPA はパス確定時にビルドと Playwright 7 件が成功。クラス名の変更後も ESLint、型検査、Vitest 173 件が成功。Vitest の行カバレッジは 84.28%、分岐は 82.44%。E2E はテスト用の管理 API 応答を使い、一般利用者一覧の取得・編集・再取得を確認。月の切り替え時の `top/dashboard_user?date=202402` と登録数の表示は Vitest で確認。
- 設計書はテスト 14 件と Nuxt 静的生成が成功。変更対象 Markdown のローカルリンク 1,921 件と生成された 6 ページの出力先を確認。健康情報 API と管理 API の OpenAPI で内部参照 212 件と設計書へのリンク 26 件も確認。管理画面と設計書サイトのビルド成果物で新しいパスを確認した。
- MySQL 9.7.4 の専用コンテナを使った結合テストと OpenAPI テストは計 31 件成功。初回に既存の出力で BaseApi の読み込みに失敗したため、検証用にソースを複製してビルドした。クラス名変更後の実行先は `target/classtest1367`。
- 旧名の可変応答に対する SpotBugs 指摘は、健康情報の所有者を不変の record にし、管理 API の 2 種類のリストを受け渡す際にコピーすることで解消した。該当する 6 件のみ既知一覧から削除した。JSON 往復とリスト変更の独立性をテストで確認した。
- Java の標準検証では新規テストのメソッド順を Checkstyle に合わせた。既存の ha-business/target で clean が失敗したため、同じソース、設定、検証スクリプトを複製して再実行した。クラス名変更後の全モジュールの実行先は `target/class1367`。レポートは同ディレクトリの各モジュールの target 以下にある。
- 実環境への配布、実メールの送信、本番 DB への接続は行っていない。管理 API の旧ドキュメントサイトには Authorization ヘッダーによる認証の説明が残っている。現行の [ログイン API](../../03_design/05_rootapi/設計書_5.1.1.ログインAPI.md) と実装は HTTP セッションを使う。認証方式の説明全体の改訂は今回の命名変更の対象外とした。
