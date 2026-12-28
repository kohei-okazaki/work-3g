# ha-docs

[要件定義](content/01_requirements/README.md) · [基本設計](content/02_basic-design/README.md) · [詳細設計](content/03_design/機能一覧.md) · [要件トレーサビリティ](content/01_requirements/要件トレーサビリティ.md)

JavaアプリケーションのBean構成は [Springの依存性注入](./content/03_design/00_共通仕様/Springの依存性注入.md) を参照してください。

[品質検証の実行方法とレポート](verification.md)

## HA Docs の使い方

TOP の検索欄や文書ヘッダーから、Markdown のタイトル、見出し、本文、カテゴリ、タグ、原本パスと既存 Vue ページの案内を検索できます。Ctrl+K（macOS では ⌘K）で開き、上下キーと Enter で移動し、Esc で閉じます。日本語の部分一致と、空白区切りの全語一致に対応します。例えば「月次健康情報集計」で設計書を、「API-FR-003」で該当する要件の見出しを開けます。初めて検索欄にフォーカスしたときに[検索用のデータ](server/routes/docs-search.bin.get.ts)を取得します。

TOP でカテゴリ別の件数と記事一覧を確認できます。左のメニューは現在の記事まで自動で開きます。960px 未満ではヘッダーからメニューを開きます。目次は本文の H2・H3 に連動し、1280px 未満では本文の上で展開できます。初期テーマは OS に従います。手動で選んだ設定をブラウザの `ha-docs.theme` に保存します。

### 文書を追加するとき

- 詳細設計書は、[詳細設計書の配置ルール](content/03_design/機能一覧.md#詳細設計書の配置ルール)で対象モジュールと作成単位を確認してから追加します。
- 設計書は[Markdown を追加するとき](#markdown-を追加するとき)の手順で登録します。SQL 生成や入力フォームなどの操作を伴う Vue ページは `pages/` に置き、[ナビゲーション](lib/navigation.mjs) に公開パスとタイトルを登録します。本文には H2 から見出しを付けます。
- 詳細画面のレイアウトは [AppNavigationLayout](components/AppNavigationLayout.vue)、配色は [Vuetify テーマ](nuxt.config.ts)、本文の共通スタイルは [baseLayout.css](assets/baseLayout.css) で管理します。
- [見出しの抽出](composables/usePageHeadings.js)から目次に `id`、`title`、`level` を渡します。[Phase 1 の受入条件](content/04_plans/1391/spec.md) · [検証記録](content/04_plans/1391/tasks.md)

[業務用語](content/01_requirements/00_system/用語集.md) と [命名規約](../.agents/guidelines/glossary.md) を参照してください。設計書は Markdown に集約しています。API の IF、画面遷移、処理フローを Vue に再掲しないでください。旧設計書の URL は[転送設定](lib/design-redirects.mjs)で機能一覧の各節または設計番号に対応する記事へ転送します。設計番号や転送先の見出しを変更する際は[ページ対応表](content/04_plans/1392/pages.md)と転送設定も確認してください。

### Nuxt Content の取込範囲

[docs Collection](content.config.ts) は、次の範囲の原本を[共通ページ](pages/docs/%5B...slug%5D.vue)で表示します。要件・基本設計・詳細設計は TOP、個別に掲載する資料は Wiki の関連ドキュメントから開けます。各記事はタイトルとパスでも検索できます。

| 対象 | 取込方法 | 入口の URL |
| --- | --- | --- |
| [要件定義](content/01_requirements/) | 配下の Markdown。用語集・要件トレーサビリティを含む | `/docs/requirements/` |
| [基本設計](content/02_basic-design/) | 配下の Markdown。実行環境と運用を含む | `/docs/basic-design/` |
| [詳細設計](content/03_design/) | `images/` を除く配下の Markdown と、そこから参照する[画面イメージ](#詳細設計書の画面イメージ) | `/docs/design/機能一覧/` |
| [Phase 1 実装計画](content/04_plans/1391/plan.md) | 個別許可 | `/docs/plans/1391/plan/` |
| [品質検証手順](verification.md) | 個別許可 | `/docs/operations/verification/` |
| [食品成分表の更新・復旧手順](food-import.md) | 個別許可 | `/docs/operations/food-import/` |

### Markdown を追加するとき

1. 上表の自動取込先に UTF-8 の `.md` を追加し、本文に H1 を 1 つ置きます。既存の階層とファイル名を使い、原本間のリンクは相対パスで書きます。例として `content/01_requirements/00_system/用語集.md` は `/docs/requirements/00_system/用語集/` になります。`README.md` は親の URL を使います。
2. [取込処理](lib/content-inventory.mjs)は `.`・`_`・`~` で始まるファイルやディレクトリ、一時ファイル（`.tmp.` を含む名前）を除外します。新しい計画やその他の資料は公開可否を確認し、[selectedPages](lib/navigation.mjs) に個別に追加して[取込テスト](tests/content.test.mjs)を更新します。掲載外の参照先は GitHub で開きます。
3. 追加・改名、H1 の変更や新しいコード言語の使用後は開発サーバーを再起動し、[テストと静的生成](#build-setup)を実行します。大文字小文字や Unicode 正規化後に重複する URL は生成できません。通常の記事に Vue ファイルやメニュー定義の追加は不要です。

開発・生成には [Node.js 組み込みの SQLite](nuxt.config.ts) を使います。作業データは `.data/content/` に保存され、外部 DB は不要です。[移行方針](content/04_plans/1392/plan.md) · [検証記録](content/04_plans/1392/tasks.md)

### 掲載可否とカテゴリの管理

このサイトの利用者は開発・保守・運用チームです。掲載した記事は配信用データからも復元できます。実在する人の個人情報・健康情報、認証情報、社外秘の証跡を原本や `static/` に置かないでください。リポジトリ内の非掲載資料への相対リンクも、パスとリンク名は読者に見えます。

| 作業 | 変更と確認 |
| --- | --- |
| 既存カテゴリに小分類を追加 | 掲載可能な自動取込先に連番付きのサブディレクトリを作り、記事を置きます。階層は原本の配置、分類と検索用のラベルは `category` で決まります。 |
| TOP の自動取込カテゴリを追加 | 配下すべてを掲載してよいか確認します。[contentSections](lib/navigation.mjs) に `folder`、重複しない `base`、入口の `index`、表示名・説明・アイコンを加えます。上表と[原本の検査](tests/content.test.mjs)・[カードの検査](tests/navigation.test.mjs)を更新し、既存 URL と配信対象を再確認します。 |
| 一部の計画・手順だけを掲載 | [selectedPages](lib/navigation.mjs) に原本単位で指定します。`content/` 外は `fromRoot: true` で `ha-docs/` からの相対パスにします。計画や証跡のディレクトリ全体を指定しないでください。 |
| 非掲載にする | 自動取込先では `_draft/` など除外される場所に置きます。個別指定した記事は登録を外します。移動時は既存の参照、生成された URL と配信データを確認してください。 |
| Collection の項目を追加 | [スキーマ・既定値](lib/content-metadata.mjs)、[Frontmatter の許可項目](lib/publication.mjs)、利用箇所、テストを更新します。解析方法を変えたら [formatVersion](nuxt.config.ts) を更新し、再生成します。 |

機密情報の一部は[取込時の検査](lib/publication.mjs)と[生成物テスト](tests/static/output.test.mjs)で検出します。指摘を受けたら値はログに出さず、原本を確認し、例示は `<PASSWORD>` のようなプレースホルダーに置き換えます。掲載判断には本文・画像・リンク先の目視確認も必要です。

### 記事の表示と検索

Frontmatter は任意です。[メタデータ](lib/content-metadata.mjs)のタイトルは `title`、最初の H1、ファイル名の順で決まります。概要には `description`、冒頭の段落、見出しなどを使います。同じフォルダでは入口と連番を基準に並べ、`order` で順序を指定できます。カテゴリとアイコンは掲載先から補います。

```yaml
---
title: 集計処理の運用
description: 集計対象と実行結果の確認方法
category: バッチ処理
order: 2
icon: mdi-clock-outline
tags: [集計, 運用]
navigation: true
search: true
---
```

- 例の項目に加え、確認できる更新日のみ `updatedAt: "2026-12-24"` の形式で指定します。未指定のときは表示しません。未定義の項目は取込時に拒否します。表示順は同じフォルダ内で数値が小さい順、同順位ならファイル名の数値順です。
- `navigation: false` はメニュー・TOP の一覧・前後移動から、`search: false` は検索から外します。**どちらも本文は配信され、URL で閲覧できます。** 非公開資料は取込対象から外してください。
- コードフェンスには `java`、`sql` などの言語名を付けます。図は `mermaid` を指定します。図の拡大、原文表示、コピーができます。図を描けない場合は元の記述を確認できます。
- 各記事の末尾から GitHub の原本と編集画面を開けます。[リポジトリと参照ブランチ](lib/navigation.mjs)は共通です。編集には GitHub 側の権限が必要です。

### リンクと図の例

例えば `content/01_requirements/00_system/` の記事からは次のように書きます。空白は `%20` にします。掲載記事への相対リンクはサイト内 URL に、ソースコードや OpenAPI などへのリンクは GitHub に変換されます。外部 URL は認証情報を含まない HTTPS を使います。

```markdown
[用語集](./用語集.md)
[要件の入口](../README.md)
[機能一覧](../../03_design/機能一覧.md)
```

図は次のようにコードフェンスで囲みます。サイト側で安全設定とテーマを管理するため、図の中に初期化指示や設定用の Frontmatter を書かないでください。折りたたみは `<details>` と `<summary>`、改行は `<br>` が使えます。その他の生 HTML は文字列として扱います。

```mermaid
flowchart LR
  A[原本を追加] --> B[掲載範囲を確認] --> C[静的生成]
```

### 詳細設計書の画面イメージ

画面イメージは設計書と一緒に管理します。例えば `content/03_design/01_dashboard/設計書_1.0.ログイン機能.md` なら、同じ階層の `images/1.0/` に PC 用とスマートフォン用を置きます。管理画面の機能 7.1 なら `content/03_design/07_rootfront/images/7.1/` です。

| 項目 | 書き方 |
| --- | --- |
| 配置 | `images/{機能番号}/`。設計書名の番号を枝番まで合わせます。画像用フォルダは記事の自動掲載対象外です。 |
| ファイル名 | `{画面名}-{pcまたはsp}.{拡張子}`。英小文字で始め、英小文字・数字の単語をハイフンでつなぎます。状態も画面名に含めます。例は `login-error-pc.png`、`search-empty-sp.webp` です。 |
| 形式 | 標準は PNG です。JPEG と WebP も使えます。拡張子は `.png`、`.jpg`、`.jpeg`、`.webp` です。 |

設計書には次のように相対パスと、画面・状態・端末が分かる代替テキストを書きます。GitHub のプレビューでも読める標準 Markdown を使います。GitHub Raw URL、環境別の絶対 URL、配信用 URL は記載しません。

```markdown
## 画面イメージ

### ログイン画面

#### PC表示

![ログイン画面（PC）](./images/1.0/login-pc.png)

#### スマートフォン表示

![ログイン画面（スマートフォン）](./images/1.0/login-sp.png)
```

1. **追加前**に架空のテストデータを使い、個人情報・健康情報・認証情報・内部 URL・通知・画像のメタデータが残っていないか目視とファイル情報で確認します。画像の自動検査は写り込んだ内容を判定できません。
2. **追加・更新**するときは端末ごとに原本を置き、同じ状態の差し替えは同名で上書きします。改名時は参照も直し、Markdown と画像を同じ変更に含めます。`static/` へのコピーやシンボリックリンクは使用しません。
3. **削除**するときはすべての参照を外し、使わなくなった原本も削除します。非掲載の資料や未参照の画像は同梱されません。画像の公開範囲は参照元の記事と同じです。
4. **開発時**は画像や参照の変更後に `npm run dev` を再起動し、記事を再読み込みします。コミット前でも確認できます。PC・スマートフォン幅と両テーマで確認します。画像をクリックするか、Tab で選択して Enter または Space で原寸表示します。大きな画像はスクロールし、「閉じる」または Esc で戻ります。リンク内の画像はリンク先に移動します。
5. **検査**は `npm test`、`npm run generate`、`node --test tests/static/output.test.mjs` の順です。参照切れや大小文字・拡張子・機能番号の違いはエラーの設計書名と画像パスから修正します。[画面 CI](../ha-infra/ci/buildspec-ha-root-front-ci.yml) でもこの順で検査します。
6. **静的生成後**は [Build Setup](#build-setup) の HTTP サーバーで記事を開きます。開発者ツールで画像が同じサイトの `/images/design/01_dashboard/1.0/login-pc.png` などから取得されること、削除した画像が出力に残っていないことを確認します。

### 静的配信

`npm run generate` の出力 `.output/public/` 一式を同じ世代でサイトのルートに置きます。`ssr: false` のため本文はブラウザで描画します。配信先での `npm run start` や外部 DB は不要です。

- 各 URL のディレクトリで `index.html` を返し、日本語ファイル名を UTF-8 で扱います。未登録の URL には 404 を返します。
- `docs-navigation.json`（`application/json`）、`_nuxt/` 配下の JS・CSS・フォントと SQLite の `.wasm`（`application/wasm`）、`__nuxt_content/docs/sql_dump.txt`（`text/plain`）も配信します。データのパスに HTML を返す一律転送は避けてください。
- 画面イメージがある場合は `images/design/` 配下を `image/png`、`image/jpeg`、`image/webp` で配信します。出力にない旧画像が配信先に残らないようにします。
- `docs-search.bin`（`application/octet-stream`）は gzip 圧縮済みの検索データです。ブラウザ側で展開するため、格納したバイト列をそのまま配信します。保存済みの圧縮に対して `Content-Encoding: gzip` を付けないでください。
- HTML、検索データ、ダンプ、画像を含む全パスに、同じチーム向けのアクセス制御を適用できることを運用担当者が配信前に確認します。旧データがキャッシュに残らないよう世代をそろえて更新します。
- 記事の表示には JavaScript、WebAssembly と DecompressionStream が必要です。配信データを展開・参照できないブラウザには GitHub の原本を案内します。検索データを展開できない場合は Vue ページなどの既存の案内を検索できます。
- 確認時は静的 HTTP サーバーで出力だけを配信し、上表の URL で直アクセス・再読み込み、検索結果からの移動、図のある既存ページへの遷移を確認します。

## DB定義・SQL

Java 側の変更は [DB 開発規約](../.agents/guidelines/database.md)、[Mapper の実装例](../ha-db/README.md#mybatis)、[JUnit と専用 MySQL の検証手順](../ha-db/coverage.md) を参照してください。

| 配置先 | 内容 |
| --- | --- |
| [db/DB.xlsx](./db/DB.xlsx) | テーブル定義とマスタデータの定義書。 |
| [db/ddl](./db/ddl/) | 定義書と Flyway に対応するテーブル別の DDL。 |
| [db/dml](./db/dml/) | 定義書から生成するマスタデータ登録用DML。 |
| [db/others](./db/others/) | DB・ユーザの初期構築SQL、削除SQL、テーブル定義参照SQL。 |

SQL生成ツールは [ha-tools/db](../ha-tools/db/) で管理する。
[食品成分表の7表](../ha-db/src/main/resources/db/migration/V1.0.11__food_master.sql)、[食事の4表](../ha-db/src/main/resources/db/migration/V1.0.13__meal.sql)、[栄養摂取目標](../ha-db/src/main/resources/db/migration/V1.0.14__nutrition_goal.sql) と[取込履歴の列削除と制約変更](../ha-db/src/main/resources/db/migration/V1.0.15__food_import_source.sql) の複合主キー・外部キー・CHECK 制約・式を使った一意索引は、[DDL テンプレート](../ha-tools/db/templates/ddl_template.sql.j2) だけでは再現できない。再生成時は Flyway の定義と照合し、`npm --prefix ha-docs test` でテーブル別 DDL と初期行の一致を確認する。

Flywayが適用するマイグレーションSQLは [ha-db/src/main/resources/db/migration](../ha-db/src/main/resources/db/migration/) で管理し、`classpath:/db/migration`から読み込む。

## AWSローカル検証資料

| 配置先 | 内容 |
| --- | --- |
| [aws/local/step-functions](./content/aws/local/step-functions/) | 健康情報分析ワークフローの参考JSON。 |
| [aws/local/athena](./content/aws/local/athena/) | Athenaテーブルの作成・確認用の参考SQL。 |

これらはローカル検証・手動設定時の参考資料で、自動デプロイには使用しない。
現行環境のインフラ定義は [ha-infra/terraform](../ha-infra/terraform/) で管理しており、参考資料とは定義内容が異なる。
健康情報計算APIの実装・CloudFormation・デプロイ手順は [ha-calc-api](../ha-calc-api/README.md) を参照する。

## Build Setup

WSL2上にNode.js `^22.22.3 || ^24.15.0 || >=26.0.0` とnpmを用意し、`ha-docs` で実行します。
図の表示には ES2024 対応ブラウザ（Safari 17.4 以降など）を使用してください。

```bash
# 依存ライブラリのインストール
npm ci

# Content の取込範囲、ナビゲーション・検索・目次・テーマ、図、DB 定義とリンクの回帰テスト
npm test

# ローカルサーバ起動
npm run dev

# ビルド
npm run build

# ビルド済サーバ起動
npm run start

# 静的ファイル生成コマンド
npm run generate

# URL ごとの HTML、メニュー、検索、SQLite ダンプ、配信対象を検査
node --test tests/static/output.test.mjs

# ローカルで出力だけを確認する場合（Python 3）
python3 -m http.server 8085 --bind 127.0.0.1 --directory .output/public
```

開発サーバーは <http://localhost:8085> です。静的ファイルは `ha-docs/.output/public/` に生成されます。

サーバーを切り替えるときは先に起動中のものを停止します。静的配信では追加した記事の直接表示と再読み込み、メニュー、目次、本文検索、前後移動、図とコードを確認してください。依存を変更した場合はリポジトリルートで `python3 ha-tools/scripts/verification/security.py npm` を実行し、[脆弱性検査の判定](verification.md#脆弱性検査)に従います。
