# Vue 84 ページの移行前後の対応表

[受入条件](spec.md) · [移行方針](plan.md) · [ページ対応表](pages.md) · [Markdown 一覧とリンク](markdown.md) · [検証記録](tasks.md)

**既存の 84 URL はすべて維持する。** URL 列は現在と移行後で共通。先に既存ページから関連する Markdown 詳細へリンクし、文書を追加しても Vue ページを増やさない。表のリンクは現行ソースと設計の原本を指す。設計番号に対応するサイト内の遷移先は[移行方針](plan.md)の規則で決める。

| 主分類 | 件数 | 移行判断 |
| --- | ---: | --- |
| 記述 | 3 | 表・リストで表現可能。既存資料で代替できない部分だけを Markdown 化の候補とし、旧 URL から同じ本文を表示する。 |
| 重複 | 9 | 一覧・手順・計算式に重なりがある。原本に集約し、固有の展開操作・画像・リンクは Vue に残す。 |
| 動的 | 8 | 入力、検索、SQL 生成、リンク判定を Vue で維持する。 |
| 図表 | 57 | 処理フロー 55 件、時刻表 1 件、構成図 1 件。図と本文を相互参照できるようにする。 |
| 共通 | 7 | TOP とセクション入口 6 件。Phase 1 の Vue と共通レイアウトを継続する。 |

## 対応づけで注意する点

- [ナビゲーション](../../../lib/navigation.mjs)の 83 件と TOP を、全 `index.vue`、`definePageMeta`、生成ファイルに照合した。`dashboard-user` を含む 6 ファイルは公開 URL が `account`。大小文字、`calc_api`、`fileRegist`、`monthlySummary` などの表記も引き継ぐ。業務 API 自体のパスとは区別する。
- 主分類は 1 ページ 1 件。別途、[AppDocs](../../../components/AppDocs.vue) の **55 ページは 52 設計書と主題が重複**する。1.0・1.2・1.4 は各 2 URL に対応するため、一律に設計書の先頭へ転送すると個別の図や文脈が失われる。2.0・5.0 には Markdown の Mermaid がない。他の 50 設計書も、分岐・エラー・シェル・Java の区分や図の操作まで同等とは限らない。
- 例えば [Dashboard TOP](../../../pages/healthinfoapp/dashboard/top/index.vue) の図は最新 2 件の比較と 10 件のグラフを扱う。[設計 1.0](../../03_design/01_dashboard/設計書_1.0.ログイン機能.md)の前週・前月差や期間統計など、図だけでは伝わらない情報もある。[一般 API の IF 一覧](../../../pages/healthinfoapp/api/interface/index.vue) の 3 操作には [OpenAPI](../../03_design/02_api/openapi.yaml) の運動関連や集約ヘルスチェックが含まれない。[ライブラリ一覧](../../../pages/wiki/libraries/index.vue)の Nuxt 4.6.2・Vue 3.5.44 は現行ロックと異なる。転記値を移行元の基準にしない。
- 逆に、[問い合わせ 1.9](../../03_design/01_dashboard/設計書_1.9.問い合わせ機能.md)、[運動記録と分析 1.10](../../03_design/01_dashboard/設計書_1.10.運動記録と分析機能.md)、[運動記録API 2.3](../../03_design/02_api/設計書_2.3.運動記録API.md)、[パージ 3.10](../../03_design/03_batch/設計書_3.10.データパージバッチ.md)、[連携 6.0](../../03_design/06_trackapi/設計書_6.0.健康情報連携API.md) などは専用 Vue がない。掲載する Markdown の一覧は [265 件の調査](markdown.md)から作り、既存メニューで絞り込まない。

## TOP

| 移行前・後の URL | 現行 Vue（`pages/` 配下） | 主分類 | 移行後の表示と参照先 |
| --- | --- | --- | --- |
| `/` | TOP [index.vue](../../../pages/index.vue) | 共通 | TOP のカード、検索、ショートカットに掲載文書を加える |

## 健康管理 API

| 移行前・後の URL | 現行 Vue（`pages/` 配下） | 主分類 | 移行後の表示と参照先 |
| --- | --- | --- | --- |
| `/healthinfoapp/api` | 健康管理API [healthinfoapp/api/index.vue](../../../pages/healthinfoapp/api/index.vue) | 共通 | AppSectionIndex で関連文書も案内 |
| `/healthinfoapp/api/interface` | IF一覧 [healthinfoapp/api/interface/index.vue](../../../pages/healthinfoapp/api/interface/index.vue) | 重複 | IF 展開を維持し、[一般 API 契約](../../03_design/02_api/openapi.yaml)と項目を同期 |
| `/healthinfoapp/api/healthinfo/regist` | 健康情報登録API [healthinfoapp/api/healthinfo/regist/index.vue](../../../pages/healthinfoapp/api/healthinfo/regist/index.vue) | 図表 | フロー図を残し、設計 [2.1](../../03_design/02_api/設計書_2.1.健康情報登録API.md) へ |
| `/healthinfoapp/api/healthinfo/refer` | 健康情報照会API [healthinfoapp/api/healthinfo/refer/index.vue](../../../pages/healthinfoapp/api/healthinfo/refer/index.vue) | 図表 | フロー図を残し、設計 [2.2](../../03_design/02_api/設計書_2.2.健康情報照会API.md) へ |
| `/healthinfoapp/api/healthcheck` | ヘルスチェックAPI [healthinfoapp/api/healthcheck/index.vue](../../../pages/healthinfoapp/api/healthcheck/index.vue) | 図表 | 死活確認図を残し、設計 [2.0](../../03_design/02_api/設計書_2.0.ヘルスチェックAPI.md) へ |

## 健康管理 Dashboard

| 移行前・後の URL | 現行 Vue（`pages/` 配下） | 主分類 | 移行後の表示と参照先 |
| --- | --- | --- | --- |
| `/healthinfoapp/dashboard` | 健康管理Dashboard [healthinfoapp/dashboard/index.vue](../../../pages/healthinfoapp/dashboard/index.vue) | 共通 | AppSectionIndex で関連文書も案内 |
| `/healthinfoapp/dashboard/list` | 画面一覧 [healthinfoapp/dashboard/list/index.vue](../../../pages/healthinfoapp/dashboard/list/index.vue) | 重複 | 画面遷移と認証要否の展開を維持し、[機能一覧](../../03_design/機能一覧.md)へ接続 |
| `/healthinfoapp/dashboard/login` | ログイン [healthinfoapp/dashboard/login/index.vue](../../../pages/healthinfoapp/dashboard/login/index.vue) | 図表 | ログイン図を残し、設計 [1.0](../../03_design/01_dashboard/設計書_1.0.ログイン機能.md) へ |
| `/healthinfoapp/dashboard/top` | TOP [healthinfoapp/dashboard/top/index.vue](../../../pages/healthinfoapp/dashboard/top/index.vue) | 図表 | TOP・ログアウト図を残し、設計 [1.0](../../03_design/01_dashboard/設計書_1.0.ログイン機能.md) へ |
| `/healthinfoapp/dashboard/healthinfo/regist` | 健康情報登録 [healthinfoapp/dashboard/healthinfo/regist/index.vue](../../../pages/healthinfoapp/dashboard/healthinfo/regist/index.vue) | 図表 | フロー図を残し、設計 [1.1](../../03_design/01_dashboard/設計書_1.1.健康情報登録機能.md) へ |
| `/healthinfoapp/dashboard/healthinfo/refer` | 健康情報照会 [healthinfoapp/dashboard/healthinfo/refer/index.vue](../../../pages/healthinfoapp/dashboard/healthinfo/refer/index.vue) | 図表 | 検索・一覧図を残し、設計 [1.2](../../03_design/01_dashboard/設計書_1.2.健康情報照会機能.md) へ |
| `/healthinfoapp/dashboard/healthinfo/detail` | 健康情報詳細 [healthinfoapp/dashboard/healthinfo/detail/index.vue](../../../pages/healthinfoapp/dashboard/healthinfo/detail/index.vue) | 図表 | 詳細図を残し、設計 [1.2](../../03_design/01_dashboard/設計書_1.2.健康情報照会機能.md) へ |
| `/healthinfoapp/dashboard/healthinfo/fileRegist` | 健康情報一括登録 [healthinfoapp/dashboard/healthinfo/fileRegist/index.vue](../../../pages/healthinfoapp/dashboard/healthinfo/fileRegist/index.vue) | 図表 | フロー図を残し、設計 [1.3](../../03_design/01_dashboard/設計書_1.3.健康情報一括登録機能.md) へ |
| `/healthinfoapp/dashboard/account/regist` | 一般利用者登録 [healthinfoapp/dashboard/dashboard-user/regist/index.vue](../../../pages/healthinfoapp/dashboard/dashboard-user/regist/index.vue) | 図表 | 登録図を残し、設計 [1.4](../../03_design/01_dashboard/設計書_1.4.一般利用者登録・変更機能.md) へ |
| `/healthinfoapp/dashboard/account/setting` | 一般利用者設定 [healthinfoapp/dashboard/dashboard-user/setting/index.vue](../../../pages/healthinfoapp/dashboard/dashboard-user/setting/index.vue) | 図表 | 設定図を残し、設計 [1.4](../../03_design/01_dashboard/設計書_1.4.一般利用者登録・変更機能.md) へ |
| `/healthinfoapp/dashboard/account/password` | パスワード再設定 [healthinfoapp/dashboard/dashboard-user/password/index.vue](../../../pages/healthinfoapp/dashboard/dashboard-user/password/index.vue) | 図表 | フロー図を残し、設計 [1.7](../../03_design/01_dashboard/設計書_1.7.パスワード再設定機能.md) へ |
| `/healthinfoapp/dashboard/calorie` | カロリー計算 [healthinfoapp/dashboard/calorie/index.vue](../../../pages/healthinfoapp/dashboard/calorie/index.vue) | 図表 | フロー図を残し、設計 [1.5](../../03_design/01_dashboard/設計書_1.5.カロリー計算機能.md) へ |
| `/healthinfoapp/dashboard/breath` | 肺活量計算 [healthinfoapp/dashboard/breath/index.vue](../../../pages/healthinfoapp/dashboard/breath/index.vue) | 図表 | フロー図を残し、設計 [1.8](../../03_design/01_dashboard/設計書_1.8.肺活量計算機能.md) へ |
| `/healthinfoapp/dashboard/news` | お知らせ情報一覧 [healthinfoapp/dashboard/news/index.vue](../../../pages/healthinfoapp/dashboard/news/index.vue) | 図表 | フロー図を残し、設計 [1.6](../../03_design/01_dashboard/設計書_1.6.お知らせ一覧機能.md) へ |

## 健康管理バッチ

| 移行前・後の URL | 現行 Vue（`pages/` 配下） | 主分類 | 移行後の表示と参照先 |
| --- | --- | --- | --- |
| `/healthinfoapp/batch` | 健康管理バッチ [healthinfoapp/batch/index.vue](../../../pages/healthinfoapp/batch/index.vue) | 図表 | AppTimeChart の時刻と一覧への導線を維持 |
| `/healthinfoapp/batch/list` | バッチ一覧 [healthinfoapp/batch/list/index.vue](../../../pages/healthinfoapp/batch/list/index.vue) | 重複 | 起動時刻・引数・図へのリンクを残し、[バッチ処理](../../02_basic-design/03_batch/バッチ処理.md)と照合 |
| `/healthinfoapp/batch/healthinfo/regist` | 健康情報一括登録バッチ [healthinfoapp/batch/healthinfo/regist/index.vue](../../../pages/healthinfoapp/batch/healthinfo/regist/index.vue) | 図表 | シェル・Java の図を残し、設計 [3.0](../../03_design/03_batch/設計書_3.0.健康情報登録バッチ.md) へ |
| `/healthinfoapp/batch/healthinfo/monthlySummary` | 月次健康情報集計バッチ [healthinfoapp/batch/healthinfo/monthlySummary/index.vue](../../../pages/healthinfoapp/batch/healthinfo/monthlySummary/index.vue) | 図表 | シェル・Java の図を残し、設計 [3.2](../../03_design/03_batch/設計書_3.2.月次健康情報集計バッチ.md) へ |
| `/healthinfoapp/batch/healthcheck` | ヘルスチェックバッチ [healthinfoapp/batch/healthcheck/index.vue](../../../pages/healthinfoapp/batch/healthcheck/index.vue) | 図表 | シェル・Java の図を残し、設計 [3.1](../../03_design/03_batch/設計書_3.1.ヘルスチェックバッチ.md) へ |
| `/healthinfoapp/batch/healthinfo/migrate` | 健康情報連携バッチ [healthinfoapp/batch/healthinfo/migrate/index.vue](../../../pages/healthinfoapp/batch/healthinfo/migrate/index.vue) | 図表 | シェル・Java の図を残し、設計 [3.3](../../03_design/03_batch/設計書_3.3.健康情報連携バッチ.md) へ |
| `/healthinfoapp/batch/sqs/import` | AWS SQS取込バッチ [healthinfoapp/batch/sqs/import/index.vue](../../../pages/healthinfoapp/batch/sqs/import/index.vue) | 図表 | シェル・Java の図を残し、設計 [3.4](../../03_design/03_batch/設計書_3.4.AWS%20SQS取込バッチ.md) へ |
| `/healthinfoapp/batch/daily/jobset` | 日次データ分析連携JobSet [healthinfoapp/batch/daily/jobset/index.vue](../../../pages/healthinfoapp/batch/daily/jobset/index.vue) | 図表 | JobSet 図を残し、設計 [3.5](../../03_design/03_batch/設計書_3.5.日次データ分析連携JobSet.md) へ |
| `/healthinfoapp/batch/daily/healthinfo` | 日次健康情報データ分析連携バッチ [healthinfoapp/batch/daily/healthinfo/index.vue](../../../pages/healthinfoapp/batch/daily/healthinfo/index.vue) | 図表 | シェル・Java の図を残し、設計 [3.6](../../03_design/03_batch/設計書_3.6.日次健康情報データ分析連携バッチ.md) へ |
| `/healthinfoapp/batch/daily/user` | 日次ユーザ情報データ分析連携バッチ [healthinfoapp/batch/daily/user/index.vue](../../../pages/healthinfoapp/batch/daily/user/index.vue) | 図表 | シェル・Java の図を残し、設計 [3.7](../../03_design/03_batch/設計書_3.7.日次ユーザ情報データ分析連携バッチ.md) へ |
| `/healthinfoapp/batch/daily/api_log` | 日次API通信ログデータ分析連携バッチ [healthinfoapp/batch/daily/api_log/index.vue](../../../pages/healthinfoapp/batch/daily/api_log/index.vue) | 図表 | シェル・Java の図を残し、設計 [3.8](../../03_design/03_batch/設計書_3.8.日次API通信ログデータ分析連携バッチ.md) へ |
| `/healthinfoapp/batch/daily/batch_log` | 日次バッチ実行ログデータ分析連携バッチ [healthinfoapp/batch/daily/batch_log/index.vue](../../../pages/healthinfoapp/batch/daily/batch_log/index.vue) | 図表 | シェル・Java の図を残し、設計 [3.9](../../03_design/03_batch/設計書_3.9.日次バッチ実行ログデータ分析連携バッチ.md) へ |

## 健康情報計算 API

| 移行前・後の URL | 現行 Vue（`pages/` 配下） | 主分類 | 移行後の表示と参照先 |
| --- | --- | --- | --- |
| `/calc_api` | 健康情報計算API [calc_api/index.vue](../../../pages/calc_api/index.vue) | 共通 | AppSectionIndex で関連文書も案内 |
| `/calc_api/interface` | IF一覧 [calc_api/interface/index.vue](../../../pages/calc_api/interface/index.vue) | 重複 | IF 展開を維持し、[計算 API 契約](../../03_design/04_calcapi/openapi.yaml)と項目を同期 |
| `/calc_api/basic` | 基礎健康情報計算API [calc_api/basic/index.vue](../../../pages/calc_api/basic/index.vue) | 図表 | フロー図を残し、設計 [4.2](../../03_design/04_calcapi/設計書_4.2.基礎健康情報計算API.md) へ |
| `/calc_api/calorie` | カロリー計算API [calc_api/calorie/index.vue](../../../pages/calc_api/calorie/index.vue) | 図表 | フロー図を残し、設計 [4.3](../../03_design/04_calcapi/設計書_4.3.カロリー計算API.md) へ |
| `/calc_api/breath_capacity` | 肺活量計算API [calc_api/breath_capacity/index.vue](../../../pages/calc_api/breath_capacity/index.vue) | 図表 | フロー図を残し、設計 [4.4](../../03_design/04_calcapi/設計書_4.4.肺活量計算API.md) へ |

## 管理者サイト用 API

| 移行前・後の URL | 現行 Vue（`pages/` 配下） | 主分類 | 移行後の表示と参照先 |
| --- | --- | --- | --- |
| `/root/api` | 管理者サイト用API [root/api/index.vue](../../../pages/root/api/index.vue) | 共通 | AppSectionIndex で関連文書も案内 |
| `/root/api/interface` | IF一覧 [root/api/interface/index.vue](../../../pages/root/api/interface/index.vue) | 重複 | IF 展開を維持し、[管理 API 契約](../../03_design/05_rootapi/openapi.yaml)と項目を同期 |
| `/root/api/healthcheck` | ヘルスチェックAPI [root/api/healthcheck/index.vue](../../../pages/root/api/healthcheck/index.vue) | 図表 | 死活確認図を残し、設計 [5.0](../../03_design/05_rootapi/設計書_5.0.ヘルスチェックAPI.md) へ |
| `/root/api/login` | ログインAPI [root/api/login/index.vue](../../../pages/root/api/login/index.vue) | 図表 | フロー図を残し、設計 [5.1](../../03_design/05_rootapi/設計書_5.1.ログインAPI.md) へ |
| `/root/api/top` | Top情報取得API [root/api/top/index.vue](../../../pages/root/api/top/index.vue) | 図表 | フロー図を残し、設計 [5.9.1](../../03_design/05_rootapi/設計書_5.9.1.Top情報取得API.md) へ |
| `/root/api/top/healthinfo` | Top情報(健康情報)取得API [root/api/top/healthinfo/index.vue](../../../pages/root/api/top/healthinfo/index.vue) | 図表 | フロー図を残し、設計 [5.9.2](../../03_design/05_rootapi/設計書_5.9.2.Top情報健康情報取得API.md) へ |
| `/root/api/top/account` | Top情報(一般利用者情報)取得API [root/api/top/dashboard-user/index.vue](../../../pages/root/api/top/dashboard-user/index.vue) | 図表 | フロー図を残し、設計 [5.9.3](../../03_design/05_rootapi/設計書_5.9.3.Top情報一般利用者情報取得API.md) へ |
| `/root/api/user` | 管理ユーザ取得API [root/api/user/index.vue](../../../pages/root/api/user/index.vue) | 図表 | フロー図を残し、設計 [5.2.3](../../03_design/05_rootapi/設計書_5.2.3.管理者サイトユーザ取得API.md) へ |
| `/root/api/user/entry` | 管理ユーザ作成API [root/api/user/entry/index.vue](../../../pages/root/api/user/entry/index.vue) | 図表 | フロー図を残し、設計 [5.2.1](../../03_design/05_rootapi/設計書_5.2.1.管理者サイトユーザ登録API.md) へ |
| `/root/api/user/edit` | 管理ユーザ編集API [root/api/user/edit/index.vue](../../../pages/root/api/user/edit/index.vue) | 図表 | フロー図を残し、設計 [5.2.2](../../03_design/05_rootapi/設計書_5.2.2.管理者サイトユーザ編集API.md) へ |
| `/root/api/account` | 一般利用者情報一覧取得API [root/api/dashboard-user/index.vue](../../../pages/root/api/dashboard-user/index.vue) | 図表 | フロー図を残し、設計 [5.3.1](../../03_design/05_rootapi/設計書_5.3.1.一般利用者情報一覧取得API.md) へ |
| `/root/api/account/edit` | 一般利用者情報編集API [root/api/dashboard-user/edit/index.vue](../../../pages/root/api/dashboard-user/edit/index.vue) | 図表 | フロー図を残し、設計 [5.3.2](../../03_design/05_rootapi/設計書_5.3.2.一般利用者情報編集API.md) へ |
| `/root/api/apidata` | API通信ログ一覧取得API [root/api/apidata/index.vue](../../../pages/root/api/apidata/index.vue) | 図表 | フロー図を残し、設計 [5.4](../../03_design/05_rootapi/設計書_5.4.API通信情報一覧取得API.md) へ |
| `/root/api/healthinfo` | 健康情報一覧取得API [root/api/healthinfo/index.vue](../../../pages/root/api/healthinfo/index.vue) | 図表 | フロー図を残し、設計 [5.5.1](../../03_design/05_rootapi/設計書_5.5.1.健康情報一覧取得API.md) へ |
| `/root/api/healthinfo/edit` | 健康情報編集API [root/api/healthinfo/edit/index.vue](../../../pages/root/api/healthinfo/edit/index.vue) | 図表 | フロー図を残し、設計 [5.5.2](../../03_design/05_rootapi/設計書_5.5.2.健康情報編集API.md) へ |
| `/root/api/news` | お知らせ情報一覧取得API [root/api/news/index.vue](../../../pages/root/api/news/index.vue) | 図表 | フロー図を残し、設計 [5.6.1](../../03_design/05_rootapi/設計書_5.6.1.お知らせ情報一覧取得API.md) へ |
| `/root/api/news/entry` | お知らせ情報登録API [root/api/news/entry/index.vue](../../../pages/root/api/news/entry/index.vue) | 図表 | フロー図を残し、設計 [5.6.2](../../03_design/05_rootapi/設計書_5.6.2.お知らせ情報登録API.md) へ |
| `/root/api/news/edit` | お知らせ情報編集API [root/api/news/edit/index.vue](../../../pages/root/api/news/edit/index.vue) | 図表 | フロー図を残し、設計 [5.6.3](../../03_design/05_rootapi/設計書_5.6.3.お知らせ情報編集API.md) へ |
| `/root/api/news/delete` | お知らせ情報削除API [root/api/news/delete/index.vue](../../../pages/root/api/news/delete/index.vue) | 図表 | フロー図を残し、設計 [5.6.4](../../03_design/05_rootapi/設計書_5.6.4.お知らせ情報削除API.md) へ |
| `/root/api/note` | メモ情報一覧取得API [root/api/note/index.vue](../../../pages/root/api/note/index.vue) | 図表 | フロー図を残し、設計 [5.7.1](../../03_design/05_rootapi/設計書_5.7.1.メモ情報一覧取得API.md) へ |
| `/root/api/note/entry` | メモ情報登録API [root/api/note/entry/index.vue](../../../pages/root/api/note/entry/index.vue) | 図表 | フロー図を残し、設計 [5.7.2](../../03_design/05_rootapi/設計書_5.7.2.メモ情報登録API.md) へ |
| `/root/api/note/edit` | メモ情報編集API [root/api/note/edit/index.vue](../../../pages/root/api/note/edit/index.vue) | 図表 | フロー図を残し、設計 [5.7.3](../../03_design/05_rootapi/設計書_5.7.3.メモ情報編集API.md) へ |
| `/root/api/note/delete` | メモ情報削除API [root/api/note/delete/index.vue](../../../pages/root/api/note/delete/index.vue) | 図表 | フロー図を残し、設計 [5.7.4](../../03_design/05_rootapi/設計書_5.7.4.メモ情報削除API.md) へ |
| `/root/api/roles` | 権限マスタ一覧取得API [root/api/roles/index.vue](../../../pages/root/api/roles/index.vue) | 図表 | フロー図を残し、設計 [5.8.1](../../03_design/05_rootapi/設計書_5.8.1.権限マスタ一覧取得API.md) へ |
| `/root/api/inquiry` | 問い合わせ情報一覧取得API [root/api/inquiry/index.vue](../../../pages/root/api/inquiry/index.vue) | 図表 | フロー図を残し、設計 [5.10.1](../../03_design/05_rootapi/設計書_5.10.1.問い合わせ情報一覧取得API.md) へ |
| `/root/api/inquiry/edit` | 問い合わせ情報編集API [root/api/inquiry/edit/index.vue](../../../pages/root/api/inquiry/edit/index.vue) | 図表 | フロー図を残し、設計 [5.10.2](../../03_design/05_rootapi/設計書_5.10.2.問い合わせ情報編集API.md) へ |
| `/root/api/inquiry/status` | 問い合わせステータスマスタ一覧取得API [root/api/inquiry/status/index.vue](../../../pages/root/api/inquiry/status/index.vue) | 図表 | フロー図を残し、設計 [5.8.2](../../03_design/05_rootapi/設計書_5.8.2.問い合わせステータスマスタ一覧取得API.md) へ |
| `/root/api/inquiry/notice` | 問い合わせ情報通知API [root/api/inquiry/notice/index.vue](../../../pages/root/api/inquiry/notice/index.vue) | 図表 | フロー図を残し、設計 [5.10.3](../../03_design/05_rootapi/設計書_5.10.3.問い合わせ情報通知API.md) へ |
| `/root/api/job` | Job履歴情報一覧取得API [root/api/job/index.vue](../../../pages/root/api/job/index.vue) | 図表 | フロー図を残し、設計 [5.11](../../03_design/05_rootapi/設計書_5.11.バッチ実行履歴一覧取得API.md) へ |

## 開発用リンク

| 移行前・後の URL | 現行 Vue（`pages/` 配下） | 主分類 | 移行後の表示と参照先 |
| --- | --- | --- | --- |
| `/developlink` | 開発用リンク [developlink/index.vue](../../../pages/developlink/index.vue) | 動的 | 環境別のグループと URL 判定、別タブ表示を保持 |

## DB

| 移行前・後の URL | 現行 Vue（`pages/` 配下） | 主分類 | 移行後の表示と参照先 |
| --- | --- | --- | --- |
| `/db` | DB [db/index.vue](../../../pages/db/index.vue) | 共通 | AppSectionIndex で関連文書も案内 |
| `/db/tables` | テーブル一覧 [db/tables/index.vue](../../../pages/db/tables/index.vue) | 動的 | [DB 定義](../../../db/DB.xlsx)由来の表・列・キー表示と絞り込みを保持。表内の縦スクロール時も列見出しを固定 |
| `/db/addColumn` | カラム追加 [db/addColumn/index.vue](../../../pages/db/addColumn/index.vue) | 動的 | 列選択と型・サイズ入力、ADD の SQL 生成を保持 |
| `/db/modColumn` | カラム変更 [db/modColumn/index.vue](../../../pages/db/modColumn/index.vue) | 動的 | テーブル選択・新旧列名入力と変更用 SQL の生成を保持 |
| `/db/dropColumn` | カラム削除 [db/dropColumn/index.vue](../../../pages/db/dropColumn/index.vue) | 動的 | 列の選択、削除用 SQL の生成を保持 |
| `/db/select` | 検索 [db/select/index.vue](../../../pages/db/select/index.vue) | 動的 | 条件入力、SELECT 生成を保持 |
| `/db/update` | 更新 [db/update/index.vue](../../../pages/db/update/index.vue) | 動的 | 更新値・条件入力、UPDATE 生成を保持 |

## Wiki

| 移行前・後の URL | 現行 Vue（`pages/` 配下） | 主分類 | 移行後の表示と参照先 |
| --- | --- | --- | --- |
| `/wiki` | Wiki [wiki/index.vue](../../../pages/wiki/index.vue) | 共通 | AppSectionIndex で関連文書も案内 |
| `/wiki/project` | プロジェクト構成 [wiki/project/index.vue](../../../pages/wiki/project/index.vue) | 図表 | [構成](../../../../ARCHITECTURE.md)と重なる説明を集約し、依存図・画像と表を残す |
| `/wiki/libraries` | ライブラリ一覧 [wiki/libraries/index.vue](../../../pages/wiki/libraries/index.vue) | 記述 | モジュール別の表。依存宣言から版を確認し、固定値の転記を解消してから移す |
| `/wiki/errorcode` | エラーコード一覧 [wiki/errorcode/index.vue](../../../pages/wiki/errorcode/index.vue) | 動的 | メッセージの安全な整形と表の絞り込みを保持。表内の縦スクロール時も列見出しを固定 |
| `/wiki/dockerEnv` | Docker環境構築手順 [wiki/dockerEnv/index.vue](../../../pages/wiki/dockerEnv/index.vue) | 重複 | [開発手順](../../../../ha-tools/docker/README.md)へ誘導。固有の画像・折りたたみ手順を保持 |
| `/wiki/localEnv` | ローカル環境構築手順 [wiki/localEnv/index.vue](../../../pages/wiki/localEnv/index.vue) | 記述 | セットアップ・ビルドへの 2 リンクを案内する短い文書の候補 |
| `/wiki/localBuild` | ローカル環境ビルド手順 [wiki/localBuild/index.vue](../../../pages/wiki/localBuild/index.vue) | 重複 | [開発手順](../../../../ha-tools/docker/README.md)と [HA Docs](../../../README.md) に手順を集約し、コマンドへの導線を維持 |
| `/wiki/dbMod` | DB変更手順 [wiki/dbMod/index.vue](../../../pages/wiki/dbMod/index.vue) | 重複 | [DB 規約](../../../../.agents/guidelines/database.md)と [検証手順](../../../../ha-db/coverage.md)を参照。手順の展開と既存テストを維持 |
| `/wiki/dest` | 接続先一覧 [wiki/dest/index.vue](../../../pages/wiki/dest/index.vue) | 記述 | 環境別の定義リスト。接続先の掲載可否を確認するまで転記・検索拡大を保留 |
| `/wiki/healthinfoCalc` | 健康情報計算方法 [wiki/healthinfoCalc/index.vue](../../../pages/wiki/healthinfoCalc/index.vue) | 重複 | [健康指標の計算](../../02_basic-design/04_calc_api/健康指標の計算.md)を参照し、式別の展開・安全な整形を保持 |
