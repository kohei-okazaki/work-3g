# Vue 84 ページの移行前後の対応表

[受入条件](spec.md) · [移行方針](plan.md) · [ページ対応表](pages.md) · [Markdown 一覧とリンク](markdown.md) · [検証記録](tasks.md)

旧サイトの84 URL のうち、設計書の65 URL は[転送設定](../../../lib/design-redirects.mjs)で詳細設計に案内する。TOP、開発用リンク、DB、Wiki の19 URL は引き続き Vue ページを表示する。

API の通信契約は各モジュールの OpenAPI、画面遷移・バッチ・API の処理フローは[詳細設計](../../03_design/機能一覧.md)で管理する。旧バッチ時刻表の起動周期は実環境で未確認のため、[バッチの基本設計](../../02_basic-design/03_batch/バッチ処理.md)を参照する。

## TOP

| 移行前・後の URL | 現行 Vue（`pages/` 配下） | 主分類 | 移行後の表示と参照先 |
| --- | --- | --- | --- |
| `/` | TOP [index.vue](../../../pages/index.vue) | 共通 | TOP のカード、検索、ショートカットに掲載文書を加える |

## 健康管理 API

| 旧 URL | 旧ページ | 転送先 |
| --- | --- | --- |
| `/healthinfoapp/api` | 健康管理API | [機能一覧](../../03_design/機能一覧.md#02_api) |
| `/healthinfoapp/api/interface` | IF一覧 | [機能一覧](../../03_design/機能一覧.md#02_api) |
| `/healthinfoapp/api/healthinfo/regist` | 健康情報登録API | [2.1](../../03_design/02_api/設計書_2.1.健康情報登録API.md) |
| `/healthinfoapp/api/healthinfo/refer` | 健康情報照会API | [2.2](../../03_design/02_api/設計書_2.2.健康情報照会API.md) |
| `/healthinfoapp/api/healthcheck` | ヘルスチェックAPI | [2.0.1](../../03_design/02_api/設計書_2.0.1.死活監視API.md) |

## 健康管理 Dashboard

| 旧 URL | 旧ページ | 転送先 |
| --- | --- | --- |
| `/healthinfoapp/dashboard` | 健康管理Dashboard | [機能一覧](../../03_design/機能一覧.md#01_dashboard) |
| `/healthinfoapp/dashboard/list` | 画面一覧 | [機能一覧](../../03_design/機能一覧.md#01_dashboard) |
| `/healthinfoapp/dashboard/login` | ログイン | [1.0](../../03_design/01_dashboard/設計書_1.0.ログイン機能.md) |
| `/healthinfoapp/dashboard/top` | TOP | [1.0](../../03_design/01_dashboard/設計書_1.0.ログイン機能.md)の TOP 画面 |
| `/healthinfoapp/dashboard/healthinfo/regist` | 健康情報登録 | [1.1](../../03_design/01_dashboard/設計書_1.1.健康情報登録機能.md) |
| `/healthinfoapp/dashboard/healthinfo/refer` | 健康情報照会 | [1.2](../../03_design/01_dashboard/設計書_1.2.健康情報照会機能.md) |
| `/healthinfoapp/dashboard/healthinfo/detail` | 健康情報詳細 | [1.2](../../03_design/01_dashboard/設計書_1.2.健康情報照会機能.md)の健康情報詳細画面 |
| `/healthinfoapp/dashboard/healthinfo/fileRegist` | 健康情報一括登録 | [1.3](../../03_design/01_dashboard/設計書_1.3.健康情報一括登録機能.md) |
| `/healthinfoapp/dashboard/account/regist` | 一般利用者登録 | [1.4](../../03_design/01_dashboard/設計書_1.4.一般利用者登録・変更機能.md) |
| `/healthinfoapp/dashboard/account/setting` | 一般利用者設定 | [1.4](../../03_design/01_dashboard/設計書_1.4.一般利用者登録・変更機能.md)のユーザ設定変更入力画面 |
| `/healthinfoapp/dashboard/account/password` | パスワード再設定 | [1.7](../../03_design/01_dashboard/設計書_1.7.パスワード再設定機能.md) |
| `/healthinfoapp/dashboard/calorie` | カロリー計算 | [1.5](../../03_design/01_dashboard/設計書_1.5.カロリー計算機能.md) |
| `/healthinfoapp/dashboard/breath` | 肺活量計算 | [1.8](../../03_design/01_dashboard/設計書_1.8.肺活量計算機能.md) |
| `/healthinfoapp/dashboard/news` | お知らせ情報一覧 | [1.6](../../03_design/01_dashboard/設計書_1.6.お知らせ一覧機能.md) |

## 健康管理バッチ

| 旧 URL | 旧ページ | 転送先 |
| --- | --- | --- |
| `/healthinfoapp/batch` | 健康管理バッチ | [機能一覧](../../03_design/機能一覧.md#03_batch) |
| `/healthinfoapp/batch/list` | バッチ一覧 | [機能一覧](../../03_design/機能一覧.md#03_batch) |
| `/healthinfoapp/batch/healthinfo/regist` | 健康情報一括登録バッチ | [3.0](../../03_design/03_batch/設計書_3.0.健康情報登録バッチ.md) |
| `/healthinfoapp/batch/healthinfo/monthlySummary` | 月次健康情報集計バッチ | [3.2](../../03_design/03_batch/設計書_3.2.月次健康情報集計バッチ.md) |
| `/healthinfoapp/batch/healthcheck` | ヘルスチェックバッチ | [3.1](../../03_design/03_batch/設計書_3.1.ヘルスチェックバッチ.md) |
| `/healthinfoapp/batch/healthinfo/migrate` | 健康情報連携バッチ | [3.3](../../03_design/03_batch/設計書_3.3.健康情報連携バッチ.md) |
| `/healthinfoapp/batch/sqs/import` | AWS SQS取込バッチ | [3.4](../../03_design/03_batch/設計書_3.4.AWS%20SQS取込バッチ.md) |
| `/healthinfoapp/batch/daily/jobset` | 日次データ分析連携JobSet | [3.5](../../03_design/03_batch/設計書_3.5.日次データ分析連携JobSet.md) |
| `/healthinfoapp/batch/daily/healthinfo` | 日次健康情報データ分析連携バッチ | [3.6](../../03_design/03_batch/設計書_3.6.日次健康情報データ分析連携バッチ.md) |
| `/healthinfoapp/batch/daily/user` | 日次ユーザ情報データ分析連携バッチ | [3.7](../../03_design/03_batch/設計書_3.7.日次ユーザ情報データ分析連携バッチ.md) |
| `/healthinfoapp/batch/daily/api_log` | 日次API通信ログデータ分析連携バッチ | [3.8](../../03_design/03_batch/設計書_3.8.日次API通信ログデータ分析連携バッチ.md) |
| `/healthinfoapp/batch/daily/batch_log` | 日次バッチ実行ログデータ分析連携バッチ | [3.9](../../03_design/03_batch/設計書_3.9.日次バッチ実行ログデータ分析連携バッチ.md) |

## 健康情報計算 API

| 旧 URL | 旧ページ | 転送先 |
| --- | --- | --- |
| `/calc_api` | 健康情報計算API | [機能一覧](../../03_design/機能一覧.md#04_calcapi) |
| `/calc_api/interface` | IF一覧 | [機能一覧](../../03_design/機能一覧.md#04_calcapi) |
| `/calc_api/basic` | 基礎健康情報計算API | [4.2](../../03_design/04_calcapi/設計書_4.2.基礎健康情報計算API.md) |
| `/calc_api/calorie` | カロリー計算API | [4.3](../../03_design/04_calcapi/設計書_4.3.カロリー計算API.md) |
| `/calc_api/breath_capacity` | 肺活量計算API | [4.4](../../03_design/04_calcapi/設計書_4.4.肺活量計算API.md) |

## 管理者サイト用 API

| 旧 URL | 旧ページ | 転送先 |
| --- | --- | --- |
| `/root/api` | 管理者サイト用API | [機能一覧](../../03_design/機能一覧.md#05_rootapi) |
| `/root/api/interface` | IF一覧 | [機能一覧](../../03_design/機能一覧.md#05_rootapi) |
| `/root/api/healthcheck` | ヘルスチェックAPI | [5.0.1](../../03_design/05_rootapi/設計書_5.0.1.死活監視API.md) |
| `/root/api/login` | ログインAPI | [5.1.1](../../03_design/05_rootapi/設計書_5.1.1.ログインAPI.md) |
| `/root/api/top` | Top情報取得API | [5.9.1](../../03_design/05_rootapi/設計書_5.9.1.Top情報取得API.md) |
| `/root/api/top/healthinfo` | Top情報(健康情報)取得API | [5.9.2](../../03_design/05_rootapi/設計書_5.9.2.Top情報健康情報取得API.md) |
| `/root/api/top/account` | Top情報(一般利用者情報)取得API | [5.9.3](../../03_design/05_rootapi/設計書_5.9.3.Top情報一般利用者情報取得API.md) |
| `/root/api/user` | 管理ユーザ取得API | [5.2.3](../../03_design/05_rootapi/設計書_5.2.3.管理者サイトユーザ取得API.md) |
| `/root/api/user/entry` | 管理ユーザ作成API | [5.2.1](../../03_design/05_rootapi/設計書_5.2.1.管理者サイトユーザ登録API.md) |
| `/root/api/user/edit` | 管理ユーザ編集API | [5.2.2](../../03_design/05_rootapi/設計書_5.2.2.管理者サイトユーザ編集API.md) |
| `/root/api/account` | 一般利用者情報一覧取得API | [5.3.1](../../03_design/05_rootapi/設計書_5.3.1.一般利用者情報一覧取得API.md) |
| `/root/api/account/edit` | 一般利用者情報編集API | [5.3.2](../../03_design/05_rootapi/設計書_5.3.2.一般利用者情報編集API.md) |
| `/root/api/apidata` | API通信ログ一覧取得API | [5.4](../../03_design/05_rootapi/設計書_5.4.API通信情報一覧取得API.md) |
| `/root/api/healthinfo` | 健康情報一覧取得API | [5.5.1](../../03_design/05_rootapi/設計書_5.5.1.健康情報一覧取得API.md) |
| `/root/api/healthinfo/edit` | 健康情報編集API | [5.5.2](../../03_design/05_rootapi/設計書_5.5.2.健康情報編集API.md) |
| `/root/api/news` | お知らせ情報一覧取得API | [5.6.1](../../03_design/05_rootapi/設計書_5.6.1.お知らせ情報一覧取得API.md) |
| `/root/api/news/entry` | お知らせ情報登録API | [5.6.2](../../03_design/05_rootapi/設計書_5.6.2.お知らせ情報登録API.md) |
| `/root/api/news/edit` | お知らせ情報編集API | [5.6.3](../../03_design/05_rootapi/設計書_5.6.3.お知らせ情報編集API.md) |
| `/root/api/news/delete` | お知らせ情報削除API | [5.6.4](../../03_design/05_rootapi/設計書_5.6.4.お知らせ情報削除API.md) |
| `/root/api/note` | メモ情報一覧取得API | [5.7.1](../../03_design/05_rootapi/設計書_5.7.1.メモ情報一覧取得API.md) |
| `/root/api/note/entry` | メモ情報登録API | [5.7.2](../../03_design/05_rootapi/設計書_5.7.2.メモ情報登録API.md) |
| `/root/api/note/edit` | メモ情報編集API | [5.7.3](../../03_design/05_rootapi/設計書_5.7.3.メモ情報編集API.md) |
| `/root/api/note/delete` | メモ情報削除API | [5.7.4](../../03_design/05_rootapi/設計書_5.7.4.メモ情報削除API.md) |
| `/root/api/roles` | 権限マスタ一覧取得API | [5.8.1](../../03_design/05_rootapi/設計書_5.8.1.権限マスタ一覧取得API.md) |
| `/root/api/inquiry` | 問い合わせ情報一覧取得API | [5.10.1](../../03_design/05_rootapi/設計書_5.10.1.問い合わせ情報一覧取得API.md) |
| `/root/api/inquiry/edit` | 問い合わせ情報編集API | [5.10.2](../../03_design/05_rootapi/設計書_5.10.2.問い合わせ情報編集API.md) |
| `/root/api/inquiry/status` | 問い合わせステータスマスタ一覧取得API | [5.8.2](../../03_design/05_rootapi/設計書_5.8.2.問い合わせステータスマスタ一覧取得API.md) |
| `/root/api/inquiry/notice` | 問い合わせ情報通知API | [5.10.3](../../03_design/05_rootapi/設計書_5.10.3.問い合わせ情報通知API.md) |
| `/root/api/job` | Job履歴情報一覧取得API | [5.11](../../03_design/05_rootapi/設計書_5.11.バッチ実行履歴一覧取得API.md) |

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
