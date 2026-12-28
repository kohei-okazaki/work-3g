# 管理一覧の作業記録

[受入条件](spec.md) · [実装計画](plan.md) · [共通の表示と操作](../../03_design/07_rootfront/設計書_7.0.管理画面の入力支援と表示設定.md)

- [x] AC-01・02・03　問い合わせ一覧を基準に、[共通一覧](../../../../ha-root-front/components/AppList.vue)、詳細パネル、状態バッジ、ページ取得を実装した。
- [x] AC-01・03・04　利用者、健康情報、お知らせ、メモに適用し、登録・編集・削除の入力、確認、失敗時の動作を共通化した。
- [x] AC-01・02・03・05　通信・バッチ履歴に適用し、時系列表示、全行表示、再試行を確認した。
- [x] AC-01〜05　要件と設計書の更新、静的解析、単体・ブラウザーテスト、ビルド、静的生成

## 受入条件の検証

| 対象 | 確認した操作 | 主なテスト |
| --- | --- | --- |
| 問い合わせ | 20件、マスタの再試行、条件の組合せ、0件から次ページへの移動、応答順の逆転、更新成否と対応者 | [inquiry](../../../../ha-root-front/tests/nuxt/inquiry.test.mjs) |
| 一般利用者・健康情報 | 各30件、ID等の絞り込み、ファイル設定、日付、体組成の変更と解除、再計算結果、再取得失敗後の操作制限 | [listEdits](../../../../ha-root-front/tests/nuxt/listEdits.test.mjs) |
| お知らせ・メモ | 登録・編集・削除、入力保持、重複送信防止、権限失効、タグ、本文、本人IDの送信 | [entryComponents](../../../../ha-root-front/tests/nuxt/entryComponents.test.mjs)・[newsNotes](../../../../ha-root-front/tests/nuxt/newsNotes.test.mjs)・[listEdits](../../../../ha-root-front/tests/nuxt/listEdits.test.mjs) |
| 通信・バッチ履歴 | 各30件、同一ページ内の時系列、状態の色、起動引数、失敗したページの再試行 | [logLists](../../../../ha-root-front/tests/nuxt/logLists.test.mjs) |
| 共通 | Chromium での7一覧、テーマ、画面幅、右パネル、フォーカス、スクロール復帰、保存と再試行 | [admin](../../../../ha-root-front/tests/e2e/admin.e2e.mjs) |

## 検証結果（2026年12月26日）

Node.js 24.15.0、npm 11.12.1 で実行し、以下はすべて終了コード0。

| 検証 | 結果 |
| --- | --- |
| 管理画面の npm ci | 依存宣言とロックの変更なし。npm の監査出力は脆弱性0件 |
| frontend.sh | ESLint・型チェック成功。Vitest 226件成功、スキップ0件。カバレッジは文92.17%、分岐91.12%、関数91.24%、行92.76%。出力は ha-root-front の reports/junit.xml と coverage/index.html |
| build:local・generate:local | 7画面を含む12経路を静的生成。7画面の HTML が参照する資材145件の存在を確認 |
| test:e2e | Chromium で16件成功。375px幅で状態タブ全体が表示されることも確認 |
| HA Docs | 単体42件、静的生成、生成物5件が成功。作業記録は配信対象外 |

管理画面のビルドではチャンクサイズと処理時間、Nitro 内部の cache-driver.mjs の解決に警告が出た。生成したクライアント側の JavaScript に該当モジュールやローカルパスの参照はない。

## 検証範囲

管理 API は既存契約の模擬応答を使う。実データ、外部ストレージ、通知、計算 API の処理、AWS 上の挙動は対象外。[要件書第16節](../../01_requirements/05_root/要件定義書.md)に既存のタグ保存と身長・体重の送信型の差異を記した。
