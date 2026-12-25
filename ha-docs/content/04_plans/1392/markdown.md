# Markdown 265 件の一覧とリンク調査

[受入条件](spec.md) · [移行方針](plan.md) · [ページ対応表](pages.md) · [Markdown 一覧とリンク](markdown.md) · [検証記録](tasks.md)

基準は [52ff6d287](https://github.com/kohei-okazaki/work-3g/tree/52ff6d2874c5c36501667d63635fba0ccacd8fb9/ha-docs/content) の `ha-docs/content/`。今回追加する `04_plans/1392/` は集計に含めない。後半の一覧から原本を開ける。「内部リンク」は本文から同じ `content/` 内の Markdown ファイルを指す相対リンクの出現数で、未解決も含む。

## No.4 の取込結果

No.1 の調査後に `04_plans/1392/` の 5 件が加わり、`content/` 内は 270 件になった。要件 12 件、基本設計 15 件、詳細設計 66 件、実装計画 [1391/plan.md](../1391/plan.md) の 1 件の計 94 件を取り込んだ。`content/` 外からは [verification.md](../../../verification.md) だけを取り込み、計 95 件となった。その他の 176 件の計画関連資料は本文を配信しない。

ルート直下の `AGENTS.md`、`README.md`、`java-coverage.md` と `assets/README.md` は規約・案内・履歴として GitHub 参照を継続する。`content/aws/` に Markdown はなく、その他のカテゴリはなかった。[追加方法と公開 URL](../../../README.md#nuxt-content-の取込範囲) · [検証記録](tasks.md)

## 取込範囲の提案（No.1 時点）

| 配下 | Markdown | 内部リンク | 外の Markdown | その他の相対リンク | 外部リンク | Mermaid | 初回の扱い |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | --- |
| `01_requirements` | 12 | 541 | 36 | 637 | 0 | 0 | 要件、用語集、追跡表を掲載候補にする |
| `02_basic-design` | 15 | 221 | 23 | 49 | 4 | 3 | 基本設計と認証資料を掲載候補にする |
| `03_design` | 66 | 254 | 8 | 612 | 19 | 137 | 詳細設計を掲載候補にする。OpenAPI は参照のみ |
| `04_plans` | 172 | 336 | 155 | 417 | 252 | 2 | 既定で除外。運用・検証記録や画像を含むため、確認した計画だけを許可する |
| `aws` | 0 | 0 | 0 | 0 | 0 | 0 | 参考 SQL と JSON のみ。GitHub を参照 |
| **合計** | **265** | **1,352** | **222** | **1,715** | **275** | **142** | **初回候補 93 件。実際の取込は未実施** |

- 直下は上記の 5 ディレクトリ。非 Markdown は 46 件。詳細設計に YAML 4 件、作業計画に TSV 2 件、CSV 1 件、WebP 17 件、PNG 20 件、`aws/local/` に [SQL](../../aws/local/athena/HEALTH_INFO.sql) と [JSON](../../aws/local/step-functions/healthinfo-analyze-statement.json) がある。
- 全 265 件に H1 が 1 つずつある。冒頭に `title` のある Frontmatter は要件の 12 件。残る 253 件にメタデータ追記を要求しない。同名の `要件定義書.md` は 6 件、`README.md` は 2 件、`spec.md`・`plan.md`・`tasks.md` は各 52 件。タイトルやファイル名単体では識別できない。
- Mermaid フェンスは 59 ファイルに 142 個（flowchart 87、sequenceDiagram 54、erDiagram 1）。初回候補に 140 個ある。既存 Vue の図とは別に検証する。

## 相対リンクの内訳と検証

Git 追跡パスを大文字小文字も含めて比較した。既存の `marked@16.4.1` で各本文を字句解析し、表やリスト内も含めてリンクと画像を数えた。同じ宛先への繰り返しを含む。コード例の文字列は除いた。

- 表の相対リンク 3 列に、同一ページ内の `#` のみ 2 件と画像記法 16 件を加えて **3,307 件**。うち **3,304 件**のファイルまたはディレクトリが存在し、3 件は下記の旧名。外部 275 件の接続可否は対象外。
- 内部リンク 1,352 件は、解決後に同じディレクトリが 296 件、別ディレクトリへの上位経由が 820 件、下位方向が 236 件。うち README 宛て 23 件、日本語を含むパス 1,053 件。初回候補から計画書へ向かう 26 件は、掲載可否に従って振り分ける。
- その他の相対リンクには Java 881 件、OpenAPI 77 件、SQL 29 件、Excel 3 件などがある。相対パス全体でパーセント符号化は 8 件。例は `設計書_3.4.AWS%20SQS取込バッチ.md` と `%5Bseq_login_id%5D.vue`。
- フラグメント付きは 115 件。内部 32 件、外の Markdown 80 件、同一ページ 2 件は見出しの小文字化・記号除去・空白置換から得た ID 候補と一致。残り 1 件は Java の行番号。GitHub と Content の実際のアンカー、初回表示時のスクロールは No.8・13 で実機確認する。

### 既存の未解決リンク

| 参照元と行 | No.1 調査時のリンク先の末尾 | 確認した改名先 |
| --- | --- | --- |
| [1300/tasks.md](../1300/tasks.md) 16 行、[1336/spec.md](../1336/spec.md) 3 行 | `設計書_1.4.アカウント登録・変更機能.md` | [設計書 1.4 一般利用者登録・変更機能](../../03_design/01_dashboard/設計書_1.4.一般利用者登録・変更機能.md) |
| [1332/report.md](../1332/report.md) 184 行 | `AccountRecoveryPersistenceTest.java` | [DashboardUserRecoveryPersistenceTest.java](../../../../ha-business/src/test/java/jp/co/ha/business/recovery/DashboardUserRecoveryPersistenceTest.java) |

[改名の記録](../1367/tasks.md)も参照。No.13 で上記 3 件のリンク先を修正し、当時の実行コマンドと本文は維持した。[相対リンクの回帰テスト](../../../tests/links.test.mjs)にサイト掲載対象外の計画書も含めた。

## 要件定義（12 件）

| `01_requirements/` からのパス | 内部リンク | Mermaid |
| --- | ---: | ---: |
| [00_system/システム概要.md](../../01_requirements/00_system/システム概要.md) | 8 | 0 |
| [00_system/共通機能要件.md](../../01_requirements/00_system/共通機能要件.md) | 1 | 0 |
| [00_system/用語集.md](../../01_requirements/00_system/用語集.md) | 0 | 0 |
| [00_system/非機能要件.md](../../01_requirements/00_system/非機能要件.md) | 3 | 0 |
| [01_dashboard/要件定義書.md](../../01_requirements/01_dashboard/要件定義書.md) | 14 | 0 |
| [02_api/要件定義書.md](../../01_requirements/02_api/要件定義書.md) | 4 | 0 |
| [03_batch/要件定義書.md](../../01_requirements/03_batch/要件定義書.md) | 8 | 0 |
| [04_calc_api/要件定義書.md](../../01_requirements/04_calc_api/要件定義書.md) | 8 | 0 |
| [05_root/要件定義書.md](../../01_requirements/05_root/要件定義書.md) | 12 | 0 |
| [06_trackapi/要件定義書.md](../../01_requirements/06_trackapi/要件定義書.md) | 5 | 0 |
| [README.md](../../01_requirements/README.md) | 13 | 0 |
| [要件トレーサビリティ.md](../../01_requirements/要件トレーサビリティ.md) | 465 | 0 |

## 基本設計（15 件）

| `02_basic-design/` からのパス | 内部リンク | Mermaid |
| --- | ---: | ---: |
| [00_system/システム共通.md](../../02_basic-design/00_system/システム共通.md) | 16 | 1 |
| [01_dashboard/ログインと利用者管理.md](../../02_basic-design/01_dashboard/ログインと利用者管理.md) | 9 | 0 |
| [01_dashboard/健康情報と利用者メニュー.md](../../02_basic-design/01_dashboard/健康情報と利用者メニュー.md) | 17 | 1 |
| [02_api/健康情報API.md](../../02_basic-design/02_api/健康情報API.md) | 12 | 0 |
| [03_batch/バッチ処理.md](../../02_basic-design/03_batch/バッチ処理.md) | 20 | 0 |
| [04_calc_api/健康指標の計算.md](../../02_basic-design/04_calc_api/健康指標の計算.md) | 10 | 0 |
| [05_root/管理API.md](../../02_basic-design/05_root/管理API.md) | 39 | 0 |
| [05_root/管理画面.md](../../02_basic-design/05_root/管理画面.md) | 9 | 0 |
| [06_trackapi/健康情報連携.md](../../02_basic-design/06_trackapi/健康情報連携.md) | 6 | 0 |
| [07_common/共通処理.md](../../02_basic-design/07_common/共通処理.md) | 6 | 0 |
| [07_common/共通業務.md](../../02_basic-design/07_common/共通業務.md) | 13 | 0 |
| [08_database/データ管理.md](../../02_basic-design/08_database/データ管理.md) | 12 | 1 |
| [09_infrastructure/実行環境と運用.md](../../02_basic-design/09_infrastructure/実行環境と運用.md) | 10 | 0 |
| [README.md](../../02_basic-design/README.md) | 31 | 0 |
| [パスワードの保存と認証.md](../../02_basic-design/パスワードの保存と認証.md) | 11 | 0 |

## 詳細設計（66 件）

| `03_design/` からのパス | 内部リンク | Mermaid |
| --- | ---: | ---: |
| [01_dashboard/設計書_1.0.ログイン機能.md](../../03_design/01_dashboard/設計書_1.0.ログイン機能.md) | 2 | 6 |
| [01_dashboard/設計書_1.1.健康情報登録機能.md](../../03_design/01_dashboard/設計書_1.1.健康情報登録機能.md) | 4 | 7 |
| [01_dashboard/設計書_1.2.健康情報照会機能.md](../../03_design/01_dashboard/設計書_1.2.健康情報照会機能.md) | 1 | 7 |
| [01_dashboard/設計書_1.3.健康情報一括登録機能.md](../../03_design/01_dashboard/設計書_1.3.健康情報一括登録機能.md) | 4 | 5 |
| [01_dashboard/設計書_1.4.一般利用者登録・変更機能.md](../../03_design/01_dashboard/設計書_1.4.一般利用者登録・変更機能.md) | 9 | 7 |
| [01_dashboard/設計書_1.5.カロリー計算機能.md](../../03_design/01_dashboard/設計書_1.5.カロリー計算機能.md) | 0 | 4 |
| [01_dashboard/設計書_1.6.お知らせ一覧機能.md](../../03_design/01_dashboard/設計書_1.6.お知らせ一覧機能.md) | 0 | 3 |
| [01_dashboard/設計書_1.7.パスワード再設定機能.md](../../03_design/01_dashboard/設計書_1.7.パスワード再設定機能.md) | 5 | 2 |
| [01_dashboard/設計書_1.8.肺活量計算機能.md](../../03_design/01_dashboard/設計書_1.8.肺活量計算機能.md) | 0 | 4 |
| [01_dashboard/設計書_1.9.問い合わせ機能.md](../../03_design/01_dashboard/設計書_1.9.問い合わせ機能.md) | 2 | 0 |
| [02_api/設計書_2.0.ヘルスチェックAPI.md](../../03_design/02_api/設計書_2.0.ヘルスチェックAPI.md) | 2 | 0 |
| [02_api/設計書_2.1.健康情報登録API.md](../../03_design/02_api/設計書_2.1.健康情報登録API.md) | 2 | 4 |
| [02_api/設計書_2.2.健康情報照会API.md](../../03_design/02_api/設計書_2.2.健康情報照会API.md) | 2 | 3 |
| [03_batch/設計書_3.0.健康情報登録バッチ.md](../../03_design/03_batch/設計書_3.0.健康情報登録バッチ.md) | 9 | 2 |
| [03_batch/設計書_3.1.ヘルスチェックバッチ.md](../../03_design/03_batch/設計書_3.1.ヘルスチェックバッチ.md) | 5 | 2 |
| [03_batch/設計書_3.10.データパージバッチ.md](../../03_design/03_batch/設計書_3.10.データパージバッチ.md) | 3 | 2 |
| [03_batch/設計書_3.11.バッチ共通処理.md](../../03_design/03_batch/設計書_3.11.バッチ共通処理.md) | 2 | 2 |
| [03_batch/設計書_3.2.月次健康情報集計バッチ.md](../../03_design/03_batch/設計書_3.2.月次健康情報集計バッチ.md) | 7 | 2 |
| [03_batch/設計書_3.3.健康情報連携バッチ.md](../../03_design/03_batch/設計書_3.3.健康情報連携バッチ.md) | 10 | 2 |
| [03_batch/設計書_3.4.AWS SQS取込バッチ.md](../../03_design/03_batch/設計書_3.4.AWS%20SQS取込バッチ.md) | 6 | 2 |
| [03_batch/設計書_3.5.日次データ分析連携JobSet.md](../../03_design/03_batch/設計書_3.5.日次データ分析連携JobSet.md) | 15 | 2 |
| [03_batch/設計書_3.6.日次健康情報データ分析連携バッチ.md](../../03_design/03_batch/設計書_3.6.日次健康情報データ分析連携バッチ.md) | 6 | 2 |
| [03_batch/設計書_3.7.日次ユーザ情報データ分析連携バッチ.md](../../03_design/03_batch/設計書_3.7.日次ユーザ情報データ分析連携バッチ.md) | 5 | 2 |
| [03_batch/設計書_3.8.日次API通信ログデータ分析連携バッチ.md](../../03_design/03_batch/設計書_3.8.日次API通信ログデータ分析連携バッチ.md) | 5 | 2 |
| [03_batch/設計書_3.9.日次バッチ実行ログデータ分析連携バッチ.md](../../03_design/03_batch/設計書_3.9.日次バッチ実行ログデータ分析連携バッチ.md) | 5 | 2 |
| [04_calcapi/設計書_4.2.基礎健康情報計算API.md](../../03_design/04_calcapi/設計書_4.2.基礎健康情報計算API.md) | 0 | 2 |
| [04_calcapi/設計書_4.3.カロリー計算API.md](../../03_design/04_calcapi/設計書_4.3.カロリー計算API.md) | 0 | 2 |
| [04_calcapi/設計書_4.4.肺活量計算API.md](../../03_design/04_calcapi/設計書_4.4.肺活量計算API.md) | 0 | 2 |
| [05_rootapi/設計書_5.0.ヘルスチェックAPI.md](../../03_design/05_rootapi/設計書_5.0.ヘルスチェックAPI.md) | 2 | 0 |
| [05_rootapi/設計書_5.1.ログインAPI.md](../../03_design/05_rootapi/設計書_5.1.ログインAPI.md) | 2 | 1 |
| [05_rootapi/設計書_5.10.1.問い合わせ情報一覧取得API.md](../../03_design/05_rootapi/設計書_5.10.1.問い合わせ情報一覧取得API.md) | 1 | 2 |
| [05_rootapi/設計書_5.10.2.問い合わせ情報編集API.md](../../03_design/05_rootapi/設計書_5.10.2.問い合わせ情報編集API.md) | 1 | 2 |
| [05_rootapi/設計書_5.10.3.問い合わせ情報通知API.md](../../03_design/05_rootapi/設計書_5.10.3.問い合わせ情報通知API.md) | 1 | 2 |
| [05_rootapi/設計書_5.11.バッチ実行履歴一覧取得API.md](../../03_design/05_rootapi/設計書_5.11.バッチ実行履歴一覧取得API.md) | 2 | 2 |
| [05_rootapi/設計書_5.12.管理画面ログアウト.md](../../03_design/05_rootapi/設計書_5.12.管理画面ログアウト.md) | 3 | 0 |
| [05_rootapi/設計書_5.13.管理APIのログとエラー通知.md](../../03_design/05_rootapi/設計書_5.13.管理APIのログとエラー通知.md) | 2 | 0 |
| [05_rootapi/設計書_5.14.管理画面の入力支援と表示設定.md](../../03_design/07_rootfront/設計書_7.0.管理画面の入力支援と表示設定.md) | 2 | 0 |
| [05_rootapi/設計書_5.2.1.管理者サイトユーザ登録API.md](../../03_design/05_rootapi/設計書_5.2.1.管理者サイトユーザ登録API.md) | 1 | 2 |
| [05_rootapi/設計書_5.2.2.管理者サイトユーザ編集API.md](../../03_design/05_rootapi/設計書_5.2.2.管理者サイトユーザ編集API.md) | 1 | 2 |
| [05_rootapi/設計書_5.2.3.管理者サイトユーザ取得API.md](../../03_design/05_rootapi/設計書_5.2.3.管理者サイトユーザ取得API.md) | 1 | 2 |
| [05_rootapi/設計書_5.3.1.一般利用者情報一覧取得API.md](../../03_design/05_rootapi/設計書_5.3.1.一般利用者情報一覧取得API.md) | 1 | 2 |
| [05_rootapi/設計書_5.3.2.一般利用者情報編集API.md](../../03_design/05_rootapi/設計書_5.3.2.一般利用者情報編集API.md) | 1 | 2 |
| [05_rootapi/設計書_5.4.API通信情報一覧取得API.md](../../03_design/05_rootapi/設計書_5.4.API通信情報一覧取得API.md) | 1 | 2 |
| [05_rootapi/設計書_5.5.1.健康情報一覧取得API.md](../../03_design/05_rootapi/設計書_5.5.1.健康情報一覧取得API.md) | 2 | 2 |
| [05_rootapi/設計書_5.5.2.健康情報編集API.md](../../03_design/05_rootapi/設計書_5.5.2.健康情報編集API.md) | 2 | 2 |
| [05_rootapi/設計書_5.6.1.お知らせ情報一覧取得API.md](../../03_design/05_rootapi/設計書_5.6.1.お知らせ情報一覧取得API.md) | 1 | 2 |
| [05_rootapi/設計書_5.6.2.お知らせ情報登録API.md](../../03_design/05_rootapi/設計書_5.6.2.お知らせ情報登録API.md) | 1 | 2 |
| [05_rootapi/設計書_5.6.3.お知らせ情報編集API.md](../../03_design/05_rootapi/設計書_5.6.3.お知らせ情報編集API.md) | 1 | 2 |
| [05_rootapi/設計書_5.6.4.お知らせ情報削除API.md](../../03_design/05_rootapi/設計書_5.6.4.お知らせ情報削除API.md) | 1 | 2 |
| [05_rootapi/設計書_5.7.1.メモ情報一覧取得API.md](../../03_design/05_rootapi/設計書_5.7.1.メモ情報一覧取得API.md) | 1 | 2 |
| [05_rootapi/設計書_5.7.2.メモ情報登録API.md](../../03_design/05_rootapi/設計書_5.7.2.メモ情報登録API.md) | 1 | 2 |
| [05_rootapi/設計書_5.7.3.メモ情報編集API.md](../../03_design/05_rootapi/設計書_5.7.3.メモ情報編集API.md) | 1 | 2 |
| [05_rootapi/設計書_5.7.4.メモ情報削除API.md](../../03_design/05_rootapi/設計書_5.7.4.メモ情報削除API.md) | 1 | 2 |
| [05_rootapi/設計書_5.8.1.権限マスタ一覧取得API.md](../../03_design/05_rootapi/設計書_5.8.1.権限マスタ一覧取得API.md) | 1 | 2 |
| [05_rootapi/設計書_5.8.2.問い合わせステータスマスタ一覧取得API.md](../../03_design/05_rootapi/設計書_5.8.2.問い合わせステータスマスタ一覧取得API.md) | 1 | 2 |
| [05_rootapi/設計書_5.9.1.Top情報取得API.md](../../03_design/05_rootapi/設計書_5.9.1.Top情報取得API.md) | 1 | 2 |
| [05_rootapi/設計書_5.9.2.Top情報健康情報取得API.md](../../03_design/05_rootapi/設計書_5.9.2.Top情報健康情報取得API.md) | 1 | 2 |
| [05_rootapi/設計書_5.9.3.Top情報一般利用者情報取得API.md](../../03_design/05_rootapi/設計書_5.9.3.Top情報一般利用者情報取得API.md) | 1 | 2 |
| [06_trackapi/設計書_6.0.健康情報連携API.md](../../03_design/06_trackapi/設計書_6.0.健康情報連携API.md) | 3 | 1 |
| [06_trackapi/設計書_6.1.疎通確認.md](../../02_basic-design/06_trackapi/健康情報連携.md#内部の疎通応答) | 3 | 0 |
| [JVMヒープ監視.md](../../03_design/00_共通仕様/JVMヒープ監視.md) | 3 | 0 |
| [Springの依存性注入.md](../../03_design/00_共通仕様/Springの依存性注入.md) | 1 | 0 |
| [体組成管理.md](../../03_design/00_共通仕様/体組成管理.md) | 17 | 0 |
| [共通データ検索仕様.md](../../03_design/00_共通仕様/共通データ検索仕様.md) | 0 | 2 |
| [機能一覧.md](../../03_design/機能一覧.md) | 70 | 0 |
| 運動記録と分析（調査時は1件。現在は[画面](../../03_design/01_dashboard/設計書_1.10.運動記録と分析機能.md)と[API](../../03_design/02_api/設計書_2.3.運動記録API.md)に分割） | 7 | 1 |

## 作業計画（172 件）

`04_plans/` 配下の 57 ディレクトリを単位に示す。各行のリンク数と図数はその行のファイルの合計。掲載の可否はファイルごとに判断する。

| ディレクトリ | Markdown | 内部リンク | Mermaid |
| --- | --- | ---: | ---: |
| `1268-checkstyle/` | [spec.md](../../04_plans/1268-checkstyle/spec.md) · [plan.md](../../04_plans/1268-checkstyle/plan.md) · [tasks.md](../../04_plans/1268-checkstyle/tasks.md) | 7 | 0 |
| `1268-front-unit-test/` | [spec.md](../../04_plans/1268-front-unit-test/spec.md) · [plan.md](../../04_plans/1268-front-unit-test/plan.md) · [tasks.md](../../04_plans/1268-front-unit-test/tasks.md) | 1 | 0 |
| `1268-spotbugs/` | [spec.md](../../04_plans/1268-spotbugs/spec.md) · [plan.md](../../04_plans/1268-spotbugs/plan.md) · [tasks.md](../../04_plans/1268-spotbugs/tasks.md) | 5 | 0 |
| `1270/` | [spec.md](../../04_plans/1270/spec.md) · [plan.md](../../04_plans/1270/plan.md) · [tasks.md](../../04_plans/1270/tasks.md) | 5 | 0 |
| `1275-phase2/` | [spec.md](../../04_plans/1275-phase2/spec.md) · [plan.md](../../04_plans/1275-phase2/plan.md) · [tasks.md](../../04_plans/1275-phase2/tasks.md) | 0 | 0 |
| `1275-phase3/` | [spec.md](../../04_plans/1275-phase3/spec.md) · [plan.md](../../04_plans/1275-phase3/plan.md) · [tasks.md](../../04_plans/1275-phase3/tasks.md) | 2 | 0 |
| `1279/` | [spec.md](../../04_plans/1279/spec.md) · [plan.md](../../04_plans/1279/plan.md) · [tasks.md](../../04_plans/1279/tasks.md) | 3 | 0 |
| `1280-jakarta-validation/` | [spec.md](../../04_plans/1280-jakarta-validation/spec.md) · [plan.md](../../04_plans/1280-jakarta-validation/plan.md) · [tasks.md](../../04_plans/1280-jakarta-validation/tasks.md) | 1 | 0 |
| `1283-configuration-properties/` | [spec.md](../../04_plans/1283-configuration-properties/spec.md) · [plan.md](../../04_plans/1283-configuration-properties/plan.md) · [tasks.md](../../04_plans/1283-configuration-properties/tasks.md) | 2 | 0 |
| `1284-spring-transactions/` | [spec.md](../../04_plans/1284-spring-transactions/spec.md) · [plan.md](../../04_plans/1284-spring-transactions/plan.md) · [tasks.md](../../04_plans/1284-spring-transactions/tasks.md) | 0 | 0 |
| `1285/` | [spec.md](../../04_plans/1285/spec.md) · [plan.md](../../04_plans/1285/plan.md) · [tasks.md](../../04_plans/1285/tasks.md) | 3 | 0 |
| `1286/` | [spec.md](../../04_plans/1286/spec.md) · [plan.md](../../04_plans/1286/plan.md) · [tasks.md](../../04_plans/1286/tasks.md) | 3 | 0 |
| `1289/` | [spec.md](../../04_plans/1289/spec.md) · [plan.md](../../04_plans/1289/plan.md) · [tasks.md](../../04_plans/1289/tasks.md) | 2 | 0 |
| `1293/` | [spec.md](../../04_plans/1293/spec.md) · [plan.md](../../04_plans/1293/plan.md) · [tasks.md](../../04_plans/1293/tasks.md) · [aws-checks.md](../../04_plans/1293/aws-checks.md) · [cost.md](../../04_plans/1293/cost.md) · [internal-http.md](../../04_plans/1293/internal-http.md) · [security.md](../../04_plans/1293/security.md) · [verification.md](../../04_plans/1293/verification.md) | 69 | 2 |
| `1294-spring-profile/` | [spec.md](../../04_plans/1294-spring-profile/spec.md) · [plan.md](../../04_plans/1294-spring-profile/plan.md) · [tasks.md](../../04_plans/1294-spring-profile/tasks.md) | 0 | 0 |
| `1296/` | [spec.md](../../04_plans/1296/spec.md) · [plan.md](../../04_plans/1296/plan.md) · [tasks.md](../../04_plans/1296/tasks.md) | 0 | 0 |
| `1298/` | [spec.md](../../04_plans/1298/spec.md) · [plan.md](../../04_plans/1298/plan.md) · [tasks.md](../../04_plans/1298/tasks.md) | 2 | 0 |
| `1299/` | [spec.md](../../04_plans/1299/spec.md) · [plan.md](../../04_plans/1299/plan.md) · [tasks.md](../../04_plans/1299/tasks.md) | 1 | 0 |
| `1300/` | [spec.md](../../04_plans/1300/spec.md) · [plan.md](../../04_plans/1300/plan.md) · [tasks.md](../../04_plans/1300/tasks.md) | 2 | 0 |
| `1301/` | [spec.md](../../04_plans/1301/spec.md) · [plan.md](../../04_plans/1301/plan.md) · [tasks.md](../../04_plans/1301/tasks.md) | 4 | 0 |
| `1308/` | [spec.md](../../04_plans/1308/spec.md) · [plan.md](../../04_plans/1308/plan.md) · [tasks.md](../../04_plans/1308/tasks.md) | 2 | 0 |
| `1323/` | [spec.md](../../04_plans/1323/spec.md) · [plan.md](../../04_plans/1323/plan.md) · [tasks.md](../../04_plans/1323/tasks.md) | 4 | 0 |
| `1324/` | [results.md](../../04_plans/1324/results.md) | 0 | 0 |
| `1327/` | [verification.md](../../04_plans/1327/verification.md) | 0 | 0 |
| `1328/` | [spec.md](../../04_plans/1328/spec.md) · [plan.md](../../04_plans/1328/plan.md) · [tasks.md](../../04_plans/1328/tasks.md) | 3 | 0 |
| `1329/` | [spec.md](../../04_plans/1329/spec.md) · [plan.md](../../04_plans/1329/plan.md) · [tasks.md](../../04_plans/1329/tasks.md) | 10 | 0 |
| `1331/` | [spec.md](../../04_plans/1331/spec.md) · [plan.md](../../04_plans/1331/plan.md) · [tasks.md](../../04_plans/1331/tasks.md) | 2 | 0 |
| `1332/` | [changes.md](../../04_plans/1332/changes.md) · [report.md](../../04_plans/1332/report.md) | 26 | 0 |
| `1333/` | [spec.md](../../04_plans/1333/spec.md) · [plan.md](../../04_plans/1333/plan.md) · [tasks.md](../../04_plans/1333/tasks.md) | 7 | 0 |
| `1334/` | [spec.md](../../04_plans/1334/spec.md) · [plan.md](../../04_plans/1334/plan.md) · [tasks.md](../../04_plans/1334/tasks.md) | 5 | 0 |
| `1335/` | [spec.md](../../04_plans/1335/spec.md) · [plan.md](../../04_plans/1335/plan.md) · [tasks.md](../../04_plans/1335/tasks.md) | 5 | 0 |
| `1336/` | [spec.md](../../04_plans/1336/spec.md) · [plan.md](../../04_plans/1336/plan.md) · [tasks.md](../../04_plans/1336/tasks.md) | 8 | 0 |
| `1337/` | [spec.md](../../04_plans/1337/spec.md) · [plan.md](../../04_plans/1337/plan.md) · [tasks.md](../../04_plans/1337/tasks.md) | 5 | 0 |
| `1338/` | [spec.md](../../04_plans/1338/spec.md) · [plan.md](../../04_plans/1338/plan.md) · [tasks.md](../../04_plans/1338/tasks.md) | 5 | 0 |
| `1339/` | [spec.md](../../04_plans/1339/spec.md) · [plan.md](../../04_plans/1339/plan.md) · [tasks.md](../../04_plans/1339/tasks.md) | 10 | 0 |
| `1340/` | [spec.md](../../04_plans/1340/spec.md) · [plan.md](../../04_plans/1340/plan.md) · [tasks.md](../../04_plans/1340/tasks.md) | 5 | 0 |
| `1341/` | [spec.md](../../04_plans/1341/spec.md) · [plan.md](../../04_plans/1341/plan.md) · [tasks.md](../../04_plans/1341/tasks.md) | 3 | 0 |
| `1342/` | [spec.md](../../04_plans/1342/spec.md) · [plan.md](../../04_plans/1342/plan.md) · [tasks.md](../../04_plans/1342/tasks.md) | 2 | 0 |
| `1343/` | [spec.md](../../04_plans/1343/spec.md) · [plan.md](../../04_plans/1343/plan.md) · [tasks.md](../../04_plans/1343/tasks.md) | 2 | 0 |
| `1346/` | [spec.md](../../04_plans/1346/spec.md) · [plan.md](../../04_plans/1346/plan.md) · [tasks.md](../../04_plans/1346/tasks.md) · [classes.md](../../04_plans/1346/classes.md) · [results.md](../../04_plans/1346/results.md) | 15 | 0 |
| `1347/` | [spec.md](../../04_plans/1347/spec.md) · [plan.md](../../04_plans/1347/plan.md) · [tasks.md](../../04_plans/1347/tasks.md) | 1 | 0 |
| `1348/` | [spec.md](../../04_plans/1348/spec.md) · [plan.md](../../04_plans/1348/plan.md) · [tasks.md](../../04_plans/1348/tasks.md) | 2 | 0 |
| `1349/` | [spec.md](../../04_plans/1349/spec.md) · [plan.md](../../04_plans/1349/plan.md) · [tasks.md](../../04_plans/1349/tasks.md) | 8 | 0 |
| `1351/` | [spec.md](../../04_plans/1351/spec.md) · [plan.md](../../04_plans/1351/plan.md) · [tasks.md](../../04_plans/1351/tasks.md) · [baseline.md](../../04_plans/1351/baseline.md) · [inventory.md](../../04_plans/1351/inventory.md) | 16 | 0 |
| `1354/` | [spec.md](../../04_plans/1354/spec.md) · [plan.md](../../04_plans/1354/plan.md) · [tasks.md](../../04_plans/1354/tasks.md) · [comparison.md](../../04_plans/1354/comparison.md) | 9 | 0 |
| `1358/` | [results.md](../../04_plans/1358/results.md) | 3 | 0 |
| `1359/` | [spec.md](../../04_plans/1359/spec.md) · [plan.md](../../04_plans/1359/plan.md) · [tasks.md](../../04_plans/1359/tasks.md) | 15 | 0 |
| `1363/` | [spec.md](../../04_plans/1363/spec.md) · [plan.md](../../04_plans/1363/plan.md) · [tasks.md](../../04_plans/1363/tasks.md) | 4 | 0 |
| `1366/` | [results.md](../../04_plans/1366/results.md) | 1 | 0 |
| `1367/` | [spec.md](../../04_plans/1367/spec.md) · [plan.md](../../04_plans/1367/plan.md) · [tasks.md](../../04_plans/1367/tasks.md) | 6 | 0 |
| `1368/` | [spec.md](../../04_plans/1368/spec.md) · [plan.md](../../04_plans/1368/plan.md) · [tasks.md](../../04_plans/1368/tasks.md) | 8 | 0 |
| `1391/` | [spec.md](../../04_plans/1391/spec.md) · [plan.md](../../04_plans/1391/plan.md) · [tasks.md](../../04_plans/1391/tasks.md) | 4 | 0 |
| `ha-infra-migration/` | [spec.md](../../04_plans/ha-infra-migration/spec.md) · [plan.md](../../04_plans/ha-infra-migration/plan.md) · [tasks.md](../../04_plans/ha-infra-migration/tasks.md) | 11 | 0 |
| `ha-track-python-ci/` | [spec.md](../../04_plans/ha-track-python-ci/spec.md) · [plan.md](../../04_plans/ha-track-python-ci/plan.md) · [tasks.md](../../04_plans/ha-track-python-ci/tasks.md) | 1 | 0 |
| `java-security-review/` | [spec.md](../../04_plans/java-security-review/spec.md) · [plan.md](../../04_plans/java-security-review/plan.md) · [tasks.md](../../04_plans/java-security-review/tasks.md) | 13 | 0 |
| `jdbc-autoconfiguration/` | [spec.md](../../04_plans/jdbc-autoconfiguration/spec.md) · [plan.md](../../04_plans/jdbc-autoconfiguration/plan.md) · [tasks.md](../../04_plans/jdbc-autoconfiguration/tasks.md) | 0 | 0 |
| `track-healthz/` | [spec.md](../../04_plans/track-healthz/spec.md) · [plan.md](../../04_plans/track-healthz/plan.md) · [tasks.md](../../04_plans/track-healthz/tasks.md) | 3 | 0 |
